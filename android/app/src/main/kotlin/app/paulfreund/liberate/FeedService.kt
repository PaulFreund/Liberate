package app.paulfreund.liberate

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

/*
 * Limit events to apps covered by consent. NodeFacts checks those windows, FeedMask
 * covers recognized feed regions, and LeaveLadder exits persistent short-video players. The
 * arrival check lets an app finish its opening transition. All checks pause on the lock screen.
 */
class FeedService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var rules: ScreenRules
    private var plan: ServicePlan? = null
    private val ladders = HashMap<String, LeaveLadder>()
    private val throttle = CheckThrottle(SystemClock::uptimeMillis)
    private var pendingCheck: Runnable? = null
    private var recoveryChecks = 0
    private var pendingRecheck: Runnable? = null
    private val arrivals = ArrivalGate(SystemClock::uptimeMillis)
    private var pendingConfirm: Runnable? = null
    private var pendingClosingLook: Runnable? = null
    private var tikTokProfileClicks = 0
    private var nextTikTokProfileClickAt = 0L
    private data class InstagramMenu(val home: Box, val expiresAt: Long)
    private val instagramSearch = InstagramSearch(SystemClock::elapsedRealtime)
    private var instagramMenu: InstagramMenu? = null
    private var instagramTabTried = false
    private var instagramMenuTried = false
    private val notice = NoticeWindow(this, main)
    private val feedMask = FeedMask(this)
    private val onSettings: () -> Unit = { applyPlan() }
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            cancelTimers()
            ladders.values.forEach { it.reset() }
            notice.hide()
            feedMask.hide()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        rules = Rules.load(this)
        running = this
        SettingsStore.addListener(onSettings)
        // SCREEN_OFF is a protected system broadcast.
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
        // No Accessibility cache, so no other app's events reach this process (see NodeFacts).
        setCacheEnabled(false)
        applyPlan()
    }

    /** Applies the plan to the CURRENT service info; never a new one (an info without its list means every app). */
    private fun applyPlan() {
        val s = SettingsStore.get(this)
        val next = ServiceConfig.plan(rules.packages, s.consent)
        check(next.packages.isNotEmpty())
        if (plan == next) return
        val info = serviceInfo ?: return
        info.packageNames = next.packages.toTypedArray()
        info.eventTypes = next.eventTypes
        info.notificationTimeout = 0
        serviceInfo = info
        plan = next
        instagramSearch.clear()
        recoveryChecks = 0
        tikTokProfileClicks = 0
        resetInstagramNavigation()
        feedMask.hide()
        if (!next.active) {
            cancelTimers()
            ladders.values.forEach { it.reset() }
            setCacheEnabled(false)
        } else if (next.packages.any { it == ViewportRules.INSTAGRAM || it == ViewportRules.LINKEDIN || it == ViewportRules.REDDIT }) {
            // A reconnected service may already be on a feed.
            scheduleWindowCheck(0, allowContinuingFeed = false)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val p = plan ?: return
        val from = event.packageName?.toString()
        if (!ServiceConfig.mayRead(p, from)) return
        if (from != null) arrivals.onEvent(from)
        val windowChanged = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val delay = throttle.delayFor(windowChanged) ?: return
        // Window state events also fire when bars collapse. NodeFacts matches the actual
        // package, window, display and bounds before using any previous Home observation.
        scheduleWindowCheck(delay, allowContinuingFeed = true)
    }

    private fun scheduleWindowCheck(delay: Long, allowContinuingFeed: Boolean) {
        pendingCheck?.let { main.removeCallbacks(it) }
        val r = Runnable {
            pendingCheck = null
            throttle.ran()
            checkWindow(allowContinuingFeed)
        }
        pendingCheck = r
        main.postDelayed(r, delay)
    }

    /** Android asks the service to stop its feedback: the on-screen message goes too. */
    override fun onInterrupt() {
        instagramSearch.clear()
        notice.hide()
        feedMask.hide()
    }

    /** Theme, font size or rotation changed: the message on screen is drawn again to match. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        instagramSearch.clear()
        notice.redraw()
        feedMask.hide()
        if (plan?.active == true) scheduleWindowCheck(CheckThrottle.GAP_MS, allowContinuingFeed = false)
    }

    private fun screenUsable(): Boolean {
        val power = getSystemService(PowerManager::class.java)
        val keyguard = getSystemService(KeyguardManager::class.java)
        return power?.isInteractive == true && keyguard?.isKeyguardLocked != true
    }

    /** One look at the screen: the feed, or not; may start a run of the ladder. */
    private fun checkWindow(allowContinuingFeed: Boolean) {
        val p = plan ?: return
        if (!p.active || !screenUsable()) return
        val previous = feedMask.current.takeIf { allowContinuingFeed }
        if (instagramMenu?.let { SystemClock.uptimeMillis() >= it.expiresAt } == true) instagramMenu = null
        val look = NodeFacts.look(this, coverFeeds = true, previousMask = previous, instagramMenu = instagramMenu?.home) { pkg ->
            if (ServiceConfig.mayRead(p, pkg)) rules.app(pkg) else null
        }
        val read = look as? NodeFacts.Look.Read
        // Window transitions can briefly have no root, or an unfinished feed hierarchy.
        // Never hold a touch target over an identified destination or a different app.
        val incomplete = look == NodeFacts.Look.TemporarilyUnavailable || read?.incompleteHome == true
        if (incomplete && recoveryChecks < MAX_RECOVERY_CHECKS) {
            retryWindow()
            return
        }
        feedMask.show(read?.mask)
        if (read?.mask != null && feedMask.current == null && recoveryChecks < MAX_RECOVERY_CHECKS) {
            retryWindow()
        } else {
            recoveryChecks = 0
        }
        val observed = observeWindow(look)
        if (switchInstagramFeed(read)) return
        val profile = read?.tikTokProfile
        if (profile != null) {
            if (tikTokProfileClicks >= 2) return
            val now = SystemClock.uptimeMillis()
            val delay = nextTikTokProfileClickAt - now
            if (delay > 0) {
                scheduleWindowCheck(delay, allowContinuingFeed = false)
            } else {
                nextTikTokProfileClickAt = now + TIKTOK_PROFILE_RETRY_MS
                tikTokProfileClicks++
                NodeFacts.clickNavigation(this, TikTokNavigation.PACKAGE, profile, requireUnselected = true)
                if (tikTokProfileClicks == 1) scheduleWindowCheck(TIKTOK_PROFILE_RETRY_MS, allowContinuingFeed = false)
            }
            return
        }
        tikTokProfileClicks = 0
        val snapshot = observed ?: return
        val verdict = rules.evaluate(snapshot) ?: return
        val pkg = verdict.app.packageName
        val ladder = ladders.getOrPut(pkg) { LeaveLadder(SystemClock::elapsedRealtime) }
        // The run keeps its own surface: its leave order and its tab.
        val surface = verdict.app.surface(verdict.surfaceId)
        if (arrivals.firstLook(surface.confirmOnArrival, ladder.isRunning(), pkg) == ArrivalGate.FirstLook.CONFIRM) {
            scheduleConfirm(verdict.app)
            return
        }
        perform(verdict.app, surface, ladder, ladder.onFeedSeen(surface.leave))
    }

    // Use the same origin check for the first Back and every delayed recheck.
    private fun observeWindow(look: NodeFacts.Look): Snapshot? {
        val read = look as? NodeFacts.Look.Read
        val fromSearch = instagramSearch.observe(read?.instagram?.frame)
        return if (fromSearch) read?.snapshot?.copy(fromInstagramSearch = true) else read?.snapshot
    }

    private fun retryWindow() {
        recoveryChecks++
        scheduleWindowCheck(150, allowContinuingFeed = true)
    }

    private fun switchInstagramFeed(read: NodeFacts.Look.Read?): Boolean {
        val observation = read?.instagram
        if ((read != null && read.snapshot.packageName != ViewportRules.INSTAGRAM) || observation?.outsideHome == true) {
            resetInstagramNavigation()
            return false
        }
        if (observation?.followed != null) {
            instagramTabTried = false
            instagramMenu = null
            if (observation.followed == InstagramFollowed.PAGE) instagramMenuTried = true
            return false
        }
        val target = observation?.target
        val menu = instagramMenu
        if (menu != null) {
            if (target?.action == InstagramNavigation.Action.FOLLOWING_MENU_ITEM) {
                instagramMenu = null
                return NodeFacts.clickNavigation(this, ViewportRules.INSTAGRAM, target.node, requireUnselected = false)
            }
            val remaining = menu.expiresAt - SystemClock.uptimeMillis()
            scheduleWindowCheck(minOf(INSTAGRAM_MENU_POLL_MS, maxOf(0L, remaining)), allowContinuingFeed = true)
            return true
        }
        when (target?.action) {
            InstagramNavigation.Action.FOLLOWING_TAB -> {
                if (instagramTabTried) return false
                instagramTabTried = true
                return NodeFacts.clickNavigation(this, ViewportRules.INSTAGRAM, target.node, requireUnselected = true)
            }
            InstagramNavigation.Action.OPEN_FEED_MENU -> {
                // Back from the standalone Following screen must allow access to Stories and the home navigation.
                if (instagramMenuTried) return false
                instagramMenuTried = true
                if (!NodeFacts.clickNavigation(this, ViewportRules.INSTAGRAM, target.node, requireUnselected = false)) return false
                instagramMenu = InstagramMenu(target.homeWindow, SystemClock.uptimeMillis() + INSTAGRAM_MENU_TIMEOUT_MS)
                scheduleWindowCheck(INSTAGRAM_MENU_POLL_MS, allowContinuingFeed = true)
                return true
            }
            else -> return false
        }
    }

    private fun resetInstagramNavigation() {
        instagramMenu = null
        instagramTabTried = false
        instagramMenuTried = false
    }

    /**
     * A feed seen at the start of a visit (ArrivalGate): look again [ArrivalGate.CONFIRM_MS] later, with
     * the same rules and the same window check, and start the ladder only if the feed is still there.
     * The first deadline stays, so a burst of content changes can never push the look out. When that
     * look finds nothing while the visit's window is still open, one closing look runs just after it.
     */
    private fun scheduleConfirm(app: AppRules) {
        if (pendingConfirm != null) return
        val r = Runnable {
            pendingConfirm = null
            arrivals.afterConfirm(lookAgain(app), app.packageName)?.let { scheduleClosingLook(app, it) }
        }
        pendingConfirm = r
        main.postDelayed(r, ArrivalGate.CONFIRM_MS)
    }

    /** One look after the visit's window: no look waits any more, so a feed still there is closed now. */
    private fun scheduleClosingLook(app: AppRules, delayMs: Long) {
        if (pendingClosingLook != null) return
        val r = Runnable {
            pendingClosingLook = null
            lookAgain(app)
        }
        pendingClosingLook = r
        main.postDelayed(r, delayMs)
    }

    /** A timed look at [app] only; starts the ladder if its feed is there. True when it found the feed. */
    private fun lookAgain(app: AppRules): Boolean {
        val p = plan
        if (p == null || !p.active || !screenUsable()) return false
        val look = NodeFacts.look(this) { pkg -> if (pkg == app.packageName && ServiceConfig.mayRead(p, pkg)) app else null }
        val snapshot = (look as? NodeFacts.Look.Read)?.snapshot ?: return false
        val verdict = rules.evaluate(snapshot) ?: return false
        val ladder = ladders.getOrPut(app.packageName) { LeaveLadder(SystemClock::elapsedRealtime) }
        val surface = verdict.app.surface(verdict.surfaceId)
        perform(verdict.app, surface, ladder, ladder.onFeedSeen(surface.leave))
        return true
    }

    private fun perform(app: AppRules, surface: Surface, ladder: LeaveLadder, step: LadderStep) {
        when (step) {
            LadderStep.Nothing -> Unit
            is LadderStep.Press -> {
                val pressed = when (step.action) {
                    LeaveAction.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
                    LeaveAction.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
                    LeaveAction.OTHER_TAB -> {
                        val tab = surface.otherTab
                        tab != null && NodeFacts.pressOtherTab(this, app.packageName, tab)
                    }
                }
                if (!pressed && step.action == LeaveAction.OTHER_TAB) {
                    // Step 3: Home instead; step 1 of a tab-first run: Back instead, which shows the message.
                    perform(app, surface, ladder, ladder.otherTabUnavailable())
                    return
                }
                scheduleRecheck(app, surface, ladder, step.recheckInMs)
            }
            LadderStep.Closed -> SettingsStore.update(this) { it.withClosed(app.packageName, Today.iso()) }
            is LadderStep.Failed -> if (step.paused) SettingsStore.update(this) { it.withLoopPause(app.packageName) }
        }
        // After the press, so the message never delays Back: step 1 of a run, or the loop guard's pause.
        Notices.forStep(app, step)?.let(notice::show)
    }

    private fun scheduleRecheck(app: AppRules, surface: Surface, ladder: LeaveLadder, delayMs: Long) {
        pendingRecheck?.let { main.removeCallbacks(it) }
        val r = Runnable {
            pendingRecheck = null
            val p = plan
            if (p == null || !p.active || !screenUsable()) {
                ladder.reset()
                return@Runnable
            }
            val look = NodeFacts.look(this) { pkg -> if (pkg == app.packageName && ServiceConfig.mayRead(p, pkg)) app else null }
            // Another app in front (the launcher after Home, say) means the feed has gone.
            val snapshot = if (app.packageName == ViewportRules.INSTAGRAM) observeWindow(look)
                else (look as? NodeFacts.Look.Read)?.snapshot
            val still = snapshot?.let { rules.evaluate(it) } != null
            perform(app, surface, ladder, ladder.onRecheck(still, surface.otherTab != null))
        }
        pendingRecheck = r
        main.postDelayed(r, delayMs)
    }

    private fun cancelTimers() {
        instagramSearch.clear()
        pendingCheck?.let { main.removeCallbacks(it) }
        pendingRecheck?.let { main.removeCallbacks(it) }
        pendingConfirm?.let { main.removeCallbacks(it) }
        pendingClosingLook?.let { main.removeCallbacks(it) }
        pendingCheck = null
        pendingRecheck = null
        pendingConfirm = null
        pendingClosingLook = null
        tikTokProfileClicks = 0
        nextTikTokProfileClickAt = 0L
        instagramMenu = null
        throttle.clear()
        arrivals.clear()
    }

    /** The bridge's "Turn StopScroll off": Android's own way for a service to switch itself off. */
    fun turnOff() = disableSelf()

    override fun onUnbind(intent: Intent?): Boolean {
        stop()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stop()
        super.onDestroy()
    }

    private fun stop() {
        notice.hide()
        feedMask.hide()
        if (running !== this) return
        running = null
        cancelTimers()
        SettingsStore.removeListener(onSettings)
        try {
            unregisterReceiver(screenOff)
        } catch (_: IllegalArgumentException) {
        }
    }

    companion object {
        private const val MAX_RECOVERY_CHECKS = 2
        private const val TIKTOK_PROFILE_RETRY_MS = 750L
        private const val INSTAGRAM_MENU_POLL_MS = 140L
        private const val INSTAGRAM_MENU_TIMEOUT_MS = 2_000L

        /** The connected service, for the app screen's state and its Turn off button. */
        var running: FeedService? = null
            private set
    }
}

/**
 * Content changes come in bursts: at most one check per [GAP_MS], with a trailing check so the last
 * change of a burst is always looked at. A window state change is checked at once (spec 6.5).
 */
class CheckThrottle(private val now: () -> Long) {
    private var lastRun = Long.MIN_VALUE / 2
    private var scheduled = false

    /** The delay before a check, or null when one is already scheduled (a state change replaces it). */
    fun delayFor(stateChange: Boolean): Long? {
        if (stateChange) {
            scheduled = true
            return 0
        }
        if (scheduled) return null
        scheduled = true
        val wait = lastRun + GAP_MS - now()
        return if (wait > 0) wait else 0
    }

    fun ran() {
        scheduled = false
        lastRun = now()
    }

    fun clear() {
        scheduled = false
    }

    companion object {
        const val GAP_MS = 250L
    }
}

package app.paulfreund.liberate

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityNodeInfo

/*
 * Check the active window's package before reading its nodes. Player checks use named view IDs,
 * geometry and bounded tag walks. Feed checks also recognize exact navigation labels and discard
 * all other text. Neither screen data nor labels are logged or stored.
 *
 * Each lookup clears Android's accessibility cache in a finally block so the cache does not extend
 * the lifetime or app scope of a check. Tab presses require a fresh package check and a target
 * in the matching navigation bar.
 */
internal object NodeFacts {
    /** What a look at the active window found. */
    sealed interface Look {
        /** No window, or a window the caller may not read: nothing but its package name was read. */
        data object NotReadable : Look
        data object TemporarilyUnavailable : Look

        data class Read(
            val snapshot: Snapshot,
            val mask: WindowMask? = null,
            val incompleteHome: Boolean = false,
            val tikTokProfile: AccessibilityNodeInfo? = null,
            val instagram: InstagramNavigation.Observation? = null,
        ) : Look
    }

    private data class Viewport(
        val mask: WindowMask?,
        val instagram: InstagramNavigation.Observation?,
        val incompleteHome: Boolean,
    )

    /**
     * Looks at the active window. [rulesFor] returns the rules for a package that may be read, or
     * null; it sees only the package name.
     */
    fun look(
        service: AccessibilityService,
        coverFeeds: Boolean = false,
        previousMask: WindowMask? = null,
        instagramMenu: Box? = null,
        rulesFor: (String) -> AppRules?,
    ): Look =
        try {
            lookOnce(service, coverFeeds, previousMask, instagramMenu, rulesFor)
        } finally {
            service.setCacheEnabled(false)
        }

    private fun lookOnce(
        service: AccessibilityService,
        coverFeeds: Boolean,
        previousMask: WindowMask?,
        instagramMenu: Box?,
        rulesFor: (String) -> AppRules?,
    ): Look {
        val root = service.getRootInActiveWindow(0) ?: return Look.TemporarilyUnavailable
        val pkg = root.packageName?.toString() ?: return Look.NotReadable
        val app = rulesFor(pkg) ?: return Look.NotReadable
        val screen = Rect()
        root.getBoundsInScreen(screen)
        if (screen.width() <= 0 || screen.height() <= 0) return Look.TemporarilyUnavailable
        if (pkg == TikTokNavigation.PACKAGE) {
            return Look.Read(Snapshot(pkg, emptyList()), tikTokProfile = findTikTokProfile(root, screen))
        }
        if (pkg == ViewportRules.INSTAGRAM && instagramMenu != null) {
            InstagramNavigation.menuTarget(root, instagramMenu)?.let { target ->
                return Look.Read(Snapshot(pkg, emptyList()), instagram = InstagramNavigation.Observation(target))
            }
        }
        val facts = ArrayList<NodeFact>()
        for (id in app.referencedIds) {
            for (node in root.findAccessibilityNodeInfosByViewId("$pkg:id/$id")) {
                facts += fact(node, id, screen)
            }
        }
        if (app.referencedTags.isNotEmpty()) facts += tagFacts(root, app.referencedTags, screen)
        val view = if (pkg == ViewportRules.INSTAGRAM || (coverFeeds && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)) {
            viewport(root, pkg, screen, previousMask, instagramMenu)
        } else null
        return Look.Read(
            Snapshot(pkg, facts), view?.mask, incompleteHome = view?.incompleteHome == true, instagram = view?.instagram,
        )
    }

    private fun findTikTokProfile(root: AccessibilityNodeInfo, screen: Rect): AccessibilityNodeInfo? {
        val window = Box(screen.left, screen.top, screen.right, screen.bottom)
        val controls = linkedMapOf<TikTokNavigation.Control, AccessibilityNodeInfo>()
        var feedVisible = false
        data class ParentTab(val node: AccessibilityNodeInfo, val box: Box, val selected: Boolean)
        data class Entry(val node: AccessibilityNodeInfo, val depth: Int, val parentTab: ParentTab?)
        val queue = ArrayDeque<Entry>()
        queue.addLast(Entry(root, 0, null))
        var remaining = 120
        while (queue.isNotEmpty() && remaining > 0) {
            val (node, depth, parent) = queue.removeFirst()
            remaining--
            if (!node.isVisibleToUser || node.packageName?.toString() != TikTokNavigation.PACKAGE) continue
            if (node.isEditable || node.isPassword) return null
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (!rect.intersect(screen)) continue
            val box = Box(rect.left, rect.top, rect.right, rect.bottom)
            val id = node.viewIdResourceName?.substringAfterLast('/').orEmpty()
            if (TikTokNavigation.isFeedView(id, box, window)) feedVisible = true
            val selected = isTabSelected(node)
            val bottom = TikTokNavigation.isBottomTab(box, window)
            val top = TikTokNavigation.isTopTab(box, window)
            val nextParent = if ((bottom || top) && node.isClickable && node.isEnabled) {
                ParentTab(node, box, selected)
            } else {
                parent
            }
            if (bottom || top) {
                val label = TikTokNavigation.label(node.contentDescription) ?: TikTokNavigation.label(node.text)
                if (label != null) {
                    val control = TikTokNavigation.Control(
                        label.tab, nextParent?.box ?: box, selected || label.selected || nextParent?.selected == true,
                        nextParent != null,
                    )
                    controls[control] = nextParent?.node ?: node
                }
            }
            if (depth >= 18) continue
            for (i in 0 until minOf(node.childCount, 22)) {
                if (queue.size >= remaining) break
                node.getChild(i, 0)?.let { queue.addLast(Entry(it, depth + 1, nextParent)) }
            }
        }
        val target = TikTokNavigation.profileTarget(window, controls.keys.toList(), feedVisible) ?: return null
        return controls[target]
    }

    fun clickNavigation(
        service: AccessibilityService,
        pkg: String,
        target: AccessibilityNodeInfo,
        requireUnselected: Boolean,
    ): Boolean =
        try {
            val root = service.getRootInActiveWindow(0)
            root != null && root.packageName?.toString() == pkg && root.windowId == target.windowId &&
                target.refresh() && target.packageName?.toString() == pkg &&
                target.isVisibleToUser && target.isEnabled && target.isClickable && !target.isEditable && !target.isPassword &&
                (!requireUnselected || !isTabSelected(target)) &&
                target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } finally {
            service.setCacheEnabled(false)
        }

    @Suppress("DEPRECATION") // The boolean property is available on every supported Android version.
    private fun isTabSelected(node: AccessibilityNodeInfo): Boolean =
        node.isSelected || (node.isCheckable && node.isChecked)

    private fun viewport(
        root: AccessibilityNodeInfo,
        pkg: String,
        rootBounds: Rect,
        previousMask: WindowMask?,
        instagramMenu: Box?,
    ): Viewport? {
        val window = root.window
        val bounds = Rect(rootBounds)
        window?.getBoundsInScreen(bounds)
        if (bounds.isEmpty || root.windowId < 0) return null
        val box = Box(bounds.left, bounds.top, bounds.right, bounds.bottom)
        val viewIds = ViewportRules.viewIds(pkg)
        val named = viewIds + ViewportRules.viewTags(pkg)
        val facts = linkedSetOf<ViewportNode>()
        val shelves = mutableListOf<Box>()
        val instagramControls = linkedMapOf<ViewportNode, AccessibilityNodeInfo>()
        fun collect(node: AccessibilityNodeInfo, known: Boolean) {
            if (!node.isVisibleToUser) return
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (!rect.intersect(bounds)) return
            val rectBox = Box(rect.left, rect.top, rect.right, rect.bottom)
            val id = node.viewIdResourceName?.substringAfterLast('/').orEmpty()
            if (known && pkg == ViewportRules.YOUTUBE && ViewportRules.isYouTubeShelf(id)) shelves += rectBox
            val navigationBand = rect.bottom <= bounds.top + bounds.height() / 4 ||
                rect.top >= bounds.top + bounds.height() * 3 / 4
            val inspectLabel = !node.isEditable && !node.isPassword && when (pkg) {
                ViewportRules.INSTAGRAM -> id in ViewportRules.instagramControlIds && rect.bottom <= bounds.top + bounds.height() / 3
                ViewportRules.YOUTUBE -> !known && shelves.any { ViewportRules.nearShelfHeading(rectBox, it, box.height) }
                ViewportRules.LINKEDIN -> rect.bottom <= bounds.top + bounds.height() / 6 ||
                    (navigationBand && isTabSelected(node))
                else -> navigationBand
            }
            val label = if (inspectLabel && pkg == ViewportRules.REDDIT) {
                ViewportRules.redditLabel(node.contentDescription).ifEmpty { ViewportRules.redditLabel(node.text) }
            } else if (inspectLabel) {
                val linkedIn = pkg == ViewportRules.LINKEDIN
                ViewportRules.label(node.contentDescription, linkedIn).ifEmpty { ViewportRules.label(node.text, linkedIn) }
            } else ""
            val activeInput = node.isEditable && when (pkg) {
                ViewportRules.INSTAGRAM -> node.isFocused || !node.isShowingHintText
                ViewportRules.REDDIT -> node.isFocused
                else -> false
            }
            val redditTab = pkg == ViewportRules.REDDIT && navigationBand && isTabSelected(node)
            if (known || id in named || node.isScrollable || label.isNotEmpty() || activeInput || redditTab) {
                val control = if (pkg == ViewportRules.INSTAGRAM && inspectLabel) {
                    InstagramNavigation.headerControl(node, box)
                } else null
                val selected = redditTab || isSelected(node, id) ||
                    (control != null && id == "tab_title" && isTabSelected(control))
                val fact = ViewportNode(id, rectBox, selected, node.isScrollable, label, activeInput)
                facts += fact
                if (control != null) instagramControls[fact] = control
            }
        }
        for (id in viewIds) root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").forEach { collect(it, true) }
        val inspectSearch = pkg == ViewportRules.INSTAGRAM && facts.any {
            it.id in ViewportRules.searchBars || (it.id == "search_tab" && it.selected)
        }
        if ((pkg != ViewportRules.INSTAGRAM || inspectSearch) && (pkg != ViewportRules.YOUTUBE || shelves.isNotEmpty())) {
            val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
            queue.addLast(root to 0)
            val nodeLimit = 120
            // Compose navigation controls may be nested below several activity wrappers.
            val depthLimit = if (pkg == ViewportRules.REDDIT || pkg == ViewportRules.LINKEDIN || inspectSearch) 24 else 11
            var visited = 0
            while (queue.isNotEmpty()) {
                visited++
                val (node, depth) = queue.removeFirst()
                if (!node.isVisibleToUser) continue
                collect(node, false)
                if (depth >= depthLimit) continue
                // Reddit nests tabs and lists inside scrollable pagers. Stop at the actual list.
                if (pkg == ViewportRules.REDDIT && ViewportRules.redditList(node.viewIdResourceName?.substringAfterLast('/'))) continue
                if (node.isScrollable && pkg != ViewportRules.YOUTUBE && pkg != ViewportRules.REDDIT) {
                    if (pkg != ViewportRules.LINKEDIN) continue
                    // A Compose wrapper can include the post toolbar above the scrollable list.
                    val rect = Rect()
                    node.getBoundsInScreen(rect)
                    if (rect.top >= bounds.top + bounds.height() / 6) continue
                }
                for (i in 0 until minOf(node.childCount, 22)) {
                    if (visited + queue.size >= nodeLimit) break
                    node.getChild(i, 0)?.let { queue.addLast(it to depth + 1) }
                }
            }
        }
        val display = window?.displayId ?: Display.DEFAULT_DISPLAY
        val continuingFeed = previousMask != null && previousMask.regions.homeFeed && previousMask.windowId == root.windowId &&
            previousMask.displayId == display && previousMask.packageName == pkg && previousMask.box == box
        val nodes = facts.toList()
        val mask = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val areas = ViewportRules.regions(pkg, box, nodes, continuingFeed)
            if (areas.covered.isEmpty()) null else WindowMask(
                root.windowId, display, box, areas, pkg,
            )
        } else null
        val instagram = if (pkg == ViewportRules.INSTAGRAM) {
            val outsideHome = ViewportRules.instagramOutsideHome(nodes)
            val target = if (outsideHome || instagramMenu != null) null else InstagramNavigation.homeTarget(box, nodes, instagramControls)
            InstagramNavigation.Observation(
                target, ViewportRules.instagramFollowedFeed(box, nodes), outsideHome,
                InstagramSearch.Frame(root.windowId, InstagramSearch.classify(box, nodes)),
            )
        } else null
        val incomplete = continuingFeed && mask == null &&
            ViewportRules.incompleteHome(pkg, box, nodes)
        return Viewport(mask, instagram, incomplete)
    }

    /** The screen tags the rules name, found by TagWalk on the first level that holds any tag. */
    private fun tagFacts(root: AccessibilityNodeInfo, named: Set<String>, screen: Rect): List<NodeFact> =
        TagWalk.walk(root, { it.childCount }, { n, i -> n.getChild(i, 0) }, { it.viewIdResourceName })
            .tagged
            .filter { (_, tag) -> tag in named }
            .map { (node, tag) -> fact(node, tag, screen, tag = true) }

    /** Presses the rule's other tab in [pkg]'s window; false when there is none to press. */
    fun pressOtherTab(service: AccessibilityService, pkg: String, tab: OtherTab): Boolean =
        try {
            pressOnce(service, pkg, tab)
        } finally {
            service.setCacheEnabled(false)
        }

    private fun pressOnce(service: AccessibilityService, pkg: String, tab: OtherTab): Boolean {
        val root = service.getRootInActiveWindow(0) ?: return false
        if (root.packageName?.toString() != pkg) return false
        val parent = root.findAccessibilityNodeInfosByViewId("$pkg:id/${tab.parentId}").firstOrNull() ?: return false
        val target = TabPick.pick(parent, tab.child, TAB_DEPTH, { it.childCount }, { n, i -> n.getChild(i, 0) }, { it.isClickable }, { it.isVisibleToUser })
            ?: return false
        return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** How far under the otherTab parent the tab may sit. */
    const val TAB_DEPTH = 2

    private val instagramTabs = setOf("feed_tab", "feed_switcher") + ViewportRules.instagramOtherTabs

    private fun isSelected(node: AccessibilityNodeInfo, id: String): Boolean {
        if (node.isSelected) return true
        if (id !in instagramTabs || node.packageName?.toString() != ViewportRules.INSTAGRAM) return false
        return (0 until minOf(node.childCount, 4)).any { i ->
            val child = node.getChild(i, 0)
            child?.viewIdResourceName == "${ViewportRules.INSTAGRAM}:id/tab_icon" && child.isSelected
        }
    }

    private fun fact(node: AccessibilityNodeInfo, id: String, screen: Rect, tag: Boolean = false): NodeFact {
        val r = Rect()
        node.getBoundsInScreen(r)
        val w = screen.width().toDouble()
        val h = screen.height().toDouble()
        return NodeFact(
            id = id,
            className = node.className?.toString().orEmpty(),
            left = ((r.left - screen.left) / w).coerceIn(0.0, 1.0),
            top = ((r.top - screen.top) / h).coerceIn(0.0, 1.0),
            right = ((r.right - screen.left) / w).coerceIn(0.0, 1.0),
            bottom = ((r.bottom - screen.top) / h).coerceIn(0.0, 1.0),
            visible = node.isVisibleToUser,
            selected = isSelected(node, id),
            tag = tag,
            scrollable = node.isScrollable,
        )
    }
}

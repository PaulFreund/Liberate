package app.paulfreund.liberate

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal object BundledRules {
    val rules = ScreenRules.parse(File("src/main/assets", Rules.ASSET).readText())
}

class BundledRulesTest {
    private val rules = BundledRules.rules

    @Test fun youtubeDistinguishesTheShortsPlayerFromRegularVideoAndPreviews() {
        assertEquals("shorts", rules.evaluate(Snapshot(ViewportRules.YOUTUBE, listOf(fact("reel_player_page_container"))))?.surfaceId)
        assertEquals("shorts", rules.evaluate(Snapshot(ViewportRules.YOUTUBE, listOf(fact("reel_watch_player"))))?.surfaceId)
        assertNull(rules.evaluate(Snapshot(ViewportRules.YOUTUBE, listOf(fact("reel_watch_player", height = 0.3)))))
        assertNull(rules.evaluate(Snapshot(ViewportRules.YOUTUBE, listOf(fact("player_view"), fact("reel_time_bar")))))
    }

    @Test fun instagramStillBlocksTheReelsTabBeforeScrollingIsAvailable() {
        val viewer = fact("clips_viewer_view_pager")
        val reelsTab = fact("clips_tab", height = 0.05, selected = true)
        assertEquals("reels", rules.evaluate(Snapshot(ViewportRules.INSTAGRAM, listOf(viewer, reelsTab)))?.surfaceId)
        assertNull(rules.evaluate(Snapshot(ViewportRules.INSTAGRAM, listOf(viewer, reelsTab.copy(selected = false)))))
        for (excluded in listOf("reel_viewer_root", "message_thread_container")) {
            assertNull(rules.evaluate(Snapshot(ViewportRules.INSTAGRAM, listOf(viewer, reelsTab, fact(excluded)))))
        }
    }

    @Test fun instagramExitsTheScrollablePlayerFromSearchWithoutAReelsTab() {
        val viewer = fact("clips_viewer_view_pager").copy(scrollable = true)
        val bar = fact("clips_viewer_action_bar", height = 0.06)
        val search = fact("search_tab", height = 0.05, selected = true)
        for (nodes in listOf(listOf(viewer, bar), listOf(viewer, search), listOf(viewer))) {
            val verdict = requireNotNull(rules.evaluate(Snapshot(ViewportRules.INSTAGRAM, nodes, fromInstagramSearch = true)))
            assertEquals("reels", verdict.surfaceId)
            val ladder = LeaveLadder { 0L }
            val press = ladder.onFeedSeen(verdict.app.surface(verdict.surfaceId).leave) as LadderStep.Press
            assertEquals(LeaveAction.BACK, press.action)
            val returned = Snapshot(ViewportRules.INSTAGRAM, listOf(search, fact("recycler_view").copy(scrollable = true)))
            assertEquals(LadderStep.Closed, ladder.onRecheck(rules.evaluate(returned) != null, true))
        }
    }

    @Test fun instagramLeavesStandaloneAndEmbeddedMediaAndOtherViewsOpen() {
        val viewer = fact("clips_viewer_view_pager").copy(scrollable = true)
        for (allowed in listOf(
            viewer.copy(bottom = 0.55), viewer.copy(right = 0.45),
            viewer.copy(visible = false), viewer.copy(id = "recycler_view"), viewer.copy(id = "post_detail"),
        )) {
            assertNull(rules.evaluate(Snapshot(ViewportRules.INSTAGRAM, listOf(allowed), fromInstagramSearch = true)))
        }
        for (excluded in listOf("story_viewer_container", "reel_viewer_root", "direct_inbox_action_bar",
            "message_thread_container", "inbox_refreshable_thread_list_recyclerview", "row_thread_composer_container")) {
            assertNull(rules.evaluate(Snapshot(ViewportRules.INSTAGRAM, listOf(viewer, fact(excluded)), fromInstagramSearch = true)))
        }
        assertNull(rules.evaluate(Snapshot(ViewportRules.YOUTUBE, listOf(viewer))))
    }

    @Test fun instagramDoesNotBlockAPlayerOfUnknownOriginEvenWhenScrollable() {
        for (scroll in listOf(true, false)) {
            val viewer = fact("clips_viewer_view_pager").copy(scrollable = scroll)
            val snapshot = Snapshot(ViewportRules.INSTAGRAM, listOf(viewer))
            assertNull(rules.evaluate(snapshot))
            assertEquals("reels", rules.evaluate(snapshot.copy(fromInstagramSearch = true))?.surfaceId)
        }
    }

    @Test fun serviceEnablesAllAndOnlyConsentedFilters() {
        val inactive = ServiceConfig.plan(rules.packages, null)
        assertFalse(inactive.active)
        assertEquals(rules.packages, inactive.packages)
        assertFalse(ServiceConfig.mayRead(inactive, ViewportRules.YOUTUBE))

        val apps = listOf(ViewportRules.YOUTUBE, ViewportRules.REDDIT)
        val plan = ServiceConfig.plan(rules.packages, Consent.recordFor("2026-12-11", apps))
        assertTrue(plan.active)
        assertEquals(apps, plan.packages)
        assertTrue(ServiceConfig.mayRead(plan, ViewportRules.YOUTUBE))
        assertTrue(ServiceConfig.mayRead(plan, ViewportRules.REDDIT))
        assertFalse(ServiceConfig.mayRead(plan, ViewportRules.INSTAGRAM))
        assertFalse(ServiceConfig.mayRead(plan, "com.android.settings"))
    }

    @Test fun addingTikTokPreservesExistingConsentAndRequiresOptInForItsOwnRule() {
        val packageName = TikTokNavigation.PACKAGE
        val existingApps = rules.packages - packageName
        val oldConsent = Consent.recordFor("2026-12-11", existingApps)
        val currentConsent = Consent.recordFor("2026-12-12", rules.packages)
        val oldPlan = ServiceConfig.plan(rules.packages, oldConsent)
        val newPlan = ServiceConfig.plan(rules.packages, currentConsent)

        assertEquals(existingApps, oldPlan.packages)
        assertFalse(ServiceConfig.mayRead(oldPlan, packageName))
        assertTrue(ServiceConfig.mayRead(newPlan, packageName))
        assertNull(rules.evaluate(Snapshot(packageName, listOf(fact("long_press_layout")))))
    }

    @Test fun touchBlockingRequiresNewConsentOnlyForInstagramAndLinkedIn() {
        val apps = rules.packages
        for (version in 2..3) {
            val priorConsent = ConsentRecord("2026-12-11", version, apps)
            assertEquals(apps - ViewportRules.INSTAGRAM - ViewportRules.LINKEDIN, Consent.agreedApps(priorConsent, apps))
        }
        assertEquals(apps, Consent.agreedApps(Consent.recordFor("2026-12-12", apps), apps))
    }

    private fun fact(id: String, height: Double = 0.9, selected: Boolean = false) =
        NodeFact(id, "android.view.View", 0.0, 0.0, 1.0, height, visible = true, selected = selected)
}

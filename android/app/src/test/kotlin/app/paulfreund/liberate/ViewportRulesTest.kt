package app.paulfreund.liberate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewportRulesTest {
    private val window = Box(0, 0, 1000, 2000)

    @Test fun youtubeCoversOnlyShortsShelves() {
        val regular = ViewportNode("horizontal_shelf_recycler_view", Box(0, 220, 1000, 610))
        val heading = ViewportNode("", Box(20, 750, 230, 810), label = "shorts")
        val shorts = ViewportNode("horizontal_shelf_recycler_view", Box(0, 810, 1000, 1140))
        val bottomTab = ViewportNode("", Box(250, 1880, 510, 2000), selected = true, label = "shorts")
        val named = ViewportNode("reel_shelf", Box(-25, 1370, 1025, 1770))
        assertEquals(
            setOf(Box(0, 750, 1000, 1140), Box(0, 1370, 1000, 1770)),
            ViewportRules.covers(ViewportRules.YOUTUBE, window, listOf(regular, heading, shorts, bottomTab, named)).toSet(),
        )
        assertTrue(ViewportRules.covers(ViewportRules.YOUTUBE, window, listOf(regular, bottomTab)).isEmpty())
    }

    @Test fun instagramKeepsTheFollowingFeedAndStoriesVisible() {
        val body = ViewportNode("merged_feed_view_pager", Box(0, 160, 1000, 1980))
        val stories = ViewportNode("reels_tray_container", Box(0, 160, 1000, 440))
        val nav = ViewportNode("tab_bar", Box(0, 1850, 1000, 2000))
        val reels = ViewportNode("clips_tab", Box(600, 1850, 800, 2000))
        val title = ViewportNode("tab_title", Box(0, 95, 250, 155), selected = true, label = "für dich")
        val sections = listOf(body, stories, nav, reels)
        assertEquals(
            listOf(Box(0, 440, 1000, 1850)),
            ViewportRules.covers(ViewportRules.INSTAGRAM, window, sections + title),
        )
        for (label in listOf("gefolgt", "favorites", "")) {
            assertEquals(
                emptyList<Box>(),
                ViewportRules.covers(ViewportRules.INSTAGRAM, window, sections + title.copy(label = label)),
            )
        }
    }

    @Test fun instagramRecognizesTabbedHomeWithCollapsedNavigationAndLeavesOtherScreensAlone() {
        val body = ViewportNode("merged_feed_view_pager", Box(0, 170, 1000, 1950))
        val title = ViewportNode("tab_title", Box(0, 90, 270, 155), selected = true, label = "für dich")
        val home = listOf(body, title)
        assertEquals(InstagramHome(body.box, tabbed = true), ViewportRules.instagramHome(window, home))
        val following = title.copy(label = "folge ich")
        assertEquals(InstagramFollowed.TAB, ViewportRules.instagramFollowedFeed(window, listOf(following, body)))
        assertEquals(InstagramFollowed.PAGE, ViewportRules.instagramFollowedFeed(window, listOf(following.copy(id = "action_bar_title"), body)))
        assertEquals(null, ViewportRules.instagramHome(window, listOf(following, body)))
        val inbox = ViewportNode("message_thread_container", body.box)
        assertEquals(null, ViewportRules.instagramHome(window, home + inbox))
        val profile = ViewportNode("profile_tab", Box(800, 1850, 1000, 2000), selected = true)
        assertEquals(null, ViewportRules.instagramHome(window, home + profile))
    }

    @Test fun exploreKeepsSearchAndBottomNavigationInteractive() {
        val tab = ViewportNode("search_tab", Box(200, 1850, 400, 2000), selected = true)
        val bar = ViewportNode("action_bar_search_edit_text", Box(30, 70, 970, 180))
        val grid = ViewportNode("explore_grid", window)
        val header = ViewportNode("action_bar_container", Box(0, 0, 1000, 210))
        val reels = ViewportNode("clips_tab", Box(400, 1850, 600, 2000))
        val screen = listOf(tab, bar, grid, header, reels)
        val result = ViewportRules.regions(ViewportRules.INSTAGRAM, window, screen)
        assertEquals(Box(0, 210, 1000, 1850), result.blockedFeed)
        assertEquals(listOf(result.blockedFeed), result.covered)
        assertTrue(!result.homeFeed)
        assertEquals(null, ViewportRules.regions(ViewportRules.INSTAGRAM, window, screen - bar).blockedFeed)
    }

    @Test fun searchTransitionsNeverRetainAFeedOverResultsOrAnOpenedPost() {
        val tab = ViewportNode("search_tab", Box(200, 1850, 400, 2000), selected = true)
        val bar = ViewportNode("search_bar", Box(30, 70, 970, 180))
        val grid = ViewportNode("", Box(0, 200, 1000, 2000), scrollable = true)
        val landing = listOf(tab, bar, grid)
        fun mask(nodes: List<ViewportNode>) =
            ViewportRules.regions(ViewportRules.INSTAGRAM, window, nodes, continuingFeed = true).blockedFeed
        assertEquals(null, mask(landing - tab))
        repeat(5) {
            assertEquals(Box(0, 200, 1000, 1850), mask(landing))
            assertEquals(null, mask(landing + bar.copy(activeInput = true)))
            val results = landing + grid.copy(id = "search_results_recycler_view")
            assertEquals(null, mask(results))
            assertEquals(null, mask(landing + grid.copy(id = "post_detail")))
            assertEquals(null, mask(results))
        }
    }

    @Test fun collapsingHomeOnlyContinuesAPreviouslyIdentifiedMixedFeed() {
        val body = ViewportNode("merged_feed_view_pager", Box(0, 120, 1000, 2000))
        val title = ViewportNode("tab_title", Box(0, 60, 200, 120), selected = true, label = "for you")
        fun mask(nodes: List<ViewportNode>, previous: Boolean) =
            ViewportRules.regions(ViewportRules.INSTAGRAM, window, nodes, previous)
        assertTrue(!mask(listOf(body), false).homeFeed)
        repeat(10) {
            assertTrue(mask(listOf(body, title), false).homeFeed)
            assertEquals(body.box, mask(listOf(body), true).blockedFeed)
            assertTrue(!mask(listOf(body, title.copy(label = "following")), true).homeFeed)
            assertTrue(!mask(listOf(body, body.copy(id = "story_viewer_container")), true).homeFeed)
        }
    }

    @Test fun linkedInRetainsFeedWhenBothBarsCollapseAndReleasesOnNavigation() {
        val body = ViewportNode("sdui_compose_view", Box(0, 110, 1000, 2000))
        val pane = body.copy(id = "home_nav_item_fragment_container")
        val tab = ViewportNode("tab_feed", Box(0, 1840, 200, 2000), selected = true)
        val screen = listOf(body, pane)
        fun mask(nodes: List<ViewportNode>, previous: Boolean) =
            ViewportRules.regions(ViewportRules.LINKEDIN, window, nodes, previous).blockedFeed
        assertEquals(null, mask(screen, false))
        repeat(10) {
            assertEquals(Box(0, 222, 1000, 1840), mask(screen + tab, false))
            assertEquals(body.box, mask(screen, true))
            assertEquals(null, mask(screen + tab.copy(selected = false), true))
            assertEquals(null, mask(screen + body.copy(id = "post_detail"), true))
        }
    }

    @Test fun incompleteFramesCanRetryButExplicitNavigationReleasesTheMaskImmediately() {
        fun retry(pkg: String, vararg ids: String) =
            ViewportRules.incompleteHome(pkg, window, ids.map { ViewportNode(it, window) })
        assertTrue(retry(ViewportRules.LINKEDIN, "home_nav_item_fragment_container", "bottom_nav_container"))
        assertTrue(!retry(ViewportRules.LINKEDIN, "tab_feed"))
        assertTrue(!retry(ViewportRules.LINKEDIN, "message_thread_container"))
        assertTrue(retry(ViewportRules.INSTAGRAM, "tab_bar"))
        assertTrue(!retry(ViewportRules.INSTAGRAM, "search_bar"))
        assertTrue(!retry(ViewportRules.INSTAGRAM, "post_detail"))
        assertTrue(!retry(ViewportRules.YOUTUBE))
    }

    @Test fun socialHomeIsCoveredAndDetailScreensRemainVisible() {
        val body = ViewportNode("feed_recycler_view", Box(0, 150, 1000, 1950), scrollable = true)
        val toolbar = ViewportNode("toolbar", Box(0, 0, 1000, 180))
        val nav = ViewportNode("bottom_navigation", Box(0, 1880, 1000, 2000))
        val homeTab = ViewportNode("", Box(0, 1880, 200, 2000), selected = true, label = "startseite")
        val detail = ViewportNode("post_detail", body.box)
        val back = ViewportNode("", Box(0, 25, 100, 145), label = "zurück")
        for (app in listOf(ViewportRules.REDDIT, ViewportRules.LINKEDIN)) {
            val screen = listOf(body, toolbar, nav, homeTab)
            assertEquals(listOf(Box(0, 180, 1000, 1880)), ViewportRules.covers(app, window, screen))
            assertTrue(ViewportRules.covers(app, window, screen + detail).isEmpty())
            assertTrue(ViewportRules.covers(app, window, screen + back).isEmpty())
            assertTrue(ViewportRules.covers(app, window, listOf(body, toolbar, nav, homeTab.copy(selected = false))).isEmpty())
        }
    }

    @Test fun redditComposeHomeUsesItsScreenAndListTags() {
        val surface = ViewportNode("home_screen_surface", Box(0, 100, 1000, 2000))
        val feed = ViewportNode("feed_lazy_column", surface.box, scrollable = true)
        val appBar = ViewportNode("home_revamp_m1_app_bar", Box(0, 100, 1000, 220))
        val navigation = ViewportNode("bottom_nav", Box(0, 1860, 1000, 2000))
        val nodes = listOf(surface, feed, appBar, navigation)
        assertEquals(listOf(Box(0, 220, 1000, 1860)), ViewportRules.covers(ViewportRules.REDDIT, window, nodes))
        assertTrue(ViewportRules.covers(ViewportRules.REDDIT, window, nodes - surface).isEmpty())
        val profile = ViewportNode("profile_details_loaded_content", feed.box)
        assertTrue(ViewportRules.covers(ViewportRules.REDDIT, window, nodes + profile).isEmpty())
    }

    @Test fun linkedInUsesTheSelectedFeedTabAndKeepsNavigationVisible() {
        val root = ViewportNode("main_content", window, scrollable = true)
        val feed = ViewportNode("sdui_compose_view", Box(0, 180, 1000, 2000))
        val header = ViewportNode("collapsing_toolbar_layout", Box(0, 0, 1000, 200))
        val navigation = ViewportNode("bottom_nav_container", Box(0, 1870, 1000, 2000))
        val homeTab = ViewportNode("tab_feed", Box(0, 1870, 200, 2000), selected = true)
        val nodes = listOf(root, feed, header, navigation, homeTab)
        assertEquals(listOf(Box(0, 200, 1000, 1870)), ViewportRules.covers(ViewportRules.LINKEDIN, window, nodes))
        assertTrue(ViewportRules.covers(ViewportRules.LINKEDIN, window, nodes - homeTab + homeTab.copy(selected = false)).isEmpty())
        val back = ViewportNode("", Box(0, 24, 100, 120), label = "zurück")
        assertTrue(ViewportRules.covers(ViewportRules.LINKEDIN, window, nodes + back).isEmpty())
    }

    @Test fun linkedInContinuesTheHomeMaskWhenTheTabsCollapseOnScroll() {
        val feed = ViewportNode("sdui_compose_view", Box(0, 115, 1000, 2000))
        val pane = ViewportNode("home_nav_item_fragment_container", feed.box)
        val collapsedToolbar = ViewportNode("collapsing_toolbar_layout", Box(0, 0, 1000, 115))
        val scrolled = listOf(feed, pane, collapsedToolbar)
        assertTrue(ViewportRules.covers(ViewportRules.LINKEDIN, window, scrolled).isEmpty())
        assertEquals(
            listOf(feed.box),
            ViewportRules.covers(ViewportRules.LINKEDIN, window, scrolled, continuingFeed = true),
        )
        val navigation = ViewportNode("bottom_nav_container", Box(0, 1870, 1000, 2000))
        assertTrue(ViewportRules.covers(ViewportRules.LINKEDIN, window, scrolled + navigation, continuingFeed = true).isEmpty())
        val back = ViewportNode("", Box(0, 24, 100, 120), label = "zurück")
        assertTrue(ViewportRules.covers(ViewportRules.LINKEDIN, window, scrolled + back, continuingFeed = true).isEmpty())
    }

    @Test fun aKnownRedditCommunityFeedCanBeCoveredWithoutTheHomeTab() {
        val community = ViewportNode("subreddit_listing", Box(0, 180, 1000, 1900), scrollable = true)
        val toolbar = ViewportNode("toolbar", Box(0, 0, 1000, 210))
        assertEquals(
            listOf(Box(0, 210, 1000, 1900)),
            ViewportRules.covers(ViewportRules.REDDIT, window, listOf(toolbar, community)),
        )
        assertTrue(ViewportRules.covers(ViewportRules.LINKEDIN, window, listOf(toolbar, community)).isEmpty())
        assertTrue(ViewportRules.covers("com.android.settings", window, listOf(toolbar, community)).isEmpty())
    }
}

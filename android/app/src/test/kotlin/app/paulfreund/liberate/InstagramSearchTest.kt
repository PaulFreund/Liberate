package app.paulfreund.liberate

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramSearchTest {
    private var time = 0L
    private val source = InstagramSearch { time }
    private val window = Box(0, 0, 1080, 2400)
    private val viewer = ViewportNode("clips_viewer_view_pager", Box(0, 132, 1080, 2347), scrollable = true)
    private val search = ViewportNode("action_bar_search_edit_text", Box(125, 162, 1035, 234))
    private val following = ViewportNode("action_bar_title", Box(161, 171, 299, 216), label = "gefolgt")

    private fun observe(vararg nodes: ViewportNode, id: Int = 7) =
        source.observe(InstagramSearch.Frame(id, InstagramSearch.classify(window, nodes.toList())))

    @Test fun samePlayerOnlyExitsWhenOpenedFromSearch() {
        assertFalse(observe(following))
        assertFalse(observe(viewer))
        assertTrue(observe(search, ViewportNode("search_tab_bar_layout", window)))
        assertFalse(observe())
        time += 350
        assertTrue(observe(viewer))
        time += 700
        assertTrue(observe(viewer))
        assertFalse(observe(following))
        assertFalse(observe(viewer))
    }

    @Test fun homeProfilesStoriesAndMessagesOverrideStaleSearchState() {
        for (id in listOf("feed_tab", "profile_tab", "direct_tab", "profile_header_container", "post_detail",
            "reel_viewer_root", "story_viewer_container", "message_thread_container", "reels_tray_container")) {
            assertTrue(observe(search))
            assertFalse(observe(ViewportNode(id, window, selected = true), search, viewer))
            assertFalse(observe(viewer))
        }
    }

    @Test fun oldOrUnrelatedSearchDoesNotBlockAPlayer() {
        assertTrue(observe(search))
        assertFalse(observe(viewer, id = 42))
        assertTrue(observe(search))
        source.observe(null)
        assertFalse(observe(viewer))
        assertTrue(observe(search))
        time += 61_000
        assertFalse(observe(viewer))
        assertTrue(observe(search))
        observe()
        time += 1_500
        assertFalse(observe(viewer))
    }

    @Test fun exploreAndResultsBothLeadToSearchReels() {
        val tab = ViewportNode("search_tab", Box(648, 2241, 864, 2347), selected = true)
        for (node in listOf(tab, ViewportNode("explore_grid", window), ViewportNode("search_results_recycler_view", window))) {
            source.clear()
            assertTrue(observe(node))
            assertTrue(observe(viewer))
        }
    }
}

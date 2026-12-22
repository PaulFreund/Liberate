package app.paulfreund.liberate

import org.junit.Assert.*
import org.junit.Test

class RedditFeedTest {
    private val window = Box(0, 0, 1080, 2400)
    private val list = ViewportNode("feed_lazy_column", Box(0, 132, 1080, 2274), scrollable = true)
    private val header = ViewportNode("home_revamp_m1_app_bar", Box(0, 132, 1080, 314))
    private val nav = ViewportNode("bottom_nav", Box(0, 2104, 1080, 2274))
    private val body = Box(0, 314, 1080, 2104)
    private val base = listOf(list, header, nav)
    private fun tab(name: String, selected: Boolean = true) =
        ViewportNode("", Box(360, 132, 720, 314), selected, label = ViewportRules.redditLabel(name))

    private fun regions(nodes: List<ViewportNode>, previous: Boolean = false) =
        ViewportRules.regions(ViewportRules.REDDIT, window, nodes, previous)

    @Test fun changingCategoryWithoutHomeSurfaceKeepsTheListCoveredAndNavigationFree() {
        var previous = false
        for (name in listOf("Gefolgt", "Beliebt", "Following", "Popular", "Gefolgt", "Popular feed", "Beliebt, Tab 2 von 3")) {
            val result = regions(base + tab(name), previous)
            assertEquals(name, listOf(body), result.covered)
            assertNull(result.blockedFeed)
            assertTrue(result.homeFeed)
            previous = result.homeFeed
        }
    }

    @Test fun recognizesDropdownAndLoadingListWithoutScrollFlag() {
        val dropdown = tab("Gefolgt", selected = false)
        val loading = list.copy(scrollable = false)
        assertEquals(listOf(body), regions(listOf(dropdown, loading, nav)).covered)
        assertEquals(listOf(body), regions(listOf(header, nav, loading, header.copy(id = "popular_screen_surface"))).covered)
        assertTrue(regions(listOf(dropdown, list.copy(id = ""), nav)).covered.isEmpty())
    }

    @Test fun selectedCategoryRecognizesAnUntaggedListBehindAPager() {
        val screen = listOf(header, nav, tab("Gefolgt", false), tab("Beliebt"), list.copy(id = ""))
        assertEquals(listOf(body), regions(screen).covered)
        assertFalse(ViewportRules.redditList("category_pager"))
        assertTrue(ViewportRules.redditList("feed_lazy_column"))
        assertTrue(regions(screen.dropLast(1) + list.copy(box = Box(0, 220, 1000, 380))).covered.isEmpty())
    }

    @Test fun collapsedHeaderRequiresPreviousFeedAndAnIdentifiableList() {
        assertTrue(regions(listOf(list)).covered.isEmpty())
        assertEquals(1, regions(listOf(list), true).covered.size)
        assertTrue(regions(listOf(list.copy(id = "")), true).covered.isEmpty())
        assertTrue(ViewportRules.incompleteHome(ViewportRules.REDDIT, window, listOf(header, nav)))
        val homeIcon = nav.copy(id = "icon", selected = true)
        assertEquals(listOf(body), regions(base + tab("Gefolgt") + homeIcon).covered)
        val otherTab = nav.copy(id = "inbox", selected = true)
        assertFalse(ViewportRules.incompleteHome(ViewportRules.REDDIT, window, base + otherTab))
        assertTrue(regions(base + tab("Popular") + otherTab, true).covered.isEmpty())
    }

    @Test fun explicitNavigationWinsEvenWithOldFeedNodes() {
        val screen = base + tab("Gefolgt") + list.copy(id = "home_screen_surface") +
            nav.copy(id = "", label = "home", selected = true)
        val excluded = listOf("post_detail", "comments_lazy_column", "search_results", "search_screen_surface",
            "message_thread_container", "profile_details_loaded_content").map { list.copy(id = it) } +
            listOf(header.copy(label = "zurück"), header.copy(activeInput = true),
                nav.copy(label = ViewportRules.redditLabel("Suche, ausgewählt"), selected = true))
        for (marker in excluded) {
            assertTrue(regions(screen + marker, true).covered.isEmpty())
            assertFalse(ViewportRules.incompleteHome(ViewportRules.REDDIT, window, screen + marker))
        }
    }

    @Test fun followingElsewhereDoesNotTurnAnyListIntoAFeed() {
        for (node in listOf(tab("Gefolgt").copy(box = Box(50, 900, 600, 1100)), tab("Unbeliebt"),
            tab("Popular science"), tab("Gefolgt von Freunden"))) {
            assertTrue(regions(base + node).covered.isEmpty())
        }
        assertTrue(ViewportRules.covers(ViewportRules.LINKEDIN, window, base + tab("Gefolgt")).isEmpty())
    }
}

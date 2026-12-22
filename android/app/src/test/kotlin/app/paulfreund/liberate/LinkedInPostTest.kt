package app.paulfreund.liberate

import org.junit.Assert.*
import org.junit.Test

class LinkedInPostTest {
    @Test fun onlyAnUnambiguousUpdateBecomesAPermalink() {
        for (type in listOf("activity", "share", "ugcPost")) {
            val urn = "urn:li:$type:1234567890123456789"
            for (route in listOf("/feed", "/feed/", "/feed/foryou/", "/feed/network")) {
                for (key in listOf("highlightedUpdateUrn", "updateUrn")) {
                    assertEquals("/feed/update/$urn/", LinkedInPost.permalink(route) {
                        if (it == key) listOf(urn) else emptyList()
                    })
                }
            }
        }
    }

    @Test fun ordinaryFeedsAndOtherDestinationsRemainUnchanged() {
        val valid = "urn:li:activity:123"
        for (path in listOf("/feed/update/$valid/", "/posts/author-123", "/jobs/", "/messaging/")) {
            assertNull(LinkedInPost.permalink(path) { listOf(valid) })
        }
        for (values in listOf(emptyList(), listOf(""), listOf(valid, "urn:li:share:456"),
            listOf("urn:li:person:123"), listOf("$valid/../"), listOf("https://example.org/"))) {
            assertNull(LinkedInPost.permalink("/feed/") { values })
        }
    }

    private val window = Box(0, 0, 1080, 2400)
    private val home = listOf(
        ViewportNode("tab_feed", Box(0, 2170, 240, 2360), selected = true),
        ViewportNode("home_nav_item_fragment_container", window),
        ViewportNode("sdui_compose_view", Box(0, 240, 1080, 2170)),
    )

    @Test fun selectedHomeTabBehindAPostDoesNotBlockThePostOrRetainTheOldMask() {
        val header = Box(10, 70, 190, 210)
        val markers = listOf("Navigate back", "Nach oben navigieren", "Zurück navigieren", "Beitrag", "Post details")
            .map { ViewportNode("", header, label = ViewportRules.label(it, linkedIn = true)) } +
            ViewportNode("feed_update_detail_container", window)
        for (marker in markers) {
            for (layout in listOf(home, home.drop(1))) {
                val post = layout + marker
                assertNull(ViewportRules.regions(ViewportRules.LINKEDIN, window, post, true).blockedFeed)
                assertFalse(ViewportRules.incompleteHome(ViewportRules.LINKEDIN, window, post))
            }
            assertNotNull(ViewportRules.regions(ViewportRules.LINKEDIN, window, home).blockedFeed)
        }
    }

    @Test fun ordinaryFeedControlsDoNotReleaseTheMask() {
        val controls = listOf(
            ViewportNode("", Box(900, 110, 1080, 260), label = "close"),
            ViewportNode("", Box(400, 2170, 620, 2330), label = "post"),
            ViewportNode("", Box(0, 900, 1000, 1240), label = "beitrag"),
        )
        assertNotNull(ViewportRules.regions(ViewportRules.LINKEDIN, window, home + controls).blockedFeed)
        assertEquals("", ViewportRules.label("Post"))
    }
}

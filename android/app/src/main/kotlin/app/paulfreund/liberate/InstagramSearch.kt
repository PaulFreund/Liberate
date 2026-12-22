package app.paulfreund.liberate

/** A search result can open a player with no tabs or search bar. Keep only the
 * source window and a deadline, never query text, content or account names. */
internal class InstagramSearch(private val now: () -> Long) {
    enum class Screen { SEARCH, PLAYER, OTHER, UNKNOWN }
    data class Frame(val windowId: Int, val screen: Screen)

    private var searchWindow: Int? = null
    private var expiresAt = 0L

    fun clear() { searchWindow = null }

    fun observe(frame: Frame?): Boolean {
        if (frame == null || frame.windowId < 0) {
            clear()
            return false
        }
        val time = now()
        if (searchWindow != frame.windowId || time >= expiresAt) clear()
        when (frame.screen) {
            Screen.SEARCH -> {
                searchWindow = frame.windowId
                expiresAt = time + 60_000
            }
            Screen.OTHER -> clear()
            // Allow a short gap while Instagram replaces the results with the player.
            Screen.UNKNOWN -> expiresAt = minOf(expiresAt, time + 1_000)
            Screen.PLAYER -> if (searchWindow != null) expiresAt = time + 3_000
        }
        return searchWindow != null && (frame.screen == Screen.SEARCH || frame.screen == Screen.PLAYER)
    }

    companion object {
        private val protectedScreens = setOf(
            "reel_viewer_root", "story_viewer_container", "direct_inbox_action_bar",
            "inbox_refreshable_thread_list_recyclerview", "message_thread_container",
            "row_thread_composer_container", "post_detail", "profile_header_container", "reels_tray_container",
        )
        private val otherTabs = setOf("feed_tab", "profile_tab", "direct_tab", "clips_tab")

        fun classify(window: Box, nodes: List<ViewportNode>): Screen {
            if (ViewportRules.instagramFollowedFeed(window, nodes) != null ||
                nodes.any { it.id in protectedScreens || (it.selected && it.id in otherTabs) }
            ) return Screen.OTHER
            if (nodes.any {
                    (it.id == "search_tab" && it.selected) || it.id in ViewportRules.searchResults ||
                        it.id in ViewportRules.exploreGrids ||
                        (it.id in ViewportRules.searchBars && it.box.bottom <= window.top + window.height / 3)
                }) return Screen.SEARCH
            if (nodes.any { it.id == "clips_viewer_view_pager" }) return Screen.PLAYER
            return Screen.UNKNOWN
        }
    }
}

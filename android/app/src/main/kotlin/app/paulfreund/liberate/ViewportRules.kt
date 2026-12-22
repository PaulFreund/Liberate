package app.paulfreund.liberate

import java.util.Locale

internal data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    fun inside(other: Box): Box? = Box(
        maxOf(left, other.left), maxOf(top, other.top), minOf(right, other.right), minOf(bottom, other.bottom),
    ).takeIf { it.width > 0 && it.height > 0 }
}

internal data class ViewportNode(
    val id: String,
    val box: Box,
    val selected: Boolean = false,
    val scrollable: Boolean = false,
    val label: String = "",
    // Only the state of a search control. Never collect the query.
    val activeInput: Boolean = false,
)

internal data class WindowMask(
    val windowId: Int,
    val displayId: Int,
    val box: Box,
    val regions: ViewportRules.Regions,
    val packageName: String,
)

internal data class InstagramHome(val body: Box, val tabbed: Boolean)
internal enum class InstagramFollowed { TAB, PAGE }

internal object ViewportRules {
    const val YOUTUBE = "com.google.android.youtube"
    const val INSTAGRAM = "com.instagram.android"
    const val REDDIT = "com.reddit.frontpage"
    const val LINKEDIN = "com.linkedin.android"

    private val youtubeShelves = setOf("shorts_shelf", "reel_shelf", "reel_shelf_container")
    private val instagramBody = setOf("feed", "feed_recycler_view", "swipeable_tab_view_pager", "merged_feed_view_pager")
    private val instagramHeader = setOf("action_bar_container", "news_tab", "reels_tray_container")
    private val instagramHomeControls = setOf("feed_tab", "feed_switcher")
    val instagramControlIds = setOf("tab_title", "action_bar_title", "feed_switcher")
    val instagramOtherTabs = setOf("clips_tab", "search_tab", "profile_tab", "direct_tab")
    val searchBars = setOf(
        "action_bar_search_edit_text", "action_bar_search_hints_text_layout", "search_bar", "search_box",
        "search_edit_text", "search_bar_container", "search_bar_text_view",
    )
    val searchResults = setOf(
        "search_results", "search_results_container", "search_results_view_pager", "search_row",
        "search_results_recycler_view", "search_recent_recycler_view", "search_tab_bar_layout",
    )
    val exploreGrids = setOf(
        "explore_grid", "explore_feed", "explore_recycler_view", "explore_grid_recycler_view",
        "explore_popular_recycler_view", "explore_surface",
    )
    private val instagramOtherScreens = searchResults + setOf(
        "action_bar_button_back", "clips_viewer_view_pager", "profile_header_container",
        "direct_inbox_action_bar", "inbox_refreshable_thread_list_recyclerview", "message_thread_container",
        "row_thread_composer_container", "reel_viewer_root", "story_viewer_container",
        "comments_recycler_view", "post_detail",
    )
    private val socialFeed = setOf("feed_recycler_view", "feed_list", "feed_list_view", "home_feed", "home_feed_list", "listing_recycler_view")
    private val redditCommunity = setOf("subreddit_feed", "subreddit_listing", "subreddit_feed_recycler_view")
    private val socialHeader = setOf("toolbar", "action_bar_container", "app_bar_layout")
    private val socialFooter = setOf("bottom_navigation", "bottom_nav", "bottom_navigation_bar", "bottom_nav_bar", "tab_bar", "navigation_bar")
    private val redditScreens = setOf("home_screen_surface", "popular_screen_surface", "following_screen_surface")
    private val redditLists = setOf("feed_lazy_column", "popular_feed_lazy_column", "following_feed_lazy_column")
    private val redditHeaders = socialHeader + "home_revamp_m1_app_bar"
    private val redditOtherScreens = setOf(
        "search_screen_surface", "search_results_screen", "search_results_lazy_column", "post_detail_screen",
        "comments_screen", "comments_lazy_column", "inbox_screen_surface", "profile_screen_surface",
    )
    private const val linkedInHomeTab = "tab_feed"
    private const val linkedInFeed = "sdui_compose_view"
    private const val linkedInFeedPane = "home_nav_item_fragment_container"
    private const val linkedInToolbar = "collapsing_toolbar_layout"
    private val linkedInPostViews = setOf(
        "feed_update_detail", "feed_update_detail_container", "feed_detail_fragment",
        "update_detail_container", "post_detail_fragment", "comment_composer", "comments_list",
    )
    private val postTitles = setOf("beitrag", "post", "beitragsdetails", "details zum beitrag", "post details")
    private val backActions = setOf(
        "navigate back", "go back", "nach oben navigieren", "zurück navigieren", "schließen", "close",
    )
    private val linkedInHeaders = socialHeader + linkedInToolbar
    private val linkedInFooters = socialFooter + "bottom_nav_container"
    private val detail = setOf("comments_recycler_view", "post_detail", "post_detail_container", "message_thread_container", "search_results", "search_results_recycler_view", "profile_details_loaded_content")
    val following = setOf("following", "gefolgt", "abonniert", "folge ich")
    val favorites = setOf("favorites", "favourites", "favoriten")
    private val forYou = setOf("for you", "für dich")
    private val home = setOf("home", "start", "startseite", "feed", "popular", "beliebt", "all", "alle", "news")
    private val redditCategories = following + setOf("popular", "beliebt")
    private val redditDestinations = setOf("inbox", "posteingang", "chat", "profile", "profil", "search", "suche")
    private val navigationLabels = following + favorites + forYou + home + setOf("instagram", "shorts", "navigate up", "back", "zurück")

    fun viewIds(pkg: String): Set<String> = when (pkg) {
        YOUTUBE -> youtubeShelves + "horizontal_shelf_recycler_view"
        INSTAGRAM -> instagramBody + instagramHeader + instagramHomeControls + instagramControlIds + instagramOtherTabs +
            instagramOtherScreens + searchBars + exploreGrids + "tab_bar"
        REDDIT -> socialFeed + redditCommunity + socialHeader + socialFooter + detail
        LINKEDIN -> socialFeed + linkedInPostViews + linkedInHeaders + linkedInFooters + detail + setOf(linkedInHomeTab, linkedInFeed, linkedInFeedPane)
        else -> emptySet()
    }

    fun viewTags(pkg: String): Set<String> = when (pkg) {
        REDDIT -> redditScreens + redditLists + redditHeaders + redditOtherScreens + detail + socialFooter + socialFeed + redditCommunity
        else -> emptySet()
    }

    fun regions(pkg: String, window: Box, nodes: List<ViewportNode>, continuingFeed: Boolean = false): Regions {
        if (pkg == INSTAGRAM) return instagram(window, nodes, continuingFeed)
        val selected = when (pkg) {
            YOUTUBE -> youtube(window, nodes)
            REDDIT, LINKEDIN -> social(pkg, window, nodes, continuingFeed)
            else -> emptyList()
        }
        val covered = selected.mapNotNull { it.inside(window) }.distinct().take(12)
        val feed = if (pkg == LINKEDIN) covered.singleOrNull() else null
        // Reddit masks stay visual only. Keep the last feed for a short category transition.
        val redditHome = pkg == REDDIT && covered.isNotEmpty() && nodes.none { it.id in redditCommunity }
        return Regions(covered, feed, homeFeed = feed != null || redditHome)
    }

    data class Regions(val covered: List<Box>, val blockedFeed: Box? = null, val homeFeed: Boolean = false)

    fun covers(pkg: String, window: Box, nodes: List<ViewportNode>, continuingFeed: Boolean = false): List<Box> =
        regions(pkg, window, nodes, continuingFeed).covered

    // The toolbar, footer and body can come from different frames during a scroll.
    // Retry an incomplete Home frame briefly, but release immediately on explicit navigation.
    fun incompleteHome(pkg: String, window: Box, nodes: List<ViewportNode>): Boolean = when (pkg) {
        INSTAGRAM -> !instagramOutsideHome(nodes) && instagramFollowedFeed(window, nodes) == null &&
            nodes.none { (it.id == "tab_title" && it.selected && it.label !in forYou) ||
                (it.id == "feed_tab" && !it.selected) }
        REDDIT -> !socialDetail(pkg, window, nodes)
        LINKEDIN -> !socialDetail(pkg, window, nodes) && nodes.none {
            (it.id == linkedInHomeTab && !it.selected) ||
                (it.selected && it.id != linkedInHomeTab && it.label !in home && it.box.top >= window.top + window.height * 0.74)
        }
        else -> false
    }

    private fun explore(window: Box, nodes: List<ViewportNode>): Box? {
        if (nodes.any { it.activeInput || it.id in instagramOtherScreens }) return null
        if (nodes.any { it.selected && it.id in instagramOtherTabs && it.id != "search_tab" }) return null
        val search = nodes.firstOrNull { it.id == "search_tab" && it.selected && it.box.top >= window.top + window.height * 0.65 }
        val grid = nodes.filter {
            it.id in exploreGrids && it.box.width >= window.width / 2 && it.box.height >= window.height / 3
        }.maxByOrNull { it.box.height }
        if (search == null && grid == null) return null
        val bar = nodes.filter {
            it.id in searchBars && it.box.bottom <= window.top + window.height / 3 && it.box.width >= window.width / 3
        }.maxOfOrNull { it.box.bottom } ?: return null
        val body = grid?.box ?: nodes.filter {
            it.scrollable && it.box.width >= window.width / 2 && it.box.height >= window.height / 3
        }.maxByOrNull { it.box.height }?.box ?: return null
        val header = nodes.filter { it.id == "action_bar_container" && it.box.bottom <= window.top + window.height / 3 }
            .maxOfOrNull { it.box.bottom } ?: bar
        val bottom = instagramTabBar(window, nodes)?.box?.top ?: search?.box?.top ?: window.bottom
        return Box(body.left, maxOf(bar, header, body.top), body.right, minOf(bottom, body.bottom)).inside(window)
    }

    private fun youtube(window: Box, nodes: List<ViewportNode>): List<Box> {
        val named = nodes.filter { it.id in youtubeShelves }.map { it.box }
        val inferred = nodes.filter { it.label == "shorts" && it.box.bottom < window.top + window.height * 0.9 }.mapNotNull { heading ->
            val shelf = nodes.firstOrNull {
                isYouTubeShelf(it.id) && nearShelfHeading(heading.box, it.box, window.height)
            } ?: return@mapNotNull null
            Box(shelf.box.left, heading.box.top, shelf.box.right, shelf.box.bottom)
        }
        return named + inferred
    }

    fun isYouTubeShelf(id: String): Boolean = id in youtubeShelves || id == "horizontal_shelf_recycler_view"

    fun nearShelfHeading(heading: Box, shelf: Box, windowHeight: Int): Boolean =
        shelf.top >= heading.top && shelf.top - heading.bottom <= windowHeight / 12 &&
            heading.height <= windowHeight / 9 && heading.right > shelf.left && heading.left < shelf.right

    private fun instagram(window: Box, nodes: List<ViewportNode>, continuingFeed: Boolean): Regions {
        val recommendations = explore(window, nodes)
        if (recommendations != null) return Regions(listOf(recommendations), recommendations)
        val feed = instagramHome(window, nodes, continuingFeed) ?: return Regions(emptyList())
        val bottom = instagramTabBar(window, nodes)?.box?.top ?: nodes.filter {
            it.id in instagramOtherTabs && it.box.top >= window.top + window.height * 0.75
        }.minOfOrNull { it.box.top } ?: feed.body.bottom
        val body = underHeader(
            window, feed.body, nodes, instagramHeader + "tab_title", bottom,
            collapsed = continuingFeed && instagramTabBar(window, nodes) == null,
        )
        return Regions(listOfNotNull(body), body, homeFeed = body != null)
    }

    fun instagramOutsideHome(nodes: List<ViewportNode>): Boolean =
        nodes.any {
            it.id in instagramOtherScreens || it.id in searchBars || it.id in exploreGrids || it.activeInput ||
                (it.id in instagramOtherTabs && it.selected)
        }

    fun instagramFollowedFeed(window: Box, nodes: List<ViewportNode>): InstagramFollowed? {
        val title = nodes.firstOrNull {
            it.box.bottom <= window.top + window.height / 3 &&
                (it.id == "action_bar_title" || (it.id == "tab_title" && it.selected)) &&
                (it.label in following || it.label in favorites)
        } ?: return null
        return if (title.id == "tab_title") InstagramFollowed.TAB else InstagramFollowed.PAGE
    }

    fun instagramHome(window: Box, nodes: List<ViewportNode>, continuingFeed: Boolean = false): InstagramHome? {
        if (instagramOutsideHome(nodes) || instagramFollowedFeed(window, nodes) != null) return null
        val feed = nodes.filter {
            it.id in instagramBody && it.box.width >= window.width / 2 && it.box.height >= window.height / 3
        }.maxByOrNull { it.box.height } ?: return null
        val selectedMixedTitle = nodes.any {
            it.id == "tab_title" && it.selected && it.label in forYou && it.box.bottom <= window.top + window.height / 3
        }
        if (selectedMixedTitle) return InstagramHome(feed.box, tabbed = true)
        val merged = nodes.any { it.id == "merged_feed_view_pager" }
        // Only a previously identified mixed feed may survive a collapsing header.
        if (continuingFeed && nodes.none { it.id == "tab_title" && it.selected } &&
            (merged || nodes.any { it.id == "feed_tab" && it.selected } ||
                (feed.id == "feed_recycler_view" && instagramTabBar(window, nodes) == null))
        ) return InstagramHome(feed.box, tabbed = merged)
        if (merged || instagramTabBar(window, nodes) == null) return null
        if (nodes.any { (it.id in instagramHomeControls && it.selected) || it.id == "reels_tray_container" }) {
            return InstagramHome(feed.box, tabbed = false)
        }
        return null
    }

    private fun instagramTabBar(window: Box, nodes: List<ViewportNode>): ViewportNode? =
        nodes.firstOrNull { it.id == "tab_bar" && it.box.top >= window.top + window.height * 0.65 }

    // A post can sit above Home while tab_feed remains selected. Use the same
    // decision for drawing the mask and for retaining it across incomplete frames.
    private fun socialDetail(pkg: String, window: Box, nodes: List<ViewportNode>): Boolean = nodes.any {
        if (it.id in detail || it.label == "navigate up" || it.label == "zurück" || it.label == "back") return@any true
        if (pkg == REDDIT) return@any it.id in redditOtherScreens || it.activeInput ||
            (it.selected && it.box.top >= window.top + window.height * 0.74 &&
                (it.label in redditDestinations || it.id in redditDestinations))
        if (pkg != LINKEDIN) return@any false
        val inHeader = it.box.bottom <= window.top + window.height / 6
        it.id in linkedInPostViews || (inHeader && (it.label in postTitles ||
            (it.label in backActions && it.box.right <= window.left + window.width / 3)))
    }

    private fun redditCategory(window: Box, node: ViewportNode) =
        node.label in redditCategories && node.box.bottom <= window.top + window.height / 4

    // A category change can replace the Home surface while keeping the list and top selector.
    // The title can also be a dropdown, in which case Android exposes no selected state.
    private fun redditFeed(window: Box, nodes: List<ViewportNode>, continuing: Boolean): ViewportNode? {
        val categories = nodes.filter { redditCategory(window, it) }
        val surface = nodes.any { it.id in redditScreens }
        val candidates = nodes.filter {
            it.box.width >= window.width / 2 && it.box.height >= window.height / 3 &&
                (it.id in redditLists || it.id in socialFeed || it.scrollable)
        }
        val tagged = candidates.filter { it.id in redditLists || it.id in socialFeed }
            .maxByOrNull { it.box.width }
        if (surface || categories.isNotEmpty()) {
            if (tagged != null) return tagged
            // Without a list tag require a selected top tab or a known feed screen.
            if (surface || categories.any { it.selected }) return candidates.maxByOrNull { it.box.height }
        }
        // During a swipe the category strip may collapse. Never carry the mask to an
        // arbitrary scrollable view or to a different bottom tab.
        return tagged?.takeIf { continuing && it.id in redditLists }
    }

    private fun social(pkg: String, window: Box, nodes: List<ViewportNode>, continuingFeed: Boolean): List<Box> {
        if (socialDetail(pkg, window, nodes)) return emptyList()
        val bottomZone = window.top + window.height * 0.74
        val tab = nodes.firstOrNull {
            val isHome = it.label in home || (pkg == REDDIT && it.label in redditCategories) ||
                (pkg == LINKEDIN && it.id == linkedInHomeTab)
            it.selected && isHome && it.box.top >= bottomZone && it.box.height <= window.height / 5
        }
        val headers = if (pkg == LINKEDIN) linkedInHeaders else redditHeaders
        val footers = if (pkg == LINKEDIN) linkedInFooters else socialFooter
        val footer = nodes.filter { it.id in footers && it.box.top >= bottomZone }.minOfOrNull { it.box.top }
        // LinkedIn hides the tab bar on scroll. Continue a known Home feed only while its frame
        // remains and a different tab or detail screen has not appeared.
        val collapsedLinkedInFeed = pkg == LINKEDIN && continuingFeed && footer == null &&
            nodes.none { it.id == linkedInHomeTab || (it.selected && it.box.top >= bottomZone) } &&
            nodes.any { it.id == linkedInFeedPane && it.box.height >= window.height / 3 }
        val community = nodes.firstOrNull { pkg == REDDIT && it.id in redditCommunity && it.box.height >= window.height / 3 }
        val homeFeed = when {
            pkg == REDDIT -> redditFeed(window, nodes, continuingFeed)
            pkg == LINKEDIN && (tab?.id == linkedInHomeTab || collapsedLinkedInFeed) ->
                nodes.firstOrNull { it.id == linkedInFeed && it.box.height >= window.height / 3 }
            else -> null
        }
        if (tab == null && community == null && homeFeed == null) return emptyList()
        val feed = community ?: homeFeed ?: nodes.filter {
            (it.id in socialFeed || it.scrollable) && it.box.width >= window.width / 2 &&
                it.box.height >= window.height / 3 && it.box.top < bottomZone
        }.maxByOrNull { it.box.height } ?: return emptyList()
        val bottom = footer ?: tab?.box?.top ?: window.bottom
        val body = underHeader(window, feed.box, nodes, headers, bottom, collapsedLinkedInFeed) ?: return emptyList()
        if (pkg != REDDIT) return listOf(body)
        val top = nodes.filter { redditCategory(window, it) }.maxOfOrNull { it.box.bottom } ?: body.top
        return listOfNotNull(body.copy(top = maxOf(body.top, top)).inside(window))
    }

    private fun underHeader(
        window: Box, body: Box, nodes: List<ViewportNode>, headers: Set<String>, bottom: Int, collapsed: Boolean,
    ): Box? {
        val headerBottom = nodes.filter { it.id in headers && it.box.top < window.top + window.height / 3 }.maxOfOrNull { it.box.bottom }
            ?: if (collapsed) body.top else window.top + window.height / 9
        return Box(body.left, maxOf(body.top, headerBottom), body.right, minOf(body.bottom, bottom)).inside(window)
    }

    fun redditList(id: String?): Boolean = id in redditLists || id in socialFeed || id in redditCommunity

    fun redditLabel(value: CharSequence?): String {
        if (value == null || value.length > 64) return ""
        val title = value.toString().substringBefore(',').trim().lowercase(Locale.ROOT)
            .removeSuffix("-feed").removeSuffix(" feed")
        return if (title in redditCategories || title in home || title in redditDestinations) title else label(value)
    }

    fun label(value: CharSequence?, linkedIn: Boolean = false): String {
        if (value == null || value.length > 45) return ""
        val normalized = value.toString().trim().lowercase(Locale.ROOT)
        return normalized.takeIf {
            it in navigationLabels || (linkedIn && (it in postTitles || it in backActions))
        }.orEmpty()
    }
}

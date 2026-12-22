package app.paulfreund.liberate

import java.util.Locale

internal object TikTokNavigation {
    const val PACKAGE = "com.zhiliaoapp.musically"

    enum class Tab { HOME, PROFILE, FOR_YOU, FOLLOWING, OTHER_SECTION }

    data class Label(val tab: Tab, val selected: Boolean)

    data class Control(
        val tab: Tab,
        val box: Box,
        val selected: Boolean,
        val clickable: Boolean,
    )

    private val tabPosition = Regex("(?:tab )?[1-9] (?:of|von) [1-9]")
    private val selectedWords = setOf("selected", "ausgewählt")
    private val appSections = setOf("live", "shop", "stem", "friends", "freunde", "explore", "entdecken")
    private val feedViewIds = setOf("long_press_layout", "view_pager_layout_wrapper")

    fun label(value: CharSequence?): Label? {
        if (value == null || value.length > 70) return null
        val parts = value.toString().lowercase(Locale.ROOT).split(',').map { it.trim() }
        val details = parts.drop(1)
        if (details.any { it !in selectedWords && !tabPosition.matches(it) }) return null
        val tab = when (parts.first()) {
            "home", "start", "startseite" -> Tab.HOME
            "profile", "profil" -> Tab.PROFILE
            "for you", "für dich" -> Tab.FOR_YOU
            "following", "folge ich", "gefolgt" -> Tab.FOLLOWING
            in appSections -> Tab.OTHER_SECTION
            else -> return null
        }
        return Label(tab, details.any { it in selectedWords })
    }

    fun isFeedView(id: String, box: Box, window: Box): Boolean =
        id in feedViewIds && box.width >= window.width / 2 && box.height >= window.height / 2

    fun isBottomTab(box: Box, window: Box): Boolean =
        box.top >= window.top + window.height * 0.75 && box.height <= window.height / 5 &&
            box.width <= window.width * 0.4

    fun isTopTab(box: Box, window: Box): Boolean =
        box.bottom <= window.top + window.height / 4 && box.width <= window.width * 0.55

    fun profileTarget(window: Box, controls: List<Control>, hasFeedView: Boolean): Control? {
        val bottom = controls.filter { isBottomTab(it.box, window) }
        val homeTab = bottom.firstOrNull {
            it.tab == Tab.HOME && it.selected && it.box.right <= window.left + window.width * 0.4
        } ?: return null
        val top = controls.filter { isTopTab(it.box, window) }
        if (top.any { it.tab == Tab.OTHER_SECTION && it.selected }) return null
        val feedTabs = top.filter { it.tab == Tab.FOR_YOU || it.tab == Tab.FOLLOWING }
        val showsFeed = feedTabs.any { it.selected } ||
            (hasFeedView && feedTabs.any { it.tab == Tab.FOR_YOU } && feedTabs.any { it.tab == Tab.FOLLOWING })
        if (!showsFeed) return null
        return bottom.singleOrNull {
            it.tab == Tab.PROFILE && it.clickable && !it.selected &&
                it.box.left >= window.left + window.width * 0.6 &&
                it.box.top < homeTab.box.bottom && it.box.bottom > homeTab.box.top
        }
    }
}

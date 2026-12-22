package app.paulfreund.liberate

import app.paulfreund.liberate.TikTokNavigation.Control
import app.paulfreund.liberate.TikTokNavigation.Label
import app.paulfreund.liberate.TikTokNavigation.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokNavigationTest {
    private val window = Box(0, 40, 1000, 2040)
    private val home = Control(Tab.HOME, Box(0, 1910, 200, 2010), selected = true, clickable = true)
    private val profile = Control(Tab.PROFILE, Box(800, 1910, 1000, 2010), selected = false, clickable = true)
    private val forYou = Control(Tab.FOR_YOU, Box(530, 80, 650, 150), selected = true, clickable = true)
    private val following = Control(Tab.FOLLOWING, Box(320, 80, 470, 150), selected = false, clickable = true)

    @Test fun parsesEnglishAndGermanNavigationLabelsAndSelection() {
        assertEquals(Label(Tab.HOME, true), TikTokNavigation.label("Home, selected, Tab 1 of 5"))
        assertEquals(Label(Tab.FOR_YOU, true), TikTokNavigation.label("Für dich, ausgewählt"))
        assertEquals(Label(Tab.FOLLOWING, false), TikTokNavigation.label("Folge ich"))
        assertEquals(Label(Tab.PROFILE, false), TikTokNavigation.label("Profil, 5 von 5"))
        assertNull(TikTokNavigation.label("Profile, @account"))
        assertNull(TikTokNavigation.label("Recommended for you"))
    }

    @Test fun findsProfileFromEitherSelectedMainFeedTab() {
        assertEquals(profile, target(home, profile, forYou, following))
        assertEquals(profile, target(home, profile, forYou.copy(selected = false), following.copy(selected = true)))
    }

    @Test fun requiresBothFeedTabsWhenOnlyTheFeedViewIsRecognized() {
        val unselected = forYou.copy(selected = false)
        assertTrue(TikTokNavigation.isFeedView("long_press_layout", Box(0, 80, 1000, 1880), window))
        assertFalse(TikTokNavigation.isFeedView("long_press_layout", Box(0, 80, 400, 180), window))
        assertEquals(profile, target(home, profile, unselected, following, hasFeedView = true))
        assertNull(target(home, profile, unselected, following))
        assertNull(target(home, profile, unselected, hasFeedView = true))
    }

    @Test fun leavesSecondaryScreensAndStandaloneVideosAlone() {
        assertNull(target(profile, forYou))
        assertNull(target(home.copy(selected = false), profile, forYou))
        assertNull(target(home, profile, hasFeedView = true))
        val live = Control(Tab.OTHER_SECTION, Box(120, 80, 240, 150), selected = true, clickable = true)
        assertNull(target(home, profile, forYou.copy(selected = false), following, live, hasFeedView = true))
    }

    @Test fun requiresOneUsableProfileControlInTheSameNavigationRow() {
        assertNull(target(home, profile.copy(selected = true), forYou))
        assertNull(target(home, profile.copy(clickable = false), forYou))
        assertNull(target(home, profile.copy(box = Box(800, 1700, 1000, 1800)), forYou))
        assertNull(target(home, profile, profile.copy(box = Box(810, 1910, 1000, 2010)), forYou))
    }

    private fun target(vararg tabs: Control, hasFeedView: Boolean = false): Control? =
        TikTokNavigation.profileTarget(window, tabs.toList(), hasFeedView)
}

package app.paulfreund.liberate

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

internal object InstagramNavigation {
    enum class Action { FOLLOWING_TAB, OPEN_FEED_MENU, FOLLOWING_MENU_ITEM }

    data class Target(val action: Action, val node: AccessibilityNodeInfo, val homeWindow: Box)
    data class Observation(
        val target: Target?,
        val followed: InstagramFollowed? = null,
        val outsideHome: Boolean = false,
        val frame: InstagramSearch.Frame? = null,
    )

    fun homeTarget(window: Box, nodes: List<ViewportNode>, controls: Map<ViewportNode, AccessibilityNodeInfo>): Target? {
        val home = ViewportRules.instagramHome(window, nodes) ?: return null
        if (home.tabbed) {
            val selectedTab = nodes.singleOrNull {
                it.id == "tab_title" && it.selected && it.box.bottom <= window.top + window.height / 3
            } ?: return null
            val followingTab = controls.filterKeys {
                it.id == "tab_title" && it.label in ViewportRules.following && !it.selected &&
                    it.box.top < selectedTab.box.bottom && it.box.bottom > selectedTab.box.top
            }.values.distinct().singleOrNull() ?: return null
            return Target(Action.FOLLOWING_TAB, followingTab, window)
        }

        val homeSelected = nodes.any {
            it.id == "feed_tab" && it.selected && it.box.top >= window.top + window.height * 0.7
        }
        if (!homeSelected) return null
        val menuButton = controls.filterKeys {
            (it.id == "feed_switcher" || (it.id == "action_bar_title" && it.label == "instagram")) &&
                it.box.left < window.left + window.width / 3
        }.values.distinct().singleOrNull() ?: return null
        return Target(Action.OPEN_FEED_MENU, menuButton, window)
    }

    fun headerControl(node: AccessibilityNodeInfo, window: Box): AccessibilityNodeInfo? =
        clickableControl(node, Box(window.left, window.top, window.right, window.top + window.height / 3), window.width * 2 / 3)

    /** The feed menu has two vertically stacked choices. Only check for it after opening the home selector. */
    fun menuTarget(root: AccessibilityNodeInfo, home: Box): Target? {
        val menuArea = Box(home.left, home.top, home.left + home.width * 3 / 4, home.top + home.height / 2)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        val following = linkedMapOf<AccessibilityNodeInfo, Box>()
        val favorites = linkedMapOf<AccessibilityNodeInfo, Box>()
        var remaining = 80
        while (queue.isNotEmpty() && remaining > 0) {
            val node = queue.removeFirst()
            remaining--
            if (!node.isVisibleToUser || node.packageName?.toString() != ViewportRules.INSTAGRAM) continue
            val bounds = boundsOf(node)
            if (bounds.inside(menuArea) == null) continue
            if (!node.isEditable && !node.isPassword && bounds.inside(menuArea) == bounds && bounds.height <= home.height / 6) {
                val label = label(node)
                val options = when (label) {
                    in ViewportRules.following -> following
                    in ViewportRules.favorites -> favorites
                    else -> null
                }
                if (options != null) {
                    clickableControl(node, menuArea, menuArea.width)?.let { options[it] = boundsOf(it) }
                }
            }
            for (i in 0 until minOf(node.childCount, 16)) {
                if (queue.size >= remaining) break
                node.getChild(i, 0)?.let(queue::addLast)
            }
        }
        val first = following.entries.singleOrNull() ?: return null
        val second = favorites.entries.singleOrNull() ?: return null
        val firstBox = first.value
        val secondBox = second.value
        val gap = maxOf(firstBox.top, secondBox.top) - minOf(firstBox.bottom, secondBox.bottom)
        if (gap !in 0..home.height / 8 || firstBox.left >= secondBox.right || secondBox.left >= firstBox.right) return null
        return Target(Action.FOLLOWING_MENU_ITEM, first.key, home)
    }

    fun label(node: AccessibilityNodeInfo): String =
        ViewportRules.label(node.contentDescription).ifEmpty { ViewportRules.label(node.text) }

    private fun clickableControl(node: AccessibilityNodeInfo, area: Box, maxWidth: Int): AccessibilityNodeInfo? {
        var candidate = node
        repeat(3) {
            val bounds = boundsOf(candidate)
            if (candidate.packageName?.toString() != ViewportRules.INSTAGRAM || candidate.windowId != node.windowId ||
                !candidate.isVisibleToUser || candidate.isEditable || candidate.isPassword ||
                bounds.inside(area) != bounds || bounds.width > maxWidth || bounds.height > area.height / 2
            ) return null
            if (candidate.isEnabled && candidate.isClickable) return candidate
            candidate = candidate.getParent(0) ?: return null
        }
        return null
    }

    private fun boundsOf(node: AccessibilityNodeInfo): Box {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        return Box(bounds.left, bounds.top, bounds.right, bounds.bottom)
    }
}

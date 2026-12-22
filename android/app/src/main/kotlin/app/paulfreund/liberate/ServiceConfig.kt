package app.paulfreund.liberate

/*
 * Android interprets an empty package filter as every app. Keep the configured list nonempty and
 * set event types to zero while consent covers no watched app.
 */

data class ServicePlan(
    /** Never empty: see the trap above. */
    val packages: List<String>,
    /** 0 when the service must receive nothing. */
    val eventTypes: Int,
) {
    val active: Boolean get() = eventTypes != 0
}

object ServiceConfig {
    // AccessibilityEvent constants kept here so the plan runs in plain JVM tests.
    const val TYPE_WINDOW_STATE_CHANGED = 0x00000020
    const val TYPE_WINDOW_CONTENT_CHANGED = 0x00000800
    const val TYPE_VIEW_SCROLLED = 0x00001000
    const val EVENT_TYPES = TYPE_WINDOW_STATE_CHANGED or TYPE_WINDOW_CONTENT_CHANGED or TYPE_VIEW_SCROLLED

    /** Enable every filter covered by the stored consent. */
    fun plan(watched: List<String>, consent: ConsentRecord?): ServicePlan {
        require(watched.isNotEmpty()) { "the watched list is empty; an empty packageNames means every app" }
        val on = Consent.agreedApps(consent, watched)
        return if (on.isEmpty()) {
            ServicePlan(watched.toList(), 0)
        } else {
            ServicePlan(on, EVENT_TYPES)
        }
    }

    /** True when the service may read past the package name of a window from [packageName]. */
    fun mayRead(plan: ServicePlan, packageName: String?): Boolean =
        plan.active && packageName != null && packageName in plan.packages
}

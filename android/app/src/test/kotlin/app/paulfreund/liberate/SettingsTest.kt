package app.paulfreund.liberate

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    private val apps = BundledRules.rules.packages

    private fun upgrade(settings: SettingsModel): SettingsModel {
        val switches = JSONObject().apply { apps.forEach { put(it, "off") } }
        return SettingsModel.fromJson(JSONObject(settings.toJson()).put("modes", switches).toString())
    }

    @Test fun upgradeDropsAllOffSwitchesAndPreservesConsentAndCounters() {
        val before = SettingsModel(consent = Consent.recordFor("2026-12-14", apps))
            .withClosed(ViewportRules.YOUTUBE, "2026-12-14")
            .withLoopPause(ViewportRules.INSTAGRAM)
        val after = upgrade(before)
        assertEquals(before, after)
        assertFalse(JSONObject(after.toJson()).has("modes"))
        val plan = ServiceConfig.plan(apps, after.consent)
        apps.forEach { assertTrue(ServiceConfig.mayRead(plan, it)) }
    }

    @Test fun upgradeCannotGrantMissingConsent() {
        val missing = upgrade(SettingsModel())
        assertFalse(ServiceConfig.plan(apps, missing.consent).active)
        val old = upgrade(SettingsModel(consent = ConsentRecord("2026-12-10", 3, apps)))
        val plan = ServiceConfig.plan(apps, old.consent)
        assertEquals(apps - ViewportRules.INSTAGRAM - ViewportRules.LINKEDIN, plan.packages)
    }
}

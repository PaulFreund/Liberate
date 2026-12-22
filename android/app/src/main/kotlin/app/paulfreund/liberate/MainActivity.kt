package app.paulfreund.liberate

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var connection: TextView
    private lateinit var rules: ScreenRules

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rules = Rules.load(this)
        val padding = (20 * resources.displayMetrics.density).toInt()
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.setPadding(padding, padding, padding, padding)
        body.setOnApplyWindowInsetsListener { view, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(padding + bars.left, padding + bars.top, padding + bars.right, padding + bars.bottom)
            windowInsets
        }
        setContentView(ScrollView(this).apply { addView(body) })

        body.addView(TextView(this).apply { setText(R.string.app_name); textSize = 26f })
        connection = TextView(this)
        body.addView(connection)
        body.addView(TextView(this).apply {
            text = "Alle Filter gelten gemeinsam."
            textSize = 17f
            setPadding(0, padding, 0, padding / 3)
        })
        rules.apps.forEach { app ->
            body.addView(TextView(this).apply {
                val label = if (app.packageName == ViewportRules.INSTAGRAM) {
                    "Instagram-Reels, Startfeed und Suchvorschläge"
                } else app.feedName
                text = "•  $label"
                textSize = 16f
                setPadding(0, padding / 4, 0, padding / 4)
            })
        }
        body.addView(Button(this).apply {
            text = "Bedienungshilfe einrichten"
            setOnClickListener { configureService() }
        })
        body.addView(Button(this).apply {
            text = "Bedienungshilfe ausschalten"
            setOnClickListener {
                FeedService.running?.turnOff()
                connection.text = "Bedienungshilfe ausgeschaltet"
            }
        })
        body.addView(Button(this).apply {
            text = "YouTube- und LinkedIn-Links zuordnen"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:$packageName")))
            }
        })
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val settings = SettingsStore.get(this)
        val agreed = Consent.agreedApps(settings.consent, rules.packages)
        val pending = rules.apps.filter { it.packageName !in agreed }
        connection.text = when {
            FeedService.running == null -> "Bedienungshilfe aus"
            pending.isEmpty() -> "Bedienungshilfe aktiv"
            else -> "Für ${pending.joinToString { it.name }} bitte unter „Bedienungshilfe einrichten“ den Hinweis bestätigen."
        }
    }

    private fun configureService() {
        if (Consent.agreedApps(SettingsStore.get(this).consent, rules.packages) == rules.packages) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        AlertDialog.Builder(this)
            .setTitle("${getString(R.string.app_name)} als Bedienungshilfe")
            .setMessage("Die Bedienungshilfe erkennt sichtbare Feed- und Player-Elemente in YouTube, Instagram, Reddit, LinkedIn und TikTok. " +
                "Sie blendet erkannte Bereiche ab und verlässt erkannte Kurzvideo-Player. " +
                "Im gemischten Instagram-Startfeed öffnet sie den Feed „Gefolgt“, wenn sie den Umschalter erkennt. " +
                "In Instagram und LinkedIn fängt sie Berührungen im abgedeckten Feed ab. " +
                "In Instagram deckt sie auch Empfehlungen unter der Suchleiste ab. Sie liest keine Suchbegriffe. " +
                "Im TikTok-Startfeed erkennt sie Navigationsbeschriftungen und tippt auf den Profil-Tab. " +
                "Alle Filter werden gemeinsam aktiviert. Die Bedienungshilfe verarbeitet alles auf dem Gerät.")
            .setNegativeButton("Abbrechen", null)
            .setPositiveButton("Zustimmen und öffnen") { _, _ ->
                SettingsStore.update(this) { it.copy(consent = Consent.recordFor(Today.iso(), rules.packages)) }
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .show()
    }
}

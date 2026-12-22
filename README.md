<img src="chromium/icons/liberate-128.png" width="88" alt="Eine Hand hält ein Smartphone hoch">

# Liberate

Liberate blendet endlose Feeds aus und unterbricht Kurzvideos. So kannst du zum Beispiel einen Reddit-Thread lesen, einem LinkedIn-Link folgen oder auf YouTube nach einem Video suchen, ohne dabei den Startfeed durchscrollen zu müssen.

Es gibt zwei unabhängige Varianten. Die **[Chromium-Erweiterung](chromium/README.md)** läuft in Chrome, Edge und Brave auf dem Desktop. Die **[Android-App](android/README.md)** filtert direkt in den unterstützten Apps. Du kannst beide einzeln verwenden.

## Was wird gefiltert?

| Dienst | Chrome, Edge und Brave | Android |
| --- | --- | --- |
| YouTube | Blendet Shorts-Karten aus, blockiert Shorts-Links und prüft normale Videolinks sowie eingebettete Player auf Shorts. | Verlässt den Shorts-Player, verdeckt Shorts-Regale und kann externe Links prüfen. |
| Instagram | Öffnet „Gefolgt“ statt des gemischten Startfeeds und blendet den Reels-Tab aus. Direktlinks zu Reels bleiben erreichbar. | Wechselt zu „Gefolgt“ oder verdeckt den gemischten Feed. Hält die Suche frei, verdeckt Empfehlungen und verlässt Reels im Reels-Tab und aus der Suche. |
| Reddit | Blendet die Listen auf der Startseite, in „Popular“, „All“ und in Subreddits aus. | Verdeckt erkannte Feed-Listen, auch nach einem Wechsel zu „Gefolgt“ oder „Beliebt“. |
| LinkedIn | Blendet den Hauptfeed aus und öffnet eindeutig verlinkte Beiträge in der Einzelansicht. | Verdeckt den Hauptfeed. Einzelbeiträge, Nachrichten und Jobs bleiben zugänglich. |
| TikTok | Kein Filter | Wechselt von „Für dich“ und „Folge ich“ zum eigenen Profil. |

## Erste Schritte

Die [Release-Seite](https://github.com/PaulFreund/Liberate/releases/latest) enthält die signierte Android-APK und die ZIP-Datei der Chromium-Erweiterung.

**Im Browser** entpackst du die ZIP-Datei an einen dauerhaften Ort. Aktiviere in der Erweiterungsverwaltung den Entwicklermodus und lade den entpackten Ordner mit der Datei `manifest.json`. Lade bereits offene Tabs neu. [Anleitung für alle drei Browser](chromium/README.md#installation)

**Unter Android** installierst du die APK, öffnest Liberate und richtest die Bedienungshilfe ein. Die App benötigt Android 13 oder neuer. Für die visuelle Abdeckung ist mindestens Android 14 erforderlich. [Installation, eigener Build und optionale Linkzuordnung](android/README.md#installation)

## Daten und Grenzen

Die Filter arbeiten lokal. Die Erweiterung reagiert auf die unterstützten Websites. Die Android-Bedienungshilfe erkennt Ansichten anhand sichtbarer Bedienelemente und kann in den genannten Apps navigieren. Sie speichert die Zustimmung und Zähler auf dem Gerät. Für die Erkennung von Shorts können beide Varianten mit der Video-ID Metadaten direkt bei YouTube abrufen.

Verdeckte Inhalte können weiterhin geladen werden. Neue Layouts, andere Sprachen oder fehlende Videometadaten können die Erkennung beeinträchtigen. Zum Abschalten deaktivierst du die Erweiterung im Browser oder die Bedienungshilfe unter Android. Optionale Linkzuordnungen kannst du in den Android-App-Einstellungen zurücknehmen.

## Entwicklung

Im Projektverzeichnis prüft `node --test tests/*.test.cjs` die Erweiterung. Im Ordner `android/` führt `./gradlew :app:testDebugUnitTest :app:assembleDebug` die Android-Tests aus und baut die Debug-APK. Unter Windows heißt der Wrapper `gradlew.bat`.

Die Versionsnummern in [`chromium/manifest.json`](chromium/manifest.json) und [`android/app/build.gradle.kts`](android/app/build.gradle.kts) müssen übereinstimmen. Der Android-Build prüft dies im vollständigen Repository. Für ein Android-Update muss auch der `versionCode` steigen.

Teile der Android-Erkennung und Rücknavigation basieren auf [StopScroll](https://github.com/StormberryAS/StopScroll) von Stormberry AS. Die [MIT-Lizenz für diese Teile](android/app/src/main/assets/LICENSE.stopscroll) liegt im Android-Ordner.

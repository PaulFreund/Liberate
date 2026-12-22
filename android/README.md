# Liberate für Android

Liberate filtert ausgewählte Bereiche der nativen Apps von YouTube, Instagram, Reddit, LinkedIn und TikTok. Die fünf Filter gelten gemeinsam. In Liberate gibt es keine Schalter für einzelne Apps.

| App | Filter |
| --- | --- |
| YouTube | Verlässt den erkannten Shorts-Player, deckt erkannte Shorts-Regale ab und kann externe Shorts-Links filtern. Normale Videos bleiben zugänglich. |
| Instagram | Wechselt vom erkannten gemischten Startfeed zu **Gefolgt**, wenn Instagram den Tab oder das Feed-Menü bereitstellt. Deckt sonst den erkannten gemischten Feed ab. In **Suchen und Entdecken** verdeckt Liberate die Empfehlungen unter der Suchleiste. Die Suche und die Trefferliste bleiben bedienbar. Im Reels-Tab und bei Vollbild-Reels aus der Suche führt Liberate zurück. Stories, Reels aus **Gefolgt**, Nachrichten und normale Beiträge bleiben zugänglich. |
| Reddit | Deckt erkannte Feeds unter **Home**, **Gefolgt** (Following), **Beliebt** (Popular) und **All** sowie in Subreddits ab. Die Kategorieauswahl, einzelne Threads, die Suche und Profile bleiben in den erkannten Ansichten zugänglich. |
| LinkedIn | Deckt die erkannten Listen des Hauptfeeds ab. Einzelbeiträge, Nachrichten und Jobs bleiben in den erkannten Ansichten zugänglich. |
| TikTok | Wechselt von den erkannten Startfeeds **Für dich** und **Folge ich** zum eigenen **Profil**. Die Erkennung verwendet die deutschen und englischen Navigationsbeschriftungen der Standard-App. |

Die Bedienungshilfe benötigt Android 13 oder neuer. Die visuelle Abdeckung setzt Android 14 oder neuer voraus. Sie orientiert sich an den sichtbaren Bedienelementen der Ziel-App. App-Updates, Sprache und kontospezifische Layouts können die Erkennung verändern. Die Ziel-App lädt die abgedeckten Inhalte weiterhin. In Instagram und LinkedIn fängt Liberate Wischgesten und Tipps ab, die im verdeckten Feed beginnen. Suchleiste, Stories und Navigation bleiben bedienbar. Am linken Rand des verdeckten Bereichs bleibt eine ein Pixel breite Linie für Berührungen frei. Dadurch kann die Bedienungshilfe die Fläche auch nach dem Einklappen der Leisten weiter erkennen. Die übrigen Abdeckungen sind rein visuell. [Android-API für fenstergebundene Overlays](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#attachAccessibilityOverlayToWindow(int,android.view.SurfaceControl))

## Installation

1. Lade die APK aus dem [aktuellen Release](https://github.com/PaulFreund/Liberate/releases/latest) und installiere sie. Die App-ID lautet `app.paulfreund.liberate`.
2. Öffne Liberate und wähle **Bedienungshilfe einrichten**. Lies den Hinweis und aktiviere die Bedienungshilfe. Falls Android die Einstellung sperrt, findest du die Freigabe im Menü der App-Info. [Android-Hilfe zu eingeschränkten Einstellungen](https://support.google.com/android/answer/12623953?hl=de)
3. Prüfe die Filter und richte bei Bedarf die YouTube- und LinkedIn-Links ein.

**Wechsel von einem selbst signierten Build** – Android setzt für ein Update eine passende Signatur voraus. Hat die installierte App einen anderen Signaturschlüssel, ist eine Neuinstallation nötig. Dabei gehen die lokalen Einstellungen und Zähler verloren.

## Selbst bauen

Du benötigst Android SDK 36 und ein aktuelles JDK. Getestet wurde mit JDK 25. Führe im Ordner `android/` den folgenden Befehl aus. Unter Windows heißt der Wrapper `gradlew.bat`.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Die Debug-APK liegt unter `app/build/outputs/apk/debug/app-debug.apk`. Für eine eigene Veröffentlichung erzeugt `./gradlew :app:assembleRelease` unter `app/build/outputs/apk/release/` eine unsignierte APK. Signiere sie mit deinem eigenen Schlüssel.

## Instagram-Suche und Startseite

Die Instagram-Suche erkennt Liberate an Bedienelementen und der Position der Leisten. Es prüft, ob das Eingabefeld aktiv ist oder einen Platzhalter zeigt. Der Suchbegriff wird dafür weder ausgelesen noch gespeichert. Bei erkannten Ergebnissen, geöffneten Beiträgen oder unklaren Suchansichten lässt Liberate den Bereich frei.

In der klassischen Instagram-Ansicht öffnet **Gefolgt** einen eigenen Bildschirm. Mit **Zurück** kommst du zur Startnavigation und den Stories. Dort deckt Liberate den erkannten gemischten Feed ab, damit du die übrigen Funktionen erreichen kannst. [Instagrams Erklärung zu „Gefolgt“](https://about.fb.com/news/2022/03/two-new-ways-to-control-your-instagram-feed/)

## Instagram-Reels

Der Reels-Button bleibt sichtbar und bedienbar. Öffnet sich der Player im ausgewählten Reels-Tab, löst Liberate **Zurück** aus. Der Player kann dabei kurz sichtbar sein.

Außerhalb des Tabs greift die Regel nur bei Reels aus **Suchen und Entdecken**. Dafür muss der Player `clips_viewer_view_pager` mindestens 80 % der Höhe und 90 % der Breite des App-Fensters einnehmen. Auch wenn der Player die Suchleiste ausblendet, kann Liberate den Wechsel im selben Fenster erkennen. Dafür merkt sich der Dienst vorübergehend die Fensterkennung und eine Ablaufzeit. Er speichert dafür weder Suchbegriffe noch Kontonamen.

Entscheidend ist der Weg zum Reel. Reels aus **Gefolgt** bleiben offen, auch wenn du darin weiterwischst. Liberate prüft keine Abonnements. Wenn die Herkunft unklar ist oder Instagram beim Öffnen das Fenster wechselt, kann ein Reel aus der Suche offen bleiben.

## LinkedIn-Beiträge öffnen

Die Bedienungshilfe lässt erkannte Einzelbeiträge auch dann frei, wenn LinkedIn den Start-Tab weiterhin als ausgewählt meldet. Bei der Rückkehr zur Startseite wird der Feed wieder abgedeckt. Die Erkennung hängt von den Bedienelementen der LinkedIn-App ab.

Einige Links öffnen den Startfeed mit einem hervorgehobenen Beitrag. Die Bedienungshilfe sieht die aufgerufene URL nicht. Für diese Links gibt es eine optionale Zuordnung.

1. Lass die offizielle LinkedIn-App installiert. Öffne in Liberate **YouTube- und LinkedIn-Links zuordnen**.
2. Aktiviere unter **Standardmäßig öffnen** die unterstützten Links für `www.linkedin.com` und `linkedin.com`. Falls Android die Auswahl sperrt, löse zuvor die entsprechende Zuordnung in der App-Info von LinkedIn. Die Einstellung gilt pro Domain und kann dazu führen, dass andere LinkedIn-Links im Browser öffnen. [Android-Hilfe zur Linkzuordnung](https://developer.android.com/training/app-links/verify-applinks)
3. Öffne einen Beitragslink aus einer anderen App. Bei Feed-Links mit einer eindeutigen `highlightedUpdateUrn` oder `updateUrn` für eine Aktivität, einen Share oder einen UGC-Post übergibt Liberate den [Einzelbeitrag](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) an LinkedIn. Die übrigen übernommenen Feed- und Beitragslinks werden unverändert weitergereicht. Die Umsetzung erfolgt lokal.
4. Zum Rückbau entferne beide Domains bei Liberate und aktiviere sie wieder bei LinkedIn.

Links, die LinkedIn intern verarbeitet oder die eine andere App direkt an LinkedIn sendet, umgehen diese Umleitung. Öffnet sich dabei nur der Hauptfeed ohne erkennbare Einzelansicht, bleibt die Abdeckung bestehen.

## Externe YouTube-Links

Diese Einrichtung ist optional. Öffne bei der offiziellen YouTube-App **Standardmäßig öffnen** und schalte **Unterstützte Links öffnen** aus. Wähle dann in Liberate **YouTube- und LinkedIn-Links zuordnen** und aktiviere dort die gewünschten Domains `www.youtube.com`, `youtube.com`, `m.youtube.com` und `youtu.be`. Die Menübezeichnungen können je nach Gerät abweichen. [Android-Dokumentation zur manuellen Linkzuordnung](https://developer.android.com/training/app-links/verify-applinks)

Liberate hält `/shorts/…` direkt an. Für Watch-, Embed- und Kurzlinks nutzt es öffentliche YouTube-Metadaten. Normale und unklare Links werden an die offizielle YouTube-App übergeben. Die Prüfung sendet die Video-ID an YouTube. Die Bedienungshilfe selbst verarbeitet Daten lokal und reagiert auf Android-Ereignisse. Sie speichert Einstellungen, Zustimmung und die Zahl der geschlossenen Player auf dem Gerät.

Zum Rückbau **Bedienungshilfe ausschalten** wählen, die optionalen Linkzuordnungen für Liberate entfernen und **Unterstützte Links öffnen** bei YouTube wieder aktivieren. Liberate lässt sich anschließend wie eine normale App deinstallieren.

## Funktion prüfen

- **YouTube** – Öffne ein Short und danach ein normales Video. Der Shorts-Player sollte sich schließen, das normale Video weiterlaufen.
- **Instagram** – Wechsle zwischen Startseite, „Gefolgt“ und Suche. Prüfe, ob die Suchleiste bedienbar bleibt, Treffer erscheinen und du einen einzelnen Beitrag öffnen kannst.
- **Reddit** – Wechsle mehrfach zwischen „Home“, „Gefolgt“ und „Beliebt“. Scrolle und öffne anschließend die Suche oder einen Thread. Nur die Feed-Liste sollte verdeckt sein.
- **LinkedIn** – Prüfe die Abdeckung beim Scrollen im Hauptfeed und öffne anschließend einen einzelnen Beitrag sowie Jobs.
- **TikTok** – Öffne den Startfeed und prüfe, ob die App zum Profil wechselt.

Die automatisierten Tests prüfen die Erkennungsregeln anhand nachgebildeter Ansichten. Die Original-Apps können je nach Version, Kontoeinstellungen und Sprache andere Bedienelemente verwenden.

## Herkunft

Vielen Dank an Stormberry AS für [StopScroll](https://github.com/StormberryAS/StopScroll). Auf dem Android-Code der Version 0.0.5 basieren die Erkennung der Kurzvideo-Player und die Rücknavigation in Liberate. [Upstream-Release](https://github.com/StormberryAS/StopScroll/releases/tag/android-v0.0.5) · [MIT-Lizenz](app/src/main/assets/LICENSE.stopscroll)

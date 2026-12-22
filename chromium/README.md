<img src="icons/liberate-128.png" width="72" alt="Liberate">

# Liberate für Chromium

Die Erweiterung verwendet Manifest V3 und läuft in Google Chrome, Microsoft Edge und Brave auf dem Desktop. Der Ordner enthält die direkt ladbare Erweiterung.

## Installation

1. Lade die Chromium-ZIP aus dem [aktuellen Release](https://github.com/PaulFreund/Liberate/releases/latest) und entpacke sie in einen dauerhaften Ordner. Alternativ kannst du direkt den Ordner `chromium/` aus dem Quellcode verwenden.
2. Öffne die Erweiterungsverwaltung deines Browsers über die Adressleiste.

   | Browser | Adresse |
   | --- | --- |
   | [Google Chrome](https://developer.chrome.com/docs/extensions/get-started/tutorial/hello-world) | `chrome://extensions` |
   | [Microsoft Edge](https://learn.microsoft.com/en-us/microsoft-edge/extensions/getting-started/extension-sideloading) | `edge://extensions` |
   | [Brave](https://support.brave.com/hc/en-us/articles/360017909112-How-can-I-add-extensions-to-Brave) | `brave://extensions` |

3. Aktiviere den **Entwicklermodus** und wähle **Entpackte Erweiterung laden**. Wähle den Ordner, in dem die Datei `manifest.json` liegt.
4. Lade bereits offene Tabs der unterstützten Websites neu. Alle Filter greifen automatisch.

**Update einer entpackten Installation** – Ersetze den Inhalt des bislang geladenen Ordners. Klicke bei Liberate in der Erweiterungsverwaltung auf **Neu laden**. So bleibt der bisherige Pfad erhalten und du vermeidest eine zweite Installation.

## Filter

- **Reddit.** Blendet die Listen auf Home, Popular, All und den Start- und Sortieransichten von Subreddits aus. Suche und einzelne Threads bleiben zugänglich.
- **LinkedIn.** Blendet die Hauptfeeds auf `/feed/`, „Für dich“ und „Netzwerk“ aus. Einzelne Beiträge, Nachrichten und Jobs bleiben zugänglich. Enthält der Feed-Link eine eindeutige Beitragskennung in `highlightedUpdateUrn` oder `updateUrn`, öffnet Liberate den Beitrag unter `/feed/update/…/`. Verweise auf Kommentare bleiben erhalten. Bei einer ungültigen oder mehrdeutigen Kennung bleibt der Feed gesperrt.
- **Instagram.** Öffnet bei Home den nativen Feed „Gefolgt“. Der Reels-Tab wird in der Navigation ausgeblendet. Die Einstiegsseite `/reels/` führt zu „Gefolgt“. Beitragsbilder bleiben sichtbar und Links zu einzelnen Beiträgen, Nachrichten, Profilen und Reels öffnen ihr Ziel.
- **YouTube.** Blendet Shorts-Karten und -Regale aus und sperrt `/shorts` und `/shorts/…`. Bei regulären Watch-Links prüft die Erweiterung das Shorts-Merkmal `isShortsExperienceEligible` in den Embed-Metadaten der Video-ID. Eingebettete Player werden anhand ihrer mitgelieferten Metadaten geprüft. Fehlt das Merkmal oder schlägt die Prüfung fehl, kann derselbe Clip über einen regulären Watch-Link abspielen.

Die Erweiterung braucht keinen Hintergrunddienst und verwendet kein Polling. CSS blendet die Feed-Elemente aus. Navigation und Linkumleitungen greifen nur auf den betroffenen Websites. Der einzige zusätzliche Webabruf ist die Watch-Prüfung bei YouTube. Die Anfrage geht ohne Cookies an YouTube und wird pro Video-ID und Dokument zwischengespeichert. [Chromium-Dokumentation zu URL-Regeln](https://developer.chrome.com/docs/extensions/reference/api/declarativeNetRequest/)

## Prüfen und deaktivieren

Öffne auf Reddit die Startseite und danach einen Thread. Auf LinkedIn kannst du zwischen Hauptfeed und einem einzelnen Beitrag wechseln. Die Listen sollten verschwinden, die einzelnen Inhalte sichtbar bleiben. Instagram sollte auf der Startseite zu „Gefolgt“ wechseln. Bei YouTube sollte ein direkter Shorts-Link blockiert sein und ein normales Video abspielen.

Zum Deaktivieren schaltest du Liberate in der Erweiterungsverwaltung aus oder entfernst die Erweiterung. Lade danach die offenen Tabs neu.

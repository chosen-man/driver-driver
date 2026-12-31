# Driver Driver für Android

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · **Deutsch** · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Finde Grafiktreiber für deinen Emulator, folge den Entwicklern auf GitHub und merke dir, welche Version bei welchem Spiel funktioniert hat. Mit einem passenden Emulator kannst du die App auf dem Smartphone, Tablet, Handheld oder Android TV nutzen.

**[Aktuelle APK herunterladen](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> Mit der APK installierst du Driver Driver. Die ZIP- oder ADPKG-Datei wählst du im Emulator aus.

## Brauche ich einen anderen Treiber?

Wenn das Spiel flüssig läuft und die Grafik stimmt, bleib beim Systemtreiber. Fehlen Texturen oder stürzt das Spiel ab, kann ein anderer Treiber helfen. Prüfe zuerst, ob dein Emulator eigene Treiber laden kann. Turnip unterstützt bestimmte Adreno-GPUs von Qualcomm. Verwende auf einer Mali-GPU keine Adreno-Pakete.

## Ein Spiel testen

1. Installiere die **.apk** unter **Assets** auf GitHub. Für die App brauchst du mindestens Android 8, für manche Treiber eine neuere Version. Root-Zugriff und ein GitHub-Konto sind dafür nicht nötig.
2. Tippe auf die Weltkugel und wähle deine Sprache. Mit <strong>Einfach</strong> wirst du Schritt für Schritt begleitet. Mit <strong>Erweitert</strong> kannst du Versionen vergleichen und Entwicklern folgen. Die Sprache lässt sich unter <strong>Einstellungen → Darstellung → Sprache</strong> ändern.

<img src="images/de-mode.png" alt="Moduswahl auf einem Smartphone" width="210">

Öffne in der Einführung zum Modus <strong>Erweitert</strong> den Bereich <strong>Entwickler</strong>. Wähle aus, wem du folgen möchtest, und tippe auf <strong>Fertig</strong>.

3. Wähle einen Ordner, den dein Emulator öffnen kann. Ab Android 10 sortiert die App die Dateien unter <strong>Downloads → Driver Driver</strong> nach Entwicklern. Über die Ordnerauswahl kannst du auch einen Ordner in „Dokumente“ anlegen, sofern verfügbar.
4. Vergleiche deine GPU mit den Angaben des Entwicklers. Bleib im Zweifel beim Systemtreiber. Passt der Treiber, lade eine ZIP- oder ADPKG-Datei herunter und lass sie unverändert.

<img src="images/de-home.png" alt="Nach GPU gefilterte Treiber auf einem Handheld" width="710">

## Einen Treiber testen und bei Bedarf zurückwechseln

Tippe nach dem Download auf <strong>Anleitung anzeigen</strong>. Im erweiterten Modus öffnest du <strong>Meine Treiber → Installation</strong>. Notiere den bisherigen Treiber. Suche in den Grafikeinstellungen des Spiels im Emulator nach **GPU-Treiber** oder **Driver manager**. Importiere die Datei und wähle sie aus. Starte das Spiel neu und teste dieselbe Szene.

Fehlt die Treiberauswahl für das Spiel, sieh in den allgemeinen Grafikeinstellungen des Emulators nach. Änderungen dort können sich auf andere Spiele auswirken.

<img src="images/de-install.png" alt="Vor dem Öffnen des Emulators Ordner und Dateinamen prüfen" width="710">

Läuft es schlechter, schließe das Spiel, wähle **System**, **Standard** oder den letzten funktionierenden Treiber und starte es erneut. Der Systemtreiber von Android bleibt unverändert.

<img src="images/de-recover.png" alt="Zum letzten funktionierenden Treiber wechseln" width="710">

## Einem Entwickler folgen

Schließe in <strong>Erweitert</strong> die Anleitung ab oder tippe auf <strong>Überspringen</strong>. Öffne <strong>Treiber → Entwickler → Hinzufügen</strong> und tippe auf <strong>Weiter</strong>, falls der Hinweis erscheint. Füge den Link zum öffentlichen GitHub-Repository oder `Name/Repository` ein und tippe auf <strong>Quelle hinzufügen</strong>. Die Treiber findest du unter **Releases**. Lass die automatisch erstellten Quellcodearchive aus.

## [Eden Autopilot (Beta)](../eden-preview.md)

<strong>Erweitert → Spiele → Eden Autopilot (Beta)</strong>

Diese optionale Funktion setzt Android 11 oder neuer und die Standardversion von Eden 0.2.1 für Android voraus. Mit deiner Zustimmung prüft und kopiert Driver Driver die ZIP-Datei. Den Treiber für jedes Spiel wählst du in Eden aus. Bei Problemen kannst du auf das Käfersymbol tippen.

<img src="images/de-autopilot.png" alt="Eden Autopilot (Beta) · Autopilot testen · Jetzt nicht · Problem melden" width="710">

**[Problem melden](https://github.com/chosen-man/driver-driver/issues/new)** · Nenne GPU, Android-Version, Emulator, Spiel und Dateinamen. Lass Anmeldecodes, persönliche Daten und private Dateien weg.

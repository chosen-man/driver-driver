# Driver Driver für Android

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · **Deutsch** · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Finde Grafiktreiber für deinen Emulator, folge den Entwicklern auf GitHub und merke dir, welche Version bei welchem Spiel funktioniert hat.

**[Aktuelle APK herunterladen](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> Die Menüs in Version 0.9.3 sind auf Englisch. Mit der APK installierst du Driver Driver. Die ZIP- oder ADPKG-Datei wählst du im Emulator aus.

## Brauche ich einen anderen Treiber?

Wenn das Spiel flüssig läuft und die Grafik stimmt, bleib beim Systemtreiber. Fehlen Texturen oder stürzt das Spiel ab, kann ein anderer Treiber helfen. Prüfe zuerst, ob dein Emulator eigene Treiber laden kann. Turnip unterstützt bestimmte Adreno-GPUs von Qualcomm. Verwende auf einer Mali-GPU keine Adreno-Pakete.

## Ein Spiel testen

1. Installiere die **.apk** unter **Assets** auf GitHub. Für die App brauchst du mindestens Android 8, für manche Treiber eine neuere Version. Root-Zugriff und ein GitHub-Konto sind dafür nicht nötig.
2. Wähle **Simple** für deinen ersten Treiber oder **Advanced**, um Versionen zu vergleichen. Die Anleitung führt dich direkt durch die App. Mit **Skip** kannst du sie jederzeit beenden.

<img src="../screenshots/guide/modes.png" alt="Simple oder Advanced wählen" width="640">

3. Tippe auf **Choose a folder**. Erstelle in der Android-Dateiauswahl unter Dokumente einen Ordner namens **Drivers**. Öffne ihn und bestätige mit **Diesen Ordner verwenden** und **Zulassen**.
4. Vergleiche deine GPU mit den Angaben des Entwicklers. Bleib im Zweifel beim Systemtreiber. Passt der Treiber, lade eine ZIP- oder ADPKG-Datei herunter und lass sie unverändert.

<img src="../screenshots/guide/simple-start.png" alt="Ordner für die Treiber auswählen" width="640">

## Einen Treiber testen und bei Bedarf zurückwechseln

Tippe nach dem Download auf **Show install steps**. Im erweiterten Modus öffnest du **My drivers → Install guide**. Notiere den bisherigen Treiber. Suche in den Grafikeinstellungen des Spiels im Emulator nach **GPU-Treiber** oder **Driver manager**. Importiere die Datei und wähle sie aus. Starte das Spiel neu und teste dieselbe Szene.

<img src="../screenshots/guide/install.png" alt="Vor dem Öffnen des Emulators Ordner und Dateinamen prüfen" width="640">

Läuft es schlechter, schließe das Spiel, wähle **System**, **Standard** oder den letzten funktionierenden Treiber und starte es erneut. Der Systemtreiber von Android bleibt unverändert.

<img src="../screenshots/guide/switch-back.png" alt="Zum letzten funktionierenden Treiber wechseln" width="640">

## Einem Entwickler folgen

Schließe in **Advanced** die Anleitung ab oder tippe auf **Skip**. Öffne **Drivers → Creators → Add own** und tippe auf **Continue**, falls der Hinweis erscheint. Füge den Link zum öffentlichen GitHub-Repository oder `Name/Repository` ein und tippe auf **Add source**. Die Treiber findest du unter **Releases**. Lass die automatisch erstellten Quellcodearchive aus.

**[Problem melden](https://github.com/chosen-man/driver-driver/issues/new)** · Nenne GPU, Android-Version, Emulator, Spiel und Dateinamen. Lass Anmeldecodes, persönliche Daten und private Dateien weg.

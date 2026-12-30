# DuraCalc

A time calculator for Android: no ads, no permissions, no internet access.
*Zeitrechner für Android: ohne Werbung, ohne Berechtigungen, ohne Internetzugriff. [Deutsch weiter unten](#deutsch)*

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="24%" alt="Calculation written line by line">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="24%" alt="End of work">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="24%" alt="Chart of a working day">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="24%" alt="Overview of the week">
</p>

## Features

- **Time calculator:** combine now, dates and durations, for example `Now + 14 h 35 min`, `Date − Now` or `2 • (3 h + 30 min)`. The calculation is written line by line, and every line can be changed. Shows the days used for every month and points out clock changes.
- **Work time:** end of work or time worked, with automatic and manual breaks, time frames, daily or weekly targets, a daily limit, an optional weekly total and saved profiles.

Only profiles, settings and, if turned on, the times of the current week are stored, on the device only. Warnings refer to German working time law and are not legal advice. Requires Android 10 or later. Finished versions are available under [Releases](../../releases). [Obtainium](https://github.com/ImranR98/Obtainium) keeps the app up to date automatically: just add the address of this page there.

## Build

JDK 17 and the Android SDK are required:

    ./gradlew testDebugUnitTest assembleDebug

Every push to `main` builds a test version (see Actions). A tag that matches the version of the app, such as `v0.1.0`, creates a signed release. This needs two repository secrets: `KEYSTORE_BASE64` (keystore with the key alias `duracalc`, base64 encoded) and `KEYSTORE_PASSWORD`.

The calculation rules are in `app/src/main/java/.../core`, independent of Android, with tests in `app/src/test`.

## Contribute

Found a bug or have an idea? [Open an issue](../../issues/new/choose), in English or German. If you want to change the code, please read [CONTRIBUTING.md](CONTRIBUTING.md) first.

## How it was made

Idea, requirements and testing by ps-elektroniK. Most of the code was written by Claude, an AI by Anthropic.

## License

[GPL-3.0](LICENSE)

## Deutsch

<p>
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/1.png" width="24%" alt="Rechnung Zeile für Zeile">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/2.png" width="24%" alt="Feierabend">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/3.png" width="24%" alt="Diagramm eines Arbeitstags">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/4.png" width="24%" alt="Übersicht der Woche">
</p>

- **Zeitrechner:** Jetzt, Daten und Dauern verrechnen, z. B. `Jetzt + 14 h 35 min`, `Datum − Jetzt` oder `2 • (3 h + 30 min)`. Die Rechnung steht Zeile für Zeile untereinander, jede Zeile lässt sich ändern. Zeigt die verrechneten Tage je Monat und weist auf die Zeitumstellung hin.
- **Arbeitszeit:** Feierabend oder geleistete Arbeitszeit, mit automatischen und manuellen Pausen, Rahmen- und Kernzeit, Tages- oder Wochensoll, täglicher Höchstzeit, Wochenberechnung auf Wunsch und speicherbaren Profilen.

Gespeichert werden nur Profile, Einstellungen und, falls eingeschaltet, die Zeiten der laufenden Woche, ausschließlich auf dem Gerät. Die Warnungen beziehen sich auf deutsches Arbeitszeitrecht und sind keine Rechtsberatung.

Fehler gefunden oder eine Idee? [Hier melden](../../issues/new/choose), gern auf Deutsch.

Benötigt Android 10 oder neuer. Fertige Versionen liegen unter [Releases](../../releases). Updates bekommst du automatisch mit [Obtainium](https://github.com/ImranR98/Obtainium): dort die Adresse dieser Seite hinzufügen.

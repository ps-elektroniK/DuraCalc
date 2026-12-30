# DuraCalc

A time calculator for Android: no ads, no permissions, no internet access.
*Zeitrechner für Android: ohne Werbung, ohne Berechtigungen, ohne Internetzugriff. [Deutsch weiter unten](#deutsch)*

## Features

- **Time calculator:** combine now, dates and durations, for example `Now + 14 h 35 min`, `Date − Now` or `2 • (3 h + 30 min)`. The calculation is written line by line, and every line can be changed. Shows the days used for every month and points out clock changes.
- **Work time:** end of work or time worked, with automatic and manual breaks, time frames, daily or weekly targets, a daily limit, an optional weekly total and saved profiles.

Only profiles, settings and, if turned on, the times of the current week are stored, on the device only. Warnings refer to German working time law and are not legal advice. Requires Android 10 or later. Finished versions are available under [Releases](../../releases).

## Build

JDK 17 and the Android SDK are required:

    ./gradlew testDebugUnitTest assembleDebug

Every push to `main` builds a test version (see Actions). A tag such as `v0.0.5` creates a signed release. This needs two repository secrets: `KEYSTORE_BASE64` (keystore with the key alias `duracalc`, base64 encoded) and `KEYSTORE_PASSWORD`.

The calculation rules are in `app/src/main/java/.../core`, independent of Android, with tests in `app/src/test`.

## How it was made

Idea, requirements and testing by ps-elektroniK. Most of the code was written by Claude, an AI by Anthropic.

## License

[GPL-3.0](LICENSE)

## Deutsch

- **Zeitrechner:** Jetzt, Daten und Dauern verrechnen, z. B. `Jetzt + 14 h 35 min`, `Datum − Jetzt` oder `2 • (3 h + 30 min)`. Die Rechnung steht Zeile für Zeile untereinander, jede Zeile lässt sich ändern. Zeigt die verrechneten Tage je Monat und weist auf die Zeitumstellung hin.
- **Arbeitszeit:** Feierabend oder geleistete Arbeitszeit, mit automatischen und manuellen Pausen, Rahmen- und Kernzeit, Tages- oder Wochensoll, täglicher Höchstzeit, Wochenberechnung auf Wunsch und speicherbaren Profilen.

Gespeichert werden nur Profile, Einstellungen und, falls eingeschaltet, die Zeiten der laufenden Woche, ausschließlich auf dem Gerät. Die Warnungen beziehen sich auf deutsches Arbeitszeitrecht und sind keine Rechtsberatung.

Benötigt Android 10 oder neuer. Fertige Versionen liegen unter [Releases](../../releases).

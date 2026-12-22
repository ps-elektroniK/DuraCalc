# DuraCalc

A time calculator for Android: no ads, no permissions, no internet access.
*Zeitrechner für Android: ohne Werbung, ohne Berechtigungen, ohne Internetzugriff. [Deutsch weiter unten](#deutsch)*

## Features

- **Moment:** start plus or minus a duration gives time and date.
- **Work time:** end of work or time worked, with automatic and manual breaks, time frames, daily or weekly targets and saved profiles.
- **Countdown:** distance between two moments.
- **Sum:** add and subtract times, also as decimal hours.

Only profiles and settings are stored, on the device only. Warnings refer to German working time law and are not legal advice. Requires Android 10 or later. Finished versions are available under [Releases](../../releases).

## Build

JDK 17 and the Android SDK are required:

    ./gradlew testDebugUnitTest assembleDebug

Every push to `main` builds a test version (see Actions). A tag such as `v1.0.0` creates a signed release. This needs two repository secrets: `KEYSTORE_BASE64` (keystore with the key alias `duracalc`, base64 encoded) and `KEYSTORE_PASSWORD`.

The calculation rules are in `app/src/main/java/.../core`, independent of Android, with tests in `app/src/test`.

## License

[GPL-3.0](LICENSE)

## Deutsch

- **Zeitpunkt:** Start plus oder minus Dauer ergibt Uhrzeit und Datum.
- **Arbeitszeit:** Feierabend oder geleistete Arbeitszeit, mit automatischen und manuellen Pausen, Rahmen- und Kernzeit, Tages- oder Wochensoll und speicherbaren Profilen.
- **Countdown:** Abstand zwischen zwei Zeitpunkten in Tagen, Wochen, Monaten und Jahren.
- **Summe:** Zeiten addieren und abziehen, auch als Dezimalstunden.

Gespeichert werden nur Profile und Einstellungen, ausschließlich auf dem Gerät. Die Warnungen beziehen sich auf deutsches Arbeitszeitrecht und sind keine Rechtsberatung.

Benötigt Android 10 oder neuer. Fertige Versionen liegen unter [Releases](../../releases).

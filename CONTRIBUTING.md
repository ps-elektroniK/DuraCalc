# Contributing to DuraCalc

Thank you for your interest! Issues and pull requests are welcome in English or German.
*Fehler und Vorschläge gern auch auf Deutsch.*

## Before you start

- **Bugs:** open an issue with the input, the result and the result you expected.
- **New features:** please open an issue first, so we can agree on it before you spend time on code. DuraCalc is meant to stay small.

## What DuraCalc will not have

- ads, tracking or accounts
- permissions, including internet access (every build checks this)
- statistics or a history of working times

## Build and test

JDK 17 and the Android SDK are required:

    ./gradlew testDebugUnitTest assembleDebug

The test version is installed next to the released app.

## Code

- The calculation rules are in `app/src/main/java/.../core`. They do not depend on Android. Every change there needs a test in `app/src/test`.
- The interface is in `ui` and uses Jetpack Compose (foundation only, no Material).
- Every text exists twice: English in `res/values`, German in `res/values-de`. If you only speak one of them, say so in the pull request.
- Please do not add libraries without asking first.

## Pull requests

One topic per pull request, with a short description of what changes for the user. By contributing, you agree that your work is published under the [GPL-3.0](LICENSE).

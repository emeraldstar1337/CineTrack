# Contributing to CineTrack

Contributions, bug reports, and translations are welcome.

## Development setup

1. Install JDK 17 and Android SDK Platform 37 (`compileSdk = 37`).
2. Clone the repository and open it in Android Studio or build from the command line using `./gradlew`.
3. Run the unit test suite before submitting changes:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

## Project conventions

- Keep all user data local-first and avoid adding proprietary tracking, analytics, or Google Play Services dependencies.
- Never commit API keys, personal tokens, or personal sync IDs.
- Put all user-facing strings in both `app/src/main/res/values/strings.xml` (English) and `app/src/main/res/values-ru/strings.xml` (Russian).
- Write unit tests for domain logic, Room/repository mutations, serialization, and ViewModel state transitions.
- Follow Material 3 Expressive color role pairs (`surface`, `surfaceContainer`, `primary`/`onPrimary`, `outlineVariant`) instead of hardcoded UI hex colors.

## Pull requests

Keep pull requests focused on one feature or fix, include clear reproduction steps for bug fixes, and verify that GitHub Actions CI passes.

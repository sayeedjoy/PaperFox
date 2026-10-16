# Contributing to PaperFox

Thank you for helping improve PaperFox. Contributions should preserve its privacy-first design, safe WebView behavior, and straightforward reading experience.

## Before you start

- Use the issue tracker to report bugs or propose substantial features before implementation.
- Search existing issues and pull requests to avoid duplicate work.
- Read the [product requirements document](docs/Newspaper_Reader_Android_PRD.md), especially its security, privacy, and publisher-integrity requirements.
- Keep pull requests focused on one change.

## Development environment

Android Studio is required for normal PaperFox development. Install:

- The latest stable Android Studio version that supports Android Gradle Plugin 9.4.1
- Android SDK 37
- JDK 17 (Android Studio's bundled JDK may be used when compatible)
- An Android emulator or physical device running Android 8.0/API 26 or later

Clone the repository, open its root directory in Android Studio, and wait for Gradle sync to finish. The checked-in Gradle wrapper downloads Gradle 9.6 automatically.

Create `local.properties` through Android Studio or point it to your SDK manually:

```properties
sdk.dir=/path/to/Android/Sdk
```

Do not commit `local.properties`; it contains machine-specific configuration.

## Build and test

Run the unit tests and create a debug APK before submitting a change:

```bash
./gradlew testDebugUnitTest assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

For UI or platform integration changes, also run the instrumentation suite on a connected device or emulator:

```bash
./gradlew connectedDebugAndroidTest
```

Manually exercise the affected flow on the oldest practical supported API and a current Android version. WebView and filtering changes should be checked with filtering both enabled and disabled.

## Code guidelines

- Follow the existing Kotlin style and package boundaries.
- Prefer small Compose components and immutable UI state.
- Keep network, database, and parsing work off the main thread.
- Add tests for parsers, policies, migrations, and other behavior that can be verified without Android UI.
- Do not weaken HTTPS enforcement, URL scheme restrictions, WebView permission handling, or local-data protections.
- Add dependencies only when their value justifies their runtime size, maintenance, security, and licensing cost.
- Keep user-facing text in Android string resources and update both English and Bangla translations when possible.

## Updating the publisher catalog

Catalog entries live in [`app/src/main/assets/catalog/newspapers.json`](app/src/main/assets/catalog/newspapers.json). For every added or changed source:

1. Verify the publisher's official HTTPS homepage and all listed domains.
2. Use a stable, unique lowercase ID.
3. Confirm language, country, and category metadata.
4. Add a feed only when it is publicly provided and its terms permit this use.
5. Do not add publisher logos or republish article text without the necessary rights.
6. Run the catalog parser tests.

Publisher sites change frequently. Mention how the URL and feed were verified in the pull request.

## Commit and pull request guidelines

Write concise, imperative commit subjects—for example, `Fix bookmark title validation`. A pull request should include:

- A clear summary and reason for the change
- The related issue, when one exists
- Tests run and their results
- Screenshots or a short recording for visible UI changes
- Devices/API levels used for manual verification
- Publisher compatibility, privacy, security, or migration considerations

Keep generated build output, IDE-local files, credentials, personal browsing data, and unrelated formatting changes out of commits.

By contributing, you agree that your contribution is licensed under the repository's [Apache License 2.0](LICENSE).

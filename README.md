# PaperFox

[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Gradle](https://img.shields.io/badge/Gradle-9.6-02303A?logo=gradle&logoColor=white)](https://gradle.org/)
[![License](https://img.shields.io/badge/License-Apache%202.0-D22128?logo=apache&logoColor=white)](LICENSE)

PaperFox is a privacy-focused Android newspaper reader for browsing publisher websites in one calm, native interface. It ships with a curated catalog of Bangla and English publications, opens articles in a hardened in-app reader, and keeps personal data such as favorites and bookmarks on the device.

The app is built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, Hilt, and Android WebView. It supports Android 8.0 (API 26) and later.

## Why PaperFox?

- **One newspaper directory:** Search and filter 30 bundled publications by language and country.
- **Latest headlines:** Read headlines from publisher-provided RSS and Atom feeds without republishing full articles.
- **Focused reading:** Use the in-app WebView or extract supported articles into a cleaner read mode.
- **Fewer ads and trackers:** Block known third-party hosts with bundled filter lists, globally or per site.
- **Safer navigation:** Upgrade HTTP links to HTTPS and block unsafe top-level schemes such as `file:`, `data:`, and `javascript:`.
- **Local-first preferences:** Store favorites, bookmarks, filter exceptions, and settings locally; no account is required.
- **Useful controls:** Reorder favorites, edit bookmarks, clear browsing data, and optionally configure Android Private DNS.
- **Adaptive and localized UI:** Use phone or expanded layouts, light/dark/dynamic themes, and English or Bangla.

PaperFox opens each publisher's own website. It does not bypass subscriptions or paywalls, and content filtering cannot remove every ad without risking article content.

## Getting started

### Requirements

- **Android Studio is required for development**, with Android SDK 37 installed
- JDK 17
- An emulator or device running Android 8.0 (API 26) or newer
- Internet access for Gradle dependencies and publisher websites

The repository includes Gradle 9.6 through the Gradle wrapper, so a separate Gradle installation is not needed.

### Build and run

1. Clone the repository and open its root directory in Android Studio.
2. Allow Android Studio to sync the Gradle project.
3. Select the `app` run configuration and an API 26+ device.
4. Run the app.

To build from a terminal on macOS or Linux:

```bash
./gradlew assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. To build and install it on a connected device in one step, run `./gradlew installDebug` (or `.\gradlew.bat installDebug` on Windows).

### Use the app

1. Choose a language and default region during onboarding, or skip onboarding.
2. Find a publisher in **Explore** and tap it to open the secure reader.
3. Use the heart to save a publisher, or the bookmark action to save the current page.
4. Open **Latest** for cached feed headlines from supported publishers.
5. Use the reader's shield control if filtering breaks a site. Site exceptions can be reviewed under **Settings**.

## Development

### Run tests

Run the local unit tests:

```bash
./gradlew testDebugUnitTest
```

With an emulator or device connected, run the instrumentation tests:

```bash
./gradlew connectedDebugAndroidTest
```

On Windows, replace `./gradlew` with `.\gradlew.bat`.

The unit suite covers catalog and feed parsing, favicon discovery, request filtering, and URL navigation policy.

### Project structure

```text
app/src/main/
├── assets/                 # Publisher catalog, filter lists, Readability.js, licenses
├── java/com/debugly/paperfox/
│   ├── data/               # Catalog, Room database, repositories, favicon cache
│   ├── filtering/          # Host-rule parsing and request decisions
│   ├── latest/             # RSS/Atom fetching, parsing, and caching
│   ├── reader/             # WebView reader, navigation policy, and cleanup
│   ├── readmode/           # Article extraction and focused reading UI
│   └── ui/                 # Compose screens, navigation, components, and theme
└── res/                    # English and Bangla strings, theme, icons, and fonts
```

The application is intentionally kept in one Gradle module, with package boundaries separating features and infrastructure. See the [product requirements document](docs/Newspaper_Reader_Android_PRD.md) for product decisions, security constraints, and the broader acceptance plan.

## Contributing

Contributions are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) for the Android Studio setup, development workflow, testing requirements, catalog rules, and pull request checklist.

## Help and documentation

- Read the [product requirements document](docs/Newspaper_Reader_Android_PRD.md) for architecture, privacy, security, and testing context.
- Review the in-app **Privacy** and **Open-source licenses** screens for runtime behavior and bundled third-party notices.
- For bugs or feature requests, use the issue tracker for the repository hosting this project. Include the Android version, device or emulator, reproduction steps, and relevant logs with private browsing data removed.

## Maintainers

PaperFox is currently maintained by **Sayeed Joy**, the primary author in the repository history.

New contributors should use pull requests so changes can be reviewed and tested before merging.

## License

PaperFox is licensed under the [Apache License 2.0](LICENSE).

Bundled third-party assets retain their own terms; notices are stored alongside the relevant files under [`app/src/main/assets`](app/src/main/assets).

# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

PaperFox is a privacy-focused Android newspaper reader. It has a catalog of newspaper sites, and it opens publisher pages in a hardened WebView that blocks third-party ad and tracker requests. It also has a "Latest" headline feed built from publishers' public RSS/Atom feeds, and a Read mode (Readability-based). The product spec is [docs/Newspaper_Reader_Android_PRD.md](docs/Newspaper_Reader_Android_PRD.md); its working title there is "PressFlow". Code comments cite it as `PRD §N` / `FR-NN`, so look up those references when changing behavior.

It is a single `:app` module (`com.debugly.paperfox`) built with Kotlin 2.2, Compose with Material 3 Expressive (material3 `1.5.0-beta01`), Navigation 3, Hilt, Room, Preferences DataStore, Coil 3 and OkHttp. minSdk is 26 and compile/target SDK is 37. Dependency versions live in [gradle/libs.versions.toml](gradle/libs.versions.toml). Coil is pinned at 3.4.0 because 3.5+ needs the Kotlin 2.4 stdlib.

## Commands

Run these from the repo root (use `./gradlew` from Git Bash, `.\gradlew` from PowerShell):

```sh
./gradlew assembleDebug                 # build debug APK
./gradlew installDebug                  # install on connected device/emulator
./gradlew testDebugUnitTest             # JVM unit tests
./gradlew testDebugUnitTest --tests "com.debugly.paperfox.filtering.FilterEngineTest"
./gradlew testDebugUnitTest --tests "com.debugly.paperfox.filtering.FilterEngineTest.parses*"
./gradlew connectedDebugAndroidTest     # instrumented tests (device required)
./gradlew lintDebug
```

Some unit tests read real assets by relative path, for example `File("src/main/assets/catalog/newspapers.json")` and the filter lists. These tests check that the shipped catalog and blocklists parse and stay valid, so editing those assets can break them.

## Architecture

### Layers

- `domain/model`: plain models such as `NewspaperSource`, `FeedItem`, `Bookmark` and `SiteException`.
- `data/`:
  - `catalog/CatalogParser` validates the bundled `assets/catalog/newspapers.json`. Invalid entries are dropped, not guessed at. Homepages and feeds must be HTTPS, and the homepage host must be in `domains`.
  - `db/Database.kt` holds every Room entity and DAO in one file. Schema export is off, so a schema change needs a hand-written `Migration` added in `AppModule`.
  - `repository/` wraps the DAOs and DataStore (`SettingsRepository`).
- `di/AppModule`: provides the singletons, plus an `@ApplicationScope` `CoroutineScope` for eager, process-lifetime state.
- UI:
  - `ui/` holds the tab screens (Explore, Favorites, Settings), onboarding, the theme and shared Expressive components. Most of their ViewModels are in `ui/ViewModels.kt`.
  - Feature packages `reader/`, `readmode/` and `latest/` keep their screen, ViewModel and logic together.

### Navigation

Navigation 3 uses `NavDisplay` in `ui/navigation/PaperFoxNavigation.kt`, and the routes are `@Serializable` `NavKey`s in `Routes.kt`. `HomeRoute` hosts the tab shell, which shows a bottom `ShortNavigationBar` or a `WideNavigationRail` when the window is expanded. `ReaderRoute(url, sourceId)` is a separate back-stack entry. `ReaderViewModel` is created with Hilt assisted injection through `hiltViewModel<ReaderViewModel, ReaderViewModel.Factory>(creationCallback = { it.create(route) })`.

### Content filtering

These pieces span several files:

- `filtering/FilterEngine.kt` is pure and unit-tested. `HostRuleSet` deliberately supports only host rules: plain hostnames, hosts-file lines and `||host^`. Cosmetic and complex Adblock Plus syntax is ignored. A rule also matches subdomains. `FilterEngine.decide` blocks only third-party subresources, never the main frame, and never when filtering is off globally or for that site.
- "Site" means the registrable domain (eTLD+1) from `Domains.registrableDomain`, which uses OkHttp's Public Suffix List. OkHttp is a dependency mainly for that; WebView traffic does not go through OkHttp.
- `filtering/ContentFilter.kt`:
  - `RuleSetRepository` loads the bundled lists `assets/filters/default_blocklist.txt` and the GPL-3.0 `adguard_mobile_adservers.txt` once, off the main thread.
  - `ContentFilter` combines the settings and the per-site exceptions into an immutable `FilterPolicy` `StateFlow`. Everything it reads must stay immutable and thread-safe, because `shouldInterceptRequest` runs on WebView network threads.
  - Service-worker fetches are intercepted too. `PaperFoxApp.onCreate` installs this, and those fetches are judged against `activeTopLevelHost`, a documented approximation.
- `reader/ReaderWebViewClient.kt` calls the filter. It also restricts navigation through `UrlPolicy`: HTTP is upgraded to HTTPS, `mailto:`/`tel:`/`sms:` open externally only on a user gesture, `intent:` URLs follow only an HTTPS `browser_fallback_url`, and every other scheme is blocked. It cancels on TLS errors and denies all page permissions.

### Reader

`ReaderScreen` owns the `WebView`. The WebView is `remember`ed per `webViewGeneration`, which increments to recreate it after a renderer crash, and it is destroyed in `onDispose`. `MainActivity` handles configuration changes itself (see the manifest) so the WebView history survives rotation. `ReaderViewModel` implements `ReaderWebListener`. All of its callbacks run on the main thread except `onRequestBlocked`.

Security invariants in `applyReaderDefaults` (keep these):

- never `addJavascriptInterface`
- no file or content access
- `MIXED_CONTENT_NEVER_ALLOW`
- Safe Browsing on
- no multiple windows

### Read mode

`readmode/ReadModeScript` combines `assets/readability/Readability.js` (Mozilla, Apache-2.0) with `extract.js`, wraps them in an IIFE and runs the result through `evaluateJavascript` on the page already loaded. The result comes back JSON-encoded twice, so it is decoded twice. Extracted articles are held in memory only. The app never stores article text: the `feed_item` table caches headline metadata only.

### Latest feed

`latest/FeedRepository` fetches the `feedUrl` of catalog sources for a region in parallel (behind a semaphore), with a minimum refresh interval. It parses results with `FeedParser` and caches them in Room with per-source trimming and age-based cleanup.

## Working on a feature or change

### Workflow

1. **Find the spec.** Locate the PRD section or `FR-NN` the change touches, and check that the change respects the PRD's non-goals and privacy rules. If the work is non-trivial and has no spec, use `spec-driven-development` first. If it is large, use `planning-and-task-breakdown`.
2. **Load the skills for the area** (see the table below) before writing code. Always load `android-skills:android-dev` and `karpathy-coding-discipline`.
3. **Write tests first** for pure logic (`android-skills:android-testing`).
4. **Implement** following the coding principles below.
5. **Verify:** run `./gradlew testDebugUnitTest lintDebug`. For UI or WebView changes, also run the app (`run` skill) and check the change in it.
6. **Review** with `code-review-and-quality` or `/code-review` before committing. Use `security-and-hardening` for anything touching the WebView, URLs, networking or stored data.

### Skills by area

| Area | Skills |
|---|---|
| Any screen, component, theme or dialog | `m3-expressive-android` (project skill, the app's visual language), `android-skills:compose`, `android-skills:android-ux` |
| ViewModels, state, async work | `android-skills:kotlin-flows`, `android-skills:kotlin-coroutines` |
| Room, repositories, DataStore | `android-skills:android-data-layer`, `android-skills:datastore` |
| Images (favicons, feed thumbnails) | `android-skills:coil-compose` |
| Tests | `android-skills:android-testing` |
| Crashes, ANRs, build failures | `android-skills:android-debugging` |
| WebView, URL handling, filtering, feeds, privacy | `security-and-hardening` |
| Cleanup after a change | `simplify` |

### Coding principles

- **Keep the change small and focused.** Change only what the task needs. Don't add speculative abstractions, refactor unrelated code or add unrequested features. Match the existing style, including terse KDoc that explains *why* and cites `PRD §N` / `FR-NN`.
- **Put decision logic in pure Kotlin objects and unit-test them.** Follow the existing pattern of `FilterEngine`, `UrlPolicy`, `CatalogParser`, `FeedParser` and `FaviconParser`, which have no Android dependencies and are tested on the JVM. Android-facing classes such as `ContentFilter` and `ReaderWebViewClient` only pass data to these pure functions.
- **Reject input that doesn't fit.** For untrusted input (catalog entries, filter rules, feeds, URLs), validate strictly and drop anything unsupported. Don't add lenient parsing that guesses what the input meant.
- **Keep the app private and secure by default:**
  - Request no permissions beyond `INTERNET`.
  - Add no analytics, trackers or third-party SDKs.
  - Never store article text.
  - Allow HTTPS only.
  - Never add `addJavascriptInterface`, and don't weaken the settings in `applyReaderDefaults`.
  - Page permissions stay denied.
- **Thread safety:** anything read from WebView network threads must be an immutable snapshot published through a `StateFlow` or a `@Volatile` field. WebView, cookie and storage APIs run on the main thread.
- **State:** ViewModels expose a single `StateFlow` UI state (built with `combine` and `stateIn`), plus a flow for one-off events. Long-lived, process-wide state belongs in an `@Singleton` that uses the `@ApplicationScope` scope. Composables don't own business state.
- **Fail soft:** if one source fails (a filter list, a feed or a catalog entry), log it and continue with the rest. Show the user a clear error state rather than crashing.
- **Strings:** every user-facing string must exist in both `res/values/strings.xml` (en-US) and `res/values-bn/strings.xml` (Bengali). `generateLocaleConfig` is on, and per-app language goes through AppCompat.
- **Network calls:** app-owned requests (favicons, feeds, images through Coil) use the shared `OkHttpClient`. It has `followSslRedirects(false)` to prevent HTTPS→HTTP downgrades, so don't create separate clients.
- **Database:** for a Room schema change, bump the version and add a hand-written `Migration` registered in `AppModule`, because schema export is off. Never destroy user data on migration.
- **Bundled third-party assets:** AdGuard filters, Readability and Google Sans Flex each have a license in `assets/licenses/` or next to the file, and they are listed on the in-app Licenses screen (`ui/settings/InfoScreens.kt`). Keep these in sync when adding or updating such assets.
- **Catalog entries:** `newspapers.json` is a seed catalog. Its `_note` asks that every entry and feed be re-verified before release.

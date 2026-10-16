# Product Requirements Document (PRD)

# PressFlow — Privacy-Focused Newspaper Reader for Android

> **Working name:** PressFlow (rename before release)  
> **Version:** 1.0 (planning draft)  
> **Research date:** 16 October 2026  
> **Platforms:** Android smartphones first; adaptive tablet layout later  
> **Implementation:** Kotlin, Jetpack Compose, Material 3, Android WebView  
> **Status:** Proposed / ready for technical spike  
> **Product owner:** TBD  

---

## 1. Executive summary

PressFlow is an Android application for discovering and reading newspapers through a unified, modern interface. Its main differentiator is **user-controlled, privacy-conscious filtering of advertising and tracking requests** while users read content on publishers' original websites. The application offers a directory of newspapers, quick access to favorite sources, article/bookmark shortcuts where feeds are officially available, in-app reading, adjustable display preferences, and an easy way to disable filtering for a site that breaks.

**Proposed initial market:** Bangladesh, with Bangla- and English-language publications, but the product and data model must support newspapers from any country. Publisher lists are *curated and verified*; example publisher names are not a commitment that their feeds may be used.

**Core recommendation:** Use **WebView-level request interception and locally evaluated ad/tracker rules as the primary in-app filtering mechanism.** Offer AdGuard DNS, Control D, and NextDNS as optional guides for Android **system Private DNS**, not as a claim that the app can silently set the DNS used by WebView. Ship without a VPN and without a mandatory backend.

### Value proposition

- One place to open trusted newspapers instead of installing many single-publisher apps.
- Reduce common third-party advertising and tracking requests on publisher pages, with transparent limitations.
- Enable ad-blocking exceptions, since some newspaper sites require advertising scripts or break when requests are filtered.
- Retain the publisher's original page, links, subscriptions, and identity; do not copy or bypass restricted content.
- Deliver a clean, fast, privacy-focused Android experience using Material 3 and accessibility-aware typography.

### Key product truths

1. **DNS filtering is domain-level**; it cannot reliably hide empty ad slots, remove same-domain ads, or handle every tracker.
2. **Android system Private DNS is a device setting.** A normal app must not promise to apply it automatically, and configuring DoH in its own HTTP client does not transparently change the DNS resolver of Android WebView.
3. **WebView interception is useful but incomplete.** `shouldInterceptRequest` is not called for all URL schemes and may see only the initial URL before a redirect. Service workers need separate handling where supported.
4. **No paywall bypass, copyright circumvention, unauthorized scraping, or publisher impersonation** is within scope.

---

## 2. Verified DNS research and decision

Provider details below were checked against their public documentation on 16 October 2026. Endpoint availability, policies, and terms can change; revalidate before shipping.

| Provider / preset | Android Private DNS (DoT) hostname | DoH endpoint | Blocks ads/trackers? | Product treatment |
|---|---|---|---|---|
| **AdGuard DNS — Default** | `dns.adguard-dns.com` | `https://dns.adguard-dns.com/dns-query` | Yes | **Recommended guided DNS preset** |
| **AdGuard DNS — Family** | `family.adguard-dns.com` | `https://family.adguard-dns.com/dns-query` | Yes; also adult-content restrictions | Optional clearly labeled family preset |
| **Control D — Ads & Tracking** | `p2.freedns.controld.com` | `https://freedns.controld.com/p2` | Yes | Alternative guided preset, no account |
| **NextDNS — User profile** | `<configuration-id>.dns.nextdns.io` | `https://dns.nextdns.io/<configuration-id>` | Configurable by user's profile | Advanced manual preset, requires own ID/configuration |
| **Mullvad public encrypted DNS** | Previously offered `adblock.dns.mullvad.net` | Previously offered matching DoH endpoint | Previously yes | **Exclude**; the public encrypted DNS service is scheduled to close on 2 Nov 2026 |
| **Cloudflare 1.1.1.1 / Quad9** | Provider-specific | Provider-specific | **Not general-purpose ad blocking** in standard configurations | Not advertised as an ad-blocking preset |

**Selected default for DNS instructions:** AdGuard Default. **Selected fallback suggestion:** Control D Ads & Tracking. **User-owned advanced alternative:** NextDNS. The recommended *app-level blocker* does not depend on any one of these third-party DNS services.

### DNS operation modes — important distinction

| Mode | Can block newspaper requests? | Scope / feasibility | Decision |
|---|---|---|---|
| WebView interception + filter rules | Yes, for supported intercepted requests | App-specific, no VPN or DNS setting needed | **Primary MVP mechanism** |
| Android Private DNS (DoT) | Yes, on matching domains | User changes device-wide setting; depends on OS/network/WebView behavior | Optional guided setup only |
| App-specific DoH using OkHttp | Yes, for requests the app itself issues | Does **not** automatically control normal WebView loads | Use only for app-owned API/feed traffic if needed, not as WebView ad blocker |
| In-app forwarding/proxy for every WebView resource | Potentially | Hard to preserve cookies, authentication, redirects, POST bodies, cache, TLS properties, CORS, content types and media | Avoid in MVP |
| `VpnService` DNS/VPN tunnel | Potentially | OS-wide tunnel, user consent, VPN conflicts, significant security and Play policy burden | Out of scope in MVP |

### DNS settings UX (MVP)

- A **DNS Protection Guide** screen displays the presets, the exact hostname, a copy button, the pros/cons, and instructions to open **Android Settings → Network & internet → Private DNS** (manufacturer menus may differ).
- Clearly label **"Changes your device DNS, not just PressFlow"** and **"Must be enabled by you in Android Settings"**.
- Do **not** add a fake in-app dropdown that implies setting WebView DNS when it only updates an OkHttp client.
- Provide a vendor documentation link and a "I configured it" acknowledgement; do not call this a verified connection unless an appropriate independent test succeeds.
- No third-party user IDs/NextDNS credentials should be sent to a PressFlow backend.

**Sources:**
- AdGuard public DNS: https://adguard-dns.io/en/public-dns.html
- Control D free DNS: https://docs.controld.com/docs/free-dns
- NextDNS: https://nextdns.io/ and https://help.nextdns.io/t/q6h5zaw/nextdns-on-android-phone
- Mullvad discontinuation: https://mullvad.net/en/help/dns-over-https-and-dns-over-tls and https://mullvad.net/en/blog/2026/9/3/shutting-down-our-public-encrypted-dns-servers-and-sponsoring-quad9-instead

---

## 3. Problem and opportunity

### User problems

1. Different publishers require users to browse different websites and apps with inconsistent interfaces.
2. Newspaper pages often have third-party ad networks, tracking scripts, sticky banners and layout distractions.
3. Users want easily accessible newspapers and favorites in their preferred language.
4. Aggressive filters can break websites, logins, article images, embedded videos and subscription flows.
5. Readers want privacy without needing to understand VPNs, custom network routing or DNS mechanics.

### Product goals

- **G1:** Make preferred newspapers easy to find and launch.
- **G2:** Reduce preventable third-party ad/tracker network loads without compromising normal reading.
- **G3:** Put users in control through an obvious per-site filter toggle and explainable behavior.
- **G4:** Keep personal reading data on device by default.
- **G5:** Make core discovery and reading work without registration, a VPN, a backend or changing Android DNS.

### Non-goals

- Circumvent publisher subscriptions, logins, paywalls or geographical restrictions.
- Redistribute complete publisher articles without permission.
- Inject credentials or impersonate other apps/browsers.
- Claim that every ad is blocked, or that ads and all blank ad placements disappear.
- Implement device-wide blocking or act as a general-purpose VPN.
- AI summarization, text-to-speech, offline full-article archiving, social feeds or news recommendation ML in the first release.

---

## 4. Personas and primary use cases

| Persona | Need | Primary job |
|---|---|---|
| Frequent news reader | Quick way to follow trusted newspapers | Open favorite newspaper in two taps |
| Bangla/English bilingual reader | Find sources by language and country | Filter newspaper directory |
| Privacy-focused reader | Fewer tracking/ad requests | Use in-app filtering by default |
| Reader with a broken publisher site | Recover from overly aggressive blocking | Disable filtering for one website and reload |
| Accessibility-focused reader | Larger text and clear navigation | Adjust app text size/contrast, use screen readers |

### User stories

- As a reader, I can browse newspapers by country and language and add favorites.
- As a reader, I can open a newspaper's official website inside the app and navigate normally.
- As a reader, I can see whether request filtering is enabled for the active site.
- As a reader, I can turn off filtering for that publisher, reload, and restore it later.
- As a reader, I can bookmark a URL/article and reopen it.
- As a reader, I can share a canonical article URL or open it in my external browser.
- As a reader, I can find out how to configure AdGuard or another compatible DNS provider on Android.
- As a reader, I can remove locally stored history/bookmarks and clear WebView site data.

---

## 5. Scope and priorities

**P0 = required for initial public MVP; P1 = next release; P2 = future idea.**

| Feature | Priority | Description |
|---|---|---|
| Onboarding / language selection | P0 | Optional 2–3 screens, skippable, no sign-up |
| Newspaper source directory | P0 | Verified curated source names, URLs, logos where licensed, country/language/categories |
| Search and filters | P0 | Local newspaper search, country and language filters |
| Favorite sources | P0 | Pin/reorder newspapers; store locally |
| Compose-hosted WebView reader | P0 | Original publisher pages, back, forward, reload, progress, open externally, share |
| In-app request filtering | P0 | Safe-by-default rule engine for intercepted subresources |
| Filter On/Off + per-site exceptions | P0 | User-visible, persistent, reload-on-change |
| Error recovery | P0 | Friendly network/error states and "Try without filtering" shortcut |
| Bookmarks | P0 | Save URL/title/publisher; remove and reopen |
| Material 3, theme, Bangla/English UI | P0 | Dynamic color where available; dark/light/system; RTL-ready architecture |
| Privacy controls | P0 | Clear local data, explain external DNS, minimize permissions |
| DNS setup guide | P0 | AdGuard / Control D / NextDNS presets, copy hostname, manual instructions |
| Feed-based article headlines | P1 | **Only** official/publicly authorized RSS/Atom/APIs; gracefully fall back to publisher homepage |
| Read/unread history | P1 | Local opt-in or clearable by default; no sensitive title uploads |
| Strict cosmetic filters | P1 | Domain-specific CSS, anti-breakage exceptions, under user control |
| Custom filter lists and rules | P1 | Validate formats, license, memory and update security |
| Reader-mode extraction | P2 | Only where legally and technically permitted; do not bypass access controls |
| Optional sync/account | P2 | Requires explicit opt-in and a separate privacy/data retention spec |
| Offline full text, notifications, widgets | P2 | Subject to permissions and licensing |

**Delivery boundary:** A reader that shows only a source directory (without individual headline feeds) is an acceptable first MVP. Do not scrape article content to make the home feed appear complete.

---

## 6. Information architecture and screen specifications

### Navigation

**Bottom navigation (3 destinations):**
1. **Explore** — search and discover newspapers.
2. **Favorites** — saved newspaper sources and article bookmarks (segmented tabs).
3. **Settings** — privacy, appearance, filtering and DNS guidance.

**Reader** is a full-screen destination above the navigation shell. On larger screens use an adaptive navigation rail; avoid nesting an independently scrollable WebView inside a Compose `LazyColumn`.

### S1 — First-run onboarding

- Brand, one-sentence proposition, Bangla/English UI choice, optional country default.
- Explain: "PressFlow filters some advertising and tracking requests inside articles; some sites may require an exception."
- Skippable, no account, no compulsory location or notification permission.
- CTA: **Start reading**.

**Acceptance:** The user reaches Explore offline and can view the bundled directory without permissions.

### S2 — Explore / directory

- Material 3 large top app bar, search, language/country filters, source cards.
- Source card contains publisher name, verified hostname, language, logo only if legal to display, favorite icon, Open action.
- Empty and offline states; curated data persists without internet.
- Do not imply editorial endorsement or publisher affiliation.

**Acceptance:** Local search is case-insensitive; Bangla text entry works; tapping a source opens its verified HTTPS landing page.

### S3 — Reader

- Collapsing or compact top app bar: publisher + domain, back, forward, reload, bookmark, share, overflow.
- WebView takes remaining screen height; display progress indicator and errors.
- Overflow: **Block ads on this site** toggle, **Open in browser**, **Copy link**, **Clear site data**.
- Preserve site cookies where needed for publisher login, with a clear data removal option.
- Do not automatically force desktop user agents, bypass paywalls or disable all site JavaScript.

**Acceptance:** Ordinary article navigation works; hardware/system back navigates page history before exiting; disabling filtering for a site and reloading can recover broken content.

### S4 — Favorites and bookmarks

- Saved newspaper sources and bookmarked URLs in separate tabs.
- Source ordering via drag or explicit reorder action (P1 if costly); article bookmarks have title and domain.
- All edits persisted locally.

**Acceptance:** Bookmarks persist after process death and device reboot; invalid/deleted URLs show a recoverable error.

### S5 — Settings and privacy

- Theme (system/light/dark), app language, font scaling where feasible, filtering default (On/Off), exception list, filter list info/update status.
- **DNS Protection Guide** cards with AdGuard, Control D and NextDNS.
- Clear browsing data, clear reading history, clear bookmarks, reset preferences; destructive actions require confirmation.
- About, privacy notice, open-source licenses, source/publisher corrections contact.

**Acceptance:** DNS guidance never changes Android system settings silently; a filter exception can be removed; reset updates behavior immediately.

---

## 7. Functional requirements (testable)

| ID | Requirement | Priority | Acceptance criteria |
|---|---|---|---|
| FR-01 | Load curated newspaper catalog | P0 | Bundled catalog loads without internet, malformed entries are ignored and logged locally |
| FR-02 | Validate newspaper URLs | P0 | HTTPS required by default; supported hosts are explicit; reject `javascript:`, `file:`, `intent:` navigation unless separately and safely handled |
| FR-03 | Filter/search newspapers | P0 | Local keyword query and language/country filters work together |
| FR-04 | Save favorite publications | P0 | Insert/remove and persistence confirmed after cold relaunch |
| FR-05 | Open reader | P0 | WebView loads supported HTTPS URLs; loading states and retry available |
| FR-06 | Navigate reader | P0 | Back/forward/reload/open externally/share/copy link work |
| FR-07 | Apply ad/tracker block rules | P0 | Matching supported third-party subresource requests are blocked without blocking initial main-frame article navigation by default |
| FR-08 | Handle Service Worker requests | P0 | Where supported, route service-worker request callbacks through same immutable rule evaluator; document unsupported cases |
| FR-09 | Control filtering globally | P0 | Turning off stops intentional WebView rule blocking on subsequent loads |
| FR-10 | Site-specific allowlist | P0 | Domain-level exception is saved and applied after reload; site exceptions override global block rules |
| FR-11 | Avoid site breakage | P0 | On error, a visible "Try without filtering" action adds/recommends a reversible site exception, no silent changes |
| FR-12 | Save article bookmark | P0 | Store safe URL, source identifier (if known), page title, timestamp; bookmark is editable/removable |
| FR-13 | DNS setup information | P0 | Show exact verified DoT hostnames and distinguish manual OS configuration from app filtering |
| FR-14 | Accessibility/localization | P0 | TalkBack labels, font scaling, contrast, English and Bangla UI; no clipped critical controls at 200% text |
| FR-15 | Theme | P0 | Material 3 dynamic color on supported systems and light/dark fallback |
| FR-16 | Local data removal | P0 | User can clear favorites/bookmarks/history independently and cookies/cache separately |
| FR-17 | Publisher page integrity | P0 | No changes to article text, subscription checks or authentication logic as a product feature |
| FR-18 | Update source catalog | P1 | Signed/versioned catalog metadata downloaded from trusted origin; previously valid catalog remains on errors |
| FR-19 | Official article feeds | P1 | Import permitted RSS/Atom feeds or licensed APIs; never guess or scrape unverified feeds |
| FR-20 | Cosmetic filter expansion | P1 | Hide ad-specific containers without hiding article text; per-domain rollback supported |
| FR-21 | User custom filtering | P1 | Import lists only after user consent; clear list licensing and security warnings |
| FR-22 | Diagnostic blocking counter | P1 | Report local count of rules applied to intercepted requests, never promise a complete total of all ads |
| FR-23 | Reader-mode extraction | P2 | Only permitted content and no access controls bypassed |
| FR-24 | Optional sync | P2 | Separate user consent, deletion/export, account lifecycle and threat model |

---

## 8. Ad-blocking functional design

### Default blocking policy

- **Default state:** Standard filtering **On** for reader WebViews; no system DNS requirement.
- **Match:** Parsed URL + current top-level site + resource metadata where the platform exposes it, through a vetted filter evaluator. Evaluate only URLs with safe `https`/`http` schemes; `http` top-level loads remain prohibited by default.
- **Primary target:** Third-party advertising/tracking hostnames and recognized request rules.
- **Default exceptions:** Preserve main-frame navigations and allowlisted site resources. Prioritize readability over maximum blocking.
- **Response:** For a known blocked subresource, return a safe empty `WebResourceResponse` appropriate for that class of request; otherwise return `null` so WebView fetches it normally.
- **Unsupported requests:** Let WebView handle them; never promise filtering of `blob:`, `javascript:` or redirect destinations that the callbacks do not expose.
- **Service workers:** Use `ServiceWorkerController` / AndroidX WebKit compatibility APIs where supported; test lifecycles and callback threading.
- **Threading:** Network interception callbacks are off the UI thread. Keep filtering rules in a read-only thread-safe snapshot, update atomically, and never access Compose state directly from callbacks.
- **Allowed sites:** Store normalized registrable site + exact host information; only use vetted public-suffix/domain parsing for eTLD+1 calculations.

### Filter-list lifecycle

1. Bundle a small, **license-reviewed** default list or approved rule pack in the APK so basic filtering works offline.
2. Download updates from a trusted HTTPS endpoint with an explicit size limit, integrity verification (hash or authenticated signed manifest), version/expiry and atomic replacement.
3. Parse and validate in background; never run remote code or treat arbitrary filter-list text as executable JavaScript.
4. Roll back to the previous known-good rules when an update is malformed or degrades a canary test.
5. Review licensing for every bundled or redistributed list and preserve attributions.
6. Avoid parsing sophisticated Adblock Plus/uBlock rule syntax with an ad-hoc regex implementation. Start with strict host-matching; evaluate a mature engine for advanced syntax.

### Advanced engine option (technical spike)

The open-source **Brave `adblock-rust`** engine supports network rules, cosmetic filtering, and hosts-format lists; it is **MPL-2.0** licensed and would require a maintained Rust/JNI integration for Kotlin/Android, dependency/licensing review, native binary packaging, and profiling. **Not a plug-and-play Android library.**

- Option A, **MVP:** Kotlin-only normalized hostname/block-rule matcher + platform request interceptors, with a small and audited filter pack.
- Option B, **Post-MVP:** JNI wrapper around a vetted engine, richer rule types and CSS cosmetics after proof of API compatibility and measured performance.

Source: https://github.com/brave/adblock-rust

### UX and diagnosis

- Display a visible filtering toggle for the current site: `On / Off for this site`.
- `Standard` and `Strict` can be introduced after real-world publisher testing. Do not show a Strict option until implemented.
- Provide a one-tap recovery path from failed article loads and persist the exception deliberately.
- A future counter should say "Requests blocked on this page" and note that it counts only intercepted matches.
- Avoid marketing claims of **"100% ad-free"**; DNS and interceptors both have coverage limits.

---

## 9. Technical architecture

### Approved technology stack

| Layer | Choice |
|---|---|
| Language | Kotlin, coroutines, Flow |
| UI | Jetpack Compose + Material 3, adaptive layouts, dynamic color |
| Navigation | Navigation Compose |
| Architecture | MVVM + unidirectional UI state + Repository pattern |
| Dependency injection | Hilt (or Koin if the team strongly prefers it; select one) |
| Reader | Android `WebView` in Compose `AndroidView` |
| Filtering | `WebViewClient.shouldInterceptRequest` + ServiceWorker interception where supported |
| Persistence | Room (favorites/bookmarks/catalog cache), DataStore (preferences) |
| Network for *app-owned feeds/catalog only* | OkHttp + Retrofit/Ktor client, timeout and TLS validation |
| Background work | WorkManager for optional source/filter-list refresh |
| Images | Coil for owned/licensed publisher icons / feed thumbnails |
| Testing | JUnit, Kotest optional, MockWebServer, Compose UI tests, Espresso/WebView integration tests |
| Observability | Opt-in privacy-preserving crash analytics; local diagnostics by default |
| Distribution | Google Play + optional reproducible GitHub releases once licensing reviewed |

### SDK and packaging

- **Recommended minSdk:** 26 (Android 8.0); consider 28 if simplifying support is more important than legacy device coverage. Private DNS guidance applies to Android 9+ (API 28), so show OS-appropriate availability.
- **targetSdk:** **36 or higher** for new Play Store Android phone apps as of the stated October 2026 planning date. Recheck at submission.
- **compileSdk:** Latest stable SDK supported by the Android Gradle Plugin (at least target SDK 36).
- **App delivery:** Android App Bundle (`.aab`) to Google Play; release-signed APK to GitHub only if policy and signing plans permit.
- **Accessibility:** large text, TalkBack, color contrast, touch targets and keyboard traversal.

**Source:** https://support.google.com/googleplay/android-developer/answer/11926878

### Architecture diagram

```text
┌───────────────────────────────────────────────────────────────────┐
│ Jetpack Compose + Material 3                                      │
│ Explore | Favorites | Settings | Reader                           │
└──────────────────────────────┬────────────────────────────────────┘
                               │ ViewModel / StateFlow
                ┌──────────────┴──────────────────┐
                │                                 │
       ┌────────▼──────────┐             ┌────────▼───────────────┐
       │ Repositories      │             │ WebView Reader         │
       │ Catalog, Bookmark │             │ WebViewClient          │
       │ Favorites, Prefs  │             │ ServiceWorkerClient    │
       └────────┬──────────┘             └────────┬───────────────┘
                │                                 │ URL + site context
       ┌────────▼──────────┐             ┌────────▼───────────────┐
       │ Room + DataStore  │             │ Filtering engine       │
       │ Optional feeds    │             │ Rules + allowlist      │
       └───────────────────┘             └────────┬───────────────┘
                                                 │
                                      Allow / Block subresource
                                                 │
                                         Publisher website

[Optional separate user action] → Android system Private DNS settings
```

### Suggested Gradle modules

```text
:app
:core:model
:core:data
:core:database
:core:designsystem
:core:network
:core:filtering
:feature:explore
:feature:favorites
:feature:reader
:feature:settings
:feature:onboarding
:testing
```

For a solo developer, a single `:app` module with the same package boundaries is a valid simpler starting point; modularize after the core reader works.

### Suggested Kotlin packages / key types

```text
com.example.pressflow
 ├── data/catalog/NewspaperRepository.kt
 ├── data/bookmark/BookmarkRepository.kt
 ├── data/settings/SettingsRepository.kt
 ├── domain/model/NewspaperSource.kt
 ├── domain/model/Bookmark.kt
 ├── reader/ReaderScreen.kt
 ├── reader/ReaderWebViewClient.kt
 ├── reader/ReaderViewModel.kt
 ├── filtering/ContentFilter.kt
 ├── filtering/RuleSetRepository.kt
 ├── filtering/SiteExceptionRepository.kt
 ├── ui/explore/ExploreScreen.kt
 ├── ui/favorites/FavoritesScreen.kt
 └── ui/settings/DnsGuideScreen.kt
```

### WebView implementation notes

- Wrap a WebView in Compose `AndroidView`; retain navigation state appropriately and destroy/release the WebView with its host lifecycle. Maintain progress and back handling as Compose state.
- Set `WebViewClient` and `WebChromeClient` deliberately; handle failures, navigation, TLS errors, downloads and external intents.
- Enable JavaScript only as necessary for publisher websites. **Do not use `addJavascriptInterface` on arbitrary publisher pages.**
- Disable file access and file-URL universal access unless justified; prohibit mixed content, prefer HTTPS, enable Safe Browsing where supported.
- Do not automatically grant publisher pages camera, microphone, location or file chooser access.
- Restrict external navigation schemes and deep links; use explicit intent handling and package verification; don't blindly dispatch any `intent://` URL.
- Intercept requests without accessing a WebView/Compose hierarchy from worker threads. Determine request context with a stable snapshot; test frames, cookies, redirects and service worker behavior.
- Avoid combining WebView with parent Compose vertical scrolling that competes for gestures.

**Android references:**
- https://developer.android.com/develop/ui/compose/migrate/interoperability-apis/wrap-webview-in-compose
- https://developer.android.com/reference/android/webkit/WebViewClient
- https://developer.android.com/reference/android/webkit/ServiceWorkerClient
- https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges

---

## 10. Data model

### `NewspaperSource`

| Field | Type | Notes |
|---|---|---|
| `id` | String | Stable catalog ID, not user-facing slug |
| `name` | String | Official publisher/source name |
| `homepageUrl` | String | Verified HTTPS official homepage |
| `domains` | List<String> | Approved hosts and alternates for site association |
| `countryCode` | String | ISO country code |
| `languageCodes` | List<String> | BCP-47 language tags such as `bn`, `en` |
| `categories` | List<String> | General, business, sports, etc. |
| `logoAsset` | String? | Bundled/licensed asset reference; optional |
| `rssUrl` | String? | **Only after feed permission/terms reviewed** |
| `sourceType` | Enum | `WEBSITE`, `AUTHORIZED_FEED` |
| `isActive` | Boolean | Can disable broken/suspicious listings via catalog update |

### Local tables

- `FavoriteSource(sourceId PRIMARY KEY, sortOrder, createdAt)`
- `Bookmark(id PRIMARY KEY, url UNIQUE, title, sourceId?, createdAt, lastOpenedAt?)`
- `ReadingHistory(id PRIMARY KEY, url, title, sourceId?, lastVisitedAt)` — optional or clearly disclosed, clearable.
- `SiteException(id, normalizedSite, filteringEnabled, updatedAt)`
- `FilterRulesMetadata(version, hash, source, updatedAt, lastSuccessfulUpdate)`
- `AppPreferences(language, theme, filteringEnabled, onboardingComplete, ...)` — DataStore rather than Room.

**Data minimization:** No compulsory account, no upload of page URLs, bookmarks, history, DNS profile identifiers or visited-domain lists. A publisher site can still set cookies and observe visits; explain this in the privacy notice.

---

## 11. Source catalog, publisher integrity and legal considerations

- Store the official publisher URL and display it visibly in the reader. Correctly distinguish official sites from lookalikes.
- Use names and logos only in a way permitted by applicable trademark/publisher rules. Offer a source correction/removal contact.
- Deep link users to original websites. **Do not republish full article contents** or cache/distribute offline copies without permission.
- RSS/Atom headlines, thumbnails and descriptions must follow each publisher's public feed terms or an explicit license. Do not assume all RSS feeds are licensed for redistribution.
- Subscription and paywall gates remain the publisher's responsibility. Do not engineer around those gates.
- Offer site exceptions because filtering can affect the publisher's revenue model and page operation; be transparent about how filters work.
- If monetization is later introduced, never replace or intercept publisher ads for app monetization or manipulate users' traffic to create ad impressions or revenue.
- If distributing an open-source client, review bundled code/filter-list licenses and publisher imagery separately. A permissive app code license does not automatically grant rights to publisher content.

---

## 12. Security, privacy and permissions

### Threat model (MVP)

| Threat | Mitigation |
|---|---|
| Malicious or typo-squatted newspaper entry | Curated catalog, HTTPS-only policy, source URL/domain validation, correction workflow |
| Remote filter-list poisoning | Trusted update endpoint, integrity verification, size cap, parser constraints, rollback |
| Hostile publisher-side JavaScript | Avoid broad JavaScript bridge; limit permissions, file access, navigation schemes |
| WebView downloads/intents | Prompt before downloads, restrict external schemes, don't follow unknown intents silently |
| Tracking by publishers/ad networks | Block supported third-party requests, clear cookies/site data, disclose limitations |
| DNS provider observing queries | DNS guide explains trust trade-off and device-wide scope, user opt-in only |
| Sensitive local reading history | Data minimization, clear data controls, no cloud upload by default |
| Broken publisher logins/media | Disable-on-site recovery and compatibility test matrix |

**Permissions:** `INTERNET` and `ACCESS_NETWORK_STATE` if actually needed. No location, contacts, phone, accessibility-service, notification, VPN, or storage permissions by default. Add any future permission only when backed by a user-facing feature and disclosure.

### Privacy notice minimum

Describe locally stored favorites/bookmarks/preferences; the fact that opening a publisher sends network requests to that publisher and its allowed third parties; how ad filters and site exceptions operate; the optional effect of Android system Private DNS; whether diagnostic data is collected; how to delete app and WebView data. Allow users to use the app without enabling analytics.

---

## 13. Non-functional requirements (initial targets)

Targets are **proposed**, not measured. Benchmark on one entry-level and one mid-range Android device with reproducible network conditions.

| Category | Target / quality bar |
|---|---|
| Cold launch to locally cached directory | p50 < 2.5 seconds on representative mid-range hardware |
| Search response | Local catalog results update < 150 ms after debounce |
| Reader startup | WebView starts loading visible page < 1.5 seconds after tap on mid-range hardware, excluding remote network wait |
| Filtering overhead | Median incremental request-matching overhead < 2 ms per intercepted request in benchmark; no main-thread parsing |
| Reliability | ≥ 99% crash-free app launches in test cohort; no repeatable ANRs |
| Accessibility | TalkBack, 200% app text, 48dp minimum touch targets or platform-recommended equivalent |
| Compatibility | Core reading tested across Android 8–16/API 26–36 and current Android System WebView releases |
| Memory | Destroy unused WebViews, cap filter-list memory and refresh frequency |
| Offline experience | Directory/favorites visible without internet; website article reading needs network unless publisher/web cache allows |
| Privacy | Zero user account required; no browsing history sent to company servers |
| Localization | Native UI strings in Bangla and English, fallback English, fonts tested for Bangla shaping |

---

## 14. Acceptance test plan

### Baseline flow

1. New install → skip onboarding → Explore works with bundled sources and no account.
2. Search source in Bangla/English → correct filtered result; add favorite → relaunch → favorite persists.
3. Open newspaper → main frame loads, progress and URL shown → navigate article → back returns correctly.
4. Save article bookmark → close app → reopen from bookmarks.
5. Share/open externally → original canonical URL without app-specific tracking or injected parameters.

### Filtering / compatibility matrix

Test a deliberately selected collection of verified Bangla and English publisher sites. Obtain appropriate permissions where necessary. For each site test:

- Homepage, category navigation, standard article, photo gallery, inline video, image slideshow.
- Filters On vs Off; ad-domain blocking vs content breakage; same-domain content; CDN images and fonts.
- Multiple redirects, iframe media, cookies, consent overlays, logged-in and logged-out reading where allowed.
- Service worker requests on supported Android versions; subresource requests when callbacks are not invoked.
- Slow 3G/4G/Wi-Fi, network disconnects, DNS failure, TLS error, captive portals.
- Reader close/reopen, process kill, orientation/config changes, multitasking, WebView updates.
- Try without filtering recovery path; exceptions persist and can be revoked.
- Dark mode, Bangla font scaling, TalkBack, accessibility checks.

### DNS guide tests

- Android 9+ displays proper DoT hostnames (without `https://` or `tls://` in a Private DNS hostname field).
- Android 8 or older explains that native Private DNS setup is unavailable.
- Copy-to-clipboard copies the exact hostname; NextDNS placeholder is not treated as a working configuration.
- Guide must not claim DNS is enabled or enforced without real evidence.
- DNS setting changes outside the app do not break in-app settings state.

### Security tests

- Reject unknown top-level `file:`, `javascript:`, `data:` and unsafe intent URLs.
- Verify external URLs are handled intentionally and lookalike catalog domains are rejected.
- Ensure hostile webpages cannot invoke a native JavaScript bridge.
- Confirm default deny for unneeded camera/microphone/geolocation access.
- Limit filter-list download size and rollback malicious/malformed updates.
- Clear data removes local records and WebView storage as advertised.

---

## 15. Success metrics and measurement

**North-star proposal:** Weekly active readers who successfully open at least one article or publication page, with privacy-respecting counting if the user opts into analytics.

| Metric | Initial target / validation |
|---|---|
| First-session activation | ≥ 70% of usability-test participants open a publisher within 2 minutes |
| Favorites adoption | ≥ 40% of test cohort adds at least one favorite source |
| Page open success | ≥ 95% successful main-frame loads on verified test publishers under healthy network |
| Filter effectiveness | Meaningful reduction in *known* third-party ad/tracker requests on test corpus vs filtering Off; report by site, not a universal percentage |
| Site breakage | < 5% of tested routine reading flows require site exception; investigate every reproducible case |
| Reader quality | ≥ 4/5 median usability score in small beta feedback |
| Privacy | No URL/history analytics by default and no remote reading telemetry without opt-in |

Metrics should come primarily from **opt-in beta studies and reproducible local integration tests**; do not automatically exfiltrate browsing domains to collect blocking statistics.

---

## 16. Delivery milestones and sequencing

| Phase | Proposed work | Exit criterion |
|---|---|---|
| **Spike, week 1** | Validate WebView interception, service worker coverage, 8–12 source sites, list licensing, DNS positioning | Technical constraints and publisher breakage risks documented |
| **Foundation, week 2** | Compose M3 theme/navigation, catalog schema, Room/DataStore, localization | Explore and favorites fully functional offline |
| **Reader, week 3** | WebView lifecycle, navigation controls, bookmarks, URL safety/error states | Stable end-to-end reading flows |
| **Filtering, week 4** | Bundled vetted rules, WebView + SW interception, global and per-site toggles | Filtering and exception recovery test suite passes |
| **Settings, week 5** | DNS guide, privacy/data deletion, accessibility, filter update/rollback if included | Complete user-facing controls |
| **QA/beta, week 6** | Publisher matrix, security review, performance tests, target API 36, Play preparation | MVP acceptance criteria met |

Dates assume one experienced Android developer and a narrow publisher directory. Feed aggregation, native Rust engine, remote catalog management and complex site compatibility work may materially extend this schedule. Treat milestones as estimates for planning, not delivery guarantees.

---

## 17. Dependencies, risks and mitigations

| Risk | Probability / impact | Mitigation |
|---|---|---|
| Request interception misses some ads | High / Medium | Document non-complete coverage; use DNS guide optionally; P1 cosmetics |
| Overblocking breaks article images or publisher login | High / High | Conservative defaults, per-site exceptions, testing and rule rollback |
| Publisher changes domain/layout or blocks WebView | High / Medium | Catalog updates, external-browser fallback, visible source domains |
| Licensing restriction on source feeds/logos/filter lists | Medium / High | Audit each source and list; avoid unlicensed syndication |
| Native adblock engine integration too expensive | Medium / Medium | Kotlin hostname matcher in MVP; Rust/JNI only after measured need |
| Users misunderstand device-wide DNS scope | Medium / Medium | Explicit guided UI and opt-in explanation |
| Vendor DNS uptime/terms change | Medium / Medium | No functional reliance; multiple suggestions; review before release |
| Google Play target-SDK/policy changes | Medium / High | Target API 36+, review policy at release; no VpnService in MVP |
| Large filter lists degrade startup/memory | Medium / Medium | Compact rule pack, background parse, immutable hot-swap, benchmarks |
| Legal concerns about publisher revenue/terms | Medium / High | Do not circumvent paywalls; accurate branding; review local law/terms and seek legal counsel |

---

## 18. Open product decisions

1. **Launch scope:** Bangladesh-first (suggested) or international catalog from day one?
2. **Directory only or native headline feed:** Begin with directory and support authorized feeds after verification (recommended).
3. **Reader sign-in:** In-WebView publisher logins supported only where they naturally work; no app-wide login/account.
4. **Filter update hosting:** Bundle fixed initial rule pack or include a small versioned update endpoint in MVP?
5. **Project license:** Apache-2.0 or MIT for application code, with separate third-party and list attributions; if using `adblock-rust`, comply with MPL-2.0.
6. **Monetization:** None proposed for MVP; any future monetization requires a separate product/ethics/terms review.
7. **Brand and logos:** Confirm app name trademark, source icon usage and source removal workflow before publication.
8. **Compatibility device range:** Reconfirm whether minimum Android 8/API 26 is worthwhile relative to API 28+ support.

---

## 19. Recommended build order / engineering checklist

- [ ] Create Kotlin Android project targeting API 36+ with Compose BOM and Material 3.
- [ ] Add source catalog JSON schema, validation and 10–20 verified seed publisher entries with verified domains.
- [ ] Implement Explore, search, filters, favorites and local persistence.
- [ ] Implement secure WebView `AndroidView` integration, navigation/back and lifecycle handling.
- [ ] Build a small unit-tested, immutable filtering engine; separate request inspection from URL-fetch handling.
- [ ] Add ServiceWorker request integration on supported Android versions.
- [ ] Provide global filter toggle, per-site exceptions and one-tap recovery.
- [ ] Build bookmark/share/open-external actions and storage-deletion UX.
- [ ] Add DNS guide with exact AdGuard/Control D hostnames and NextDNS user-ID example.
- [ ] Add Bangla/English localization, typography and Material 3 dark/dynamic theme.
- [ ] Finish publisher compatibility matrix and security/privacy tests.
- [ ] Review filter-list licensing, publisher naming, Android policy, Data safety form and store listing claims.
- [ ] Beta release, collect *opt-in* feedback and fix filter-induced breakage.

---

## 20. Authoritative references

1. **AdGuard Public DNS:** https://adguard-dns.io/en/public-dns.html
2. **Control D Free DNS:** https://docs.controld.com/docs/free-dns
3. **NextDNS setup / personal profile:** https://nextdns.io/ ; https://help.nextdns.io/t/q6h5zaw/nextdns-on-android-phone
4. **Mullvad public DNS discontinuation (2 Nov 2026):** https://mullvad.net/en/help/dns-over-https-and-dns-over-tls
5. **Android WebView interception API:** https://developer.android.com/reference/android/webkit/WebViewClient
6. **Android ServiceWorker interception API:** https://developer.android.com/reference/android/webkit/ServiceWorkerClient
7. **Official WebView-in-Compose guide:** https://developer.android.com/develop/ui/compose/migrate/interoperability-apis/wrap-webview-in-compose
8. **WebView JavaScript bridge/security guidance:** https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges
9. **Google Play target API policy:** https://support.google.com/googleplay/android-developer/answer/11926878
10. **Google Play VpnService policy:** https://support.google.com/googleplay/android-developer/answer/12564964
11. **Brave adblock-rust engine and MPL-2.0:** https://github.com/brave/adblock-rust

**Evidence note:** These links substantiate technical/policy research; performance numbers, priorities, dates and audience choices are proposed requirements, not externally verified claims. Re-evaluate third-party endpoints and Google Play policies immediately before release.

---

## 21. Final MVP decision

**Build a publisher-directory-first Android newspaper reader with a native Compose/Material 3 shell and a secure WebView reader. Put rule-based resource blocking inside the WebView integration, make site exceptions first-class, and treat DNS as a clearly documented opt-in system setting.** Defer full article feed aggregation, native cosmetic filtering and VPN-level DNS control until the lean reader has shipped and compatibility data demonstrates the need.

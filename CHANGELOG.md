# Changelog

All notable changes to NetKeeper (formerly SAYYXF PINGER) are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and
versions use the app's `X.Y.Z-premium` versionName.

## [Unreleased]

## [2.6.0] - 2027-01-02

### Added
- **Playful mascot reactions and a hidden Easter egg** – tap the network mascot on Home for three distinct cute reactions: a giggle with floating hearts, a cheeky wink and a starry sparkle, each with its own expression, body colour, caption and bounce animation. The fourth tap unlocks the hidden **Founder Mode** Easter egg, with a crown, confetti burst and thank-you message; dismissing it resets the sequence so the reactions can be replayed.
- **Shield icon long-press animation** – long-pressing the Shield tab icon plays a short glow, pulse and wiggle animation in place (with a haptic tick). It is animation only: no navigation, message or Easter egg. A normal tap still opens the Shield page.
- English and Tamil strings for the mascot reactions, Founder Mode message and accessibility labels.
- Tests for the tap sequence and reaction mapping, the Compose flow through all three reactions and the Easter egg, and the Shield icon long-press animation-only path.

### Changed
- README, PRIVACY, Play Store/F-Droid guides, fastlane listing/changelog, generated store/social assets and release notes updated for v2.6.0.

## [2.5.0] - 2027-01-02

### Added
- **Built-in DNS ad blocker (Shield tab)** – a new fifth navigation tab and a local `VpnService` (`AdBlockVpnService`) that filters DNS on-device. Blocked domains are answered immediately with `NXDOMAIN`; allowed lookups are forwarded over a protected UDP socket to the chosen upstream resolver (Cloudflare 1.1.1.1, Google 8.8.8.8 or Quad9 9.9.9.9). Only DNS to the virtual resolver `10.111.222.2` enters the tunnel — browsing traffic is never proxied or inspected.
- **Offline bundled filter lists** – Standard (85,916 domains, StevenBlack-based) and Strict (235,137 domains, adding Block List Project tracking and scam lists), generated reproducibly by `scripts/generate_adblock_lists.py` with attribution in `assets/THIRD_PARTY_FILTERS.txt`. No filter updates are downloaded at runtime.
- **Ad block controls and visibility** – VPN consent flow, enable/disable switch, Standard/Strict filter picker, upstream resolver picker, allowlist and custom blocklist (one domain per line, subdomain matching), live blocked/allowed/query counters, reset stats, recently blocked domains, foreground notification with a Stop action, `[ADBLOCK]` log entries, Shield tab error reporting, optional restart after reboot, and lifecycle-safe reload/generation handling so changing rules swaps the tunnel without dropping the enabled state.
- **Health dashboard on History** – hourly privacy-friendly aggregates kept for 7 days power 24-hour and 7-day uptime %, p50/p95 latency, outage count/total outage time and a 24-hour hourly chart. Clearing history also clears health data.
- **Richer session history** – summaries now include outage count, outage duration, network kind and an interrupted marker, keep up to 50 sessions, replace an interrupted snapshot when the same session resumes (no duplicate rows), and export as **JSON** alongside CSV.
- **Probe modes and failure insight** – switch between HTTPS and TCP-connect probes, choose a 2 / 3.5 / 5 / 8-second timeout, and see classified failure reasons (DNS, timeout, TLS, connect, network, HTTP 4xx/5xx, captive portal, invalid) on Home, in logs and in target checks.
- **Guards and quiet hours** – pause monitoring on Wi-Fi-only networks, metered networks or battery saver, and optionally limit monitoring to a configurable quiet-hours schedule (with live draft validation).
- **More reliability controls** – recovery notifications toggle, configurable log retention (100 / 300 / 1000 lines), notification permission status and shortcuts, plus a one-tap diagnostics export with monitoring, ad block, health and recent-log sections.
- **Backup V2** – settings export/import now includes every new setting (probe mode/timeout, guards, schedule, theme mode, dynamic colour, log retention, ad block configuration) and can optionally embed session history and logs in the same file. Ad block is restarted on import only when VPN consent already exists; otherwise the consent error is shown on Shield.
- **Themes** – System / Dark / Light theme mode, optional Material You dynamic colour, and the existing AMOLED pure-black option; status and navigation bars follow the active theme.
- **Update check inside the app** – queries the public GitHub releases API, compares versions, shows release notes in a dialog and links to the release page; failures are shown inline without leaving the app.
- **New launcher icon** – adaptive layers generated from the supplied artwork (`design/icon-source.png`) into mdpi–xxxhdpi foreground/background PNGs, a new monochrome layer for Android 13+ themed icons, `#020A22` background, refreshed Play Store icon, icon preview and regenerated store/social assets including the new Shield and Health mockups. `scripts/generate_icon.py` reproduces every icon output.
- **Localized network labels** – network kind, network state, primary status, failure reasons and pause reasons now use English and Tamil string resources instead of raw English enums.
- **Tests** – new suites for DNS packet/rule parsing, ad block engine/controller/diagnostics (Robolectric), health aggregates, backup V2, update checker/version comparison, probe failure classification and timeouts, schedule/guard math, history snapshot replacement, and updated History/Home Compose tests.

### Changed
- Session history limit increased from 10 to 50 entries and its CSV gained outage, network-kind and interrupted columns; JSON export was added.
- Interval upper clamp raised from 60 s to 120 s; timeout presets are 2 / 3.5 / 5 / 8 s (default 3.5 s) and are respected by both HTTPS and TCP probes.
- The widget and notification labels now use localized strings, refresh via a periodic `AlarmManager` broadcast while monitoring is active, and handle paused/outage/stale-heartbeat states.
- Settings import refreshes the schedule text fields immediately and the notification permission is requested when starting monitoring or enabling the ad blocker instead of on app launch.
- README, PRIVACY, Play Store/F-Droid guides, fastlane listing, changelog, release notes and generated store/social assets updated for v2.5.0.

### Fixed
- Ad block reload no longer clears the enabled flag or calls `stopSelf()` mid-swap; worker/heartbeat threads carry a generation token so an old session cannot clobber the new tunnel, counters, engine or foreground notification.
- Ad block startup and tunnel failures (missing VPN consent, failed `establish()`, closed tunnel/read error) always satisfy the foreground-service contract, record the error, reset both running and enabled flags and stop cleanly; normal service destruction keeps the enabled flag so `START_STICKY` can restore filtering.
- `AdBlockController.disable()` always delivers the stop action to the service, even if the heartbeat looks stale or the service is still starting, and `flushStats()`/`recordError()` are synchronized across worker, heartbeat and stop paths.
- A sticky service resume no longer creates a duplicate interrupted history entry for the same session, and the health probe recorder no longer double-counts probes.
- Scheduled quiet-hours text fields stay in sync after backup import, and importing an ad-block-enabled backup without VPN consent no longer silently drops the configuration.
- Compose lint errors for non-configuration-aware string lookups (`LocalContext.current.getString`) were removed by using `stringResource`/`LocalResources`.

## [2.4.0] - 2027-01-02

### Added
- **Outage guard — multi-minute drop protection** – when the default network disappears, or three consecutive probes fail on a stale interface, the session enters `OUTAGE` protection. NetKeeper keeps the foreground service, partial wake lock, counters, latency history and outage timer alive; retries gently (5 s → 10 s → 20 s → 30 s, plus an immediate probe when connectivity returns); and logs `[OUTAGE]` and `[RECOVERED]` with the outage duration. The 5-minute protection window (and an extended notice after it) is shown on Home, while the alert, notification, widget and Quick Settings tile show the protected state. The session is never stopped automatically.
- **Session restore after process restart** – if Android restarts the sticky foreground service with a null intent, persisted session counters (totals, successes, bytes, latency sum/count/samples, rolling results, consecutive failures, score, last latency and outage state) are restored with a `[RESUME]` log event instead of starting a fresh session.
- **Expressive network mascot** (`ui/Mascot.kt`) – redrawn vector Canvas character with glowing aura, antenna with signal arcs, headset pods, gradient capsule body with gloss and outline, blinking eyes with highlights, eyebrows, cheeks, mood-specific mouths, sparkles, sweat drop and a shield badge with orbiting dots for Outage guard. Seven moods: happy, calm, ready, tired, worried, determined and protected.
- New English and Tamil strings for status labels, outage protection countdown, last-outage summary, notification alerts, widget and tile.
- New log event types `OUTAGE`, `RECOVERED` and `RESUME`, grouped under **Events**.
- Tests for outage status/backoff/hold helpers, sticky-session resume decisions, fallback-slot retention, outage log categories, snapshot outage fields, mascot moods and the Compose Home outage state.

### Changed
- Heartbeat is refreshed every 10 s while waiting between probes (not only after probes); the stale threshold is now 120 s and shared by the UI, widget and tile.
- Network callbacks persist state immediately, ignore stale `onLost` events from a network already replaced by a handover, and request an immediate probe after both loss and availability. Initial network state is read from `ConnectivityManager.activeNetwork` on service creation.
- Multi-target fallback now always keeps its two fallback slots: extra targets are limited to 3 with fallback on and 5 without (6 targets in total), and duplicates show an "Already in the target list" toast.
- While offline, only the first two targets are probed to fail fast and keep radio wakeups light.
- Alert handling escalates once from `UNSTABLE` to an outage-specific alert without waiting for the 2-minute throttle.
- README, release notes, fastlane metadata and generated store mockups updated for v2.4.0 with the upgraded mascot.

### Fixed
- Home could show monitoring as OFF during an idle wait or slow probe because the heartbeat was only written after probes.
- A `START_STICKY` process restart wiped persisted session statistics and started a new session; it now restores the session (and stops cleanly if monitoring was explicitly disabled).
- Wi-Fi ↔ mobile handover could be overwritten by a stale `onLost` event, leaving status stuck on Unknown or delaying recovery probes.
- Adding more than 3 extra targets with multi-target fallback enabled silently dropped the Google/Cloudflare fallback targets.
- Adding a duplicate custom target showed a "Target added" toast.
- Widget and Quick Settings tile now show the `OUTAGE` protected state.

## [2.3.0] - 2027-01-02

### Added
- **Release signing in CI** – tagged builds are signed with a dedicated release keystore stored in GitHub Actions secrets, so future releases install over each other without uninstalling. The public certificate fingerprint is documented in the README.
- **R8 code shrinking and resource shrinking** for release builds, with OkHttp/Kotlin keep rules.
- **Tamil localization** (`values-ta`) with an Android 13+ `localeConfig` and an in-app language selector (System / English / தமிழ்). The language changes apply immediately.
- **Captive portal detection** – redirects to a different host or to HTTP are flagged as captive portal instead of counting as a successful reachability probe, with a warning on Home and a log event.
- **Instability alerts** – optional notification when the connection becomes UNSTABLE or RECOVERING, throttled to once per 2 minutes per episode, with separate ON/OFF and sound & vibration toggles.
- **Quick Settings tile** (`KeepAliveTileService`) to start/stop monitoring from the notification shade.
- **Home screen widget** (`NetKeeperWidgetProvider`) showing status, latency, score and a Start/Stop button.
- **Static app shortcuts** for Start monitoring, Stop monitoring and View logs.
- **Opt-in Start on boot** (default OFF) via `BootReceiver`.
- **Notification improvements** – a **Reconnect** action, plus network kind and target host in the notification text.
- **Logs tools** – category filter chips (All / Probes / Network / Events), text search, Copy and document export (SAF) alongside Share and Clear.
- **Session history** – every stopped/reset session records duration, probes, average latency, loss % and quality score (last 10 kept). New History tab with CSV export.
- **Live session info** – monitoring duration, last probe age and countdown to the next probe on Home.
- **Per-target checks** – individual reachability and latency for each probed target on Home.
- **Latency breakdown** – DNS, TCP, TLS and TTFB timings recorded with an OkHttp event listener.
- **Multiple custom targets** – add, remove and reorder up to 6 targets in total (including multi-target fallbacks).
- **Settings export/import** to a plain-text file via the system file picker (auto-backup stays disabled).
- **Check for updates** button opening the latest GitHub release page.
- **Optional AMOLED pure-black theme**.
- **Accessibility** – TalkBack descriptions for the Canvas mascot and latency sparkline, scalable text layouts, and higher-contrast Material 3 colour scheme.
- **Engineering** – version catalog (`gradle/libs.versions.toml`), Dependabot and Renovate configs, R8 rules, ktlint via the ktlint Gradle plugin, expanded JVM unit tests (MockWebServer, OkHttp TLS, Robolectric, Compose UI test), `lintDebug` in CI, Gradle dependency caching, version-from-tag derivation and a tag/CHANGELOG version check. `MainActivity` was split into `ui/` screens and components, `data/` helpers and `util/`.
- **Documentation & distribution** – CHANGELOG, CONTRIBUTING, issue templates, Play Store readiness guide (AAB, targetSdk 36, Data safety, FGS justification), F-Droid/fastlane metadata, screenshots/social preview assets and release notes.

### Changed
- Target SDK raised from 35 to 36; `compileSdk` remains 37.
- Probing now uses OkHttp with an event listener; HTTP 200–399 responses count as reachable only when the final URL stays on the target host/scheme.
- Version name/code are derived from git tags (`vX.Y.Z` → `X.Y.Z-premium`, versionCode `X*100 + Y*10 + Z`), falling back to the in-development version on dirty trees.
- The CI workflow now runs unit tests, lint, debug + release builds and AAB bundling, and publishes signed APK + AAB assets for version tags.

### Fixed
- Switching builds from debug-signed to release-signed fixes the "app not installed" error on updates. One uninstall of a previous debug-signed build is required when moving to the release-signed 2.3.0 APK.

### Upgrade note
- Because earlier releases were debug-signed (a different key each CI run), uninstall any older NetKeeper build once before installing the release-signed 2.3.0 APK. Future 2.3.x/2.x releases signed with the same release key will update in place.

## [2.2.0] - 2027-01-01

### Added
- Scrollable Home dashboard with mascot, lateness sparkline, response-bytes card and note.
- Live preference updates via `OnSharedPreferenceChangeListener`, 2 s stale-heartbeat ticker (`HEARTBEAT_STALE_MS = 75 s`).
- Edge-to-edge layout, adaptive launcher icon with monochrome layer.
- Partial wake lock (`NetKeeper:guardian`) and immediate probe on network available.
- Per-target jitter histories, `latency_samples` history (last 30), `ACTION_RESET_STATS` / `resetStats()`.
- Logs Share/Clear, timestamped `MM-dd HH:mm:ss` log lines.
- Settings Reliability section (notification status, notification/battery settings shortcuts) and Maintenance section (Reconnect now, Reset session).
- `PingerMath` pure helpers and JUnit tests, `PRIVACY.md`, CI tag auto-release.

## [2.1.0] - 2027-01-01

### Changed
- Rebranded SAYYXF PINGER to **NetKeeper** with new adaptive icon and README.
- Package/applicationId `com.netoptimizer.app` and preferences name `pinger_preferences` kept for compatibility.

## [2.0.0] - 2027-01-01

### Added
- Reconstructed Kotlin/Compose source for SAYYXF PINGER.
- First rebuilt APK published alongside the original APK.

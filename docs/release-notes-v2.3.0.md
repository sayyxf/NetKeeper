# NetKeeper v2.3.0

Tamil localization, captive portal detection, instability alerts, Quick Settings tile, home screen widget, app shortcuts, session history, latency breakdown, release signing and much more.

## Highlights

- **Tamil + English UI** with a language selector (System / English / தமிழ்) and Android 13+ per-app language support.
- **Captive portal detection** — redirects to another host or to HTTP are flagged instead of counting as reachable.
- **Instability alerts** — notification on UNSTABLE / RECOVERING (throttled), with ON/OFF and sound & vibration toggles.
- **Quick Settings tile**, **home screen widget** (status, latency, score, Start/Stop) and **app shortcuts** (Start, Stop, Logs).
- **Optional Start on boot** (default OFF).
- **Notification Reconnect action** plus network kind and target host in the notification.
- **Logs tools** — category filters, search, Copy and file export (SAF) along with Share and Clear.
- **Session history tab** with duration, probes, average latency, loss %, score and **CSV export**.
- **Live session info** — monitoring duration, last probe age, next-probe countdown, per-target checks and DNS / TCP / TLS / TTFB breakdown.
- **Multiple custom targets** — add, remove and reorder up to 6 targets total.
- **Settings export/import** file via the system file picker.
- **Check for updates** button and optional **AMOLED pure-black theme**.
- **Accessibility** — TalkBack descriptions for the Canvas mascot and sparkline, scalable layouts and higher contrast.

## Engineering

- Release builds are now **R8-minified and resource-shrunk** and **signed with a release keystore in CI** (GitHub Actions secrets).
- **targetSdk 36**, version catalog, Dependabot/Renovate configs, Gradle dependency caching, `ktlintCheck`, `lintDebug`, tag/CHANGELOG version checks.
- Version name/code derived from git tags (`v2.3.0` → `2.3.0-premium`, versionCode `230`).
- New tests: MockWebServer/OkHttp TLS probe tests, Robolectric localization & snapshot tests, Compose UI test, pure log/CSV/backup/format tests.
- Refactored `MainActivity` into `ui/`, `data/` and `util/` modules.

## Download

- `NetKeeper-v2.3.0-premium.apk` — signed release APK for direct installation.
- `NetKeeper-v2.3.0.aab` — Android App Bundle for Play Store uploads.

## Important upgrade note

Earlier releases were signed with a per-build debug key, so Android could not update them in place. **Uninstall any older NetKeeper build once, then install this release-signed 2.3.0 APK.** Future releases signed with the same release key will update in place.

HTTP timing is not ICMP ping. NetKeeper measures HTTPS reachability and does not tunnel traffic or guarantee lower latency. All data stays on your device.

**Full changelog:** see `CHANGELOG.md` in the repository.

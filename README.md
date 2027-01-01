# NetKeeper

**Stay connected. Stay in control.**

A lightweight, privacy-friendly Android network keep-alive and HTTPS reachability monitor, built with Kotlin and Jetpack Compose (Material 3). NetKeeper runs a user-started foreground service that periodically checks whether your connection can actually reach the internet, then shows live latency, packet loss, jitter, data usage and a 0–100 connection quality score.

> HTTP timing is not ICMP ping. NetKeeper measures HTTPS reachability and application-level response time. It does not tunnel your traffic, does not bypass ISP throttling and does not guarantee lower latency.

> **Rename note:** NetKeeper is the new name of **SAYYXF PINGER** (renamed in `2.1.0-premium`). The package name (`com.netoptimizer.app`), features, data format and privacy behaviour are unchanged. The [v2.0.0 release](../../releases/tag/v2.0.0) with the original SAYYXF PINGER APKs is still available.

தமிழ் விளக்கம் கீழே உள்ளது → [Tamil](#தமிழ்)

---

## Highlights

- **One-tap Keep-Alive** – start and stop a foreground monitoring service from the Home screen.
- **Live network dashboard** – status, latency, rolling loss, jitter, session loss, quality score, active target, request method, data used and sample count.
- **Friendly network mascot** – the mascot changes colour and expression with connection health (great / steady / tired / needs attention / reconnecting).
- **Real-time connection logs** – newest-first timeline of probes, network changes and recovery events, capped at 300 lines on-device.
- **Multiple targets & fallback** – Google connectivity check, Cloudflare trace and six regional/global presets, plus any custom HTTPS URL.
- **Adaptive guardian modes** – Adaptive, Radio warm, Gaming and Power saver scheduling.
- **Tiny data footprint** – `HEAD` requests by default, with a capped `GET` fallback (max 4 KB) only when a server rejects `HEAD`.
- **Private by design** – no accounts, no ads, no analytics, no trackers, no third-party SDKs. All stats and logs stay in local app storage.
- **Modern Android stack** – Kotlin, Jetpack Compose, Material 3, coroutines, `LifecycleService`, Android 8.0+ (API 26+).

---

## Screens

| Screen | What it shows |
| --- | --- |
| **Home** | Brand header, mascot + status headline, Keep-Alive switch card, current session card (status, network kind/state, quality score, primary target status, session loss, latency, rolling loss, jitter), Target/Method/Data used/Samples cards and a low-data note. |
| **Logs** | Scrollable list of connection logs (`HH:mm:ss [TYPE] message`) with a **Clear** button. |
| **Settings** | Keep-alive interval chips, target server presets + custom HTTPS URL field, guardian mode chips, multi-target fallback switch and a short Behavior checklist. |

Bottom navigation switches between **Home**, **Logs** and **Settings**. The tune icon on the Home screen also opens Settings.

---

## How it works

### Keep-alive service

Tapping the Home switch calls `ContextCompat.startForegroundService()` with `NetworkGuardianService`. The service:

1. Creates a low-importance notification channel (`NetKeeper monitoring`) and shows an ongoing notification with a **Stop** action.
2. Registers a default `ConnectivityManager.NetworkCallback` to track transport type (Wi-Fi, Mobile data, Ethernet, VPN, Other) and validated state.
3. Runs a coroutine loop on `Dispatchers.IO`:
   - probes the target list,
   - updates rolling loss (last 20 probes), session loss, jitter (last 30 latency samples), quality score and status,
   - writes the snapshot to `SharedPreferences` (`pinger_preferences`),
   - prepends a log line,
   - updates the notification,
   - waits for the next delay.

Turning the switch off (or pressing **Stop** in the notification) cancels the loop, clears `monitoring_enabled` and stops the foreground service. Destroying the service also clears the flag.

### Probe behaviour

- Only **HTTPS** URLs are accepted (the manifest also disables cleartext traffic).
- Each target is probed in parallel with a **3.5 s** hard timeout.
- A probe sends `HEAD` first (3 s connect timeout, 3 s read timeout, redirects followed, no cache).
- If the server replies `405 Method Not Allowed` or `501 Not Implemented`, the probe retries with `GET`, sending `Range: bytes=0-1023` and `Accept-Encoding: identity`, and reads at most **4096 bytes** (also from error streams for 4xx/5xx responses).
- Any HTTP status in **200–399** counts as reachable. Network errors, timeouts and invalid URLs count as failures.
- With **Use multi-target fallback** enabled (default), the service probes your selected target plus `connectivitycheck.gstatic.com/generate_204` and `cloudflare.com/cdn-cgi/trace`, de-duplicated. The first reachable result (in target order) is reported; the primary target's own reachability is shown as `REACHABLE` / `UNREACHABLE`. If every target fails, the first result is used. Disable the switch to probe only your selected target.

### Status values

| Status | Meaning |
| --- | --- |
| `READY` | No probe has completed yet. |
| `CONNECTED` | Reachable with a quality score of 60 or more. |
| `DEGRADED` | Reachable, but the quality score is below 60. |
| `UNSTABLE` | The latest probe failed. |
| `RECOVERING` | Two or more consecutive probes failed; fast recovery checks are active. |

### Quality score (0–100)

Only a successful probe earns points; a failed probe scores 0.

| Component | Points |
| --- | --- |
| Latency | `< 60 ms` → 40 · `< 120 ms` → 30 · `< 250 ms` → 18 · otherwise 8 |
| Jitter | `< 10 ms` → 30 · `< 30 ms` → 22 · `< 70 ms` → 12 · otherwise 4 |
| Loss | `30 − min(rolling loss, 30)` (so 0% loss → 30, 30%+ loss → 0) |

`rolling loss` = failed probes in the last 20 × 100 ÷ window size. `session loss` = failed probes since the service started × 100 ÷ total probes (rounded). `jitter` = average absolute difference between consecutive latency samples over the last 30 successful timings.

### Delay between probes

| Condition | Delay |
| --- | --- |
| Last probe failed or score `< 55` | 5 s |
| Mode `ADAPTIVE`, score `>= 90` | 30 s |
| Mode `ADAPTIVE`, otherwise | Selected interval (5–60 s; default 15 s) |
| Mode `RADIO_WARM` | 8 s |
| Mode `GAMING` | 10 s |
| Mode `POWER` | 30 s |

Interval presets in Settings: **Turbo** (5 s), **Fast** (10 s), **Balanced** (15 s, default), **Saver** (30 s).

### Target presets

| Label | URL |
| --- | --- |
| Google connectivity · 204 | `https://connectivitycheck.gstatic.com/generate_204` |
| Cloudflare trace | `https://www.cloudflare.com/cdn-cgi/trace` |
| Dialog Sri Lanka | `https://dialog.lk` |
| SLT-MOBITEL Sri Lanka | `https://www.slt.lk` |
| Hutch Sri Lanka | `https://hutch.lk` |
| Fast.com · Netflix route | `https://fast.com` |
| Microsoft connectivity | `https://www.msftconnecttest.com/connecttest.txt` |
| Apple captive portal check | `https://captive.apple.com/hotspot-detect.html` |

Custom URLs are saved only when they start with `https://` and are longer than 8 characters. Fast.com is included for Netflix-route reachability; the app does **not** run a speed test.

### Logs

Log lines look like:

```text
14:05:31  [CONNECTED]  HEAD https://connectivitycheck.gstatic.com/generate_204 · 42 ms · rolling loss 0% · jitter 3ms · score 100
14:05:18  [NETWORK]  Wi-Fi available
14:04:59  [RECOVERY]  Manual network revalidation started
```

- `NETWORK` events are recorded when the default network becomes available or is lost.
- `RECOVERY` is recorded by the service's manual revalidation action (`ACTION_FORCE_RECONNECT`; currently not wired to a UI control).
- Logs are stored newest-first in the app's private `SharedPreferences`, limited to 300 lines. **Clear** removes them immediately.

### Notification

- Channel: `NetKeeper monitoring` (low importance).
- Ongoing notification titled **NetKeeper**, subtext **Adaptive network guardian**, with the latest status line (e.g. `CONNECTED · 42 ms · score 100`) and a **Stop** action.
- The notification icon is the same S monogram as the app icon.

---

## Install

1. Download the latest APK from the [**Releases**](../../releases/latest) page (`NetKeeper-v2.1.0-premium.apk`).
2. **Coming from SAYYXF PINGER v2.0.0?** Uninstall the old app first. Both builds use the same package name (`com.netoptimizer.app`) but are signed with different debug keys, so Android will refuse to install over the old one.
3. On your Android device (Android 8.0 / API 26 or newer), allow installation from the source you downloaded from, then open the APK.
4. Launch **NetKeeper**, allow notifications on Android 13+ (needed for the ongoing status notification), and flip the switch on the Home screen.

### Which APK is which?

| Asset | Notes |
| --- | --- |
| `NetKeeper-v2.1.0-premium.apk` | Latest build (this release, `v2.1.0`): freshly rebuilt from this repository's source by GitHub Actions (`./gradlew assembleDebug`), debug-signed. Version `2.1.0-premium` (versionCode 21), app name **NetKeeper**. |
| `SAYYXF-PINGER-v2.0.0-premium.apk` | [v2.0.0 release](../../releases/tag/v2.0.0) – the original APK as shared by the author under the old SAYYXF PINGER name. Built as a debug variant (`app_debug`), debug-signed and `android:debuggable="true"`, version `2.0.0-premium` (versionCode 20). |
| `SAYYXF-PINGER-v2.0.0-premium-rebuilt-debug.apk` | [v2.0.0 release](../../releases/tag/v2.0.0) – rebuild of the old SAYYXF PINGER source, debug-signed. |

All APKs are debug builds and are installable on any supported device. Debug builds are not intended for Play Store distribution; create your own release keystore and signed release build if you need one.

---

## Build from source

### Requirements

- JDK 17
- Android SDK with **platform 37.0** (`platforms;android-37.0`) and **build-tools 36.0.0** (or newer)
- Git

The project uses Gradle 9.3.1 (wrapper included), Android Gradle Plugin 9.1.0, Kotlin 2.4.0 and Compose BOM 2026.12.00.

### Debug APK

```bash
git clone https://github.com/sayyxf/NetKeeper.git
cd NetKeeper
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

### Release APK

```bash
./gradlew assembleRelease
```

Output: `app/build/outputs/apk/release/app-release-unsigned.apk`. The release build type is not minified and is unsigned; sign it with your own keystore using `apksigner` before installing or distributing.

### GitHub Actions

Every push to `main`, pull request and version tag triggers [`.github/workflows/build.yml`](.github/workflows/build.yml), which installs JDK 17, the required Android SDK packages and runs `./gradlew assembleDebug`. The APK is uploaded as the `NetKeeper-debug-apk` artifact.

> **Note:** The original SAYYXF PINGER APK (v2.0.0) was built with an older toolchain (Compose 1.7.6 / Material3 1.3.1 / Activity 1.10.0 / Lifecycle 2.8.7 / Core 1.15.0). This source tree reproduces the same app behaviour under the NetKeeper name but builds with the newer toolchain listed above, so CI APKs are not byte-for-byte identical to the original APK.

---

## Permissions

| Permission | Why it is used |
| --- | --- |
| `INTERNET` | Send HTTPS reachability probes. |
| `ACCESS_NETWORK_STATE` | Read transport type and network capabilities via `ConnectivityManager`. |
| `POST_NOTIFICATIONS` | Show the ongoing foreground-service notification (Android 13+). |
| `FOREGROUND_SERVICE` | Run the monitor as a foreground service. |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Required on Android 14+ for the declared `specialUse` foreground service subtype (`User-started HTTPS reachability monitoring`). |
| `WAKE_LOCK` | Declared in the original manifest; the app does not acquire a wake lock in code. |

There is no `BOOT_COMPLETED` receiver, no location access, no storage access and no accessibility service. The monitoring service only starts when you switch it on.

## Privacy

- No accounts, sign-in, ads, analytics, crash reporters or tracking libraries.
- Probe requests go only to the HTTPS targets you select (plus the built-in Google/Cloudflare fallback targets when multi-target fallback is on). As with any HTTPS request, those servers can see your IP address.
- Latency, loss, jitter, score, data counters and logs are stored only in the app's private `SharedPreferences` (`pinger_preferences`). Android auto-backup is disabled (`allowBackup="false"`).
- Clearing app data or pressing **Clear** on the Logs screen removes the stored logs.

## Limitations

- **Not ICMP ping** – timings include TCP/TLS setup and HTTP response time for an HTTPS request.
- **Not a VPN, proxy or packet accelerator** – it does not route, compress or prioritise your traffic.
- **OEM battery optimisation** – some manufacturers aggressively stop background services; exclude NetKeeper from battery optimisation if monitoring stops unexpectedly.
- **Server behaviour** – some servers block `HEAD`, rate-limit automated probes or sit behind CDNs/captive portals, which can affect results. The `GET` fallback is capped at a few kilobytes, but actual traffic depends on the server and network.
- **`WAKE_LOCK`** is declared but unused; the service relies on the foreground notification to stay alive while the device is awake.
- `ACTION_BOOT_SYNC` and `ACTION_FORCE_RECONNECT` service actions exist in the service, but the app has no boot receiver and no UI button for them.

---

## Project structure

```text
NetKeeper/
├── .github/workflows/build.yml          # CI: builds debug APK on GitHub Actions
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/netoptimizer/app/
│       │   ├── MainActivity.kt          # Activity + all Compose UI
│       │   ├── service/
│       │   │   └── NetworkGuardianService.kt  # Foreground service, probing and scoring
│       │   └── ui/theme/Theme.kt        # Dark Material 3 colour scheme
│       └── res/
│           ├── drawable/ic_s_monogram.xml
│           └── values/{strings,themes}.xml
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper/
├── LICENSE
└── README.md
```

### SharedPreferences keys (`pinger_preferences`)

| Key | Type | Meaning |
| --- | --- | --- |
| `monitoring_enabled` | Boolean | Whether the keep-alive service should be running. |
| `interval_seconds` | Int | Base interval for Adaptive mode (default 15). |
| `target_url` | String | Selected HTTPS target. |
| `guardian_mode` | String | `ADAPTIVE`, `RADIO_WARM`, `GAMING` or `POWER`. |
| `multi_target` | Boolean | Probe fallback targets in parallel (default true). |
| `last_status`, `last_latency`, `last_method`, `last_target`, `primary_status` | String | Latest probe snapshot. |
| `total_probes`, `successful_probes`, `packet_loss`, `session_packet_loss`, `jitter`, `quality_score` | Int | Latest counters. |
| `network_state`, `network_kind` | String | Latest connectivity callback state. |
| `data_used_bytes` | Long | Bytes read by `GET` fallback responses. |
| `connection_logs` | String | Newline-separated log lines (max 300). |

---

## தமிழ்

**NetKeeper** (முன்பு **SAYYXF PINGER**) — உங்கள் இணைய இணைப்பு உயிர்ப்புடன் இருக்க உதவும், தனியுரிமைக்கு மரியாதை தரும் லேசான Android செயலி. Kotlin மற்றும் Jetpack Compose (Material 3) மூலம் உருவாக்கப்பட்டது. `2.1.0-premium` பதிப்பில் ஆப்ஸின் பெயர் SAYYXF PINGER-லிருந்து NetKeeper என மாற்றப்பட்டது; package name (`com.netoptimizer.app`), அம்சங்கள், தனியுரிமை எதுவும் மாறவில்லை.

### முக்கிய அம்சங்கள்

- **ஒரே ஒரு ஸ்விட்ச்** — Home திரையில் Keep-Alive ஸ்விட்சை ஆன் செய்தால் foreground சேவை தொடங்கி, HTTPS மூலம் இணைப்பை தொடர்ந்து சோதிக்கும்.
- **நேரடி அளவீடுகள்** — Latency, rolling loss, jitter, session loss, data usage, target, HTTP method மற்றும் 0–100 Quality Score.
- **Network Mascot** — இணைப்பு நிலைக்கு ஏற்ப முகம்/நிறம் மாறும் அனிமேஷன் கேரக்டர்.
- **Logs** — நேர முத்திரையுடன் சோதனை முடிவுகள், network மாற்றங்கள் (Wi-Fi/Mobile data) மற்றும் recovery நிகழ்வுகள்; அதிகபட்சம் 300 வரிகள் மட்டுமே சாதனத்தில் சேமிக்கப்படும்.
- **Targets** — Google, Cloudflare, Dialog, SLT-MOBITEL, Hutch, Fast.com, Microsoft, Apple ஆகிய presets மற்றும் உங்கள் சொந்த HTTPS URL.
- **Guardian modes** — Adaptive, Radio warm, Gaming, Power saver.
- **Multi-target fallback** — தேர்ந்தெடுத்த target தோல்வியடைந்தாலும் Google/Cloudflare மூலம் இணைப்பு உள்ளதா என்பதைக் கண்டறியும்.
- **முழுமையான தனியுரிமை** — விளம்பரம் இல்லை, analytics இல்லை, கணக்கு இல்லை, வேறு எந்த இணைப்பும் இல்லை. தரவுகள் அனைத்தும் சாதனத்தின் private storage-ல் மட்டுமே.

### எப்படி வேலை செய்கிறது?

- சேவை தொடங்கும் போது ஒரு ongoing notification காட்டும் (அதில் **Stop** பட்டன் உண்டு).
- ஒவ்வொரு சோதனையும் முதலில் `HEAD` request அனுப்பும்; சர்வர் `405` அல்லது `501` திருப்பினால் மட்டும் `GET` (அதிகபட்சம் 4 KB) முயற்சிக்கும். 200–399 HTTP நிலைகள் வெற்றி.
- சோதனை தோல்வியடைந்தால் அல்லது score 55-க்கும் குறைவாக இருந்தால் அடுத்த சோதனை 5 விநாடிகளில்; Adaptive mode-ல் score 90-க்கு மேல் இருந்தால் 30 விநாடிகள் இடைவெளி.
- **Status:** `READY` (இன்னும் சோதனை இல்லை), `CONNECTED` (score ≥ 60), `DEGRADED` (score < 60), `UNSTABLE` (கடைசி சோதனை தோல்வி), `RECOVERING` (தொடர்ச்சியாக 2+ தோல்விகள் — விரைவு சோதனைகள் நடக்கும்).
- **Quality Score:** Latency (அதிகபட்சம் 40) + Jitter (அதிகபட்சம் 30) + Loss (அதிகபட்சம் 30); தோல்வியடைந்த சோதனைக்கு 0.

### நிறுவுதல்

1. [Releases](../../releases/latest) பக்கத்திலிருந்து `NetKeeper-v2.1.0-premium.apk`-ஐ பதிவிறக்கவும் (Android 8.0 / API 26 அல்லது அதற்கு மேல் தேவை).
2. பழைய **SAYYXF PINGER** v2.0.0 நிறுவியிருந்தால் முதலில் அதை uninstall செய்யவும் (package name ஒன்றே, ஆனால் debug signature வேறு என்பதால் பழையதின் மேல் நிறுவ முடியாது).
3. APK-ஐ திறந்து நிறுவவும்; Android 13+ இல் notification அனுமதி வழங்கவும்.
4. Home திரையில் உள்ள ஸ்விட்சை ஆன் செய்யவும்.

### முக்கிய குறிப்பு

இது **ICMP ping அல்ல** — HTTPS request-க்கான நேரத்தை அளக்கிறது. இது VPN அல்லது proxy அல்ல; ISP latency-ஐ குறைக்கவோ throttling-ஐ தவிர்க்கவோ முடியாது. சில உற்பத்தியாளர்களின் battery optimisation சேவையை நிறுத்தலாம்; அப்படியானால் NetKeeper-ஐ battery optimisation-லிருந்து விலக்கவும். Fast.com target-ஐ சேர்த்திருப்பதால் வேகம் (speed test) அளக்கப்படுவதில்லை.

### ஆதாரக் குறியீட்டை build செய்ய

```bash
git clone https://github.com/sayyxf/NetKeeper.git
cd NetKeeper
./gradlew assembleDebug
```

வெளியீடு: `app/build/outputs/apk/debug/app-debug.apk`. தேவைகள்: JDK 17, Android SDK platform 37.0 + build-tools 36.0.0. விரிவான விவரங்களுக்கு மேலே உள்ள English பகுதியைப் பார்க்கவும்.

---

## Author

**Sayyaf** ([@sayyxf](https://github.com/sayyxf))

- Package: `com.netoptimizer.app`
- App name: **NetKeeper** (formerly SAYYXF PINGER)
- Version: `2.1.0-premium` (versionCode 21)
- Min SDK: 26 (Android 8.0) · Target SDK: 35 · Compile SDK: 37

## License

[MIT](LICENSE) © 2027 Sayyaf (sayyxf)

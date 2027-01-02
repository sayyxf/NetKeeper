# NetKeeper

[![Latest release](https://img.shields.io/github/v/release/sayyxf/NetKeeper)](https://github.com/sayyxf/NetKeeper/releases/latest)
[![Build & Release](https://github.com/sayyxf/NetKeeper/actions/workflows/build.yml/badge.svg)](https://github.com/sayyxf/NetKeeper/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-cyan.svg)](LICENSE)

**Stay connected. Stay in control.**

A lightweight, privacy-friendly Android network keep-alive, HTTPS reachability monitor and optional on-device DNS ad blocker, built with Kotlin and Jetpack Compose (Material 3). NetKeeper runs a user-started foreground service that periodically checks whether your connection can actually reach the internet, then shows live latency, packet loss, jitter, response bytes and a 0–100 connection quality score with a latency trend graph. A separate **Shield** tab filters ads, trackers and scam domains locally through DNS.

> **Current version:** `2.6.0-premium` (versionCode 260 on tagged builds) — see [CHANGELOG.md](CHANGELOG.md) for the full list of changes.

> HTTP timing is not ICMP ping. NetKeeper measures HTTPS reachability and application-level response time. It does not tunnel your browsing traffic, does not bypass ISP throttling and does not guarantee lower latency. The optional ad blocker's local VPN tunnel handles DNS queries only.

> **Rename note:** NetKeeper is the new name of **SAYYXF PINGER** (renamed in `2.1.0-premium`). The package name (`com.netoptimizer.app`) and privacy behaviour are unchanged. The [v2.0.0 release](../../releases/tag/v2.0.0) with the original SAYYXF PINGER APKs is still available.

தமிழ் விளக்கம் கீழே உள்ளது → [Tamil](#தமிழ்)

---

## Highlights

- **One-tap Keep-Alive** – start and stop monitoring from Home, a notification action, a **Quick Settings tile**, a **home screen widget** or **app shortcuts** (Start / Stop / Logs).
- **Built-in DNS ad blocker (Shield tab)** – turn on local DNS filtering backed by offline bundled lists: **Standard** (85,916 domains) or **Strict** (235,137 domains, adds tracking and scam lists). Blocked domains are answered immediately with `NXDOMAIN`; allowed lookups are forwarded over a protected UDP socket to Cloudflare, Google or Quad9. Only DNS to the virtual resolver `10.111.222.2` enters the tunnel — browsing traffic is never proxied or inspected. Includes allowlist and custom blocklist rules (with subdomain matching), live blocked/allowed/query counters, recently blocked domains, a foreground notification with a Stop action, `[ADBLOCK]` log entries and optional restart after reboot. Off by default.
- **Outage guard (multi-minute drop protection)** – when your network suddenly drops, NetKeeper switches to `OUTAGE`, keeps the foreground service, wake lock, session counters and latency history alive for the whole outage, retries gently (5 s → 10 s → 20 s → 30 s) with an immediate probe when connectivity returns, logs `[OUTAGE]` / `[RECOVERED]` with the outage duration and auto-resumes without ever stopping the session. Home shows a 5-minute protection countdown (extended notice after that), the last recovered outage, and the alert/notification/widget/tile show the protected state.
- **Sticky session restore** – if Android restarts the background service, persisted totals, successes, bytes, latency samples, rolling results and outage state are restored instead of wiped.
- **Live network dashboard** – status, latency, rolling loss, jitter, session loss, quality score, active target, request method, response bytes, sample count, monitoring duration, last-probe age, next-probe countdown, classified failure reasons and outage protection info.
- **Probe modes & failure insight** – choose **HTTPS** (TLS + HTTP status) or **TCP connect** probes and a **2 / 3.5 / 5 / 8-second** timeout. Failures are classified (DNS, timeout, TLS, connect, network, HTTP 4xx/5xx, captive portal, invalid) on Home, in logs and in target checks.
- **Latency trend sparkline** – a compact Canvas graph of the last up to 30 latency samples on the Home screen.
- **Latency breakdown** – DNS, TCP, TLS and TTFB phases recorded with an OkHttp event listener.
- **Per-target checks** – individual reachability and latency for every probed target.
- **Expressive network mascot** – redrawn vector Canvas character with glowing aura, antenna with signal arcs, headset pods, glossy gradient body, blinking eyes with highlights, eyebrows, cheeks and mood-specific mouths. Seven moods (happy / calm / ready / tired / worried / determined / protected) add sparkles, a sweat drop or a shield badge, with a TalkBack description. Tap it on Home for three cute reactions (giggle with hearts, cheeky wink, starry sparkle) with their own captions; the fourth tap unlocks a hidden **Founder Mode** Easter egg with a crown and confetti.
- **Captive portal detection** – redirects to another host or to HTTP are flagged as unreachable (probable Wi-Fi sign-in) instead of counting as a successful probe.
- **Instability, outage & recovery alerts** – optional throttled notification on `UNSTABLE` / `RECOVERING`, a dedicated outage alert when protection starts and a recovery notification when the connection returns, with separate ON/OFF and sound & vibration toggles.
- **Real-time connection logs** – timestamped timeline of probes, network changes, portal, outage/recovery, resume and `[ADBLOCK]` events (100 / 300 / 1000 lines, default 300) with **search**, category **filters**, **Copy**, **Share**, **Export** (SAF) and **Clear**.
- **Session history & health dashboard** – outage count/time, network kind and interrupted marker per session, up to **50** sessions, **CSV** and **JSON** export, plus a **24-hour / 7-day health overview** (uptime %, p50/p95 latency, outages and a 24-hour hourly chart) computed from 7-day on-device hourly aggregates kept alongside History.
- **Multiple targets & fallback** – Google connectivity check, Cloudflare trace and six regional/global presets, plus custom HTTPS URLs (up to 3 extra targets with multi-target fallback on, 5 without — 6 targets in total) that can be added, removed and reordered.
- **Adaptive guardian modes** – Adaptive, Radio warm, Gaming and Power saver scheduling, with per-target jitter history.
- **Guards & quiet hours** – pause monitoring on Wi-Fi-only networks, metered networks or battery saver, or restrict it to a configurable quiet-hours schedule (times validated live in Settings).
- **Reliability controls** – partial wake lock while monitoring, instant probe on both network loss and availability, optional **Start on boot** (default OFF), notification permission status and notification/battery-optimisation shortcuts, recovery alerts, configurable log retention, **diagnostics export**, **Reconnect now** and **Reset session**.
- **Tamil & English UI** – full Tamil translation, Android 13+ per-app language support and an in-app language selector; **System / Dark / Light** theme, optional **AMOLED pure-black** mode and Material You **dynamic colour**.
- **Backup V2 & in-app update check** – settings export/import covers every option and can optionally embed session history and logs in one plain-text file (auto-backup stays OFF). **Check for updates** queries the public GitHub releases API, compares versions and shows release notes in a dialog.
- **Tiny data footprint** – `HEAD` requests by default, with a capped `GET` fallback (max 4 KB) only when a server rejects `HEAD`; TCP mode skips HTTP entirely.
- **Private by design** – no accounts, no ads, no analytics, no trackers. All stats, logs, history, health aggregates and ad-block rules stay in local app storage. See [PRIVACY.md](PRIVACY.md).
- **Modern Android stack** – Kotlin, Jetpack Compose, Material 3, coroutines, `LifecycleService`, OkHttp, adaptive launcher icon with a monochrome themed layer, Android 8.0+ (API 26+), targetSdk 36. Pure logic, probing, ad-block DNS parsing and UI are covered by JVM, MockWebServer, Robolectric and Compose tests.

---

## Screenshots

Illustrative mockups generated by [`scripts/generate_assets.py`](scripts/generate_assets.py) (actual device UI may vary). The launcher/store icon is generated from `design/icon-source.png` by [`scripts/generate_icon.py`](scripts/generate_icon.py). More assets — social preview banner, Play Store icon (512×512), adaptive icon preview, feature graphic (1024×500) and an animated `home.gif` — live in [`docs/assets/`](docs/assets).

<p align="center">
  <img src="docs/assets/screenshots/home.png" width="18%" alt="Home screen" />
  <img src="docs/assets/screenshots/logs.png" width="18%" alt="Logs screen" />
  <img src="docs/assets/screenshots/history.png" width="18%" alt="History screen" />
  <img src="docs/assets/screenshots/shield.png" width="18%" alt="Ad block shield screen" />
  <img src="docs/assets/screenshots/settings.png" width="18%" alt="Settings screen" />
</p>

---

## Screens

| Screen | What it shows |
| --- | --- |
| **Home** | Scrollable dashboard: brand header, expressive mascot (tap for three cute reactions; fourth tap unlocks a Founder Mode Easter egg) + status headline, Keep-Alive switch card, current session card (status label, outage guard protection countdown or last recovered outage, network kind/state, quality score, primary target status, session loss, captive portal warning, failure reason, pause/guard notice, live timers, latency, rolling loss, jitter, DNS/TCP/TLS/TTFB breakdown, latency trend sparkline), Target/Method/Response bytes/Samples cards, per-target checks, recent sessions and a response-bytes note. |
| **Logs** | Searchable connection log list (`MM-dd HH:mm:ss [TYPE] message`) with category filter chips (All / Probes / Network / Events), **Share**, **Copy**, **Export** (system file picker) and **Clear**; retention is configurable in Settings (100 / 300 / 1000 lines). |
| **History** | **Health overview** (Last 24 hours / Last 7 days: uptime %, p50/p95 latency, outages + total downtime, 24-hour hourly bar chart), summaries of the last **50** sessions (start, duration, probes, average latency, loss %, score, outage count/time, network kind, interrupted marker) and **Export CSV**, **Export JSON** and **Clear**. |
| **Shield** | Ad block status (Protecting / Starting / Off, last error), enable switch with Android VPN consent, blocked / allowed / total query counters and Reset, filter strength (Standard / Strict), upstream DNS (Cloudflare / Google / Quad9), allowlist and custom blocklist text fields with **Save rules**, recently blocked domains and a privacy note. Long-pressing the Shield tab icon in the bottom navigation plays a glow-and-wiggle animation only. |
| **Settings** | Wrapping interval chips; target presets + validated custom HTTPS URL field; additional targets list with add/remove/reorder; guardian mode chips; multi-target fallback; **Probe** mode (HTTPS / TCP) and timeout; **Smart guards** (Wi-Fi only, metered, battery saver, quiet-hours schedule); **Reliability** (notification permission status, system settings shortcuts, instability/outage/recovery alerts, alert sound & vibration, opt-in start on boot, log retention); **Maintenance** (Reconnect now, Reset session, Export diagnostics, Check for updates); **Backup & data** (export/import settings with optional history & logs, clear history); **Appearance & language** (System / English / தமிழ், System / Dark / Light theme, AMOLED pure black, dynamic colour) and the Behavior checklist. |

Bottom navigation switches between **Home**, **Logs**, **History**, **Shield** and **Settings**. The tune icon on the Home screen also opens Settings. The app draws edge-to-edge and is fully scrollable on small screens and large font scales. It also provides a Quick Settings tile, a home screen widget and static launcher shortcuts.
---

## How it works

### Keep-alive service

Tapping the Home switch calls `ContextCompat.startForegroundService()` with `NetworkGuardianService`. The service:

1. Creates a low-importance notification channel (`NetKeeper monitoring`) and silence-capable alert channels (`NetKeeper alerts` / `NetKeeper silent alerts`), and shows an ongoing notification with **Reconnect** and **Stop** actions plus the latest status, network kind and target host.
2. Acquires a partial wake lock (`NetKeeper:guardian`) so probes keep running while the screen is off, and releases it when monitoring stops or the service is destroyed.
3. Writes a **heartbeat** timestamp (`last_heartbeat`) when it starts, after every probe, and every 10 s while waiting between probes.
4. Registers a default `ConnectivityManager.NetworkCallback` that persists transport type (Wi-Fi, Mobile data, Ethernet, VPN, Other) and validated state immediately. Stale `onLost` events for a network already replaced by a handover (Wi-Fi ↔ mobile) are ignored, and both loss and availability wake the probe loop immediately instead of waiting for the next scheduled delay. The initial state is read from `ConnectivityManager.activeNetwork` on service creation.
5. Runs a coroutine loop on `Dispatchers.IO`:
   - probes the target list (only the first two targets while offline or after three consecutive failures, to fail fast),
   - updates rolling loss (last 20 probes), session loss, per-target jitter (last 30 latency samples for the responding target), quality score, status and the latency trend samples,
   - writes the snapshot to `SharedPreferences` (`pinger_preferences`),
   - prepends a log line naming the method and the responding target or event,
   - sends a throttled instability alert (max once per 2 minutes per episode) when the state becomes `UNSTABLE` or `RECOVERING`, and escalates once to the outage-specific alert when protection starts, if enabled,
   - updates the notification, widget and Quick Settings tile,
   - waits for the next delay in ≤ 500 ms slices so a network change can interrupt it.

### Outage guard and sticky session restore

- A failed probe while the default network is lost (`OUTAGE`) or on the third consecutive failure with a stale interface enters **Outage guard**: `status = OUTAGE`, `outage_started_at` is stored, an `[OUTAGE]` event is logged, and the session keeps running. NetKeeper never stops the session automatically during an outage.
- While protected, probes back off gently: 5 s for the first retries, then 10 s, 20 s and 30 s (capped). A connectivity callback still triggers an immediate probe. Counters, bytes, latency samples, rolling results and session start time stay in place, and the foreground notification, alert, Home, widget and tile show the protected state.
- A 5-minute protection window (`OUTAGE_HOLD_MS`) is displayed as a live countdown on Home and in the notification; if the drop lasts longer, the session is still preserved and an "extended outage" notice is shown.
- When a probe succeeds, NetKeeper logs `[RECOVERED] … session preserved` with the outage duration, updates `last_outage_ms`, increments `outage_count` and resumes normal scheduling immediately.
- If Android restarts the sticky service with a null intent, `startMonitoring(resume = true)` restores persisted session totals, successes, bytes, latency sum/count/samples, rolling results, consecutive failures, score, last latency and outage state, logs `[RESUME]`, and continues the same session. Explicit **Start** actions still begin a fresh session, and a null-intent restart when monitoring was explicitly disabled stops cleanly.

Stopping or resetting the session records a `SessionSummary` (start time, duration, probes, average latency, loss %, score) into the last-10 session history. A **Reconnect now** notification action, a **Start** shortcut, the Quick Settings tile, the widget or (optionally, default OFF) `BootReceiver` after reboot can start/restart monitoring as well.

Turning the switch off (or pressing **Stop** in the notification) cancels the loop, clears `monitoring_enabled`, releases the wake lock and stops the foreground service. Destroying the service keeps `monitoring_enabled` and persisted counters intact so Android can resume the session via `START_STICKY`, and releases the wake lock.

The UI uses a single `SharedPreferences.OnSharedPreferenceChangeListener` to refresh instead of per-screen polling loops. A lightweight 2-second ticker only re-evaluates the heartbeat: the service is shown as **active** when `monitoring_enabled` is true and `last_heartbeat` is either absent (older installs) or no more than **120 seconds** old (`HEARTBEAT_STALE_MS`; the heartbeat is refreshed every 10 s while idle). If the service is truly dead, the Home switch falls back to OFF after the stale threshold.

### Probe behaviour

- Only **HTTPS** URLs are accepted for HTTPS mode (the manifest also disables cleartext traffic); **TCP connect** mode is an optional lower-data alternative that checks whether the target host accepts a connection on port 443.
- Each target is probed in parallel (`ProbeEngine`) with a configurable **2 / 3.5 / 5 / 8 s** timeout (default **3.5 s**).
- In HTTPS mode a probe sends `HEAD` first (connect/read/write timeout bounded by the selected probe timeout, redirects followed, no cache).
- If the server replies `405 Method Not Allowed` or `501 Not Implemented`, the probe retries with `GET`, sending `Range: bytes=0-1023` and `Accept-Encoding: identity`, and reads at most **4096 bytes**.
- Any HTTP status in **200–399** counts as reachable **only when the final URL stays on the same host (ignoring a leading `www.`) and scheme**. A redirect to another host or to HTTP is treated as a probable **captive portal**: the probe is flagged `captivePortal`, counted as a failure (not reachable), shows a warning on Home and logs a `[PORTAL]` event. Network errors, timeouts and invalid URLs count as failures.
- Failures are classified as `DNS`, `TIMEOUT`, `TLS`, `CONNECT`, `NETWORK`, `HTTP` (4xx/5xx), `CAPTIVE_PORTAL` or `INVALID`, stored with the latest snapshot (`last_failure_reason`) and shown on Home, in logs and in per-target checks.
- An OkHttp `EventListener` records DNS, TCP, TLS and TTFB timings for the latest HTTPS probe.
- With **Use multi-target fallback** enabled (default), the service probes your selected target, up to 3 additional custom targets, plus `connectivitycheck.gstatic.com/generate_204` and `cloudflare.com/cdn-cgi/trace`, de-duplicated and capped at **6 targets**. The two fallback slots are always reserved, so extra URLs can never push them out. The first reachable result (in target order) is reported; the primary target's own reachability is shown as `REACHABLE` / `UNREACHABLE`. If every target fails, the first result is used. Disable the switch to probe only your selected and additional targets (up to 5 extras).

### Status values

| Status | Meaning |
| --- | --- |
| `READY` | No probe has completed yet. |
| `CONNECTED` | Reachable with a quality score of 60 or more. |
| `DEGRADED` | Reachable, but the quality score is below 60. |
| `UNSTABLE` | The latest probe failed while the default network still looks connected. |
| `RECOVERING` | Two consecutive probes failed; fast recovery checks are active. |
| `OUTAGE` | The default network was lost, or three consecutive probes failed on a stale interface. Outage guard keeps the session alive with gentle backoff; Home/notification/widget/tile show the protected state. |

### Quality score (0–100)

Only a successful probe earns points; a failed probe scores 0. The scoring, scheduling, jitter and loss formulas live in `PingerMath.kt` and are unit-tested.

| Component | Points |
| --- | --- |
| Latency | `< 60 ms` → 40 · `< 120 ms` → 30 · `< 250 ms` → 18 · otherwise 8 |
| Jitter | `< 10 ms` → 30 · `< 30 ms` → 22 · `< 70 ms` → 12 · otherwise 4 |
| Loss | `30 − min(rolling loss, 30)` (so 0% loss → 30, 30%+ loss → 0) |

- `rolling loss` = failed probes in the last 20 × 100 ÷ window size.
- `session loss` = failed probes since the service started × 100 ÷ total probes (rounded).
- `jitter` = average absolute difference between consecutive latency samples over the last 30 successful timings **for the target that responded**. Fallback responses therefore do not mix their timings into another target's jitter history.
- The Home sparkline shows the last up to 30 successful latencies of the selected (reported) response, which may include fallback responses if the primary target failed.

### Delay between probes

| Condition | Delay |
| --- | --- |
| State `OUTAGE` (network lost / 3+ failures) | 5 s for first retries, then 10 s, 20 s, 30 s (capped; network callback probes immediately) |
| Last probe failed or score `< 55` | 5 s |
| Mode `ADAPTIVE`, score `>= 90` | 30 s |
| Mode `ADAPTIVE`, otherwise | Selected interval (5–120 s; default 15 s) |
| Mode `RADIO_WARM` | 8 s |
| Mode `GAMING` | 10 s |
| Mode `POWER` | 30 s |

Interval presets in Settings: **Turbo** (5 s), **Fast** (10 s), **Balanced** (15 s, default), **Saver** (30 s); saved intervals are clamped to 5–120 s.

**Smart guards** pause probes while a guard condition is active and resume automatically when it clears: Wi-Fi-only networks (`wifi_only`), metered networks (`pause_metered`), battery saver (`pause_battery_saver`) and a quiet-hours schedule (`schedule_enabled`, default 08:00–23:00, supports overnight windows). Home and the widget show the active pause reason.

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

Custom URLs are trimmed and saved only when they start with `https://`, are longer than 8 characters, parse as a valid URI and have a non-blank host. Invalid input shows an inline error and highlights the field; a valid save shows a **Target saved** toast. Fast.com is included for Netflix-route reachability; the app does **not** run a speed test.

### Logs

Log lines look like (the timestamp includes the date, `MM-dd HH:mm:ss`):

```text
01-02 14:05:31  [CONNECTED]  HEAD https://connectivitycheck.gstatic.com/generate_204 · 42 ms · rolling loss 0% · jitter 3ms · score 100
01-02 14:05:26  [ADBLOCK]  Blocked ads.example.net
01-02 14:05:18  [NETWORK]  Wi-Fi available
01-02 14:04:59  [RECOVERY]  Manual network revalidation started
01-02 14:04:40  [OUTAGE]  Network lost — outage guard protecting session for 5m 0s
01-02 14:04:10  [RESUME]  Service restarted — session preserved (42 probes kept)
01-02 14:03:40  [STATS]  Session counters reset
```

- `NETWORK` events are recorded when the default network becomes available, is lost (with the outage-guard note), or during handover.
- `PORTAL` is recorded when a captive portal redirect is detected.
- `OUTAGE` is recorded when Outage guard starts protecting a session; `RECOVERED` is recorded with the outage duration when the network returns.
- `RESUME` is recorded when a sticky service restart restores the persisted session.
- `RECOVERY` is recorded when **Reconnect now** is used (`ACTION_FORCE_RECONNECT`).
- `STATS` is recorded when **Reset session** is used (`ACTION_RESET_STATS`).
- `ADBLOCK` records filter reloads and blocked-domain events (throttled to one line per minute while blocking continues), and ad-block errors are reported on Shield.
- Each probe line names the method and the target that produced the reported result.
- Logs are stored newest-first in the app's private `SharedPreferences`, limited to the configured retention (**100 / 300 / 1000** lines, default **300**). The Logs screen supports text **search**, category filter chips (All / Probes / Network / Events), **Copy**, **Share** (subject `NetKeeper connection logs`), **Export** via the system file picker (`netkeeper-logs.txt`) and **Clear**.

### Notification & reliability controls

- Channel: `NetKeeper monitoring` (low importance). Alert channels: `NetKeeper alerts` (default importance, sound + vibration) and `NetKeeper silent alerts` (low importance, no sound/vibration), selected by Settings → Reliability → **Alert sound & vibration**.
- Ongoing notification titled **NetKeeper**, subtext **Adaptive network guardian**, with the latest status line including network kind and target host (e.g. `CONNECTED · 42 ms · score 100 · Wi-Fi · example.com`), plus **Reconnect** and **Stop** actions.
- The notification icon is the S monogram (`ic_s_monogram`).
- **Widget:** `NetKeeperWidgetProvider` shows status, latency/score and a Start/Stop toggle, switching to an `OUTAGE` / "Session protected · waiting for network" display while Outage guard is active; **Quick Settings tile:** `KeepAliveTileService` toggles monitoring and its content description reports when Outage guard is active; **app shortcuts:** Start monitoring, Stop monitoring and View logs (`res/xml/shortcuts.xml`).
- **Instability & outage alerts:** when state becomes `UNSTABLE` or `RECOVERING`, a throttled notification fires once per episode (max once per `ALERT_THROTTLE_MS = 120 s`) if **Instability alerts** is enabled. Entering `OUTAGE` escalates once to a dedicated "Network dropped — session protected" alert and ongoing notification text with the remaining protection time. Tapping opens Logs.
- **Start on boot** (default OFF): when enabled and monitoring was on, `BootReceiver` restarts the foreground service after `BOOT_COMPLETED` or app update. If ad blocking was enabled and VPN consent is still granted, it also restarts the ad-block service.
- **Recovery alerts:** when a session recovers from an outage and **Recovery notifications** is enabled (default ON), an alert reports the recovered connection and outage duration.
- **Notification permission:** Settings → Reliability shows whether notifications are enabled; on Android 13+ the permission is requested when you first start monitoring or enable ad blocking, not on app launch.
- **Log retention:** choose 100 / 300 / 1000 lines; trimming applies immediately and on every new log line.
- **Maintenance → Export diagnostics** writes `netkeeper-diagnostics.txt` via the system file picker containing monitoring settings/state, ad-block status/counters, health aggregates and recent log lines (nothing is uploaded).
- **Maintenance → Check for updates** queries the public GitHub releases API in-app, compares the latest tag with the installed version, shows release notes in a dialog and opens the release page in the browser on request; errors are shown inline. The request sends no identifiers beyond standard HTTPS metadata.
- Settings → **Reliability** shows whether notifications are enabled for NetKeeper and provides two buttons:
  - **Notification settings** → opens the system notification settings for the app (`ACTION_APP_NOTIFICATION_SETTINGS`).
  - **Battery optimisation** → opens the system battery-optimisation list (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`, falling back to general Settings).
- Settings → **Maintenance**:
  - **Reconnect now** → `ACTION_FORCE_RECONNECT`: restarts the probe loop, clears the rolling windows and logs a `RECOVERY` event (also starts monitoring if it was off).
  - **Reset session** → `ACTION_RESET_STATS`: zeroes counters, response bytes, quality score, latency trend and rolling windows, removes the stats keys from `SharedPreferences`, logs `[STATS] Session counters reset`, and restarts the loop if monitoring was running.

### DNS ad blocker (Shield)

- `AdBlockVpnService` is a local `VpnService` (also a `specialUse` foreground service) started only when you enable **Ad block** on the Shield tab after granting Android's VPN consent dialog. If consent is missing or revoked, the error is recorded and shown on Shield.
- The tunnel is deliberately tiny: virtual address `10.111.222.1/30`, DNS server `10.111.222.2`, and a single route for `10.111.222.2/32`. Only DNS packets addressed to the virtual resolver enter the tunnel; app/browsing traffic is never routed, inspected or proxied.
- For each DNS query, the rule engine checks the domain against the allowlist first (allowlist wins, including subdomains), then the custom blocklist and the selected bundled list (exact or parent-domain match). Blocked queries are answered immediately with `NXDOMAIN` and counted + recorded in the recent-blocked list (last 20).
- Allowed queries are forwarded from the device over a protected UDP socket (`VpnService.protect`) to the selected upstream — Cloudflare `1.1.1.1`, Google `8.8.8.8` or Quad9 `9.9.9.9` — with a 2.5 s timeout; the response is relayed back through the tunnel. If the upstream fails, the query is answered with `SERVFAIL` rather than leaking to another resolver.
- Bundled offline lists (no runtime downloads): `assets/adblock_standard.txt` (85,916 domains, StevenBlack/hosts-based) and `assets/adblock_strict.txt` (235,137 domains, adds Block List Project tracking and scam lists). Attribution is in `assets/THIRD_PARTY_FILTERS.txt` and both files are generated by `scripts/generate_adblock_lists.py`.
- Changing filter, upstream, allowlist or custom rules saves the configuration and sends `ACTION_RELOAD` when the shield is running: the service loads the new rules and swaps the tunnel without clearing `ad_block_enabled` or dropping the foreground notification. A generation token ensures an old worker/heartbeat can never clobber the new tunnel, engine, counters or notification.
- Stats (blocked / allowed / total, recently blocked domains) are flushed periodically, survive restarts and can be reset from Shield. `[ADBLOCK]` log lines are throttled while blocking continues. The foreground notification shows blocked/allowed counts and a **Stop** action; turning the shield off always stops the service, even if it is still starting.
- Limits: only apps that use the system DNS resolver are filtered — apps with hard-coded DNS-over-HTTPS/TLS (DoH/DoT) servers can bypass local DNS filtering. Android allows only one active VPN at a time, so enabling another VPN app pauses NetKeeper's shield. The shield is off by default.

### Health dashboard and session history

- Every completed probe updates lightweight hourly aggregates (`health_stats`, kept for 7 days): probe/outage counts, outage duration and a 6-bucket latency histogram. No per-probe browsing data or domains are stored.
- History computes **Last 24 hours** and **Last 7 days** uptime %, p50/p95 latency, outage count and total outage time, plus a 24-hour hourly bar chart. Clearing history also clears the health aggregates; the same aggregates are folded into `netkeeper-diagnostics.txt`.
- Session summaries store start time, duration, probes, successes, loss %, average latency, score, outage count, outage duration, network kind and an interrupted marker; up to **50** sessions are kept. Clear on History (or Settings → Clear history) removes them.
- Export offers **CSV** (`netkeeper-history.csv`) and **JSON** (`netkeeper-history.json`) via the system file picker. When a sticky service restores a session after an interruption, the new snapshot replaces the earlier interrupted snapshot for the same start time, so resumed sessions never appear twice.

### Launcher icon

- Adaptive icon (`mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`) generated from the supplied artwork (`design/icon-source.png`) by `scripts/generate_icon.py`: `#020A22` background colour, foreground PNG layers in `drawable-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}`, and a `<monochrome>` layer (`ic_launcher_monochrome.xml`) for themed icons on Android 13+.
- The same script writes the 512×512 Play Store icon (`docs/assets/play-icon-512.png`, `fastlane/.../icon.png`) and the adaptive preview strip (`docs/assets/icon-preview.png`).
- The in-app brand mark and notification icon continue to use `drawable/ic_s_monogram.xml`.

---

## Install

1. Download the latest APK from the [**Releases**](../../releases/latest) page (`NetKeeper-v2.6.0-premium.apk`).
2. **Updates:** v2.6.0 installs in place over v2.5.0, v2.4.0, v2.3.0 or any other release-signed build. **Coming from v2.2.0 or older (including original SAYYXF PINGER)?** Uninstall the old app once — those builds were debug-signed with a different key per CI run, so Android cannot update them in place.
3. On your Android device (Android 8.0 / API 26 or newer), allow installation from the source you downloaded from, then open the APK.
4. Launch **NetKeeper**, allow notifications on Android 13+ (needed for the ongoing status notification), and flip the switch on the Home screen. To block ads locally, open the **Shield** tab, turn on **Enable ad blocking** and accept Android's VPN connection request (DNS filtering only).

### Which APK is which?

| Asset | Notes |
| --- | --- |
| `NetKeeper-v2.6.0-premium.apk` | Latest build (`v2.6.0`): R8-minified release build from GitHub Actions, **release-signed** with the NetKeeper release keystore. Version `2.6.0-premium`, versionCode `260`, app name **NetKeeper**. |
| `NetKeeper-v2.6.0.aab` | Android App Bundle for Play Store upload (same version, signed with the release upload key). |
| `NetKeeper-v2.5.0-premium.apk` | [v2.5.0 release](../../releases/tag/v2.5.0) – release-signed. Version `2.5.0-premium`, versionCode `250`. |
| `NetKeeper-v2.5.0.aab` | App Bundle from the v2.5.0 release. |
| `NetKeeper-v2.4.0-premium.apk` | [v2.4.0 release](../../releases/tag/v2.4.0) – release-signed. Version `2.4.0-premium`, versionCode `240`. |
| `NetKeeper-v2.4.0.aab` | App Bundle from the v2.4.0 release. |
| `NetKeeper-v2.3.0-premium.apk` | [v2.3.0 release](../../releases/tag/v2.3.0) – release-signed. Version `2.3.0-premium`, versionCode `230`. |
| `NetKeeper-v2.3.0.aab` | App Bundle from the v2.3.0 release. |
| `NetKeeper-v2.2.0-premium.apk` | [v2.2.0 release](../../releases/tag/v2.2.0) – debug-signed. Version `2.2.0-premium` (versionCode 22). |
| `NetKeeper-v2.1.0-premium.apk` | [v2.1.0 release](../../releases/tag/v2.1.0) – first release under the NetKeeper name. Version `2.1.0-premium` (versionCode 21), debug-signed. |
| `SAYYXF-PINGER-v2.0.0-premium.apk` | [v2.0.0 release](../../releases/tag/v2.0.0) – the original APK as shared by the author under the old SAYYXF PINGER name. Built as a debug variant (`app_debug`), debug-signed and `android:debuggable="true"`, version `2.0.0-premium` (versionCode 20). |
| `SAYYXF-PINGER-v2.0.0-premium-rebuilt-debug.apk` | [v2.0.0 release](../../releases/tag/v2.0.0) – rebuild of the old SAYYXF PINGER source, debug-signed. |

**Release signing certificate (v2.3.0+):** SHA-256 `8A:F2:C6:EA:AF:2E:44:9C:6C:D8:2D:4B:39:DC:54:02:8C:36:8A:14:34:49:C2:13:1A:BB:50:3A:AA:E1:52:89`. Verify an APK with `apksigner verify --print-certs NetKeeper-v2.6.0-premium.apk`; the keystore itself is stored only in GitHub Actions secrets and never committed.

---

## Build from source

### Requirements

- JDK 17
- Android SDK with **platform 37.0** (`platforms;android-37.0`) and **build-tools 36.0.0** (or newer)
- Git

The project uses Gradle 9.3.1 (wrapper included), Android Gradle Plugin 9.1.0, Kotlin 2.4.0 and Compose BOM 2026.12.00.

### Debug APK & unit tests

```bash
git clone https://github.com/sayyxf/NetKeeper.git
cd NetKeeper
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

Tests cover `PingerMath` (quality score, probe delays, timeout presets, guards/schedule math, jitter, rolling/session loss, outage status/backoff/hold window, fallback-slot retention, session-resume decision), URL validation, settings backup V2/validation, log parser/filter (including outage/recovery/resume events), session history CSV/JSON and interrupted-snapshot replacement, health aggregates, update checker/version comparison, probe failure classification, formatting helpers, OkHttp probe behavior with MockWebServer + TLS (HEAD/GET fallback, HTTPS/TCP modes, timeouts, errors, captive portal), DNS rule/packet parsing, ad-block engine/controller/diagnostics under Robolectric, Robolectric localization/snapshot parsing (including outage fields), mascot mood/headline mapping and tap-reaction/Easter egg sequence, and Compose UI tests for the History screen, Home outage-protection state, mascot reactions and Founder Mode dialog, and Shield icon long-press animation; no device or emulator is required. CI also runs `lintDebug`.

### Release APK/AAB with signing

Release builds are **R8-minified with resource shrinking** and use `targetSdk = 36`. Signing is configured in `app/build.gradle.kts` from environment variables and falls back to debug signing when they are absent:

```bash
export NETKEEPER_KEYSTORE_FILE="$PWD/netkeeper-release.jks"
export NETKEEPER_KEYSTORE_PASSWORD='…'
export NETKEEPER_KEY_ALIAS=netkeeper
export NETKEEPER_KEY_PASSWORD='…'
./gradlew assembleRelease bundleRelease
```

Outputs: `app/build/outputs/apk/release/app-release.apk` and `app/build/outputs/bundle/release/app-release.aab`.

1. Create a release keystore **once** and keep it safe (never commit it; losing it breaks in-place updates for installed users):

   ```bash
   keytool -genkeypair -v -keystore netkeeper-release.jks -alias netkeeper \
     -keyalg RSA -keysize 4096 -validity 10000
   ```

2. In GitHub, add the repository secrets `NETKEEPER_KEYSTORE_BASE64` (base64 of the `.jks`), `NETKEEPER_KEYSTORE_PASSWORD`, `NETKEEPER_KEY_ALIAS` and `NETKEEPER_KEY_PASSWORD` (see [CONTRIBUTING.md](CONTRIBUTING.md)).

3. Verify the signature:

   ```bash
   "$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs \
     app/build/outputs/apk/release/app-release.apk
   ```

### Versioning

The build derives `versionName` and `versionCode` from a git tag `vX.Y.Z` on a clean checkout (`X.Y.Z-premium`, versionCode `X*100 + Y*10 + Z`), falling back to the in-development version (`2.6.0-premium`, 260) on dirty working trees and `main` branch commits. `./gradlew :app:printVersion` prints the resolved values.

### GitHub Actions

Every push to `main`, pull request and version tag triggers [`.github/workflows/build.yml`](.github/workflows/build.yml), which:

- sets up JDK 17, the Android SDK packages and Gradle dependency caching (`gradle/actions/setup-gradle`);
- decodes the release keystore from secrets when configured;
- for version tags, verifies that the tag-derived version matches `CHANGELOG.md`;
- runs `ktlintCheck testDebugUnitTest lintDebug assembleDebug assembleRelease bundleRelease`;
- uploads `NetKeeper-debug-apk`, `NetKeeper-release-artifacts` (APK + AAB) and the lint report;
- for version tags, creates the GitHub release with `NetKeeper-<tag>-premium.apk` and `NetKeeper-<tag>.aab` using `docs/release-notes-<tag>.md` when present (or generated notes otherwise). Existing releases are left untouched.

The repository also ships [Dependabot](.github/dependabot.yml) and [Renovate](renovate.json) configs and a Gradle version catalog (`gradle/libs.versions.toml`).

> **Note:** The original SAYYXF PINGER APK (v2.0.0) was built with an older toolchain (Compose 1.7.6 / Material3 1.3.1 / Activity 1.10.0 / Lifecycle 2.8.7 / Core 1.15.0). This source tree reproduces the same app behaviour under the NetKeeper name with many improvements, built with the newer toolchain listed above, so CI APKs are not byte-for-byte identical to the original APK.

---

## Permissions

| Permission | Why it is used |
| --- | --- |
| `INTERNET` | Send HTTPS/TCP reachability probes, check GitHub releases when you tap Check for updates, and forward allowed DNS queries to the selected upstream resolver when ad blocking is enabled. |
| `ACCESS_NETWORK_STATE` | Read transport type and network capabilities via `ConnectivityManager`. |
| `POST_NOTIFICATIONS` | Show the ongoing foreground-service notifications (monitoring and ad block) and optional alerts (Android 13+). |
| `FOREGROUND_SERVICE` | Run the monitor and the optional ad-block service as foreground services. |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Required on Android 14+ for the declared `specialUse` foreground service subtypes (`User-started HTTPS reachability monitoring`, `User-started local DNS ad filtering`). |
| `WAKE_LOCK` | Holds a partial wake lock (`NetKeeper:guardian`) only while monitoring is switched on, so probes continue with the screen off. Released when monitoring stops or the service is destroyed. |
| `RECEIVE_BOOT_COMPLETED` | Optional: restarts monitoring after reboot only when the user enabled “Start monitoring after reboot” (default OFF) and monitoring was on; restarts ad blocking after reboot when it was enabled and VPN consent is still granted. |
| `BIND_VPN_SERVICE` (service permission, not requested at runtime) | Required by Android for the optional local `VpnService` used for DNS filtering. VPN access requires the user's explicit system consent dialog. |

There is no location access, no storage access (file exports use the Storage Access Framework) and no accessibility service. The monitoring service only starts when you switch it on (or when the opt-in boot receiver restarts it after a reboot). The ad-block VPN service starts only after you enable it on Shield and grant Android's VPN consent.

## Privacy

See **[PRIVACY.md](PRIVACY.md)** for the full policy. In short:

- No accounts, sign-in, ads, analytics, crash reporters or tracking libraries.
- Probe requests go only to the HTTPS/TCP targets you select (plus the built-in Google/Cloudflare fallback targets when multi-target fallback is on). As with any HTTPS request, those servers can see your IP address.
- **Ad block** is off by default and optional. When enabled, the local VPN tunnel handles only DNS packets addressed to the virtual resolver `10.111.222.2`; browsing traffic is never proxied, inspected or sent to the developer. Blocked domains are answered locally with `NXDOMAIN`; allowed lookups are forwarded directly from your device to the resolver you pick (Cloudflare, Google or Quad9), whose privacy policy applies. Filter lists are bundled offline — nothing is downloaded at runtime.
- Latency, loss, jitter, score, response-byte counters, latency samples, phase timings, per-target results, logs, session history, health aggregates and ad-block configuration/stats are stored only in the app's private `SharedPreferences` (`pinger_preferences`). Android auto-backup is disabled (`allowBackup="false"`).
- Clearing app data, using **Clear** on Logs/History, **Clear history** in Settings, **Reset** on Shield or **Reset session** removes the stored data. Logs/History/settings/diagnostics exports are written only when you tap Export and pick a destination with the system file picker.
- **Check for updates** sends a single request from the app to the public GitHub releases API (`api.github.com`) and shows the result in-app; the request contains no account or device identifiers added by NetKeeper.

## Limitations

- **Not ICMP ping** – timings include TCP/TLS setup and HTTP response time for an HTTPS request.
- **Not a traffic VPN, proxy or packet accelerator** – the optional VPN tunnel is a local DNS filter only; NetKeeper does not route, compress, inspect or prioritise your browsing traffic.
- **Ad block coverage** – DNS filtering only affects apps that use the system DNS resolver. Apps with hard-coded DNS-over-HTTPS/TLS servers can bypass it, and Android permits only one active VPN at a time (another VPN app pauses the shield). Blocklists are bundled at build time and do not update at runtime; use the allowlist if a site breaks.
- **Health aggregates** – uptime and percentiles are computed from hourly buckets kept for 7 days; they are indicative summaries, not exact per-probe audits, and are cleared when you clear history.
- **OEM battery optimisation** – some manufacturers aggressively stop background services even with a wake lock and foreground notification. Use Settings → Reliability → Battery optimisation if monitoring stops unexpectedly.
- **Server behaviour** – some servers block `HEAD`, rate-limit automated probes or sit behind CDNs/captive portals, which can affect results. The `GET` fallback is capped at a few kilobytes, but actual traffic depends on the server and network.
- **Response bytes are partial** – the counter includes only bytes read from `GET` fallback responses; `HEAD` response headers, TLS and connection overhead are not counted.
- **Wake lock scope** – the partial wake lock keeps the CPU awake for probe scheduling and Outage guard keeps the session protected while the service runs, but the OS, force-stop or aggressive OEM battery manager can still stop the service; the heartbeat indicator will then show monitoring as OFF after ~120 s. Use Settings → Reliability → Battery optimisation if monitoring stops unexpectedly.
- **Outage guard scope** – Outage guard protects the session, counters and service through multi-minute network drops and resumes automatically; it cannot keep a connection that the OS itself has torn down, and a force-stop always ends the session. The 5-minute countdown is a protection display window — sessions are kept beyond it until you stop or reset them.
- **Older debug-signed APKs** – releases before v2.3.0 were debug-signed with a new key per CI run, so uninstall any older build once before installing v2.6.0. Releases from v2.3.0 onward share the stable release key and update in place (v2.6.0 installs directly over v2.5.0, v2.4.0 and v2.3.0).
- **Tamil translations** – all UI strings are localized in `values-ta`, contributed on a best-effort basis; technical terms (DNS, TCP, TLS, HTTP, TTFB, Wi-Fi, etc.) remain in English.
- **Captive portal heuristic** – a redirect to another host or HTTP is treated as a portal; unusual servers that intentionally redirect probes to a different host will be marked unreachable. Choose a direct HTTPS endpoint for those servers.
- **Screenshots** – 5 illustrative mockups live in `docs/assets/screenshots/`; capture real device screenshots with `./gradlew connectedDebugAndroidTest` or manually before Play Store submission.

---

## Project structure

```text
NetKeeper/
├── .github/
│   ├── workflows/build.yml              # CI: tests, lint, debug+release APK/AAB, tag release
│   ├── dependabot.yml
│   ├── ISSUE_TEMPLATE/
│   └── PULL_REQUEST_TEMPLATE.md
├── app/
│   ├── build.gradle.kts                 # version catalog, signing config, R8, targetSdk 36
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # localeConfig, tile, widget, VPN service, boot receiver, shortcuts
│       │   ├── assets/
│       │   │   ├── adblock_standard.txt # 85,916 domains (StevenBlack-based)
│       │   │   ├── adblock_strict.txt   # 235,137 domains (+ tracking and scam lists)
│       │   │   └── THIRD_PARTY_FILTERS.txt
│       │   ├── java/com/netoptimizer/app/
│       │   │   ├── MainActivity.kt      # Activity, navigation (5 tabs), intents, preferences listener
│       │   │   ├── LocaleHelper.kt      # In-app language override (system/en/ta)
│       │   │   ├── adblock/             # AdBlockRules, AdBlockEngine, AdBlockController, AdBlockVpnService
│       │   │   ├── data/                # HomeSnapshot, LogEntry/LogParser, SessionHistory, TargetResult,
│       │   │   │                        # SettingsBackup, HealthStats, UpdateChecker, DiagnosticsReport
│       │   │   ├── service/
│       │   │   │   ├── NetworkGuardianService.kt  # Foreground service, alerts, guards, health, state
│       │   │   │   ├── ProbeEngine.kt             # OkHttp HTTPS + TCP probe, failure classification, timings
│       │   │   │   ├── PingerMath.kt              # Pure scoring/scheduling/guards/schedule/targets logic
│       │   │   │   ├── KeepAliveTileService.kt    # Quick Settings tile
│       │   │   │   └── BootReceiver.kt            # Opt-in start on boot (monitor + ad block)
│       │   │   ├── ui/                  # Components, Mascot, HomePage, LogsPage, HistoryPage, ShieldPage,
│       │   │   │   │                    # SettingsPage, theme/Theme.kt (dark/light/AMOLED/dynamic colour)
│       │   │   ├── util/                # UrlValidation, Format helpers, NetworkLabels
│       │   │   └── widget/NetKeeperWidgetProvider.kt
│       │   └── res/
│       │       ├── drawable/            # ic_s_monogram, widget shapes, ic_launcher_monochrome
│       │       ├── drawable-{m,h,xh,xxh,xxxh}dpi/  # generated adaptive foreground layers
│       │       ├── layout/widget_netkeeper.xml
│       │       ├── mipmap-anydpi-v26/{ic_launcher,ic_launcher_round}.xml
│       │       ├── values/{colors,strings,themes}.xml
│       │       ├── values-ta/strings.xml
│       │       └── xml/{locales_config,shortcuts,netkeeper_widget_info}.xml
│       └── test/java/com/netoptimizer/app/
│           ├── UrlValidationTest.kt
│           ├── RobolectricAndroidTest.kt
│           ├── ShieldNavIconTest.kt
│           ├── adblock/                  # AdBlockRulesTest, RobolectricAdBlockTest
│           ├── data/                     # CoreLogicTest, HealthStatsTest, SettingsBackupV2Test, UpdateCheckerTest
│           ├── service/                  # PingerMathTest, PingerMathExtraTest, PingerMathV25Test, OutageGuardTest, ProbeEngineTest
│           ├── ui/                       # HistoryPageComposeTest, HomePageOutageComposeTest, HomePageEasterEggComposeTest, MascotTest
│           └── util/FormatTest.kt
├── design/                              # icon-source.png (supplied launcher artwork)
├── docs/                                # PLAY_STORE.md, FDROID.md, release notes, assets
├── fastlane/metadata/android/en-US/     # Store listings, changelogs & images (F-Droid/IzzyOnDroid/Play)
├── scripts/
│   ├── generate_icon.py                 # Adaptive layers, store icon and preview from design/icon-source.png
│   ├── generate_adblock_lists.py        # Builds the bundled offline filter assets
│   └── generate_assets.py               # Store/social mockups, feature graphic and home.gif
├── gradle/libs.versions.toml            # Version catalog
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper/
├── CHANGELOG.md
├── CONTRIBUTING.md
├── PRIVACY.md
├── README.md
├── renovate.json
└── LICENSE
```

### SharedPreferences keys (`pinger_preferences`)

| Key | Type | Meaning |
| --- | --- | --- |
| `monitoring_enabled` | Boolean | Whether the keep-alive service should be running. |
| `last_heartbeat` | Long | Epoch millis of the last service start/probe/idle tick; older than 120 s means the service is treated as stopped. |
| `interval_seconds` | Int | Base interval for Adaptive mode (default 15; clamped 5–120). |
| `target_url` | String | Selected primary target. |
| `guardian_mode` | String | `ADAPTIVE`, `RADIO_WARM`, `GAMING` or `POWER`. |
| `multi_target` | Boolean | Probe fallback targets in parallel (default true). |
| `probe_mode`, `probe_timeout_ms` | String / Int | `https` (default) or `tcp`; timeout in ms (default 3500; presets 2000 / 3500 / 5000 / 8000). |
| `last_status`, `last_latency`, `last_method`, `last_target`, `primary_status`, `last_failure_reason` | String | Latest probe snapshot (`last_target` is the target that produced the reported result; failure reason is classified, e.g. `TIMEOUT`, `DNS`, `TLS`). |
| `total_probes`, `successful_probes`, `packet_loss`, `session_packet_loss`, `jitter`, `quality_score` | Int | Latest counters. |
| `network_state`, `network_kind` | String | Latest connectivity callback state. |
| `data_used_bytes` | Long | Response bytes read from `GET` fallback responses (shown as **Response bytes**). |
| `latency_samples` | String | Comma-separated last up to 30 latencies (ms) for the Home sparkline. |
| `connection_logs`, `log_retention` | String / Int | Newline-separated log lines (retention 100 / 300 / 1000, default 300). |
| `alert_enabled`, `alert_sound`, `recovery_alert` | Boolean | Instability/outage alert ON/OFF, sound & vibration toggle and recovery notification toggle (defaults true). |
| `start_on_boot` | Boolean | Opt-in restart after reboot (default false). |
| `wifi_only`, `pause_metered`, `pause_battery_saver` | Boolean | Smart guard switches (default false). |
| `schedule_enabled`, `schedule_start_minutes`, `schedule_end_minutes` | Boolean / Int | Quiet-hours schedule (default 08:00–23:00, stored as minutes since midnight). |
| `pause_reason` | String | Current guard/schedule pause reason, empty when not paused. |
| `app_language` | String | `system`, `en` or `ta`. |
| `theme_mode`, `pure_black`, `dynamic_color` | String / Boolean | `system` / `dark` / `light` (default `dark`), AMOLED pure black and Material You dynamic colour (default false). |
| `custom_targets` | String | Newline-separated additional HTTPS target URLs (up to 6 total targets). |
| `captive_portal` | Boolean | Whether the latest probe flagged a probable captive portal. |
| `target_results`, `dns_ms`, `tcp_ms`, `tls_ms`, `ttfb_ms` | String / Int | Latest per-target results (with failure reason) and phase timings (`-1` when unavailable). |
| `session_started_at`, `last_probe_at`, `next_probe_at` | Long | Epoch millis for live session timers on Home. |
| `outage_started_at`, `last_outage_ms`, `outage_total_ms` | Long | Start of the active outage (0 when online), duration of the last recovered outage and total downtime in the session. |
| `outage_count` | Int | Number of recovered outages in the current session. |
| `consecutive_failures`, `latency_sum_ms`, `latency_sample_count`, `rolling_results` | Int / Long / String | Persisted session continuity fields restored after a sticky service restart. |
| `last_checkpoint_at`, `last_checkpoint_total` | Long / Int | Periodic interrupted-session checkpoint (used to avoid duplicate history rows on resume). |
| `session_history` | String | Newline-separated `startedAt\|duration\|total\|success\|loss\|avgLatency\|score\|outageCount\|outageSeconds\|networkKind\|interrupted` rows (max 50, legacy 7-field rows still decoded). |
| `health_stats` | String | 7-day hourly health aggregates (probe/outage counts, uptime milliseconds, 6-bucket latency histogram). |
| `ad_block_enabled` | Boolean | Whether the DNS ad blocker should be running (default false). |
| `ad_block_filter`, `ad_block_upstream` | String | `standard` (default) or `strict`; `cloudflare` (default), `google` or `quad9`. |
| `ad_block_allowlist`, `ad_block_blocklist` | String | Newline-separated allowlist and custom blocklist domains. |
| `ad_block_running`, `ad_block_heartbeat` | Boolean / Long | Whether the VPN service reports running and its last heartbeat (stale after 30 s). |
| `ad_block_blocked_count`, `ad_block_allowed_count`, `ad_block_total_count` | Int | Live ad-block counters since last reset. |
| `ad_block_recent_domains`, `ad_block_last_error` | String | Recently blocked domains (up to 20) and last start/tunnel error shown on Shield. |

---

## தமிழ்

**NetKeeper** (முன்பு **SAYYXF PINGER**) — உங்கள் இணைய இணைப்பு உயிர்ப்புடன் இருக்க உதவும், தனியுரிமைக்கு மரியாதை தரும் லேசான Android செயலி. Kotlin மற்றும் Jetpack Compose (Material 3) மூலம் உருவாக்கப்பட்டது. `2.1.0-premium` பதிப்பில் ஆப்ஸின் பெயர் SAYYXF PINGER-லிருந்து NetKeeper என மாற்றப்பட்டது; தற்போதைய பதிப்பு **`2.6.0-premium`** (tagged build versionCode 260).

### முக்கிய அம்சங்கள்

- **ஒரே ஒரு ஸ்விட்ச்** — Home திரையில் Keep-Alive ஸ்விட்சை ஆன் செய்தால் foreground சேவை தொடங்கி, HTTPS மூலம் இணைப்பை தொடர்ந்து சோதிக்கும். Quick Settings tile, home screen widget, app shortcuts (Start / Stop / Logs), notification-ல் **Reconnect** பட்டன் ஆகியவற்றிலும் இருந்து கட்டுப்படுத்தலாம்.
- **Ad Block Shield (உள்ளூர் DNS வடிகட்டி)** — புதிய **Shield** தாவலில் ஆன் செய்யலாம். சாதனத்திலேயே சேமிக்கப்பட்ட **Standard** (85,916 domains) அல்லது **Strict** (235,137 domains) பட்டியலைக் கொண்டு விளம்பரம், tracker, scam domains-ஐ DNS மட்டத்தில் தடுக்கும். தடுக்கப்பட்ட domain-களுக்கு உடனே `NXDOMAIN`; மற்ற lookup-கள் Cloudflare / Google / Quad9-க்கு மட்டும் அனுப்பப்படும். VPN tunnel `10.111.222.2` DNS-க்கு மட்டுமே — உலாவல் traffic எப்போதும் proxy ஆகாது. Android VPN consent, allowlist, custom blocklist (subdomain match), நேரடி blocked/allowed/query எண்ணிக்கைகள், சமீபத்தில் தடுக்கப்பட்ட domains, Stop பட்டனுடன் foreground notification, `[ADBLOCK]` logs, reboot-க்குப் பிறகு மீண்டும் தொடங்கும் விருப்பம் ஆகியவை உண்டு. இயல்பாக OFF. Bottom navigation-ல் Shield ஐகானை நீண்ட நேரம் அழுத்தினால் glow-and-wiggle animation மட்டும் இயங்கும் (page, message அல்லது Easter egg கிடையாது).
- **Outage Guard (பல நிமிட துண்டிப்பு பாதுகாப்பு)** — நெட்வொர்க் திடீரென விலகினால் NetKeeper `OUTAGE` நிலைக்கு மாறி, foreground சேவை, wake lock, அமர்வு கவுண்டர்கள் மற்றும் latency வரலாற்றை தொடர்ந்து பாதுகாக்கும். 5 விநாடி → 10 → 20 → 30 விநாடி என மெதுவாக மீண்டும் சோதித்து, நெட்வொர்க் திரும்பியதும் உடனே தொடரும்; `[OUTAGE]` / `[RECOVERED]` log உடன் துண்டிப்பு கால அளவு பதிவாகும். Home-ல் 5 நிமிட பாதுகாப்பு countdown (அதற்கு மேல் extended அறிவிப்பு), கடைசி துண்டிப்பு மீட்பு தகவல், alert/notification/widget/tile-ல் பாதுகாப்பு நிலை ஆகியவை காட்டப்படும். அமர்வு ஒருபோதும் தானாக நிறுத்தப்படாது.
- **Sticky session restore** — Android சேவையை மறுதொடக்கம் செய்தாலும், சேமிக்கப்பட்ட totals, வெற்றிகள், bytes, latency samples, rolling results மற்றும் outage நிலை மீட்டெடுக்கப்படும்.
- **நேரடி அளவீடுகள்** — Latency, rolling loss, jitter, session loss, target, HTTP method, response bytes, samples, 0–100 Quality Score, கண்காணிப்பு நேரம், அடுத்த சோதனை countdown, target-வாரியான முடிவுகள், outage பாதுகாப்பு தகவல் மற்றும் DNS / TCP / TLS / TTFB breakdown.
- **Latency Trend Graph** — கடைசி 30 அளவீடுகளின் latency மாற்றத்தை Home திரையில் சிறிய graph ஆகக் காட்டும் (TalkBack description உடன்).
- **Expressive Network Mascot** — புதிதாக வரையப்பட்ட vector Canvas கேரக்டர்: ஒளிரும் aura, antenna + signal arcs, headset pods, gradient capsule உடல், கண் சிமிட்டும் தெளிவான கண்கள், புருவங்கள், கன்னங்கள், மனநிலைக்கு ஏற்ப வாய்; 7 மனநிலைகள் (happy / calm / ready / tired / worried / determined / protected) — sparkles, வியர்வைத் துளி அல்லது Outage Guard shield badge; TalkBack விளக்கம் உண்டு. Home-ல் மாஸ்காட்டைத் தட்டினால் 3 க்யூட் ரியாக்ஷன்கள் (இதயங்களுடன் சிரிப்பு, கண் சிமிட்டல், நட்சத்திரக் கண்கள்); 4-வது தட்டில் மறைந்திருக்கும் **Founder Mode** Easter egg (கிரீடம் + கான்ஃபெட்டி).
- **Captive portal கண்டறிதல்** — வேறு host-க்கோ HTTP-க்கோ redirect ஆனால் captive portal எனக் குறிக்கப்பட்டு, வெற்றியாகக் கணக்கிடப்படாமல் `[PORTAL]` log உடன் எச்சரிக்கை காட்டப்படும்.
- **நிலையற்ற தன்மை & outage எச்சரிக்கைகள்** — `UNSTABLE` / `RECOVERING` ஆனால் notification (2 நிமிடத்திற்கு ஒருமுறை மட்டும்); `OUTAGE` தொடங்கும்போது தனி "நெட்வொர்க் துண்டானது — அமர்வு பாதுகாப்பில்" எச்சரிக்கை; ON/OFF மற்றும் ஒலி/அதிர்வு தனி toggle.
- **Logs** — தேதி + நேர முத்திரையுடன் (`MM-dd HH:mm:ss`) பதிவுகள்; தேடல், வகை வடிகட்டிகள் (அனைத்தும் / சோதனைகள் / நெட்வொர்க் / நிகழ்வுகள்), **Copy**, **Share**, **Export** (கோப்பாக) மற்றும் **Clear**. சேமிப்பு வரம்பு 100 / 300 / 1000 வரிகள் (இயல்பு 300).
- **Session History & Health Dashboard** — கடைசி **50** அமர்வுகளில் காலம், சோதனைகள், சராசரி latency, இழப்பு %, மதிப்பெண், outage எண்ணிக்கை/நேரம், network வகை, interrupted குறி; **CSV** மற்றும் **JSON** ஏற்றுமதி. History திரையில் **கடந்த 24 மணி / 7 நாள்** uptime %, p50/p95 latency, outages மற்றும் 24-மணி hourly chart (7 நாள் hourly aggregates சாதனத்திலேயே).
- **Probe முறை & failure காரணங்கள்** — HTTPS அல்லது TCP connect probe; 2 / 3.5 / 5 / 8 விநாடி timeout; DNS, timeout, TLS, connect, network, HTTP 4xx/5xx, captive portal, invalid ஆகிய தோல்விக் காரணங்கள் Home, logs, target checks-ல் காட்டப்படும்.
- **Smart guards & quiet hours** — Wi-Fi only, metered, battery saver நிலைகளில் தானாக pause; அல்லது 08:00–23:00 (மாற்றக்கூடிய) quiet-hours schedule. Schedule நேரங்கள் Settings-ல் உடனே சரிபார்க்கப்படும்.
- **Targets** — Google, Cloudflare, Dialog, SLT-MOBITEL, Hutch, Fast.com, Microsoft, Apple ஆகிய presets; சரிபார்க்கப்பட்ட சொந்த HTTPS URL மற்றும் கூடுதல் target-களை சேர்/நீக்கு/வரிசைமாற்று (multi-target fallback ஆன் ஆனால் கூடுதல் 3, ஆஃப் ஆனால் 5 — மொத்தம் அதிகபட்சம் 6; fallback இடங்கள் எப்போதும் ஒதுக்கப்படும்).
- **Guardian modes** — Adaptive, Radio warm, Gaming, Power saver; multi-target fallback; target-வாரியான jitter.
- **Reliability** — Screen off ஆனாலும் probes தொடர partial wake lock; நெட்வொர்க் விலகினாலும்/கிடைத்தாலும் உடனே probe; Wi-Fi ↔ mobile handover-ல் பழைய `onLost` புறக்கணிக்கப்படும்; notification permission நிலை மற்றும் settings shortcuts; recovery notification toggle; log retention; **Export diagnostics**; **Reconnect now**, **Reset session**, **Check for updates** (in-app GitHub releases சோதனை); விருப்பமான **Start on boot** (இயல்பாக OFF).
- **Backup V2, themes & language** — எல்லா அமைப்புகளையும் விருப்பமாக session history மற்றும் logs உடன் ஒரே கோப்பாக ஏற்றுமதி/இறக்குமதி (auto-backup OFF); **தமிழ் / English / System** மொழி தேர்வு (உடனே மாறும், Android 13+ per-app language); **System / Dark / Light** theme, விருப்பமான **AMOLED முழு கருப்பு** மற்றும் dynamic colour.
- **Heartbeat கண்காணிப்பு** — சேவை தொடங்கும்போது, ஒவ்வொரு சோதனைக்குப் பிறகும், மற்றும் காத்திருக்கும்போது 10 விநாடிக்கு ஒருமுறையும் heartbeat புதுப்பிக்கப்படும்; சேவை உண்மையில் நின்றால் 120 விநாடிகளுக்குப் பிறகு UI அதை OFF ஆகக் காட்டும்.
- **புதிய launcher icon** — வழங்கப்பட்ட artwork-ல் இருந்து உருவாக்கப்பட்ட adaptive foreground/background layers, monochrome themed icon (Android 13+), புதிய Play Store icon மற்றும் previews (`scripts/generate_icon.py`).
- **முழுமையான தனியுரிமை** — விளம்பரம் இல்லை, analytics இல்லை, கணக்கு இல்லை; எல்லா தரவும் (அளவீடுகள், logs, history, health, ad block விதிகள்) சாதனத்திலேயே. ad block இயல்பாக OFF; DNS-only tunnel உலாவல் traffic-ஐ proxy ஆகாது. விவரங்கள்: [PRIVACY.md](PRIVACY.md).

### எப்படி வேலை செய்கிறது?

- சேவை தொடங்கும் போது ongoing notification காட்டும் (அதில் **Reconnect** மற்றும் **Stop** பட்டன்கள், network வகை மற்றும் target host உடன்). சேவை தொடங்கும்போது, ஒவ்வொரு சோதனைக்குப் பிறகும், காத்திருக்கும்போது 10 விநாடிக்கு ஒருமுறையும் `last_heartbeat` பதிவாகும்.
- ஒவ்வொரு சோதனையும் OkHttp மூலம் முதலில் `HEAD` request அனுப்பும்; சர்வர் `405` அல்லது `501` திருப்பினால் மட்டும் `GET` (அதிகபட்சம் 4 KB) முயற்சிக்கும். 200–399 HTTP நிலைகள் **அதே host/scheme-ல்** முடிந்தால் மட்டுமே வெற்றி; வேறு host/HTTP-க்கு redirect ஆனால் captive portal என flag ஆகி தோல்வி.
- சோதனை தோல்வியடைந்தால் அல்லது score 55-க்கும் குறைவாக இருந்தால் அடுத்த சோதனை 5 விநாடிகளில்; Adaptive mode-ல் score 90-க்கு மேல் இருந்தால் 30 விநாடிகள் இடைவெளி. **Outage** நிலையில் 5 → 10 → 20 → 30 விநாடிகள் (அதிகபட்சம்) மெதுவான backoff; நெட்வொர்க் callback வந்தால் உடனே சோதனை.
- **Outage Guard:** நெட்வொர்க் விலகியதும் (அல்லது தொடர்ச்சியாக 3 சோதனைகள் தோல்வி) `OUTAGE` நிலைக்கு மாறும்; 5 நிமிட பாதுகாப்பு countdown காட்டும், counters/service தொடர்ந்து இயங்கும், 5 நிமிடம் கடந்தாலும் அமர்வு பாதுகாக்கப்பட்டு extended அறிவிப்பு காட்டும்; நெட்வொர்க் திரும்பியதும் `[RECOVERED]` log உடன் தானாகத் தொடரும். சேவை மறுதொடக்கம் ஆனால் சேமித்த அமர்வு `[RESUME]` log உடன் மீட்டெடுக்கப்படும்.
- **Status:** `READY` (இன்னும் சோதனை இல்லை), `CONNECTED` (score ≥ 60), `DEGRADED` (score < 60), `UNSTABLE` (கடைசி சோதனை தோல்வி), `RECOVERING` (தொடர்ச்சியாக 2 தோல்விகள் — விரைவு சோதனைகள் நடக்கும்), `OUTAGE` (நெட்வொர்க் இல்லை / 3+ தொடர் தோல்விகள் — Outage Guard அமர்வைப் பாதுகாக்கிறது).
- **Quality Score:** Latency (அதிகபட்சம் 40) + Jitter (அதிகபட்சம் 30) + Loss (அதிகபட்சம் 30); தோல்வியடைந்த சோதனைக்கு 0.
- **Response bytes:** `GET` fallback-ல் படிக்கப்பட்ட bytes மட்டுமே கணக்கிடப்படும்; `HEAD` headers மற்றும் connection overhead சேர்க்கப்படாது.

### நிறுவுதல்

1. [Releases](../../releases/latest) பக்கத்திலிருந்து `NetKeeper-v2.6.0-premium.apk`-ஐ பதிவிறக்கவும் (Android 8.0 / API 26 அல்லது அதற்கு மேல் தேவை).
2. v2.3.0 அல்லது அதற்குப் பிந்தைய **NetKeeper** பதிப்பு (v2.4.0, v2.5.0 உட்பட) இருந்தால் நேரடியாக update ஆகும் (அதே release key). v2.2.0 அல்லது அதற்கு முந்தைய பதிப்பு / பழைய **SAYYXF PINGER** (debug-signed) நிறுவியிருந்தால் முதலில் அதை ஒருமுறை uninstall செய்யவும்.
3. APK-ஐ திறந்து நிறுவவும்; Android 13+ இல் notification அனுமதி வழங்கவும்.
4. Home திரையில் உள்ள ஸ்விட்சை ஆன் செய்யவும். சேவை நின்றால் Settings → Reliability → Battery optimisation-ல் NetKeeper-ஐ விலக்கவும்.

### முக்கிய குறிப்பு

இது **ICMP ping அல்ல** — HTTPS request-க்கான நேரத்தை அளக்கிறது. இது உலாவல் traffic-க்கான VPN, proxy அல்லது packet accelerator அல்ல (ad block VPN tunnel DNS-க்கு மட்டுமே); ISP latency-ஐ குறைக்கவோ throttling-ஐ தவிர்க்கவோ முடியாது. Ad block DNS-ஐ மட்டுமே வடிகட்டும் — DoH/DoT பயன்படுத்தும் apps அதைத் தவிர்க்கலாம், Android-ல் ஒரே நேரத்தில் ஒரு VPN மட்டுமே இயங்கும். சில உற்பத்தியாளர்களின் battery optimisation சேவையை நிறுத்தலாம்; அப்படியானால் Settings → Reliability பகுதியைப் பயன்படுத்தவும். Fast.com target-ஐ சேர்த்திருப்பதால் வேகம் (speed test) அளக்கப்படுவதில்லை.

### ஆதாரக் குறியீட்டை build செய்ய

```bash
git clone https://github.com/sayyxf/NetKeeper.git
cd NetKeeper
./gradlew testDebugUnitTest lintDebug assembleDebug
```

வெளியீடு: `app/build/outputs/apk/debug/app-debug.apk`. தேவைகள்: JDK 17, Android SDK platform 37.0 + build-tools 36.0.0. Signed release APK/AAB, release keystore, tests, CI மற்றும் Play Store/F-Droid தகவல்களுக்கு மேலே உள்ள English பகுதியையும் [CONTRIBUTING.md](CONTRIBUTING.md), [docs/PLAY_STORE.md](docs/PLAY_STORE.md), [docs/FDROID.md](docs/FDROID.md) ஆகியவற்றையும் பார்க்கவும்.

---

## Author

**Sayyaf** ([@sayyxf](https://github.com/sayyxf))

- Package: `com.netoptimizer.app`
- App name: **NetKeeper** (formerly SAYYXF PINGER)
- Version: `2.6.0-premium` (versionCode 260 on tagged builds)
- Min SDK: 26 (Android 8.0) · Target SDK: 36 · Compile SDK: 37

## License

[MIT](LICENSE) © 2027 Sayyaf (sayyxf)

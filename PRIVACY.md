# NetKeeper Privacy Policy

**Effective date:** 2 January 2027 · **Applies to:** NetKeeper (`com.netoptimizer.app`), version 2.6.0-premium and newer sources in this repository.

NetKeeper is a local network keep-alive, HTTPS reachability monitor and optional on-device DNS ad blocker. It is designed to work without accounts, ads, analytics or tracking.

## Summary

- **No data is sent to the developer.** NetKeeper has no backend server, no sign-in, no analytics SDK and no crash reporter.
- **No ads or third-party trackers.**
- **All measurements, logs, session history, health aggregates, ad-block stats and settings stay on your device** in the app's private storage.
- **Network requests go only to the monitoring targets you choose** (plus the built-in Google/Cloudflare fallback targets when multi-target fallback is enabled), **to the DNS resolver you select only when the optional ad blocker is on**, and — only when you tap **Check for updates** — to the public GitHub releases API.
- **Exports are user-initiated.** Logs, session history (CSV/JSON), settings backups and diagnostics files are written only when you tap Export/Copy/Share and pick a destination via Android's system UI.

## What the app stores on your device

NetKeeper saves the following in its private `SharedPreferences` file (`pinger_preferences`), which is readable only by the app (Android auto-backup is disabled with `allowBackup="false"`):

| Data | Purpose |
| --- | --- |
| Settings | Keep-alive interval, primary target URL, up to 6 custom/fallback target URLs, guardian mode, multi-target fallback, probe mode (HTTPS/TCP) and timeout, smart guard switches (Wi-Fi only, metered, battery saver), quiet-hours schedule, instability/outage/recovery alert switches and sound toggle, log retention, opt-in start-on-boot flag, app language, theme mode, AMOLED pure-black and dynamic-colour flags, monitoring on/off flag and last service heartbeat timestamp. |
| Measurements | Latest status, latency, rolling loss, session loss, jitter, quality score, probe counts, response bytes read, captive portal flag, classified failure reason, up to 30 recent latency samples for the trend sparkline, latest per-target results, outage counters and latest DNS/TCP/TLS/TTFB timings. |
| Session metadata | Session start time, next-probe time, last-probe time, checkpoint counters and up to 50 recent session summaries (start time, duration, probe counts, average latency, loss %, quality score, outage count and duration, network kind, interrupted marker). |
| Health aggregates | Up to 7 days of hourly buckets containing probe/outage counts, uptime and outage milliseconds, and a 6-bucket latency histogram. No per-probe browsing history or domains are kept. |
| Network state | Transport type (Wi-Fi, Mobile data, Ethernet, VPN, Other) and validated/connected/lost state reported by Android's `ConnectivityManager`. |
| Connection logs | Recent event lines (timestamps, probe results, network changes, captive portal, outage/recovery, recovery/stats, ad-block events), limited to 100 / 300 / 1000 lines (default 300). |
| Ad-block settings & stats | Enabled flag, filter strength (`standard`/`strict`), upstream resolver (`cloudflare`/`google`/`quad9`), allowlist and custom blocklist domains, running flag, last heartbeat, blocked/allowed/total query counters, recently blocked domains (up to 20) and last error message. |
| Temporary export state | Only while a backup import/export, history export, log export or diagnostics export is in progress; the resulting file is written to the location you pick with Android's file picker. |

You can erase measurements at any time with **Reset session** in Settings, erase logs with **Clear** on the Logs screen, erase session history and health aggregates with **Clear** on History or **Clear history** in Settings, reset ad-block counters with **Reset** on Shield, or delete everything by clearing the app's storage / uninstalling the app. **Share**, **Copy**, **Export** (logs/history/settings/diagnostics) only run when you explicitly tap them and choose a destination app or file location.

## Network requests

- When monitoring is active, NetKeeper periodically sends HTTPS `HEAD` requests (and, only if a server replies `405` or `501`, a `GET` request capped at 4 KB) — or a TCP connection check when you select TCP mode — to your selected target URL and additional targets, plus `https://connectivitycheck.gstatic.com/generate_204` and `https://www.cloudflare.com/cdn-cgi/trace` when multi-target fallback is on.
- Redirects to a different host or to HTTP are detected locally as a probable captive portal and marked as unreachable instead of being counted as a successful probe.
- Those requests contain no account identifiers or device identifiers added by NetKeeper. Like any HTTPS/TCP connection, the target servers can see your IP address and standard protocol metadata, and their own privacy policies apply.
- The custom URL feature lets you send probes to any HTTPS endpoint you choose. You are responsible for that endpoint.
- **Ad block (off by default):** when you enable it and grant Android's VPN consent, Android routes DNS queries addressed to the virtual resolver `10.111.222.2` through the local `VpnService`. NetKeeper answers blocked domains locally with `NXDOMAIN`; allowed lookups are forwarded from your device over a protected UDP socket to the upstream resolver you choose — Cloudflare (`1.1.1.1`), Google (`8.8.8.8`) or Quad9 (`9.9.9.9`). That resolver can see your IP address and the domains you look up, and its own privacy policy applies. Only DNS packets for the virtual resolver are routed through the tunnel; your browsing traffic is never proxied, inspected, logged or sent to the developer. Filter lists are bundled in the APK; nothing is downloaded at runtime.
- **Check for updates** (only when you tap it) sends a request to `https://api.github.com/repos/sayyxf/NetKeeper/releases/latest` and shows release notes in-app. The request contains no account or device identifiers added by NetKeeper; GitHub's privacy policy applies. No update check runs automatically in the background.
- The app contains no other network code and contacts no developer-operated servers.

## Permissions

| Permission | Use |
| --- | --- |
| `INTERNET` | Send HTTPS/TCP reachability probes to your selected targets, perform the user-initiated update check, and forward allowed DNS queries when ad blocking is enabled. |
| `ACCESS_NETWORK_STATE` | Read transport type and validated state via `ConnectivityManager`. |
| `POST_NOTIFICATIONS` | Show the ongoing monitor and ad-block notifications and optional alerts (Android 13+). |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Run the user-started monitoring service and optional DNS ad-block service with ongoing notifications. |
| `WAKE_LOCK` | Hold a partial wake lock only while monitoring is switched on, so probes keep running with the screen off. |
| `RECEIVE_BOOT_COMPLETED` | Restart monitoring after reboot **only** if you enabled “Start monitoring after reboot” (default OFF) and monitoring was on; restart ad blocking after reboot only if it was enabled and VPN consent is still granted. |
| `BIND_VPN_SERVICE` (service-level) | Required by Android for the optional local `VpnService` that filters DNS. VPN access always requires your explicit system consent dialog. |

NetKeeper does **not** request location, storage, contacts, camera, microphone or accessibility permissions. File exports use Android's Storage Access Framework, so the app never needs broad storage access. The app does **not** use `QUERY_ALL_PACKAGES` or inspect other apps' traffic.

## Notifications

The ongoing monitoring notification shows status, latency, quality score, network kind and target host, with Stop and Reconnect actions. Optional instability/outage alerts are throttled and can be switched off or set to silent; recovery notifications can be switched off separately. The ad-block notification (only while you enable the shield) shows filter strength and blocked/allowed counts with a Stop action. On Android 13+ notification permission is requested when you first start monitoring or enable ad blocking.

## Data sharing and sale

NetKeeper does not collect, transmit, sell, rent or share personal data with the developer or any third party. Share/Copy/Export actions hand text or files to an app or location you choose via Android's system UI. DNS queries you allow while ad blocking is on are forwarded to the resolver you selected, as described above.

## Children

NetKeeper is a general-purpose network utility and is not directed at children. It does not knowingly collect any personal information.

## Changes

Changes to this policy will be published in this repository. Material changes will be noted in the release notes of the relevant version.

## Contact

Questions about privacy can be raised via GitHub Issues at <https://github.com/sayyxf/NetKeeper/issues>.

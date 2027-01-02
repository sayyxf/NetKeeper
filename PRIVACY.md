# NetKeeper Privacy Policy

**Effective date:** 2 January 2027 · **Applies to:** NetKeeper (`com.netoptimizer.app`), version 2.4.0-premium and newer sources in this repository.

NetKeeper is a local network keep-alive and HTTPS reachability monitor. It is designed to work without accounts, ads, analytics or tracking.

## Summary

- **No data is sent to the developer.** NetKeeper has no backend server, no sign-in, no analytics SDK and no crash reporter.
- **No ads or third-party trackers.**
- **All measurements, logs, session history and settings stay on your device** in the app's private storage.
- **Network requests go only to the monitoring targets you choose** (plus the built-in Google/Cloudflare fallback targets when multi-target fallback is enabled) and, if you tap **Check for updates**, to GitHub in your browser.
- **Exports are user-initiated.** Logs, session history CSV and settings files are written only when you tap Export/Copy/Share and pick a destination via Android's system UI.

## What the app stores on your device

NetKeeper saves the following in its private `SharedPreferences` file (`pinger_preferences`), which is readable only by the app (Android auto-backup is disabled with `allowBackup="false"`):

| Data | Purpose |
| --- | --- |
| Settings | Keep-alive interval, primary target URL, up to 6 custom/fallback target URLs, guardian mode, multi-target fallback, instability alert ON/OFF and sound toggle, opt-in start-on-boot flag, app language, pure-black theme flag, monitoring on/off flag and last service heartbeat timestamp. |
| Measurements | Latest status, latency, rolling loss, session loss, jitter, quality score, probe counts, response bytes read, captive portal flag, up to 30 recent latency samples for the trend sparkline, latest per-target results, and latest DNS/TCP/TLS/TTFB timings. |
| Session metadata | Session start time, next-probe time, last-probe time and up to 10 recent session summaries (start time, duration, probe counts, average latency, loss %, quality score). |
| Network state | Transport type (Wi-Fi, Mobile data, Ethernet, VPN, Other) and validated/connected/lost state reported by Android's `ConnectivityManager`. |
| Connection logs | Up to 300 recent event lines (timestamps, probe results, network changes, captive portal, recovery/stats events). |

You can erase measurements at any time with **Reset session** in Settings, erase logs with **Clear** on the Logs screen, erase session history with **Clear** on History or **Clear history** in Settings, or delete everything by clearing the app's storage / uninstalling the app. **Share**, **Copy**, **Export** (logs/settings/CSV) only run when you explicitly tap them and choose a destination app or file location.

## Network requests

- When monitoring is active, NetKeeper periodically sends HTTPS `HEAD` requests (and, only if a server replies `405` or `501`, a `GET` request capped at 4 KB) to your selected target URL and additional targets, plus `https://connectivitycheck.gstatic.com/generate_204` and `https://www.cloudflare.com/cdn-cgi/trace` when multi-target fallback is on.
- Redirects to a different host or to HTTP are detected locally as a probable captive portal and marked as unreachable instead of being counted as a successful probe.
- Those requests contain no account identifiers or device identifiers added by NetKeeper. Like any HTTPS connection, the target servers can see your IP address and standard HTTP/TLS request metadata, and their own privacy policies apply.
- The custom URL feature lets you send probes to any HTTPS endpoint you choose. You are responsible for that endpoint.
- **Check for updates** opens `https://github.com/sayyxf/NetKeeper/releases/latest` in your browser; no data is sent by the app itself.
- The app contains no other network code.

## Permissions

| Permission | Use |
| --- | --- |
| `INTERNET` | Send HTTPS reachability probes to your selected targets. |
| `ACCESS_NETWORK_STATE` | Read transport type and validated state via `ConnectivityManager`. |
| `POST_NOTIFICATIONS` | Show the ongoing keep-alive notification and optional instability alerts (Android 13+). |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Run the user-started monitoring service with an ongoing notification. |
| `WAKE_LOCK` | Hold a partial wake lock only while monitoring is switched on, so probes keep running with the screen off. |
| `RECEIVE_BOOT_COMPLETED` | Restart monitoring after reboot **only** if you enabled “Start monitoring after reboot” (default OFF) and monitoring was on. |

NetKeeper does **not** request location, storage, contacts, camera, microphone or accessibility permissions. File exports use Android's Storage Access Framework, so the app never needs broad storage access.

## Notifications

The ongoing monitoring notification shows status, latency, quality score, network kind and target host, with Stop and Reconnect actions. Optional instability alerts fire when the connection becomes UNSTABLE or RECOVERING, are throttled to one alert per 2 minutes per episode, and can be switched off (or set to silent without sound/vibration) in Settings.

## Data sharing and sale

NetKeeper does not collect, transmit, sell, rent or share personal data with the developer or any third party. Share/Copy/Export actions hand text or files to an app or location you choose via Android's system UI.

## Children

NetKeeper is a general-purpose network utility and is not directed at children. It does not knowingly collect any personal information.

## Changes

Changes to this policy will be published in this repository. Material changes will be noted in the release notes of the relevant version.

## Contact

Questions about privacy can be raised via GitHub Issues at <https://github.com/sayyxf/NetKeeper/issues>.

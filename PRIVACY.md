# NetKeeper Privacy Policy

**Effective date:** 2 January 2027 · **Applies to:** NetKeeper (`com.netoptimizer.app`), version 2.2.0-premium and newer sources in this repository.

NetKeeper is a local network keep-alive and HTTPS reachability monitor. It is designed to work without accounts, ads, analytics or tracking.

## Summary

- **No data is sent to the developer.** NetKeeper has no backend server, no sign-in, no analytics SDK and no crash reporter.
- **No ads or third-party trackers.**
- **All measurements and logs stay on your device** in the app's private storage.
- **Network requests go only to the monitoring targets you choose** (plus the built-in Google/Cloudflare fallback targets when multi-target fallback is enabled).

## What the app stores on your device

NetKeeper saves the following in its private `SharedPreferences` file (`pinger_preferences`), which is readable only by the app (Android auto-backup is disabled with `allowBackup="false"`):

| Data | Purpose |
| --- | --- |
| Settings | Keep-alive interval, target URL, guardian mode, multi-target fallback switch, monitoring on/off flag and last service heartbeat timestamp. |
| Measurements | Latest status, latency, rolling loss, session loss, jitter, quality score, probe counts, response bytes read, and up to 30 recent latency samples for the trend sparkline. |
| Network state | Transport type (Wi-Fi, Mobile data, Ethernet, VPN, Other) and validated/connected/lost state reported by Android's `ConnectivityManager`. |
| Connection logs | Up to 300 recent event lines (timestamps, probe results, network changes, recovery/stats events). |

You can erase measurements at any time with **Reset session** in Settings, erase logs with **Clear** on the Logs screen, or delete everything by clearing the app's storage / uninstalling the app. The **Share** button on the Logs screen shares log text only when you explicitly tap it and choose a destination app.

## Network requests

- When monitoring is active, NetKeeper periodically sends HTTPS `HEAD` requests (and, only if a server replies `405` or `501`, a `GET` request capped at 4 KB) to your selected target URL, plus `https://connectivitycheck.gstatic.com/generate_204` and `https://www.cloudflare.com/cdn-cgi/trace` when multi-target fallback is on.
- Those requests contain no account identifiers or device identifiers added by NetKeeper. Like any HTTPS connection, the target servers can see your IP address and standard HTTP/TLS request metadata, and their own privacy policies apply.
- The custom URL feature lets you send probes to any HTTPS endpoint you choose. You are responsible for that endpoint.
- The app contains no other network code.

## Permissions

| Permission | Use |
| --- | --- |
| `INTERNET` | Send HTTPS reachability probes to your selected targets. |
| `ACCESS_NETWORK_STATE` | Read transport type and validated state via `ConnectivityManager`. |
| `POST_NOTIFICATIONS` | Show the ongoing keep-alive notification (Android 13+). |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Run the user-started monitoring service with an ongoing notification. |
| `WAKE_LOCK` | Hold a partial wake lock only while monitoring is switched on, so probes keep running with the screen off. |

NetKeeper does **not** request location, storage, contacts, camera, microphone or accessibility permissions, and has no boot receiver.

## Data sharing and sale

NetKeeper does not collect, transmit, sell, rent or share personal data with the developer or any third party. The Share button hands log text to an app you choose via Android's system share sheet.

## Children

NetKeeper is a general-purpose network utility and is not directed at children. It does not knowingly collect any personal information.

## Changes

Changes to this policy will be published in this repository. Material changes will be noted in the release notes of the relevant version.

## Contact

Questions about privacy can be raised via GitHub Issues at <https://github.com/sayyxf/NetKeeper/issues>.

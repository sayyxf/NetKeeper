# NetKeeper v2.5.0

A built-in DNS ad blocker arrives in a new Shield tab, alongside a session health dashboard, richer history, new probe and guard controls, a refreshed launcher icon and a fully background-safe ad-block service.

## Highlights

- **Ad block shield (new Shield tab)** — turn on local DNS filtering with a single switch. Blocked ad, tracker and scam domains are answered with `NXDOMAIN`; everything else is forwarded privately to Cloudflare, Google or Quad9 over a protected UDP socket. The small VPN tunnel is used for DNS only — your browsing traffic is not proxied, inspected or routed through any server.
- **Two offline filter lists** — **Standard** (85,916 domains) and **Strict** (235,137 domains, adds tracking and scam lists). Both are bundled in the APK, so no filter downloads or accounts are needed.
- **Your rules** — allowlist domains (always bypass blocking) and a custom blocklist, one domain per line; subdomains match automatically. Changes reload the live filter without turning protection off.
- **Live visibility** — blocked / allowed / total query counters, recently blocked domains, `[ADBLOCK]` log lines and an ongoing notification with a Stop action. VPN consent is requested the first time you enable the shield, and filtering can restart after reboot when you opt in.
- **Health dashboard on History** — 24-hour and 7-day uptime %, p50/p95 latency, outage count and total outage time, plus a 24-hour hourly chart. Health data is stored locally as hourly counts only.
- **Richer session history** — outage count, outage time, network kind and an interrupted marker on every session, up to 50 sessions, **CSV and JSON export**, and resumed sessions replace their interrupted snapshot instead of appearing twice.
- **Smarter probes** — choose HTTPS or TCP connect probes and a 2 / 3.5 / 5 / 8-second timeout, with classified failure reasons (DNS, timeout, TLS, connect, network, HTTP 4xx/5xx, captive portal, invalid) shown on Home and in logs.
- **Guards and quiet hours** — pause on Wi-Fi-only networks, metered networks or battery saver, or limit monitoring to a configurable time schedule.
- **More controls** — recovery notification toggle, log retention (100 / 300 / 1000 lines), diagnostics export, in-app update check via the GitHub releases API, System / Dark / Light theme, AMOLED pure black and optional dynamic colour.
- **Backup V2** — export/import every setting and optionally include session history and logs in one file.
- **New launcher icon** — adaptive foreground/background layers from the supplied artwork, a monochrome layer for themed icons and a matching store icon; all store and social mockups were regenerated (including Shield and Health screens).

## Fixes

- Ad block reload keeps the foreground service and enabled state intact, and worker/heartbeat threads use generation guards so an old session cannot clobber a new one.
- Startup or tunnel failures now record the error, reset state cleanly and always honour the Android foreground-service contract; normal service destruction keeps filtering enabled for sticky restart.
- Turning ad blocking off always stops the service, even when it is still starting or its heartbeat looks stale.
- Sticky monitoring resumes no longer create duplicate interrupted history entries, and health probes are counted once.
- Schedule fields stay in sync after backup import; importing an ad-block-enabled backup without VPN consent reports the consent error on Shield.

## Download

- `NetKeeper-v2.5.0-premium.apk` — signed release APK for direct installation (updates in place over v2.4.0, v2.3.0 and other release-signed builds).
- `NetKeeper-v2.5.0.aab` — Android App Bundle for Play Store uploads.

## Notes

- Ad blocking is optional and off by default. Android will show a VPN connection request the first time you enable it; the tunnel only handles DNS queries to `10.111.222.2`. No traffic is sent to the developer.
- Blocking works for apps and browsers that use the system DNS resolver; apps with hard-coded DNS-over-HTTPS/TLS servers may bypass local DNS filtering.
- Installing over v2.4.0 works in place. Builds older than v2.3.0 were debug-signed with a per-build key and still need one uninstall first.
- HTTP timing is not ICMP ping; NetKeeper does not tunnel browsing traffic or guarantee lower latency. All data stays on your device.

**Full changelog:** see `CHANGELOG.md` in the repository.

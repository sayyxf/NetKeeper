# NetKeeper v2.4.0

Outage guard protects your session through multi-minute network drops, plus sticky session restore, smarter network handover handling and a fully redrawn expressive mascot.

## Highlights

- **Outage guard (5-minute protection, never auto-stops)** — when your network suddenly drops, NetKeeper switches to `OUTAGE`, keeps the foreground service, wake lock and session counters alive, retries gently (5 s → 10 s → 20 s → 30 s) and resumes immediately when connectivity returns. The alert, notification, Home screen, widget and Quick Settings tile all show the protected state, and the log records `[OUTAGE]` / `[RECOVERED]` with the outage duration.
- **Session restore** — if Android restarts the service in the background, your totals, latency history, rolling results and outage state are restored instead of wiped.
- **Redrawn mascot with 7 expressions** — glowing aura, antenna with signal arcs, headset pods, glossy capsule body, blinking eyes with highlights, eyebrows, cheeks, mood-specific mouths, sparkles, sweat drop and a shield badge while Outage guard is holding your session.
- **Smarter network handling** — stale `onLost` callbacks during Wi-Fi ↔ mobile handover are ignored, both loss and recovery trigger immediate probes, and the heartbeat now refreshes every 10 s while idle (120 s stale threshold).
- **Target fixes** — multi-target fallback always keeps its Google/Cloudflare slots (up to 3 extra targets with fallback on, 5 without), and duplicate URLs show an "already in the target list" message instead of "Target added".
- **Tamil + English strings** for every new status, outage message and widget/tile label.

## Fixes

- Home no longer falsely shows monitoring as OFF during an idle interval or slow probe.
- Sticky service restarts no longer wipe session statistics.
- Network handovers no longer leave the status stuck on Unknown or delay recovery probing.

## Download

- `NetKeeper-v2.4.0-premium.apk` — signed release APK for direct installation (updates in place over v2.3.0).
- `NetKeeper-v2.4.0.aab` — Android App Bundle for Play Store uploads.

## Notes

- Installing over v2.3.0 or another release-signed build works in place. Builds older than v2.3.0 were debug-signed with a per-build key and still need one uninstall first.
- HTTP timing is not ICMP ping. NetKeeper measures HTTPS reachability and does not tunnel traffic or guarantee lower latency. All data stays on your device.

**Full changelog:** see `CHANGELOG.md` in the repository.

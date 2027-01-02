# Google Play Store readiness

This checklist covers everything needed to publish NetKeeper on Google Play. The project already produces the required artifacts; account-specific steps (Play Console sign-up, upload, review) are done by the maintainer.

## Build artifacts

| Artifact | Command | Notes |
| --- | --- | --- |
| Android App Bundle (`.aab`) | `./gradlew bundleRelease` | Required for Play. Built and uploaded by CI as `NetKeeper-vX.Y.Z.aab`. |
| Signed release APK | `./gradlew assembleRelease` | For GitHub releases / direct installs. Signed with the release keystore from GitHub Actions secrets. |
| Target SDK | `targetSdk = 36` | Meets the Play target API requirement (Android 16). `compileSdk = 37`, `minSdk = 26`. |
| Version | derived from git tag `vX.Y.Z` | `versionName = X.Y.Z-premium`, `versionCode = X*100 + Y*10 + Z` (e.g. 2.3.0 → 230). |

### Play App Signing

Use **Play App Signing** (recommended). Upload the release AAB with the upload key stored in GitHub Actions secrets. Keep the keystore offline backup; losing it may require a Play Console key reset.

## Data safety form

Suggested answers (verify before submitting):

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data collected by your app encrypted in transit? | **Not applicable — no data is collected** |
| Do you provide a way for users to request that their data be deleted? | **Not applicable — all data stays on-device** (uninstalling removes it) |

Justification: NetKeeper has no accounts, analytics, ads or third-party SDKs. Settings, logs, session history and probe results are stored only in local `SharedPreferences` (`pinger_preferences`). HTTPS requests go only to the user-selected target(s) and fallback connectivity-check endpoints.

## Foreground service declaration

NetKeeper starts a user-initiated foreground service of type `specialUse` with the permission `FOREGROUND_SERVICE_SPECIAL_USE`.

Use this description in Play Console → **App content → Foreground service permissions**:

> NetKeeper runs a user-started network keep-alive monitor. While enabled from the Home screen switch, notification action, Quick Settings tile or widget, the foreground service sends periodic lightweight HTTPS reachability probes to a user-selected target (plus optional fallback endpoints) and shows an ongoing notification with status, latency, quality score and Stop/Reconnect actions. This keeps the user informed about connection stability and allows fast recovery checks when connectivity becomes unstable. The service stops immediately when the user turns monitoring off.

## Store listing

Use the text from `fastlane/metadata/android/en-US/` (also valid for Play):

- **App name:** NetKeeper: Keep-Alive (≤ 30 characters)
- **Short description:** Private HTTPS reachability monitor with keep-alive and live logs. (≤ 80 characters)
- **Full description:** `fastlane/metadata/android/en-US/full_description.txt`
- **Category:** Tools
- **Privacy policy URL:** `https://github.com/sayyxf/NetKeeper/blob/main/PRIVACY.md`
- **App access:** All functionality is available without login.

### Graphics assets

| Asset | Requirement | Location |
| --- | --- | --- |
| App icon | 512×512 PNG, 32-bit | `docs/assets/play-icon-512.png` |
| Feature graphic | 1024×500 PNG/JPEG, no transparency | `docs/assets/feature-graphic-1024x500.png` |
| Phone screenshots | 2–8 images, 16:9 or 9:16, min 320 px | `docs/assets/screenshots/` |

## Content rating questionnaire hints

- No ads, no in-app purchases, no user-generated content, no social features.
- No location sharing, no personal info collection.
- Category: Utility / Tools.

## Permissions declaration summary

| Permission | Why |
| --- | --- |
| `INTERNET` | HTTPS reachability probes and optional update check link. |
| `ACCESS_NETWORK_STATE` | Network transport/state tracking via `ConnectivityManager`. |
| `POST_NOTIFICATIONS` | Ongoing monitoring notification and optional instability alerts. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | User-started monitoring service. |
| `WAKE_LOCK` | Partial wake lock so probes continue with the screen off. |
| `RECEIVE_BOOT_COMPLETED` | Only used when the user enables “Start monitoring after reboot” (default OFF). |

## Pre-submission checklist

- [ ] `./gradlew ktlintCheck testDebugUnitTest lintDebug bundleRelease assembleRelease` passes locally/CI.
- [ ] Tag `vX.Y.Z` pushed; GitHub release contains signed APK + AAB.
- [ ] `CHANGELOG.md` and `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` updated.
- [ ] Data safety form submitted (no data collected).
- [ ] Foreground service declaration submitted with the text above.
- [ ] Privacy policy URL reachable without login.
- [ ] Store listing graphics and screenshots uploaded (see `docs/assets/`).

# Contributing to NetKeeper

Thanks for helping improve NetKeeper! This document explains how to build, test and submit changes.

## Ground rules

- Keep the app **privacy-friendly**: no analytics, ads, trackers or third-party SDKs that collect data.
- Keep `applicationId` (`com.netoptimizer.app`) and the SharedPreferences name (`pinger_preferences`) stable so existing installs keep their settings.
- Keep the Android 8.0+ (API 26+) minimum and the existing foreground-service type (`specialUse`) justification accurate.
- Do not commit keystores, passwords, `local.properties` or build outputs.
- Use clear, conventional commit messages (e.g. `feat: ...`, `fix: ...`, `docs: ...`).

## Requirements

- JDK 17
- Android SDK with `platforms;android-37.0` and `build-tools;36.0.0`
- Gradle wrapper (`./gradlew`)

If Maven Central is slow or blocked on your network, set `MAVEN_MIRROR_URL` to a Maven Central mirror (for example `https://maven.aliyun.com/repository/public`) before running Gradle. The build uses it for dependencies, plugins and Robolectric's runtime jar, and keeps `google()`/`mavenCentral()` as fallbacks when the variable is unset.

## Build & test

```bash
./gradlew testDebugUnitTest        # JVM unit + Robolectric + Compose + MockWebServer tests
./gradlew lintDebug                # Android lint
./gradlew ktlintCheck              # Kotlin style (ktlint, Android mode)
./gradlew ktlintFormat             # Auto-fix Kotlin style issues
./gradlew assembleDebug            # debug APK
./gradlew assembleRelease bundleRelease   # minified release APK + AAB
```

The unit tests include:

- pure Kotlin tests for scoring math, URL validation, backup format, log parser, CSV export and snapshot parsing;
- `ProbeEngineTest` (OkHttp + MockWebServer + okhttp-tls) for HEAD/GET fallback, timings, errors and captive portal detection;
- Robolectric tests for string resources, Tamil localization and preferences snapshots;
- a Compose UI test for the History screen.

## Release process

1. Update `CHANGELOG.md` with a new `## [X.Y.Z]` section.
2. Commit the changes and push to `main`; wait for CI (tests, lint, debug + release builds, AAB) to pass.
3. Create and push a tag `vX.Y.Z` on that commit.
4. CI derives `versionName = X.Y.Z-premium` and `versionCode = X*100 + Y*10 + Z` from the tag, verifies that `CHANGELOG.md` contains `[X.Y.Z]`, builds signed release artifacts and creates a GitHub release with `NetKeeper-vX.Y.Z-premium.apk` and `NetKeeper-vX.Y.Z.aab` using `docs/release-notes-vX.Y.Z.md` when present.

## Release signing

Release builds are signed when these GitHub Actions secrets are configured (repository **Settings → Secrets and variables → Actions**):

| Secret | Purpose |
| --- | --- |
| `NETKEEPER_KEYSTORE_BASE64` | Base64 of the release keystore (`.jks`) |
| `NETKEEPER_KEYSTORE_PASSWORD` | Keystore password |
| `NETKEEPER_KEY_ALIAS` | Key alias (default `netkeeper`) |
| `NETKEEPER_KEY_PASSWORD` | Key password |

When the secrets are missing, `assembleRelease` falls back to debug signing so contributors can still build locally.

For local signed release builds, create a keystore once and export the same environment variables:

```bash
keytool -genkeypair -v -keystore netkeeper-release.jks -alias netkeeper \
  -keyalg RSA -keysize 4096 -validity 10000

export NETKEEPER_KEYSTORE_FILE="$PWD/netkeeper-release.jks"
export NETKEEPER_KEYSTORE_PASSWORD='...'
export NETKEEPER_KEY_ALIAS=netkeeper
export NETKEEPER_KEY_PASSWORD='...'
./gradlew assembleRelease bundleRelease
```

> **Important:** keep the release keystore and passwords safe (encrypted backup). Losing them breaks the update path for all installed users, because Android only allows in-place updates signed with the same key.

## Style

- Kotlin official code style (4-space indentation, trailing commas where practical).
- Compose UI strings must live in `app/src/main/res/values/strings.xml` and be mirrored in `values-ta/strings.xml`.
- New behavior should have a unit test when it can be expressed as pure logic.
- Avoid adding permissions unless the feature needs them; document any new permission in `PRIVACY.md`, `README.md` and the Play Store guide.

## Pull requests

- Fill in the pull request template.
- Make sure CI is green.
- Include screenshots for visible UI changes when possible.

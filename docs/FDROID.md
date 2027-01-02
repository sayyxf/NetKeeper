# F-Droid & IzzyOnDroid readiness

NetKeeper is a good fit for F-Droid and IzzyOnDroid: it is MIT-licensed, built from public source with Gradle, has no proprietary dependencies, no ads and no trackers.

## Metadata

Fastlane-format metadata is provided in `fastlane/metadata/android/en-US/`:

- `title.txt`
- `short_description.txt`
- `full_description.txt`
- `changelogs/230.txt`, `changelogs/240.txt`, `changelogs/250.txt`, `changelogs/260.txt` (and future version codes)
- `images/phoneScreenshots/` (5 illustrative phone mockups, 1080×2160)
- `images/icon.png` (512×512) and `images/featureGraphic.png` (1024×500)

IzzyOnDroid reads fastlane metadata directly and also uses GitHub releases. Tagged releases upload a signed APK (`NetKeeper-vX.Y.Z-premium.apk`) and AAB (`NetKeeper-vX.Y.Z.aab`).

## Build recipe

F-Droid builds from source using the Gradle wrapper:

```
version: v2.6.0
commit: <tag commit>
subdir: app
gradle:
  - yes
outputs:
  - app/build/outputs/apk/release/app-release.apk
```

Notes:

- `compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`, JDK 17, Android SDK build-tools 36.0.0, platform `android-37.0`.
- No prebuilt binaries, no Google Play Services, no Firebase, no proprietary blobs.
- F-Droid signs with its own key; the GitHub release APK is signed with the NetKeeper release key. Both use the same `applicationId` (`com.netoptimizer.app`), so users should pick one distribution channel and reinstall if switching.
- Dependencies are resolved from `google()` and `mavenCentral()` only (see `settings.gradle.kts` and `gradle/libs.versions.toml`).

## Anti-features

None expected:

- No ads.
- No tracking / analytics.
- No non-free network services required (the app contacts user-selected HTTPS targets and public connectivity-check fallbacks; the optional ad blocker forwards allowed DNS queries to Cloudflare, Google or Quad9, selectable in Settings; the in-app update check contacts the public GitHub releases API only when tapped).
- No in-app purchases.
- No account requirement.

## Submission steps

1. Make sure the source is committed and tagged `vX.Y.Z` on GitHub.
2. Ensure `fastlane/metadata/android/en-US/` descriptions and `changelogs/<versionCode>.txt` are up to date.
3. Open an IzzyOnDroid issue with the repository URL: <https://codeberg.org/IzzyOnDroid/repodata/issues/new> (or use the repo's submission form).
4. For F-Droid main repository, open an RFP (Request For Packaging) issue at <https://gitlab.com/fdroid/rfp/-/issues> if the app is not picked up automatically by the F-Droid bot.
5. Attach a copy of `PRIVACY.md` and mention the absence of anti-features.

## Reproducible builds

Release builds are minified with R8. F-Droid builds unsigned APKs from source, so R8 output is largely deterministic for the same AGP/JDK/SDK versions; pinning the SDK versions listed above helps reproducibility. The release keystore is **not** required for F-Droid builds because F-Droid re-signs the APK.

@AGENTS.md

# This fork (SolaireRocks/AntennaPod)

A personal build of AntennaPod: a simple app for listening to podcasts and downloaded audiobooks.
The rules here take precedence over AGENTS.md where they conflict.

## Building: always use GitHub Actions
- Build the APK with GitHub Actions, never locally (there is no Android SDK on this machine).
  Ignore the local `./gradlew` compile/install commands in AGENTS.md.
- Work on the `custom` branch (the fork's default branch). A push to `custom` starts the
  "Custom APK" workflow (`.github/workflows/custom-build.yml`). It can also be run with
  `gh workflow run custom-build.yml --repo SolaireRocks/AntennaPod --ref custom`.
- After pushing, watch the run (`gh run watch <id> --repo SolaireRocks/AntennaPod --exit-status`,
  in the background) and **tell the user when it finishes**, with the result and the download link.
  On failure, read the log (`gh run view <id> --log-failed`) and fix it.
- Download link (always the newest build):
  https://github.com/SolaireRocks/AntennaPod/releases/download/custom-latest/AntennaPod-Custom.apk

## Signing and updates
- Every build is signed with the same key, so each new APK installs as an update over the previous one.
- The keystore is at `%USERPROFILE%\.android\antennapod-custom.jks`. Its alias and password are in
  `%USERPROFILE%\.android\antennapod-custom-keystore.txt`. Neither file is in git.
  GitHub secrets: `RELEASE_KEYSTORE_B64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`.
- Cert SHA-256: F4:AA:70:3F:F5:AD:68:77:8F:77:C5:FA:BB:18:93:04:3A:DE:87:1D:34:63:D3:D6:E8:42:2F:CF:33:9F:42:A2
- versionCode = upstream versionCode + workflow run number (`-PcustomBuildNumber`), so it always increases.
  Don't rename or recreate the workflow: that resets the run number, and Android won't install a lower versionCode.
- Release builds use the app ID `de.danoeh.antennapod.custom` (`free` flavor), so they install alongside official AntennaPod.

## Upstream
- `upstream` remote = AntennaPod/AntennaPod. To pick up their fixes, merge a release tag or `upstream/master` into `custom`.

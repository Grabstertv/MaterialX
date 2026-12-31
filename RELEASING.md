# Releasing MaterialX

MaterialX is in beta: versions are `0.x.y`. A release is a version tag; GitHub builds and signs the APK.

## Before the tag
1. Set the version in `app/build.gradle.kts` (the `versionName` fallback, used by local builds).
2. Run the checks:
   ```sh
   ./gradlew test :app:lintDebug
   ```
3. Try the release build type on a phone. Code shrinking only runs there, so a debug build can't show what it breaks. On a foldable, check both screens:
   ```sh
   ./gradlew :app:assembleBenchmark
   ```
   It installs beside the released app and the debug app, with its own sign-in.
4. In `CHANGELOG.md`, change `## x.y.z (unreleased)` to `## x.y.z (YYYY-MM-DD)`. The text under that heading becomes the release notes.
5. Move what shipped to Done on the [roadmap project](https://github.com/users/Grabstertv/projects/1).

## Release
1. Merge to `main`.
2. Tag that commit and push the tag:
   ```sh
   git tag vX.Y.Z
   git push origin vX.Y.Z
   ```
3. `.github/workflows/release.yml` builds the signed `MaterialX-X.Y.Z.apk` and publishes it with the notes from the changelog.
4. Check that the release has the APK, and that it installs over the previous version with the sign-in kept.

If several versions go out together, only the tagged version's notes are copied. Add the others to the release by hand.

## Signing
The workflow needs these repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Never commit the keystore or its passwords. Every release must use the same key: with a different one, people would have to uninstall the app to update.

## Baseline Profile
`app/src/main/baseline-prof.txt` helps the app start and animate smoothly after an install. Record it again after large changes to the main screens, with the `:baselineprofile` module on a phone where the test build is signed in.

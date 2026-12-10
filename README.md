# MaterialX

> [!WARNING]
> **MaterialX is in active development.** Expect rough edges: some screens are unfinished, things may break between versions, and X can change its web endpoints at any time.
>
> **You can help make it better:**
> - Found a bug or something that looks wrong? In the app, open the menu → **Report a problem**. It builds an anonymous report you can check before sending, then [open a problem report](../../issues/new?template=problem-report.yml) with it.
> - Missing a feature from x.com? [Open an issue](../../issues) and describe it.
> - Want to fix something yourself? Pull requests are welcome; see [`CONTRIBUTING.md`](CONTRIBUTING.md).

A native **Material 3 Expressive** client for X (Twitter) on Android.

MaterialX draws every main screen natively in Jetpack Compose and talks to the same web endpoints x.com uses, with your own signed-in session. No API keys, no paid API: you sign in once in a web view and the app uses that session.

See [`CHANGELOG.md`](CHANGELOG.md) for what's new.

## Highlights
- **Material 3 Expressive throughout:** spring motion, shape morphs, predictive back, and the Allo typeface (Round or Sharp).
- **Your colours:** wallpaper colours, any custom colour, or the classic X and Twitter looks, with pure-black dark mode.
- **Made for foldables:** on a wide screen the list and the post you open sit side by side, and the divider can be dragged. On the cover screen, a regular bottom navigation bar.
- **Timelines, threads, profiles, search, notifications and communities,** all native. Post, reply, quote and write whole threads with photos, video (or straight from the camera), alt text and, for Premium, bold and italic.
- **Privacy:** tracking parameters are stripped from links you copy or open, and X's telemetry is blocked in web pages.
- **Ad blocking:** promoted posts, muted words and accounts are filtered out.
- **Zero Slop (optional):** labels from the [Zero Slop](https://github.com/woodrock/zero-slop) community registry flag slop factories, AI-heavy accounts and AI-generated posts and images. Blur or hide them, vote on labels, and report slop yourself. Bait phrases can also be underlined, on the phone.
- **Chat and Grok** run X's own web clients, themed to match the app (chat stays end-to-end encrypted by X).
- **Several accounts,** with system notifications for mentions, replies, likes and follows.

## Install
Download the latest `MaterialX-x.y.z.apk` from [Releases](../../releases) and open it on your phone. Android 12 or newer is required.

Updates: install the newer APK over the old one; your sign-in and settings stay.

## Build it yourself
Requirements: JDK 17 or newer and the Android SDK (`compileSdk` 37).

```sh
./gradlew assembleDebug        # debug build, app id com.grabsterstudios.materialx.debug
./gradlew test                 # unit tests
./gradlew installDebug         # install on a connected device
```

Release builds are signed only when a `keystore.properties` file (or the `MX_KEYSTORE_*` environment variables) is present. Tagging `vX.Y.Z` builds and publishes a signed APK to GitHub Releases.

## Reporting a problem
In the app, open the menu → **Report a problem** (or a post's ⋮ → **Report a display problem**). It builds an anonymous report of the screen in the app and the same page on x.com; you choose what goes in and can preview every part. Then open a [problem report](../../issues/new?template=problem-report.yml) and attach the file.

## Contributing
See [`CONTRIBUTING.md`](CONTRIBUTING.md).

## Disclaimer
MaterialX is an unofficial third-party client. It is not affiliated with or endorsed by X Corp. It uses X's private web endpoints, which may change without notice, and using third-party clients may be against X's Terms of Service. Use it at your own risk.

Your session cookies stay on your device. The app talks only to X's own servers, plus the Zero Slop registry if you turn Zero Slop on (it then checks the IDs and handles of posts you scroll past; your votes and answers are public and anonymous).

## License
MaterialX is [GPL-3.0](LICENSE). The Allo typeface is © Josh Puckett and The Inter Project Authors, under the SIL Open Font License 1.1 (see App Settings → Open-source licences in the app). Zero Slop labels come from its community registry; no Zero Slop code is included.

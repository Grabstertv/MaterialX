<img src=".github/icon.png" alt="MaterialX icon" width="96">

# MaterialX

> [!WARNING]
> **MaterialX is in active development.** Expect rough edges: some screens are unfinished, things may break between versions, and X can change its web endpoints at any time.
>
> **You can help make it better:**
> - Found a bug or something that looks wrong? In the app, open the menu → **Report a problem**. It builds an anonymous report you can check before sending, then [open a problem report](../../issues/new?template=problem-report.yml) with it.
> - Missing a feature from x.com? [Open an issue](../../issues) and describe it.
> - Want to fix something yourself? Pull requests are welcome; see [`CONTRIBUTING.md`](CONTRIBUTING.md).

A native **Material 3 Expressive** client for X (Twitter) on Android.

MaterialX draws every main screen natively in Jetpack Compose and uses the same web endpoints as x.com. You sign in once in a web view, and the app uses that session.

[What's new](CHANGELOG.md) · [Roadmap](https://github.com/users/Grabstertv/projects/1)

## Highlights
- **Material 3 Expressive** design and motion
- **Theming:** dynamic Material colours, official X and classic Twitter colour schemes, or your own colours
- **Foldable and tablet support:** two-column layouts for more productivity (limited for now, more to come)
- **Native** timelines, threads, profiles, search, notifications, lists, communities and Spaces
- **Post composer:** undo send, templates, drafts, scheduling and polls, all without Premium
- **Several accounts,** and post from any of them
- **Translation:** read posts in your own language
- **Offline posts:** save long posts and read them later without internet
- **Ad blocking and privacy:** blocks ads, trackers and X's telemetry, removes tracking from copied links, and supports custom filter lists
- **[Zero Slop](https://github.com/woodrock/zero-slop) integration (optional):** spot slop factories and clear AI slop from your feed

## Screenshots

> [!NOTE]
> The UI is a work in progress and may change from version to version.

<table>
  <tr>
    <td><img src=".github/screenshots/timeline.png" alt="A profile's posts" width="200"></td>
    <td><img src=".github/screenshots/post.png" alt="A post" width="200"></td>
    <td><img src=".github/screenshots/profile.png" alt="A profile" width="200"></td>
    <td><img src=".github/screenshots/explore.png" alt="Explore in Search" width="200"></td>
  </tr>
  <tr>
    <td><img src=".github/screenshots/composer.png" alt="Writing a post" width="200"></td>
    <td><img src=".github/screenshots/settings.png" alt="App settings" width="200"></td>
    <td colspan="2" align="center"><sub>Cover screen of a Galaxy Z Fold. Example posts are from public accounts.</sub></td>
  </tr>
</table>

**Unfolded:** the list and what you open sit side by side.

<img src=".github/screenshots/fold-two-pane.png" alt="Two panes on a foldable: posts and a profile" width="49%"> <img src=".github/screenshots/fold-explore.png" alt="Explore beside a profile on a foldable" width="49%">

## Install
Download the latest `MaterialX-x.y.z.apk` from [Releases](../../releases) and open it on your phone. Android 12 or newer is required.

Updates: install the newer APK over the old one; your sign-in and settings stay.

**Automatic updates:** add MaterialX to [Obtainium](https://github.com/ImranR98/Obtainium) and it installs each new release for you. With Obtainium on your phone, tap the badge to add it in one step, or add `https://github.com/Grabstertv/MaterialX` by hand.

[![Get it on Obtainium](https://img.shields.io/badge/Obtainium-Get%20it%20on%20Obtainium-6750A4?style=for-the-badge)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.grabsterstudios.materialx%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FGrabstertv%2FMaterialX%22%2C%22author%22%3A%22Grabstertv%22%2C%22name%22%3A%22MaterialX%22%7D)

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

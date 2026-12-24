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
- **Ad blocking and filters:** promoted posts are removed; hide or collapse posts by word, account, website or pattern, and add blocklists for web pages.
- **Zero Slop (optional):** labels from the [Zero Slop](https://github.com/woodrock/zero-slop) community registry flag slop factories, AI-heavy accounts and AI-generated posts and images. Blur or hide them, vote on labels, and report slop yourself. Bait phrases can also be underlined, on the phone.
- **Chat and Grok** run X's own web clients, themed to match the app (chat stays end-to-end encrypted by X).
- **Several accounts,** with system notifications for mentions, replies, likes and follows.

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

## Roadmap

What's in the app and what's coming. Each step ships as its own release; tap a heading to open it. The order may change as X changes or as feedback comes in.

<details>
<summary><b>✅ Already built</b></summary>

- **Reading:** For you and Following, threads with clear reply lines and Author labels, quotes, polls, long posts, link cards, a "new posts" button, and your place in the feed kept.
- **Media:** photo viewer with zoom, video with speed and mute, GIFs that play in the feed, and a photo carousel.
- **Posting:** posts, replies, quotes and threads with photos, video, camera, alt text, and bold or italic for Premium.
- **Actions:** like, repost, bookmark, share, copy embed links (FxTwitter, vxTwitter or your own), follow, mute and block.
- **Notifications:** All, Verified and Mentions tabs, mark as unread (MaterialX only), and system notifications that show once.
- **Search and Explore:** trends, news, sports and entertainment, plus people and media results. Paste a post link to open it.
- **Profiles and communities,** with several accounts.
- **Foldables:** two columns when unfolded, with a draggable divider. Bottom bar on the cover screen.
- **Look and feel:** Material 3 Expressive motion, predictive back, wallpaper or custom colours, X and Twitter looks, pure black, the Allo typeface, and text size.
- **Privacy and filters:** tracking stripped from links, X's telemetry blocked in web pages, promoted posts hidden, muted words.
- **Zero Slop** labels (optional), and an anonymous **Report a problem**.
- **Chat and Grok** through X's own web clients, themed to match.

</details>

<details>
<summary><b>✅ Released: 0.4.0 – 0.9.1</b></summary>

#### 0.9.1: templates, scheduling and polls
- [x] Post templates you can reuse (text, media, poll and reply setting, threads too)
- [x] Scheduled posts: single posts are scheduled on X itself; threads, replies, quotes and polls are sent by your phone at the time
- [x] Polls, and choosing who can reply, when you post; change who can reply on your own posts later
- [x] One **Unsent** place in the composer for drafts, scheduled posts and templates

#### 0.9.0: sending and drafts
- [x] A "Sending…" indicator with upload progress until the post is live
- [x] Undo send: the post waits for a delay you pick, shown greyed out with a progress bar on your timeline or profile, with **Send now** and **Edit**
- [x] Posts that fail to send are saved as drafts marked "Failed" (posts, replies, quotes and threads); a failed repost offers Retry
- [x] Drafts for single posts and long threads, saved as you type
- [x] "This will be public" check before posting, and a check before deleting a draft
- [x] Threads post in order with progress, and pick up where they stopped if something fails

#### 0.8.0: a better composer
For new posts, replies, quotes and threads:
- [x] Paste or drop photos, videos and GIFs from other apps
- [x] Hold and drag to reorder attachments; they post in that order
- [x] Type @ to mention people, with suggestions
- [x] Hashtags highlighted as you type, with suggestions
- [x] Adding and removing posts in a thread animates
- [x] Mix photos, videos and GIFs (up to 4), and a smoother Reply / Quote opening

#### 0.7.1: settings tidy-up and fixes
- [x] New Feed and Composer pages in App Settings, with shorter descriptions
- [x] Motion blur moves to Appearance → Motion, off by default
- [x] "Ad blocking" is now "Content & Ad Blocking"
- [x] Fix: the new posts button scrolls up to the new posts again
- [x] Fix: the hue slider is smooth and stays where you leave it (rainbow track, colour dot)
- [x] Back rebuilt to Android's guidelines: posts collapse back into their card as you swipe, other pages fade through

#### 0.7.0: media and scrolling
- [x] Motion blur when you fling, tap a tab again or jump to the top (can be turned off)
- [x] Only the GIF in the middle of the screen plays, to save battery
- [x] Videos pause when you leave the app; optional picture-in-picture (off by default)
- [x] Cancel a download; its progress stays faintly visible in full screen, with a tick when it's done
- [x] The status bar stays readable over photos and videos

#### 0.6.0: smoother motion
- [x] Every animation reviewed: smooth starts and landings, Material 3 Expressive springs
- [x] Posts, pages, tabs and the composer morph and fade through cleanly
- [x] Faster first launch and first animations (Baseline Profile)

#### 0.5.0: media, video and links
- [x] Videos load reliably at a size that fits your screen, with a loading indicator while they buffer
- [x] Video downloads that work for everyone, with a real progress bar
- [x] The screen stays on while a video plays full screen
- [x] Photo carousel: starts at the first photo, equal glimpses on both sides; photos and videos close back into it cleanly
- [x] Option to show photos and videos in their real shape, uncropped
- [x] Open x.com and twitter.com links in MaterialX
- [x] The new posts button scrolls up quickly, with a touch of motion blur

#### 0.4.0: live updates, notifications and accurate themes
- [x] Likes, reposts and views update live through X's own push updates (lighter than checking)
- [x] X's own unread markers shown next to MaterialX's, and "mark all read"
- [x] X theme matched to x.com (Default and Lights out; x.com has dropped Dim)
- [x] Twitter theme in two flavours: the last Twitter look (2021–23) and Classic Twitter (2015–20)
- [x] Photo carousel: one big photo centred between two smaller ones for posts with 3 or more photos; narrower side glimpse
- [x] Unread notifications remembered by what they point to, so they stay right even if X changes things
- [x] Search tabs: underline under the right tab
- [x] Unfolded: the divider handle sits between the two columns

</details>

<details>
<summary><b>✅ 0.10.0: more to read</b></summary>

- [x] Your pinned lists as tabs on Home, in one header row with your account
- [x] Posts in other languages translated automatically into yours (X's translator or on-device), with the original one tap away
- [x] See who quoted and reposted a post (and who liked your own), and its hidden replies
- [x] "Not interested in this post"
- [x] Bookmarks with folders and search, in the app
- [x] Lists in the app: your lists, members, create and edit, add people from their profile
- [x] Opening a post: everything moves into place and the text grows, word by word

</details>

<details>
<summary><b>✅ 0.11.0: offline and more screens</b></summary>

- [x] Save posts to read offline, and search them
- [x] Sign out of a single account
- [x] Listen to Spaces
- [x] Grok, Premium and X's other settings themed to match the app

</details>

<details>
<summary><b>✅ 0.12.0: your own filters</b></summary>

- [x] Your own rules: words, patterns, accounts or websites, hidden or collapsed
- [x] Ad and tracker blocklists for web pages, with your own list links and auto-update
- [x] Import and export, and a count of what was blocked

</details>

<details>
<summary><b>✅ 0.13.0: polish and missing features</b></summary>

- [x] Smaller and lighter: a 40% smaller download, photo sizes that fit your screen and connection, pictures loaded ahead
- [x] Accessibility pass (TalkBack, contrast, touch targets, reduced motion)
- [x] Final app icon
- [x] Search: recent searches, suggestions, advanced search, search in a profile, lists
- [x] Your own posts: pin, highlight, edit and activity; Reposts and Highlights tabs on profiles
- [x] Unfolded: trends beside Home, and keyboard shortcuts

</details>

<details>
<summary><b>Later</b></summary>

- [ ] Notification bell on profiles, requesting a Community Note, and a menu on trends
- [ ] Post preview: see how a post or thread will look on x.com and in MaterialX before you post it

</details>

**Not possible right now:** reading and sending messages natively, because X encrypts them end to end. Chat stays on X's own web client.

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

# Changelog

User-facing changes only. Newest first.

## 0.15.0 (2027-01-01)

This version overhauls how MaterialX looks on large screens (including foldables and tablets), and more!

### What's new on large screens
- **Better sidebar.** Items have been reordered and divided into 2 sections. Nav and other tabs are now always accessible and reorderable, so you can personalize the sidebar to your own needs.
- **Switch accounts from the sidebar.** Tap your picture for your accounts, or swipe it up or down to quickly switch between them.
- **Scroll one-handed.** Drag on the empty space beside the timeline, between the columns or on the sidebar to scroll with ease.
- **Settings side by side.** Two-column settings for faster adjustments and less navigation.
- **Write in a floating window.** New posts, threads, replies and quotes open over the page instead of covering it. Tap outside the window to close it.
- **Notifications are read when you see them.** Prefer to do it yourself? Turn off "Mark as read when seen" in Settings. The "Mark all as read" button can be hidden there too.

### Little big UI changes
- **New spacing on every screen.** Titles, posts, cards and buttons line up and have even gaps, on phones and tablets. Before, this was different from screen to screen. You're welcome, OCD havers.
- **Wider posts on phones.** There is less empty space at the edges of the screen.
- **Nothing stretches on tablets.** Settings, Spaces and the report page used to run across the whole screen.
- **One look for similar pages.** All Settings pages share the same style, including Appearance and Zero Slop. Lists and Communities match each other too.
- **Tidier buttons under posts.** Reply, repost and like get the most room, with even spacing all around. Under replies they line up with the text.
- **Trending beside Home is hidden at first,** so your timeline gets the space. The arrow button at the top of Home shows it. If you had set this yourself in Settings → Feed, your choice stays.
- **Drag the handle to the edge to close the right column.** It closes everything open there. Going back still goes one page at a time.
- **Smaller touches.** The page behind a window, menu or open sidebar is darker, so what's in front stands out. Loading and error messages look the same on more screens.

### What's fixed
- The number on Notifications is now the number of notifications you haven't read. It could count ones you never see, or drop to zero too early.
- New mentions and replies are marked "New" in Notifications, like everything else there.
- On large screens, opening a reply keeps it in place while the posts above it load, instead of jumping.

## 0.14.0 (2026-12-31)

### What's new
- **Your likes.** Your own profile now has a Likes tab with every post you've liked. Only you can see it.
- **Post from another account.** While writing, tap your picture to pick another account, or swipe it up or down. It applies to that post only, and the account shows under the title when it isn't the one you're using.
- **Reply button on open posts.** The Post button becomes Reply while a post is open. On the unfolded screen, the open post has its own Reply button.

### What's changed
- **GIFs save as real GIFs** in Pictures/MaterialX. They used to be saved as videos.
- **Everything to share a post is under its Share button:** copy the link, copy the embed link, or send either one to another app.
- **Refreshing For you adds new posts on top** and keeps the ones you had below, instead of swapping the whole feed.

### What's fixed
- A post always goes out from the account you wrote it with. If you switched accounts right after tapping Post, it could go out from the other one.
- Newer GIFs saved as files the gallery couldn't open. X packs them with a small mistake, which MaterialX now repairs when it saves GIFs and videos.
- The download button could disappear when you swiped from a video to a GIF. Tap the GIF to show it again.
- On the unfolded screen, the buttons of the highlighted post are easier to see.
- A post you like stays liked. The count could go up and then drop back by one, and liking a post you had already liked somewhere else was undone. Reposts and bookmarks got the same fix.
- For you kept showing the same posts after a refresh. MaterialX now tells X which posts you have already seen, the way x.com does.
- Your feed keeps its place when you open posts and go back. It could jump to the top after a refresh.
- Opening the same post again from one of its replies now starts at the post, and the earlier page keeps its place.

## 0.13.1 (2026-12-24)

### What's fixed
- A quick fix for "main bundle not found". X is moving some accounts to its new website, and on those accounts the app couldn't load anything. It now falls back to a setup that comes with the app. Full support for the new website will come later.

## 0.13.0 (2026-12-24)

### What's new
- **A new app icon:** an orange axolotl whose gills form an X.
- **Better search.** Your recent searches are kept on your phone, and you get suggestions while you type. Advanced search helps you search by account, words, dates, language, likes and more. Results now have a Lists tab.
- **Search in a profile.** Tap the search button on any profile to look through that account's posts.
- **More on the unfolded screen.** Trends and Who to follow show beside Home until you open a post. You can turn this off in Settings → Feed.
- **Edit, pin and highlight your posts.** Open ⋮ on one of your own posts to pin it to your profile or see its activity. With Premium you can also highlight it, or edit it for as long as X allows.
- **More on profiles:** Reposts and Highlights tabs, and a line showing who you follow that also follows them.
- **Keyboard shortcuts.** With a keyboard connected, use the same keys as on X: J and K to move, L to like, R to reply, N for a new post. Press ? to see them all.
- **Photo quality.** Photos are now sharp on Wi-Fi and smaller on mobile data. You can change this in Settings → Feed.

### What's changed
- The app is about 40% smaller to download.
- Pictures further down your feed load before you reach them.
- TalkBack reads each post in one go, with like, reply, repost and more as actions.
- When Android's "Remove animations" is on, GIFs and motion effects stay still.
- Grey text in the X and Twitter looks is easier to read.

### What's fixed
- With several accounts, X's web pages in the app could open signed in as a different account than the one you were using.
- With greyscale wallpaper colours, the text of the post you had open was hard to read in the feed on the unfolded screen.
- Like, reply and repost counts are no longer cut off on narrow buttons or with large text.
- A long username no longer pushes the time off a post.

## 0.12.0 (2026-12-24)

### What's new
- Your own filters: hide or collapse posts by word, account, website or pattern. A collapsed post leaves a small row that says why, with a Show button.
- Filters can end by themselves after 24 hours, 7 days or 30 days. Handy for spoilers.
- "Filter…" in a post's menu makes a filter from its author, link or hashtags.
- Blocklists for web pages such as Grok and Premium: turn on EasyList or EasyPrivacy, or add your own list. They update by themselves.
- See how much was blocked, in total and by each filter.
- Export your filters to a file and import them on another phone.

### What's changed
- Filters work in your feeds, search, notifications and replies. Profiles you open, your bookmarks and a post you tap always show.
- A new filter works at once on posts already on screen.

### What's fixed
- Muted words now match whole words only. Muting "cat" no longer hides posts about "education".
- Posts that quote a muted account or a muted word are now hidden too.
- Muted websites now match real web addresses only. Muting x.co no longer hides posts that mention x.com.
- Feeds no longer stop early when everything on a page was filtered out.
- Grok, Chat and other web pages no longer stay signed out after you close the app while adding an account.

## 0.11.0 (2026-12-14)

### What's new
- **Read your bookmarks offline.** Open a post's ⋮ menu and pick **Keep offline**. The post is bookmarked and saved on your phone with its pictures and videos, marked with a small pin. Find saved posts under **Offline** in Bookmarks and search them there. With no internet, Bookmarks shows them by itself. Nothing is saved unless you choose it.
- **Listen to Spaces.** Spaces shared in posts show as cards with a play button. Each Space has its own page with the hosts, speakers and listeners, and you can skip through recordings. It keeps playing while you browse and when the app is closed, with controls in your notifications. Open **Spaces** from the side menu to see who you follow is live or to search for Spaces.
- **Sign out of one account.** App Settings → **Accounts** lists every account on your phone, each with its own Sign out. In the side menu, hold another account's picture to switch to it or sign it out. Signing out also signs you out on X, and posts waiting to go out from that account move back to your drafts.

### What's changed
- Grok, Premium and X's settings pages now use the app's colours instead of X's.
- Settings → Feed shows how much space your offline posts use, with a button to remove them all.

### What's fixed
- The buttons under a post now grow and shrink smoothly when you open or close it, instead of jumping at the end.
- Without internet, the side menu shows your account instead of spinning, and updates once you're back online.
- Videos recorded at high frame rates (like slow motion or 90–120 fps modes) can now be posted. The app adjusts them to what X accepts before uploading.
- Posting photos and videos no longer fails when X's servers have a brief hiccup during the upload.
- When X refuses a post, you now see X's reason instead of a vague error.

## 0.10.0 (2026-12-14)

### What's new
- **Lists.** See your lists and the ones you follow, read a list's posts, and see its members and followers. Make, edit and delete your own lists, follow other people's, and add anyone to a list from their profile with **Add to list**.
- **Your lists on Home.** Lists you pin show next to For you and Following, and match what you pinned on x.com. Pin or unpin from a list's page, or hold its button on Home.
- **Translation.** Posts in other languages show up translated, right where they are. Tap the small **Translated** badge to see the original. You can turn this off, pick your language, or translate on your phone instead (private, and works offline) in Settings → Feed.
- **See who reposted and quoted.** On an open post, tap the reposts or quotes count. On your own posts, likes too.
- **Hidden replies.** If the author hid some replies, a **Hidden replies** button at the end lets you read them.
- **Not interested.** On For you, ⋮ → **Not interested in this post** removes it, with Undo.
- **Search your bookmarks**, and with Premium sort them into folders. Right after you bookmark a post, **Add to folder** puts it straight into one.

### What's changed
- **One row at the top of Home:** your picture and the feed buttons share a single row that slides away while you scroll down and comes back when you scroll up. The **+** button takes you to your lists.
- **Opening a post** is smoother: the picture, name, photos and buttons move into place and the text grows into its new size. Going back plays it in reverse and follows your swipe.
- **Reading deeper into a thread:** opening a reply continues the thread instead of starting a new page, and the posts you came through stay above it. A **2 deep**, **3 deep**… button takes you back to the start in one tap.
- Messages at the bottom of the screen can be swiped away.
- The app now only runs on phones with ARM processors (almost all Android phones), which keeps the download smaller.

## 0.9.1 (2026-12-13)

Scheduling, polls and templates:
- **Schedule posts:** tap the arrow next to Post and pick a day and time. A single post is scheduled on X itself, so it goes out even if your phone is off, and it shows in x.com's scheduled list. Threads, replies, quotes, polls and posts with limited replies (X doesn't schedule those) are sent by your phone at that time instead; they can be a little late if the phone is off or offline. The composer tells you which.
- **Polls:** add a poll with 2 to 4 choices, open from 5 minutes to 7 days.
- **Who can reply:** choose Everyone, accounts you follow, verified accounts or only accounts you mention, right in the composer. On your own posts you can change it later from the ⋮ menu.
- **Templates:** save a post you write often (text, photos, poll, reply setting, even a whole thread) and start new posts from it.
- **Unsent:** drafts, scheduled posts and templates now live together under **Unsent** in the composer. Scheduled posts can be changed, sent now or deleted there.
- **Works in the background:** MaterialX asks once, in one go, for notifications and to turn off battery optimizations for it, so notifications arrive and posts scheduled on your phone go out on time. It asks again if you schedule a post on your phone while one is still missing. Both are in App Settings → **Permissions** (Notifications, Battery Optimizations).
- If scheduling fails, the post is kept in Drafts with its time; **Open** picks it up again instead of posting it right away.

Polish and fixes:
- Adding or removing a poll now animates in and out.
- Opening a page from the side menu no longer flickers: the menu slides away, then the page opens.
- Badges in Who can reply and Unsent all share one shape; the icon says what each one is.
- Notifications and download progress now show on Android 12, which has no notification permission prompt.
- Pages inside the app (Chat, Grok, sign-in) recover if their web view crashes, instead of taking the app down.
- Even spacing on profiles: the name sits right under the picture, and the name, handle, bio, details and counts are evenly spaced.
- The first post in a list sits as far from the top as from the sides, and the post buttons have the same space at the sides and below in every card.
- The **new posts** pill tucks into a small arrow and count after a few seconds, so it stays out of the way; tap it any time.
- A tidier **Report a problem** screen, laid out like Settings.
- Unfolded: the divider between the columns stops before the post buttons get squashed; drag it on toward the right to close the post.
- Unfolded: post buttons with no number now have their icon centred.
- Fixed a crash when live like and repost counts stopped updating.

## 0.9.0 (2026-12-12)

Sending posts:
- **Undo send:** a post waits a moment before going out (5 seconds by default; Off to 30 in Settings → Composer). Meanwhile tap **Edit** to change it or **Send now** to skip the wait.
- **See it sending:** a pill above the navigation shows the countdown, upload progress and "Posting 2 of 3…" for threads. Your new post shows greyed out at the top of Home and your profile, then turns into the real post once it's live.
- **Nothing gets lost:** if a post, reply, quote or thread fails, it's saved to Drafts marked Failed, with the reason. Tap **Retry**, or open it to change it first. A thread that stopped partway carries on from where it stopped.
- **Drafts:** what you write is saved on your phone as you type, even if the app closes. Closing the composer asks whether to save or discard it. Tap **Drafts** in the composer to see them and pick one up where you left off; what you were writing is kept. Deleting a draft asks first. Drafts stay on this phone and don't sync to x.com.
- **Ask before posting** (optional, in Settings → Composer): a "This will be public" check before anything goes out.
- **Retry** when a like, repost, bookmark or follow doesn't go through.
- Error messages now give X's own reason when it gives one.
- Fixed: when X didn't actually create a post, the app said it was posted anyway.
- Messages with a button (View, Open, Retry) now go away by themselves.

## 0.8.0 (2026-12-12)

For new posts, replies, quotes and threads:
- **Paste or drop media:** photos, videos and GIFs from other apps, by drag and drop, from the keyboard, or with the **Paste copied media** button that appears when you've copied one.
- **Mix photos, videos and GIFs:** up to four of any kind in one post, as X now allows.
- **Reorder attachments:** hold one and drag it; it stays under your finger, and the row scrolls at the edges. Posts publish them in that order.
- **Replies:** the post you're replying to shows in full above, and what you're writing (with New thread) stays above the keyboard.
- **Smoother composer opening:** it grows straight out of the Reply or Quote button you tapped, count and all, and settles gently before the keyboard comes up.
- **@mentions with suggestions:** type @ and pick from people, with their picture and handle.
- **Hashtags highlighted as you type,** with suggestions from hashtags you've come across in the app. Mentions and links are highlighted too.
- **Threads animate:** a new post grows in below the last one, and a removed one folds away.

## 0.7.1 (2026-12-11)

- **Tidier App Settings:** new **Feed** and **Composer** pages, and shorter descriptions where the name says it all.
- **Motion blur** now lives in Appearance → Motion, and is off by default.
- **"Ad blocking" is now "Content & Ad Blocking".**
- **The new posts button scrolls up to the new posts again.**
- **Smoother hue slider:** a rainbow track with a dot showing your colour. It follows your finger without lag or jumping, and the app takes the colour when you let go.
- **Back, rebuilt to Android's guidelines:** a post or a profile opened from its avatar collapses back into where it came from, following your swipe. Other pages fade through to the one before, also following your swipe. Swipe, button and arrow all look the same.

## 0.7.0 (2026-12-11)

- **Motion blur on fast scrolls:** a hard flick, tapping Home or a feed tab again, and jumping to the top blur the feed slightly along the motion, sharp again as it slows. Normal scrolling never blurs. Turn it off under App Settings → Motion blur.
- **Only one GIF plays:** the one in the middle of the screen. Flinging past GIFs doesn't start them, which saves battery.
- **Videos pause when you leave the app,** and carry on when you come back.
- **Picture-in-picture (optional, off by default):** a playing video keeps going in a small window when you leave the app, with a play/pause button. Turn it on under App Settings.
- **Downloads can be cancelled:** tap the ✕ in the progress ring. With the controls hidden, the ring stays faintly visible, and a ✓ shows when the file is saved.
- **Readable status bar over photos and videos,** in light themes too.

## 0.6.0 (2026-12-11)

- **Opening a post is one clean motion:** the card grows into the post page without the doubled text or the see-through page in between, and closes back into the card the same way. The page starts moving as soon as you tap.
- **Pages and tabs fade through:** the old screen is gone before the new one fades in, so two screens never show through each other.
- **The composer grows out of the button you tapped:** the compose button, Reply or Quote turns into the composer, keeping its colour and icon for the first moment, instead of a window opening over it.
- **Back gestures follow your finger from the first frame,** and a cancelled swipe settles back smoothly.
- **Photos and videos:** a flick to close keeps its speed all the way back to the thumbnail.
- **Smaller touches:** the like pop dips and springs instead of jumping, and counts roll within their button.
- **Faster first animations:** the app now ships with a Baseline Profile, so screens and transitions run precompiled from the first launch.

## 0.5.0 (2026-12-11)

- **Videos load more reliably:** they play the size that fits your screen instead of X's largest file, ride out a dropped connection instead of failing, and switch to X's other stream if one breaks. Played videos are kept for a while, so replaying and seeking back are instant. A loading indicator shows while a video buffers.
- **Video downloads for everyone:** no X Premium needed. The download button fills up with real progress, keeps going if you close the video, picks up again after a dropped connection, and also works for videos X only streams. Long downloads show a progress notification.
- **The screen stays on** while a video plays full screen.
- **Photo carousel:** posts with 3 or more photos start with the first photo at the left and scroll right; photos in the middle get an equal narrow glimpse on each side. Tap a glimpse to bring that photo in. Closing a photo or video lands back exactly where it came from.
- **Uncropped media:** turn on App Settings → Reading → Uncropped media to see photos and videos in their real shape in your feed.
- **Open X links in MaterialX:** x.com and twitter.com links from other apps (and fixupx, fxtwitter, vxtwitter) open posts, profiles and searches here. Turn it on in App Settings → Links and sharing.
- **New posts button:** jumps to the top much faster, with a touch of motion blur on the way up.

## 0.4.0 (2026-12-11)

- **Live numbers:** likes, reposts and views of the posts on screen update as they happen, pushed by X the same way x.com does it, instead of the app asking again and again. It stops as soon as you leave the app.
- **X's own "New" markers:** notifications X counts as unread show a "New" chip, next to the ones you marked unread yourself.
- **Mark all as read:** the ✓✓ button on Notifications clears MaterialX's unread marks and tells X you've seen everything, so the badge clears on your other devices too.
- **X theme matches x.com:** colours taken from the site itself: black Follow buttons (white in dark), blue compose button, links and tab underline, and the selected tab in the text colour. Dark is always Lights out, as x.com has dropped Dim.
- **Twitter, two ways:** pick the last Twitter look (2021–23) or Classic Twitter (2015–20) under Appearance → Twitter. Both keep the navy Dim or Lights out in dark.
- **Photo carousel:** posts with 3 or more photos show one big photo centred between two narrow ones; the side glimpses are narrower so the photo in focus gets more room.
- **Unread notifications stay right:** a notification you mark unread is remembered by what it's about, so it stays unread after a refresh and never jumps to a different one. Notifications marked unread before this update are cleared.
- **Search tabs:** the underline sits under the right tab again.
- **Unfolded:** the divider handle sits in the gap between the two columns; Back with the drawer open closes the drawer first; status bar icons keep the right colour after folding or unfolding.

## 0.3.0 (2026-12-10)

- **Explore in Search:** before you search, Search now shows X's Explore tabs (Explore, Trending, News, Sports, Entertainment) with today's news and ranked trends. Tap a trend to see its posts. Pasting a post link into Search opens that post.
- **New posts button:** when you come back to Home after a while, posts X has for you wait behind a "new posts" button at the top. There's no constant checking in the background, like on x.com. Turn it off in App Settings → Reading.
- **Photo carousel:** posts with several photos show them as a swipeable carousel, so each gets real space. Turn it off in App Settings → Reading to get the grid back.
- **GIFs play on their own** in lists (muted) while they're on screen. Turn it off in App Settings → Reading.
- **Text size:** make the app's text smaller or bigger in Appearance → Text size.
- **Easier to follow threads:** replies by the post's author carry an Author label, answers to other replies say who they're replying to, and answers to the post above are joined to it. Deeper branches are indented with a coloured line.
- **Live numbers:** an open post updates its likes, reposts, replies and views while you read it, and switching Top / Recent / Most liked no longer changes them.
- **Who can reply:** posts where the author limited replies now say so instead of looking empty. Short threads also load their next replies.
- **Mark notifications unread:** long-press a notification to mark it unread (a MaterialX feature: on X it stays read).
- **Copy embed link:** a post link that shows the post's text and media in Discord, Telegram and other chat apps. Pick the service, or your own, in App Settings → Sharing.
- **Better contrast** on the post page: buttons and quoted posts stand out from their card.
- **Lighter:** smaller profile pictures in lists, and memory is freed when Android asks.
- **Your place in the feed is kept** when you open a post or a profile and come back, even after a refresh.
- **Notifications show once:** each new notification pops up a single time, even if you dismiss it, and none pop up while you're using the app.
- **Opening a post:** the card itself grows into the post and lands in place, with its picture, text and media moving together. Closing it, also after scrolling down the replies, no longer hangs.
- **Smoother back:** pages slide and fade away instead of vanishing, and the system back gesture carries straight on instead of pausing at the end.
- **Composer:** **New thread** adds another post to the thread at any time; empty ones are left out when posting. The character ring now shows how many characters are left (turn the number off in App Settings → Writing). Less empty space above New thread, and the composer opens faster.
- **Video:** play/pause sits in the centre under the progress bar, with more room between the progress bar and the controls.
- **Navigation bar settings:** the preview now looks exactly like the real bar, and dragging a tab no longer scrolls the page.
- **Report a problem:** clearer wording.

## 0.2.1 (2026-12-09)

### Latest
- **Smoother opening:** a post now grows out of its card with its picture and avatar moving into place, instead of two pages blending together. Profiles open with their header already showing, and close without hanging over the feed.
- **Long posts:** lists show the first lines with **Show more** (and Show less). Turn it off in App Settings → Reading.
- **Swipe between tabs** in Search results, follow lists and Communities.
- **Back no longer closes the app from the composer;** with the keyboard up, back just puts it away.
- **Bottom bar:** more room above it, it stays visible while posts open and close, and Chat no longer hides it when you're not in a conversation.
- **Leaving and coming back:** backing out of the app starts you fresh on Home next time; switching apps still brings you back to where you were. Old notifications no longer reopen their post.
- **Community notes:** links inside notes open (x.com links open in the app), the note page has the right title, and back leaves it in one press.
- **Zero Slop:** the label on profiles sits next to the @handle; showing a blurred or hidden post now animates in place. Zero Slop stays off until you turn it on.

## 0.2.0 (2026-12-09)

### Latest
- **Zero Slop (new, off by default):** community labels for AI slop, from the Zero Slop registry. Turn it on in App Settings → Zero Slop.
  - Posts get a label next to their time: "Slop factory", "High AI use", "Suspicious", "Human", "82% AI" or "AI image". Profiles get a label and a notice.
  - Blur or hide flagged posts, from a threshold you choose.
  - Tap a label to see why, vote on it, or say whether a post (or account) is slop yourself, with 5 seconds to undo.
  - Optional: bait phrases ("comment AI and I'll DM you", "here are 7 tools…") are underlined, worked out on your phone.
- **Bottom navigation bar:** the cover screen has a regular navigation bar again; the compose button tucks away while you scroll.
- **Tabs:** Home, Notifications, profiles, follow lists, communities and search results switch with proper tabs.
- **Back gesture:** posts, profiles, the post beside the list and the composer follow your finger as you swipe back.
- **Composer:**
  - Opens out of the button you tapped and settles smoothly, with the keyboard arriving as it lands.
  - Take a photo or record a video right from the composer.
  - Bold and italic for Premium accounts; formatted posts from others now show their formatting.
- **Community notes:** open the full note, and links inside notes work.
- **Alt text:** tap ALT on a photo (or the description in the viewer) to read it in full and copy it.
- **Home:** no more duplicate search button; Search is in the navigation bar.
- **Report a problem:** from the menu, App Settings or a post's ⋮. It makes an anonymous report of what you see in the app and on x.com, and you choose what goes in (screenshots and real text are off unless you tick them). Save it, attach it to a GitHub issue, or share it.
- **Settings** is now called **App Settings**.

## 0.1.0 (2026-12-09)

### Latest
- **Navigation bar:** bounces back out of the compose button when you scroll up, and the Notifications count is no longer cut off.
- **New font:** the app is set in Allo, with a Round (default) or Sharp style under Settings → Appearance → Font.
- **Chat:**
  - The inbox runs to the bottom of the screen, with no empty band under the navigation bar.
  - Inside a conversation the navigation bar steps aside, so the message box sits at the bottom.
  - The new-message sheet slides up smoothly instead of popping in, the navigation bar makes room for it, and it stays fully visible above the keyboard.
- **Settings → About:** open-source licences.
- **Fixed:** a crash when opening the sidebar while the Notifications badge showed a number.
- **Profiles:**
  - Tap Following or Followers to see the lists (plus verified followers). On the unfolded Fold, a person you tap opens beside the list.
  - Edit profile is native: change your banner (or remove it), photo, name, bio, location and website, with character counters. Saving asks first.
  - Profiles without a banner no longer count as having one.
- **Composer:**
  - Full screen; it grows out of the button you tapped and the keyboard only comes up once it's there.
  - Write threads: "Add to thread" continues with another post, each with its own photos and character count. Posting shows "Posting 2 of 3…".
  - Video attachments show a preview frame.
- **Unfolded Fold:**
  - The second column slides in beside the list instead of popping up, and the post you opened stays where it was.
  - The divider position is remembered.
  - Home's top bar drops the search button (the sidebar has Search).
- **Cover screen:**
  - The navigation bar is centred, with the Post button at the edge.
  - Settings pages hide both for a cleaner full-screen look.
- **Mute and block:** Undo now confirms ("Unmuted"). The block dialog warns that follows between you are removed.
- **Posts:** a steady gap under the header, so photos no longer touch the avatar.
- **Settings:** calmer, consistent icons.
- **Tabs:** switching back to Home from another tab is more reliable.
- **Writing posts:** the Post button, Reply and Quote open a composer.
  - It has a character ring and up to four photos (or one video or GIF) with alt text.
  - If you leave with unsent text, it asks first.
  - Posting continues in the background, with a View button when done.
  - A thread you're viewing refreshes to show your reply.
- **Post menu:**
  - Delete your own posts, with confirmation; they disappear everywhere at once.
  - Mute or block the author, with Undo.
  - Report on x.com.
- **Notifications:** mentions, replies, likes, reposts and new followers arrive as system notifications, checked every 15 minutes. Tap one to open it. Settings → Notifications turns them off.
- **Notifications tab:** shows an unread badge.
- **Chat and Grok:** stay loaded when you switch tabs, so coming back is instant. The navigation bar stays put on these pages.
- **Palettes:** choose MaterialX colours, the X look (white or "Lights out" black), or classic Twitter (with "Dim" navy).
- **Navigation:** calmer navigation colours. The compose button sits at the screen edge and stays there while the bar tucks away.
- **Home:** For you and Following switch in the top bar, next to search.
- **Unfolded Fold:**
  - One column until you open something; then two columns with a divider you can drag.
  - The labelled sidebar slides over the content smoothly, and your avatar lives in the sidebar.
- **Back:** always closes the most recent thing you opened, and no longer quits the app unexpectedly.
- **Motion:**
  - Repost and Quote pop up above the repost button.
  - Profiles expand out of the avatar you tapped.
  - Videos grow out of their thumbnail into full screen.
- **Refresh:** goes back to the top, with no posts overlapping.
- **Chat:** no dark band under the bar, and full width on the unfolded screen.
- **Privacy, on by default:**
  - Links you copy, share or open lose their tracking tags.
  - X's telemetry and ad trackers are blocked in web pages.
- **Speed:**
  - Posts open instantly while replies load.
  - Slow or failed loads (such as HTTP 522) retry automatically.

### Chat
- Chat now uses the app's Material colours, with rounder tonal message bubbles. Messages stay end-to-end encrypted by X.

### Communities
- Native Communities: your communities and their combined feed, Explore, and a community page with join/leave, About & rules, and Top / Latest / Media.

### Posts and threads
- Expressive post cards: tonal, rounded, and they react to touch.
- Like pops with a burst of hearts. Repost splits into Repost | Quote right where you tapped.
- Reposts are labelled with who reposted them.
- A compact stats line shows views, quotes and bookmarks.
- Threads open as a large main post with replies on one continuous sheet, sortable by Top, Recent or Most liked.

### Media
- The full-screen viewer grows out of the thumbnail and shrinks back into it. Swipe down or press back to close.
- Pinch or double-tap to zoom, and alt text is shown.
- Save photos (full size) and videos to your gallery.
- Video controls: play/pause, scrubber, speed, mute, and double-tap to skip 10 seconds.

### Navigation and layout
- On phones, a floating toolbar that tucks away while you scroll.
- On the unfolded Fold, a navigation rail and a second column: the Deck (Following, Mentions, Activity) or the post or profile you opened.
- Choose and reorder the items in the navigation bar.
- Predictive back gestures, and edge-to-edge screens with see-through system bars.

### Timelines and screens
- Home (For you / Following), Search (Top, Latest, People, Media), Notifications (All, Verified, Mentions), Bookmarks, Profiles.
- Pull to refresh and endless scrolling.
- Profiles have a round avatar, stat tiles, and Posts / Replies / Media tabs.

### Accounts
- Sign in with X's own login page. Your session is stored encrypted on the device.
- Several accounts: switch with one tap from the drawer.

### Theme
- Material You colours from your wallpaper, or pick your own colour.
- Light, dark, or follow the system. Pure black and contrast options.
- Expressive motion can be turned off.

### Ad blocking
- Promoted posts and inserted suggestions are hidden.
- Mute words, accounts and domains.

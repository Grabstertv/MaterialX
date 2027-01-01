package com.grabsterstudios.materialx.ui.shell

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.Motion
import com.grabsterstudios.materialx.designsystem.ThemeSettings
import com.grabsterstudios.materialx.ui.bookmarks.BookmarksScreen
import com.grabsterstudios.materialx.ui.home.HomeScreen
import com.grabsterstudios.materialx.ui.nav.AdBlockKey
import com.grabsterstudios.materialx.designsystem.outerMargin
import com.grabsterstudios.materialx.ui.common.PageFrame
import com.grabsterstudios.materialx.ui.nav.LocalSettingBeside
import com.grabsterstudios.materialx.ui.nav.settingBeside
import com.grabsterstudios.materialx.ui.nav.AppSettingsKey
import com.grabsterstudios.materialx.ui.nav.LocalPaneRole
import com.grabsterstudios.materialx.ui.nav.LocalSelectedPostId
import com.grabsterstudios.materialx.ui.nav.PaneRole
import com.grabsterstudios.materialx.ui.nav.CommunitiesKey
import com.grabsterstudios.materialx.ui.nav.CommunityKey
import com.grabsterstudios.materialx.ui.communities.CommunitiesScreen
import com.grabsterstudios.materialx.ui.communities.CommunityScreen
import com.grabsterstudios.materialx.ui.nav.ListsKey
import com.grabsterstudios.materialx.ui.nav.NavBarSettingsKey
import com.grabsterstudios.materialx.ui.nav.SelfProfileKey
import com.grabsterstudios.materialx.ui.nav.SidebarSettingsKey
import com.grabsterstudios.materialx.ui.settings.AppSettingsScreen
import com.grabsterstudios.materialx.ui.settings.NavBarSettingsScreen
import com.grabsterstudios.materialx.ui.settings.SidebarSettingsScreen
import com.grabsterstudios.materialx.ui.nav.AppearanceKey
import com.grabsterstudios.materialx.ui.nav.BookmarksKey
import com.grabsterstudios.materialx.ui.nav.HomeKey
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.NotificationsKey
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.SearchKey
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.notifications.NotificationsScreen
import com.grabsterstudios.materialx.ui.post.PostDetailScreen
import com.grabsterstudios.materialx.ui.profile.ProfileScreen
import com.grabsterstudios.materialx.ui.search.SearchScreen
import com.grabsterstudios.materialx.ui.settings.AdBlockSettingsScreen
import com.grabsterstudios.materialx.ui.settings.ThemeSettingsScreen
import com.grabsterstudios.materialx.ui.web.WebScreen
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleOut
import androidx.compose.material3.LoadingIndicator
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.ui.nav.ComposerSettingsKey
import com.grabsterstudios.materialx.ui.nav.EditProfileKey
import com.grabsterstudios.materialx.ui.nav.FeedSettingsKey
import com.grabsterstudios.materialx.ui.nav.FollowListKey
import com.grabsterstudios.materialx.ui.nav.LicensesKey
import com.grabsterstudios.materialx.ui.nav.LocalMorph
import com.grabsterstudios.materialx.ui.nav.morphFor
import com.grabsterstudios.materialx.ui.nav.postRun
import com.grabsterstudios.materialx.ui.post.ThreadSeeds
import com.grabsterstudios.materialx.ui.nav.ProfileOrigin
import com.grabsterstudios.materialx.ui.nav.ReportKey
import com.grabsterstudios.materialx.ui.nav.ZeroSlopKey
import com.grabsterstudios.materialx.ui.home.SideColumn
import com.grabsterstudios.materialx.ui.profile.EditProfileScreen
import com.grabsterstudios.materialx.ui.profile.FollowListScreen
import com.grabsterstudios.materialx.ui.report.ReportScreen
import com.grabsterstudios.materialx.ui.settings.ComposerSettingsScreen
import com.grabsterstudios.materialx.ui.settings.FeedSettingsScreen
import com.grabsterstudios.materialx.ui.settings.LicensesScreen
import com.grabsterstudios.materialx.ui.settings.X_SETTINGS_URL
import com.grabsterstudios.materialx.ui.settings.ZeroSlopSettingsScreen

/** The current tab's back stack. Tab switches fade and scale through; pushes slide on the shared X axis. */
@Composable
internal fun TabContent(tab: Tab, stacks: Map<Tab, NavBackStack<NavKey>>) {
    val holder = rememberSaveableStateHolder()
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = tab,
        transitionSpec = {
            // Fade-through: the old tab is gone before the new one fades and settles in.
            (Motion.fadeThroughIn() + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f)) togetherWith Motion.fadeThroughOut()
        },
        label = "tab",
    ) { t ->
        holder.SaveableStateProvider(t.name) {
            TabNavDisplay(stacks.getValue(t))
        }
    }
}

@Composable
private fun TabNavDisplay(stack: NavBackStack<NavKey>) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    // Two columns from 840dp (the unfolded Fold is ~860dp wide); below that a split is too cramped.
    val widthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value }
    // One scene per list entry: the right column slides in and out without a scene change (D31).
    val saved by container.settings.splitFraction.collectAsStateWithLifecycle(0.5f)
    val scope = rememberCoroutineScope()
    val split = remember { SplitState(saved) { f -> scope.launch { container.settings.setSplitFraction(f) } } }
    LaunchedEffect(saved) { split.fraction = saved }
    val sideColumn by container.sideColumn.collectAsStateWithLifecycle()
    val listDetail = remember(widthDp >= 840, widthDp >= 1200, stack) { TwoPaneStrategy<NavKey>(enabled = widthDp >= 840, split = split, onClose = { pages -> repeat(pages) { if (stack.size > 1) stack.removeAt(stack.lastIndex) } }, besideShown = { sideColumn }, outer = outerMargin(widthDp.dp), beside = { SideColumn(onHide = { scope.launch { container.settings.setSideColumn(false) } }) }) }
    val twoPane = widthDp >= 840
    // The post open on the right (if it came from the list) is highlighted in the list.
    val selectedPost = if (twoPane) stack.lastOrNull { it is PostKey && it.inList }?.let { (it as PostKey).id } else null
    val listRole = if (twoPane) PaneRole.List else PaneRole.Single
    val detailRole = if (twoPane) PaneRole.Detail else PaneRole.Single
    val setting = stack.settingBeside(twoPane)
    @Composable fun Pane(role: PaneRole, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalPaneRole provides role, LocalSelectedPostId provides selectedPost, LocalSettingBeside provides setting) {
            // Two columns leave the room at the window's sides themselves.
            PageFrame(if (role == PaneRole.Single) outerMargin(widthDp.dp) else 0.dp, content)
        }
    }
    // Opening a post on compact: the card grows into the page's hero (shared bounds, see
    // sharedPost) while the list fades through to the page: the list is gone in the first 90 ms,
    // then the page fades in, so the two are never seen through each other (D54). Back mirrors it.
    // The morphing card is drawn in the overlay, solid the whole way.
    // Back from a post is the continuity animation in reverse (D59): the list is in place underneath,
    // fully drawn, and the hero shrinks back into its card (shared bounds, drawn in the overlay) while
    // the rest of the page fades away early. The back gesture scrubs it; release or a button runs it.
    val postTransitions = NavDisplay.transitionSpec {
        Motion.fadeThroughIn() togetherWith Motion.fadeThroughOut()
    } + NavDisplay.popTransitionSpec {
        (EnterTransition.None togetherWith Motion.fadeThroughOut()).apply { targetContentZIndex = -1f }
    } + NavDisplay.predictivePopTransitionSpec {
        // The page's other rows (replies, top bar) are gone in the first fifth of the swipe, so they
        // hardly overlap the list coming back underneath; the post itself morphs on its own.
        (EnterTransition.None togetherWith fadeOut(Motion.seek(BACK_SEEK_MS / 5))).apply { targetContentZIndex = -1f }
    }
    val motion = MaterialTheme.motionScheme
    // Profiles expand out of wherever they were opened from (the tapped avatar) and shrink back
    // into it; plain pages keep the shared-axis slide below.
    // Only a tapped avatar has somewhere to expand from; names, mentions and the drawer open the
    // profile with the ordinary page slide. The list underneath stays fully drawn (no crossfade
    // with a half-transparent profile), and on the way back the profile's content is gone within
    // the first stretch while its avatar flies home.
    val expandScale = motion.defaultSpatialSpec<Float>()
    val offset = motion.defaultSpatialSpec<IntOffset>()
    // Pages move on the spatial spring and fade *through* (old page gone first, then the new one),
    // so two half-transparent pages are never drawn over each other (D54). The fades are timed:
    // the effects springs settle in two or three frames and made pages blink out.
    val push = slideInHorizontally(offset) { it / 5 } + Motion.fadeThroughIn() togetherWith
        slideOutHorizontally(offset) { -it / 10 } + Motion.fadeThroughOut()
    val fromAvatar = { ProfileOrigin.avatarId != null }
    // Opened from an avatar: the page grows out of it on the spatial spring and fades in right away
    // (its avatar flies to the header as a shared element); the list stays drawn beneath. Back is the
    // same continuity in reverse: the profile shrinks toward the avatar and fades, over the list.
    // Opened any other way, it is a plain page (fade-through back).
    val toAvatar = { spec: FiniteAnimationSpec<Float>, fade: FiniteAnimationSpec<Float> ->
        (EnterTransition.None togetherWith
            (scaleOut(spec, targetScale = 0.6f, transformOrigin = ProfileOrigin.pivot) + fadeOut(fade)))
            .apply { targetContentZIndex = -1f }
    }
    val profileTransitions = NavDisplay.transitionSpec {
        if (!fromAvatar()) push
        else (scaleIn(expandScale, initialScale = 0.2f, transformOrigin = ProfileOrigin.pivot) +
            Motion.fadeThroughIn(delay = 0)) togetherWith ExitTransition.KeepUntilTransitionsFinished
    } + NavDisplay.popTransitionSpec {
        if (!fromAvatar()) pagePop()
        else toAvatar(tween(BACK_COMMIT_MS, easing = Motion.EmphasizedAccelerate), tween(BACK_COMMIT_MS, easing = Motion.EmphasizedAccelerate))
    } + NavDisplay.predictivePopTransitionSpec { edge ->
        if (!fromAvatar()) predictivePop(edge)
        else toAvatar(backScaleSeek(), Motion.seek(BACK_FADED_AT))
    }

    // Which posts morph right now (D69, morphFor): the top post (ready for a back gesture, which
    // scrubs before the stack changes), the one just popped while its transition runs, and the
    // thread path between two post pages. Other cards with the same post (it can be in Home and on
    // a profile at once) stay put instead of flying between pages.
    val previousTop = remember { arrayOfNulls<NavKey>(1) }
    val poppedKey = remember { arrayOfNulls<NavKey>(1) }
    val top = stack.lastOrNull()
    if (top !== previousTop[0]) {
        val prev = previousTop[0]
        poppedKey[0] = prev?.takeIf { it !in stack }
        previousTop[0] = top
    }
    val morph = morphFor(stack.toList(), poppedKey[0], ThreadSeeds::pathOf)

    CompositionLocalProvider(LocalMorph provides morph) {
    NavDisplay(
        backStack = stack,
        onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        sceneStrategies = listOf(listDetail),
        transitionSpec = { push },
        popTransitionSpec = { pagePop() },
        predictivePopTransitionSpec = { edge -> predictivePop(edge) },
        entryProvider = distinctPages(stack, entryProvider {
            // On wide screens Home's second column is the deck until a post or profile takes its place.
            entry<HomeKey>(metadata = TwoPaneStrategy.list(beside = true)) {
                // The button that brings the column back, while it's hidden and nothing else is there.
                val hidden = twoPane && !sideColumn && stack.lastOrNull() is HomeKey
                Pane(listRole) { HomeScreen(onShowTrends = if (hidden) ({ scope.launch { container.settings.setSideColumn(true) } }) else null) }
            }
            entry<SearchKey>(metadata = TwoPaneStrategy.list()) { Pane(listRole) { SearchScreen(it.query, isRoot = it.query == null, edit = it.edit) } }
            entry<NotificationsKey>(metadata = TwoPaneStrategy.list()) { Pane(listRole) { NotificationsScreen() } }
            entry<PostKey>(metadata = TwoPaneStrategy.detail(post = true) + postTransitions) { key ->
                // Fixed when the page first shows: while it leaves it's no longer in the stack.
                val (openedFrom, depth) = remember(key) {
                    val i = stack.indexOfLast { it === key }
                    val below = stack.getOrNull(i - 1) as? PostKey
                    below?.id to (if (i < 0) 1 else postRun(stack.subList(0, i + 1)).first)
                }
                Pane(detailRole) {
                    PostDetailScreen(
                        key.id, heroVisible = !(twoPane && key.inList),
                        openedFrom = openedFrom,
                        depth = if (twoPane) 1 else depth,
                        // Back to the first post of this run of post pages, in one step.
                        onDepth = {
                            val i = stack.indexOfLast { it === key }
                            if (i >= 0) {
                                val first = postRun(stack.subList(0, i + 1)).second
                                while (stack.size > first + 1) stack.removeAt(stack.lastIndex)
                            }
                        },
                    )
                }
            }
            entry<ProfileKey>(metadata = TwoPaneStrategy.detail() + profileTransitions) {
                Pane(detailRole) { ProfileScreen(it.handle) }
            }
            entry<BookmarksKey>(metadata = TwoPaneStrategy.list()) { Pane(listRole) { BookmarksScreen(isRoot = stack.firstOrNull() == BookmarksKey) } }
            entry<EditProfileKey> { Pane(PaneRole.Single) { EditProfileScreen() } }
            // A list in its own right: a profile tapped from it opens beside it.
            entry<FollowListKey>(metadata = TwoPaneStrategy.list()) {
                Pane(listRole) {
                    FollowListScreen(
                        it.userId, it.handle, XRepository.FollowKind.valueOf(it.kind),
                    )
                }
            }
            entry<WebKey> { WebScreen(it, first = stack.firstOrNull() === it) }
            // Settings and the page picked from it, side by side (D101).
            entry<AppSettingsKey>(metadata = TwoPaneStrategy.list(together = true)) { Pane(listRole) { AppSettingsScreen(onOpen = nav::open, onBack = nav::back) } }
            entry<AdBlockKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { AdBlockSettingsScreen(onBack = nav::back) } }
            entry<ReportKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { ReportScreen(onBack = nav::back) } }
            entry<ZeroSlopKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { ZeroSlopSettingsScreen(onBack = nav::back) } }
            entry<NavBarSettingsKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { NavBarSettingsScreen(onBack = nav::back) } }
            entry<SidebarSettingsKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { SidebarSettingsScreen(onBack = nav::back) } }
            entry<FeedSettingsKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { FeedSettingsScreen(onBack = nav::back) } }
            entry<ComposerSettingsKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { ComposerSettingsScreen(onBack = nav::back) } }
            entry<com.grabsterstudios.materialx.ui.nav.SpaceKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { com.grabsterstudios.materialx.ui.spaces.SpaceScreen(it.id) } }
            entry<com.grabsterstudios.materialx.ui.nav.SpacesKey>(metadata = TwoPaneStrategy.list()) { Pane(listRole) { com.grabsterstudios.materialx.ui.spaces.SpacesScreen(isRoot = stack.firstOrNull() == com.grabsterstudios.materialx.ui.nav.SpacesKey) } }
            entry<com.grabsterstudios.materialx.ui.nav.AccountsKey>(metadata = TwoPaneStrategy.detail()) {
                Pane(detailRole) { com.grabsterstudios.materialx.ui.settings.AccountsScreen(onAddAccount = com.grabsterstudios.materialx.ui.settings.LocalAddAccount.current, onBack = nav::back) }
            }
            entry<LicensesKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { LicensesScreen(onBack = nav::back) } }
            entry<SelfProfileKey>(metadata = TwoPaneStrategy.list()) {
                val me by container.viewer.collectAsStateWithLifecycle()
                Pane(listRole) { me?.let { ProfileScreen(it.handle, isRoot = stack.firstOrNull() == SelfProfileKey) } ?: CenteredLoading() }
            }
            entry<ListsKey>(metadata = TwoPaneStrategy.list()) {
                Pane(listRole) { com.grabsterstudios.materialx.ui.lists.ListsScreen(isRoot = stack.firstOrNull() == ListsKey) }
            }
            // A list's posts open beside it, like a feed.
            entry<com.grabsterstudios.materialx.ui.nav.ListKey>(metadata = TwoPaneStrategy.list()) {
                Pane(listRole) { com.grabsterstudios.materialx.ui.lists.ListScreen(it.id) }
            }
            entry<com.grabsterstudios.materialx.ui.nav.ListMembersKey>(metadata = TwoPaneStrategy.list()) {
                Pane(listRole) {
                    com.grabsterstudios.materialx.ui.lists.ListMembersScreen(it.id, com.grabsterstudios.materialx.network.ListPeople.valueOf(it.kind))
                }
            }
            entry<CommunitiesKey>(metadata = TwoPaneStrategy.list()) {
                Pane(listRole) { CommunitiesScreen(isRoot = stack.firstOrNull() == CommunitiesKey) }
            }
            entry<CommunityKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { CommunityScreen(it.id) } }
            entry<com.grabsterstudios.materialx.ui.nav.HiddenRepliesKey>(metadata = TwoPaneStrategy.detail()) {
                Pane(detailRole) { com.grabsterstudios.materialx.ui.post.HiddenRepliesScreen(it.postId) }
            }
            entry<AppearanceKey>(metadata = TwoPaneStrategy.detail()) {
                val theme by container.settings.theme.collectAsStateWithLifecycle(ThemeSettings())
                val scope = rememberCoroutineScope()
                Pane(detailRole) { ThemeSettingsScreen(theme, onChange = { f -> scope.launch { container.settings.updateTheme(f) } }, onBack = nav::back) }
            }
        }),
    )
    }
}

/*
 * Back on one-pane screens (D59), after Android's predictive back guidelines:
 * - Plain full-screen pages: a fade-through the back gesture scrubs. The page you leave scales
 *   100 → 90 % and has faded out by 35 % of the swipe; the page you return to scales 110 → 100 % and
 *   fades in from there. Release (or the back button, or the bar's arrow) finishes the same
 *   fade-through quickly; swiping back undoes it.
 * - Pages that grew out of something (a post from its card, a profile from an avatar): back is
 *   that continuity in reverse, with the list fully drawn underneath (postTransitions,
 *   profileTransitions). The guidelines: with a navigation library, run the shared element
 *   transition on back instead of scaling the screen.
 * NavDisplay owns the gesture; no page has its own back handler.
 */

/** Gesture progress eased (decelerate, 0,0,0,1), as the guidelines ask for scale previews. */
private val BackDecelerate = CubicBezierEasing(0f, 0f, 0f, 1f)
private fun backScaleSeek() = tween<Float>(BACK_SEEK_MS, easing = BackDecelerate)

/** While the finger moves (plain pages). */
@Suppress("UNUSED_PARAMETER")
private fun AnimatedContentTransitionScope<*>.predictivePop(edge: Int): ContentTransform {
    val enter = scaleIn(backScaleSeek(), initialScale = 1.1f) +
        fadeIn(Motion.seek(BACK_SEEK_MS - BACK_FADED_AT, BACK_FADED_AT))
    val exit = scaleOut(backScaleSeek(), targetScale = 0.9f) +
        fadeOut(Motion.seek(BACK_FADED_AT))
    return (enter togetherWith exit).apply { targetContentZIndex = -1f }
}

/** Released, or any other back (plain pages): the fade-through, quickly. */
private fun AnimatedContentTransitionScope<*>.pagePop(): ContentTransform {
    val scale = tween<Float>(BACK_COMMIT_MS, easing = Motion.EmphasizedDecelerate)
    val enter = scaleIn(scale, initialScale = 1.1f) + Motion.fadeThroughIn()
    val exit = scaleOut(scale, targetScale = 0.9f) + Motion.fadeThroughOut()
    return (enter togetherWith exit).apply { targetContentZIndex = -1f }
}

@Composable
private fun CenteredLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
}

/**
 * The same page can be in the stack twice (a post, a reply to it, then the post again). The library
 * tells pages apart by what they show, so both shared one scroll position; the second and later
 * ones get an identity of their own (D84).
 */
private fun distinctPages(stack: List<NavKey>, pages: (NavKey) -> NavEntry<NavKey>): (NavKey) -> NavEntry<NavKey> = { key ->
    val entry = pages(key)
    val n = samePagesBelow(stack, key)
    if (n == 0) entry else NavEntry(key, contentKey = "${entry.contentKey}#$n", metadata = entry.metadata) { entry.Content() }
}

/** How many pages equal to [key] sit under this very one. */
internal fun samePagesBelow(stack: List<NavKey>, key: NavKey): Int {
    val i = stack.indexOfFirst { it === key }
    return if (i <= 0) 0 else stack.subList(0, i).count { it == key }
}

/** App settings pages: shown full-screen on the cover screen. */
internal fun isSettingsKey(k: NavKey) = k is AppSettingsKey || k is AppearanceKey || k is NavBarSettingsKey || k is SidebarSettingsKey || k is AdBlockKey ||
    k is LicensesKey || k is ZeroSlopKey ||
    k is ReportKey ||
    k is FeedSettingsKey || k is ComposerSettingsKey || k is com.grabsterstudios.materialx.ui.nav.AccountsKey ||
    (k is WebKey && !k.root && k.url.startsWith(X_SETTINGS_URL))

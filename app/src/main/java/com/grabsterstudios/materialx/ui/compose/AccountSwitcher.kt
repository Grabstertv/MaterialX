package com.grabsterstudios.materialx.ui.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.data.AccountsState
import com.grabsterstudios.materialx.data.StoredAccount
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.ui.post.Avatar
import kotlinx.coroutines.launch

/** Which account a post being written goes out from (D88). */
internal object PostAs {
    /** The account picked for this post, while it's still signed in; else the active one. */
    fun account(picked: String?, state: AccountsState): String? =
        picked?.takeIf { id -> state.accounts.any { it.id == id } } ?: state.active?.id

    /** The next account down the switcher's order ([step] 1) or up (-1), going round. */
    fun next(from: String?, step: Int, state: AccountsState): String? {
        val ids = state.accounts.map { it.id }
        if (ids.size < 2) return null
        return ids[Math.floorMod(ids.indexOf(from) + step, ids.size)]
    }

    /** How long a post from [user] can be. Not known yet counts as no Premium. */
    fun limit(user: User?): Int = if (user?.isPremium == true) 25_000 else 280
}

/** The account as the switcher last saw it, for when its full profile isn't loaded. */
fun StoredAccount.asUser(): User? = handle?.let { User(id, it, name ?: it, avatarUrl = avatarUrl) }

/** How far the picture is dragged for each account it moves by. */
private val STEP = 36.dp

/**
 * Your picture beside the post being written: tap for a menu of your accounts, or swipe it up or
 * down to go through them, and the post goes out from the one shown. Just the picture when
 * there's nothing to pick from ([accounts] null).
 */
@Composable
internal fun PostAsAvatar(user: User?, accounts: AccountsState?, badge: Boolean, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    if (accounts == null || user == null) {
        Box(modifier.size(40.dp)) { user?.let { Avatar(it, 40.dp, clickable = false) } }
        return
    }
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    // Which way the pictures slide: the new one comes in from the side the finger is pulling from.
    var direction by remember { mutableIntStateOf(1) }
    val drag = remember { Animatable(0f) }
    val spring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val current by rememberUpdatedState(user.id)
    val state by rememberUpdatedState(accounts)
    val pick by rememberUpdatedState(onPick)
    fun go(id: String, dir: Int) {
        if (id == current) return
        direction = dir
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        pick(id)
    }
    Box(modifier.size(40.dp)) {
        Box(
            Modifier.size(40.dp)
                .pointerInput(Unit) {
                    val step = STEP.toPx()
                    var moved = 0f
                    fun release() { moved = 0f; scope.launch { drag.animateTo(0f, spring) } }
                    detectVerticalDragGestures(onDragEnd = ::release, onDragCancel = ::release) { change, dy ->
                        change.consume()
                        moved += dy
                        if (kotlin.math.abs(moved) >= step) {
                            // Swiping up brings the next one in from below.
                            val dir = if (moved < 0) 1 else -1
                            moved = 0f
                            PostAs.next(current, dir, state)?.let { go(it, dir) }
                        }
                        scope.launch { drag.snapTo(moved * 0.3f) }
                    }
                }
                .clickable(remember { MutableInteractionSource() }, ripple(bounded = false, radius = 24.dp)) { menu = true }
                .clearAndSetSemantics {
                    contentDescription = "Posting as @${user.handle}"
                    role = Role.DropdownList
                    onClick("Change account") { menu = true; true }
                    customActions = accounts.accounts.filter { it.id != user.id }.map { a ->
                        CustomAccessibilityAction("Post as @${a.handle ?: a.id}") { go(a.id, 1); true }
                    }
                }
                .clipToBounds(),
        ) {
            val slide = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
            val fade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                user, contentKey = { it.id }, label = "post as",
                transitionSpec = {
                    (slideInVertically(slide) { it * direction } + fadeIn(fade)) togetherWith
                        (slideOutVertically(slide) { -it * direction } + fadeOut(fade))
                },
                modifier = Modifier.graphicsLayer { translationY = drag.value },
            ) { Avatar(it, 40.dp, clickable = false) }
        }
        // Says it can be changed.
        if (badge) Box(
            Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(18.dp)
                .background(scheme.surface, CircleShape).background(scheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.UnfoldMore, null, Modifier.size(14.dp), tint = scheme.onSecondaryContainer) }
        DropdownMenu(menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
            accounts.accounts.forEachIndexed { i, a ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(a.name ?: a.handle ?: a.id, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            a.handle?.let { Text("@$it", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1) }
                        }
                    },
                    leadingIcon = { a.asUser()?.let { Avatar(it, 32.dp, clickable = false) } },
                    trailingIcon = { if (a.id == user.id) Icon(Icons.Filled.Check, "Selected") },
                    onClick = {
                        menu = false
                        go(a.id, if (i >= accounts.accounts.indexOfFirst { it.id == user.id }) 1 else -1)
                    },
                )
            }
        }
    }
}

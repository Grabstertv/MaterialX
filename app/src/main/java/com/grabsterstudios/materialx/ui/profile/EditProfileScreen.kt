package com.grabsterstudios.materialx.ui.profile

import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.ui.compose.MediaPrep
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.CancellationException

/**
 * Edit the signed-in account's banner, avatar, name, bio, location and website, natively.
 * Pictures are centre-cropped to X's shapes (3:1 banner, square avatar) and previewed that way.
 * Saving confirms first, because every change is public at once.
 */
@Composable
fun EditProfileScreen() {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by container.viewer.collectAsStateWithLifecycle()
    val user = me ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
        return
    }

    var name by rememberSaveable { mutableStateOf(user.name) }
    var bio by rememberSaveable { mutableStateOf(user.bio.orEmpty()) }
    var location by rememberSaveable { mutableStateOf(user.location.orEmpty()) }
    var website by rememberSaveable { mutableStateOf(user.url.orEmpty()) }
    var avatar by rememberSaveable { mutableStateOf<Uri?>(null) }
    var banner by rememberSaveable { mutableStateOf<Uri?>(null) }
    var removeBanner by rememberSaveable { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val textChanged = name != user.name || bio != user.bio.orEmpty() || location != user.location.orEmpty() || website != user.url.orEmpty()
    val changed = textChanged || avatar != null || banner != null || removeBanner
    val valid = name.isNotBlank() && name.length <= 50 && bio.length <= 160 && location.length <= 30 && website.length <= 100

    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> avatar = u } }
    val pickBanner = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> banner = u; removeBanner = false } }
    val images = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    BackHandler(enabled = changed && !saving) { confirmDiscard = true }

    fun save() {
        saving = true
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    if (removeBanner && banner == null) container.repo.removeBanner()
                    banner?.let { u ->
                        val bytes = MediaPrep.cropped(context, u, 3f, 1500)
                        container.repo.setBanner(container.repo.uploadMedia(bytes, "image/jpeg"))
                    }
                    avatar?.let { u ->
                        val bytes = MediaPrep.cropped(context, u, 1f, 400)
                        container.repo.setAvatar(container.repo.uploadMedia(bytes, "image/jpeg"))
                    }
                    if (textChanged) container.repo.updateProfile(name.trim(), bio.trim(), location.trim(), website.trim())
                }
                runCatching { container.repo.viewer() }.getOrNull()?.let { container.viewer.value = it }
            }
            saving = false
            result.onSuccess {
                container.profileEdits.value++
                nav.showMessage("Profile updated")
                nav.back()
            }.onFailure { e ->
                if (e is CancellationException) throw e
                nav.showMessage("Couldn't update your profile: ${e.message ?: "something went wrong"}")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit profile", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = {
                    IconButton(onClick = { if (changed) confirmDiscard = true else nav.back() }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = { confirm = true }, enabled = changed && valid && !saving,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { if (saving) LoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary) else Text("Save") }
                },
                contentPadding = Space.bar,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                    .padding(horizontal = Space.page).padding(bottom = Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                // Banner (3:1) with the round avatar overlapping its bottom edge, like the profile.
                Box(Modifier.fillMaxWidth().padding(top = Space.s, bottom = Space.xxl)) {
                    val bannerModel = banner ?: user.bannerUrl.takeUnless { removeBanner }
                    PictureSlot(
                        model = bannerModel, label = "Change banner", shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.fillMaxWidth().aspectRatio(3f),
                    ) { pickBanner.launch(images) }
                    if (bannerModel != null) {
                        FilledTonalIconButton(
                            onClick = { banner = null; removeBanner = user.bannerUrl != null },
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.align(Alignment.TopEnd).padding(Space.s).size(48.dp),
                        ) { Icon(Icons.Outlined.Delete, "Remove banner") }
                    }
                    PictureSlot(
                        model = avatar ?: user.avatarUrl, label = "Change profile photo", shape = CircleShape,
                        modifier = Modifier.align(Alignment.BottomStart).offset(x = Space.m - Space.xs, y = Space.xxl).size(104.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape).padding(Space.xs),
                    ) { pickAvatar.launch(images) }
                }
                Field("Name", name, 50) { name = it }
                Field("Bio", bio, 160, minLines = 3) { bio = it }
                Field("Location", location, 30) { location = it }
                Field("Website", website, 100, keyboard = KeyboardType.Uri) { website = it }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Update your profile?") },
            text = { Text("Your changes will be public straight away.") },
            confirmButton = { TextButton(onClick = { confirm = false; save() }) { Text("Update") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep editing") } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("Your edits haven't been saved.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; nav.back() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
}

/** A picture you can tap to replace, with a camera badge so it reads as editable. */
@Composable
private fun PictureSlot(model: Any?, label: String, shape: Shape, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.primaryContainer).clickable(onClickLabel = label, onClick = onClick)) {
        if (model != null) AsyncImage(model, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.align(Alignment.Center).size(48.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.AddAPhoto, label, Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun Field(label: String, value: String, max: Int, minLines: Int = 1, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(if (minLines == 1) it.replace("\n", "") else it) },
        label = { Text(label) },
        supportingText = { Text("${value.length} / $max", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End) },
        isError = value.length > max,
        singleLine = minLines == 1,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

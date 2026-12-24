package com.grabsterstudios.materialx.ui.settings

import com.grabsterstudios.materialx.designsystem.revealIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically

private data class License(val name: String, val holder: String, val license: String, val asset: String?)

private val licenses = listOf(
    License(
        "MaterialX", "Grabster Studios",
        "GNU General Public License v3.0. You may copy, change and share it under the same licence.", null,
    ),
    License(
        "Allo typeface", "Copyright 2026 Josh Puckett · Copyright (c) 2016 The Inter Project Authors",
        "SIL Open Font License 1.1", "licenses/Allo-OFL.txt",
    ),
    License(
        "RE2/J", "Copyright (c) 2009 The Go Authors",
        "Go License (BSD-style). Runs the patterns in your filters.", "licenses/RE2J.txt",
    ),
    License(
        "Zero Slop community registry", "Zero Slop by woodrock · github.com/woodrock/zero-slop",
        "Labels and votes come from the Zero Slop community registry. MaterialX uses its own code to read and add to it; no Zero Slop code is included.", null,
    ),
)

/** Open-source notices: the app's own licence and the full text of bundled licences. */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Open-source licences", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = {
                    IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
            ) {
                licenses.forEach { l -> item(l.name) { LicenseCard(l) } }
            }
        }
    }
}

@Composable
private fun LicenseCard(l: License) {
    val context = LocalContext.current
    var open by rememberSaveable(l.name) { mutableStateOf(false) }
    val text = remember(l.asset) { l.asset?.let { a -> runCatching { context.assets.open(a).bufferedReader().use { it.readText() } }.getOrNull() } }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(20.dp)) {
            Text(l.name, style = MaterialTheme.typography.titleMediumEmphasized)
            Text(l.holder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            Text(l.license, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            if (text != null) {
                TextButton(onClick = { open = !open }, modifier = Modifier.padding(top = 4.dp)) { Text(if (open) "Hide licence" else "Show licence") }
                AnimatedVisibility(
                    open,
                    enter = revealIn(),
                    exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    Text(text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

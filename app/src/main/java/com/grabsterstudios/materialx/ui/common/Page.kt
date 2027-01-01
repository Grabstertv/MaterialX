package com.grabsterstudios.materialx.ui.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.designsystem.Space

/** What every page is drawn in: centred, never wider than [Space.maxWidth], with [outer] at the sides. */
@Composable
fun PageFrame(outer: Dp = 0.dp, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(horizontal = outer), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = Space.maxWidth).fillMaxSize()) { content() }
    }
}

/** A card on a page: it starts at the page's edge, [Space.s] from the next one. */
fun Modifier.pageCard(): Modifier = fillMaxWidth().padding(horizontal = Space.page, vertical = Space.xs)

/** The title of a section. [start]: 16dp in from the cards; lists that already have the page's edge pass that. */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier, start: Dp = Space.text) {
    Text(
        text, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = start, end = start, top = Space.l, bottom = Space.s).semantics { heading() },
    )
}

/** Something is loading, at the same place on every page. */
@Composable
fun PageLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(Space.xxl), Alignment.Center) { LoadingIndicator() }
}

/** Nothing here, or it went wrong: one line, and what can be done about it. */
@Composable
fun PageMessage(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) OutlinedButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(action) }
    }
}

/** Something you can open, as a card: a picture, a few lines, and what you can do with it (people, lists, communities). */
@Composable
fun CardRow(
    onClick: () -> Unit, modifier: Modifier = Modifier,
    leading: @Composable () -> Unit, trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.pageCard(),
    ) {
        Row(Modifier.padding(start = Space.m, end = if (trailing != null) Space.s else Space.m, top = Space.m, bottom = Space.m), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Column(Modifier.weight(1f).padding(start = Space.m, end = if (trailing != null) Space.s else 0.dp), verticalArrangement = Arrangement.spacedBy(Space.xxs), content = content)
            trailing?.invoke()
        }
    }
}

/** The top of a list's or community's page: its banner as a card, then its name and [content] on the text edge. */
@Composable
fun BannerHeader(
    title: String, banner: @Composable (Modifier, Shape) -> Unit, titleEnd: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        banner(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.page, vertical = Space.s).aspectRatio(3f), RoundedCornerShape(32.dp))
        Column(Modifier.padding(horizontal = Space.text, vertical = Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.weight(1f, fill = false))
                titleEnd()
            }
            content()
        }
    }
}

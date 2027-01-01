package com.grabsterstudios.materialx.ui.search

import androidx.compose.foundation.layout.PaddingValues
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.data.Translator
import com.grabsterstudios.materialx.model.SearchMedia
import com.grabsterstudios.materialx.model.SearchQuery
import com.grabsterstudios.materialx.ui.settings.ChoiceDialog
import com.grabsterstudios.materialx.ui.settings.TRANSLATE_TARGETS
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class Day { Since, Until }

/** X's advanced search as a form. Opens filled in from [text]; Search gives the query back. */
@Composable
internal fun AdvancedSearchSheet(text: String, onDismiss: () -> Unit, onSearch: (String) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val start = remember { SearchQuery.parse(text) }
    var q by remember { mutableStateOf(start) }
    // Several words at once, as typed (split only when searching).
    var none by remember { mutableStateOf(start.none.joinToString(", ")) }
    var day by remember { mutableStateOf<Day?>(null) }
    var languages by remember { mutableStateOf(false) }
    val query = q.copy(none = none.split(',').map { it.trim() }.filter { it.isNotEmpty() }).text()

    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(bottom = Space.l)) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                Text("Advanced search", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.semantics { heading() })
                Field("Words", q.words) { q = q.copy(words = it) }
                Field("Exact phrase", q.phrase) { q = q.copy(phrase = it) }
                Field("None of these words", none, "Separate them with commas") { none = it }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    Field("From account", q.from, modifier = Modifier.weight(1f), prefix = "@") { q = q.copy(from = it.trimStart('@')) }
                    Field("To account", q.to, modifier = Modifier.weight(1f), prefix = "@") { q = q.copy(to = it.trimStart('@')) }
                }
                Label("Only posts with")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchMedia.entries.forEach { m ->
                        val on = m in q.media
                        FilterChip(
                            selected = on, onClick = { q = q.copy(media = if (on) q.media - m else q.media + m) },
                            label = { Text(m.name) }, leadingIcon = if (on) ({ Icon(Icons.Filled.Check, null) }) else null,
                        )
                    }
                }
                Label("When and in which language")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickChip("From", q.since?.format(DAY), Icons.Outlined.CalendarMonth, { q = q.copy(since = null) }) { day = Day.Since }
                    PickChip("Until", q.until?.format(DAY), Icons.Outlined.CalendarMonth, { q = q.copy(until = null) }) { day = Day.Until }
                    PickChip("Any language", q.lang?.let { Translator.languageName(it) ?: it }, Icons.Outlined.Language, { q = q.copy(lang = null) }) { languages = true }
                }
                Label("At least")
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    NumberField("Likes", q.minLikes, Modifier.weight(1f)) { q = q.copy(minLikes = it) }
                    NumberField("Reposts", q.minReposts, Modifier.weight(1f)) { q = q.copy(minReposts = it) }
                    NumberField("Replies", q.minReplies, Modifier.weight(1f)) { q = q.copy(minReplies = it) }
                }
            }
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { q = SearchQuery(); none = "" }, contentPadding = PaddingValues(0.dp), modifier = Modifier.heightIn(min = 48.dp)) { Text("Reset") }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { scope.launch { sheet.hide() }.invokeOnCompletion { onSearch(query) } },
                    enabled = query.isNotBlank(), shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Search") }
            }
        }
    }
    day?.let { which ->
        val current = if (which == Day.Since) q.since else q.until
        val state = rememberDatePickerState(initialSelectedDateMillis = (current ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { day = null },
            confirmButton = {
                TextButton(onClick = {
                    // The picker works in UTC days.
                    val picked = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    if (picked != null) q = if (which == Day.Since) q.copy(since = picked) else q.copy(until = picked)
                    day = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { day = null }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    if (languages) ChoiceDialog(
        "Language", listOf("" to "Any language") + TRANSLATE_TARGETS.map { it to (Translator.languageName(it) ?: it) }, q.lang.orEmpty(),
        onDismiss = { languages = false },
    ) { q = q.copy(lang = it.ifEmpty { null }) }
}

private val DAY = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Space.s).semantics { heading() })

@Composable
private fun Field(label: String, value: String, help: String? = null, modifier: Modifier = Modifier.fillMaxWidth(), prefix: String? = null, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, modifier, label = { Text(label) }, singleLine = true,
        supportingText = help?.let { { Text(it) } }, prefix = prefix?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = prefix == null),
    )
}

@Composable
private fun NumberField(label: String, value: Int?, modifier: Modifier, onChange: (Int?) -> Unit) {
    OutlinedTextField(
        value?.toString().orEmpty(), { t -> onChange(t.filter(Char::isDigit).take(9).toIntOrNull()) }, modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun PickChip(empty: String, value: String?, icon: androidx.compose.ui.graphics.vector.ImageVector, onClear: () -> Unit, onClick: () -> Unit) {
    InputChip(
        selected = value != null, onClick = if (value != null) onClear else onClick,
        label = { Text(if (value == null || empty.startsWith("Any")) value ?: empty else "$empty $value") },
        leadingIcon = { Icon(icon, null) },
        trailingIcon = if (value != null) ({ Icon(Icons.Filled.Close, "Clear") }) else null,
    )
}

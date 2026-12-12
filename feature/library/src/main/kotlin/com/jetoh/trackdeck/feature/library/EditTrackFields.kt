package com.jetoh.trackdeck.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jetoh.trackdeck.core.designsystem.flagText
import com.jetoh.trackdeck.core.designsystem.isHardToRead
import com.jetoh.trackdeck.core.designsystem.tileColour
import com.jetoh.trackdeck.core.designsystem.toColor
import com.jetoh.trackdeck.core.domain.library.MAX_NOTE_LENGTH
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.defaultText
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Instant

/** Colour swatches are at least this big to tap (spec 003, AC-7). */
private val SWATCH_SIZE = 48.dp

/** The tile as the grid will show it: the title on the chosen colour (spec 003, AC-5). */
@Composable
internal fun PreviewTile(draft: TrackDraft) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .background(tileColour(draft.colour), RoundedCornerShape(12.dp))
                .padding(16.dp)
                // The fields below say the same thing to TalkBack.
                .clearAndSetSemantics {},
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            draft.title,
            style = MaterialTheme.typography.titleLarge,
            color = (draft.text ?: draft.colour.defaultText).toColor(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TitleField(
    title: String,
    error: Boolean,
    onTitle: (String) -> Unit,
) {
    OutlinedTextField(
        value = title,
        onValueChange = onTitle,
        label = { Text(stringResource(R.string.edit_field_title)) },
        singleLine = true,
        // Names start each word with a capital by default; the performer can still type lower case (005-T7).
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        isError = error,
        supportingText = { if (error) Text(stringResource(R.string.edit_title_required)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The tile colours, each named for TalkBack, with a tick on the selected one (spec 003, AC-5, AC-7). */
@Composable
internal fun ColourPicker(
    selected: TileColour,
    onColour: (TileColour) -> Unit,
) {
    Column {
        SectionLabel(stringResource(R.string.edit_field_colour))
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TileColour.entries.forEach { colour ->
                Swatch(colour, colour == selected) { onColour(colour) }
            }
        }
    }
}

@Composable
private fun Swatch(
    colour: TileColour,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val name = stringResource(colour.nameRes())
    val description = if (selected) stringResource(R.string.edit_colour_selected, name) else name
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier =
            Modifier
                .size(SWATCH_SIZE)
                .background(tileColour(colour), shape)
                .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colour.defaultText.toColor())
        }
    }
}

@Composable
internal fun NoteField(
    note: String,
    onNote: (String) -> Unit,
) {
    OutlinedTextField(
        value = note,
        onValueChange = onNote,
        label = { Text(stringResource(R.string.edit_field_note)) },
        placeholder = { Text(stringResource(R.string.edit_note_hint)) },
        singleLine = true,
        supportingText = {
            Text(stringResource(R.string.edit_note_count, note.length.toString(), MAX_NOTE_LENGTH.toString()))
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Read-only facts about the track, and its health flag (spec 003, AC-1, AC-4, AC-17). */
@Composable
internal fun TrackDetails(facts: TrackFacts) {
    Column {
        SectionLabel(stringResource(R.string.edit_details))
        DetailRow(stringResource(R.string.edit_detail_duration), facts.duration)
        DetailRow(stringResource(R.string.edit_detail_original), facts.originalName)
        DetailRow(stringResource(R.string.edit_detail_size), facts.size)
        DetailRow(stringResource(R.string.edit_detail_imported), formatImportDate(facts.importedAt))
        DetailRow(
            stringResource(R.string.edit_detail_file),
            facts.health.flagText() ?: stringResource(R.string.edit_detail_file_ok),
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** Deliberately not red: red means "stopped" (CLAUDE.md). The confirmation is the safeguard (AC-13). */
@Composable
internal fun DeleteButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.edit_delete))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
    )
}

/** The import date in the device's own date format. Dates are meant to follow the language and region. */
@Composable
private fun formatImportDate(importedAt: Instant): String {
    val locale = LocalConfiguration.current.locales[0]
    return DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(locale)
        .format(
            java.time.Instant
                .ofEpochMilli(importedAt.toEpochMilliseconds())
                .atZone(ZoneId.systemDefault()),
        )
}

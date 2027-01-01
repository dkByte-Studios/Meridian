package com.meridian.tracker.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meridian.tracker.data.ActivityDetails
import com.meridian.tracker.data.ActivityEdits
import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.Feeling
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lets the Save button grab a note that was typed a moment ago. [DetailsSection] fills in
 * [action]; the summary screen calls it just before saving a new activity.
 */
class DetailsFlush {
    var action: (() -> Unit)? = null
}

/** Survives leaving the screen, so a note typed just before going back still gets saved. */
private val detailsScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

/** "How did you feel?" and a note. Works on a new draft and on saved activities. */
@Composable
fun DetailsSection(
    record: ActivityRecord,
    isNew: Boolean,
    flush: DetailsFlush,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var note by rememberSaveable(record.id) { mutableStateOf(record.note) }
    val currentRecord by rememberUpdatedState(record)
    val currentNote by rememberUpdatedState(note)

    /** Writes the note if it changed. For a new activity this lands in the draft immediately. */
    fun commitNote(background: Boolean) {
        val r = currentRecord
        val clean = ActivityDetails.cleanNote(currentNote)
        if (clean == r.note) return
        if (isNew && ActivityEdits.editDraftNow(r.id) { it.copy(note = clean) }) return
        (if (background) detailsScope else scope).launch { ActivityEdits.setNote(r.id, clean) }
    }

    // Save a moment after typing stops, and when leaving the screen.
    LaunchedEffect(note) {
        delay(500)
        commitNote(background = false)
    }
    DisposableEffect(record.id) {
        flush.action = { commitNote(background = true) }
        onDispose {
            commitNote(background = true)
            flush.action = null
        }
    }

    Column(modifier) {
        Text("How did you feel?", style = MType.Heading.copy(fontSize = 17.sp))
        Spacer(Modifier.height(12.dp))

        // How you felt
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Feeling.entries.forEach { f ->
                Choice(
                    label = f.label,
                    selected = record.feeling == f,
                    modifier = Modifier.weight(1f),
                ) {
                    scope.launch { ActivityEdits.setFeeling(record.id, if (record.feeling == f) null else f) }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Notes
        val shape = RoundedCornerShape(22.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MColors.Surface)
                .border(1.dp, MColors.Stroke, shape)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            if (note.isEmpty()) {
                Text("Add a note: route, weather, how the legs felt…", style = MType.Body.copy(color = MColors.Faint))
            }
            BasicTextField(
                value = note,
                onValueChange = { if (it.length <= ActivityDetails.MAX_NOTE) note = it },
                textStyle = MType.Body.copy(color = MColors.Text),
                cursorBrush = SolidColor(MColors.Accent),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Default,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
            )
        }
        if (note.length > ActivityDetails.MAX_NOTE - 80) {
            Spacer(Modifier.height(6.dp))
            Text("${note.length} of ${ActivityDetails.MAX_NOTE}", style = MType.Small)
        }
    }
}

@Composable
private fun Choice(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (selected) MColors.Pine else MColors.Surface2, label = "choiceBg")
    val fg by animateColorAsState(if (selected) MColors.OnPine else MColors.Text, label = "choiceFg")
    // Five words share one line, so very large text settings stop growing here before "Hurting" is cut off.
    val scale = LocalDensity.current.fontScale
    val fit = scale.coerceAtMost(1.2f) / scale
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(bg)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MType.Button.copy(color = fg, fontSize = MType.Button.fontSize * 0.8f * fit),
            maxLines = 1,
        )
    }
}

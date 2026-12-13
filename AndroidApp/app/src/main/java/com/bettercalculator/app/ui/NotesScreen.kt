package com.bettercalculator.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercalculator.app.data.AppViewModel
import com.bettercalculator.app.data.Note

/** Maths Notes list: header with count, notes, coming-soon banner, bottom search + compose. */
@Composable
fun NotesScreen(vm: AppViewModel, onOpen: (noteId: String, isNew: Boolean) -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    var search by rememberSaveable { mutableStateOf("") }

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) search = spoken
    }

    val query = search.trim()
    val notes = vm.notes.sortedNotes.let { all ->
        if (query.isEmpty()) all else all.filter { it.body.contains(query, ignoreCase = true) }
    }
    val count = vm.notes.notes.size

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 6.dp)) {
            Text("Maths Notes", color = palette.primaryText, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text(if (count == 1) "1 Note" else "$count Notes", color = palette.secondaryText, fontSize = 15.sp)
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) {
            if (notes.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (query.isEmpty()) Icons.Outlined.EditNote else Icons.Outlined.Search,
                            contentDescription = null,
                            tint = CalcOrange,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(if (query.isEmpty()) "No Notes Yet" else "No Results", color = palette.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Text(
                            if (query.isEmpty()) "Tap the compose button to start a note. Type a sum ending in = to solve it."
                            else "No notes contain “$query”.",
                            color = palette.secondaryText,
                            textAlign = TextAlign.Center,
                            fontSize = 15.sp,
                        )
                    }
                }
            } else {
                itemsIndexed(notes, key = { _, note -> note.id }) { index, note ->
                    val shape = RoundedCornerShape(
                        topStart = if (index == 0) 14.dp else 0.dp,
                        topEnd = if (index == 0) 14.dp else 0.dp,
                        bottomStart = if (index == notes.lastIndex) 14.dp else 0.dp,
                        bottomEnd = if (index == notes.lastIndex) 14.dp else 0.dp,
                    )
                    SwipeToDeleteNote(
                        onDelete = {
                            haptics.success()
                            vm.notes.delete(note.id)
                        },
                        modifier = Modifier.clip(shape),
                    ) {
                        Column(Modifier.background(palette.card)) {
                            NoteRow(note) {
                                haptics.light()
                                onOpen(note.id, false)
                            }
                            if (index != notes.lastIndex) {
                                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 16.dp))
                            }
                        }
                    }
                }
            }
            item {
                ComingSoonBanner(Modifier.padding(top = 24.dp, bottom = 8.dp))
            }
        }

        // Bottom search bar with microphone, plus compose button.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(palette.frosted)
                    .border(0.5.dp, palette.frostedBorder, CircleShape)
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.secondaryText, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f)) {
                    if (search.isEmpty()) Text("Search", color = palette.secondaryText, fontSize = 17.sp)
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.primaryText, fontSize = 17.sp),
                        cursorBrush = SolidColor(CalcOrange),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search notes" },
                    )
                }
                if (search.isNotEmpty()) {
                    Icon(
                        Icons.Filled.Cancel,
                        contentDescription = "Clear search",
                        tint = palette.secondaryText,
                        modifier = Modifier.size(20.dp).clip(CircleShape).clickable { search = "" },
                    )
                }
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            haptics.light()
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Search Maths Notes")
                            try {
                                speech.launch(intent)
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(context, "Voice input isn't available on this phone.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .semantics { contentDescription = "Search by voice" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = null, tint = palette.secondaryText, modifier = Modifier.size(20.dp))
                }
            }
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(46.dp)
                    .pressScale(interaction)
                    .clip(CircleShape)
                    .background(palette.frosted)
                    .border(0.5.dp, palette.frostedBorder, CircleShape)
                    .clickable(interaction, indication = null, role = Role.Button) {
                        haptics.medium()
                        val note = vm.notes.create()
                        onOpen(note.id, true)
                    }
                    .semantics { contentDescription = "New note" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.EditNote, contentDescription = null, tint = CalcOrange, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteNote(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { value ->
        if (value == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
            true
        } else {
            false
        }
    })
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(Color(0xFFFF3B30)).padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = Color.White)
            }
        },
    ) { content() }
}

@Composable
private fun NoteRow(note: Note, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val date = if (DateUtils.isToday(note.modified)) {
        DateUtils.formatDateTime(context, note.modified, DateUtils.FORMAT_SHOW_TIME)
    } else {
        DateUtils.formatDateTime(context, note.modified, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(note.title, color = palette.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(date, color = palette.secondaryText, fontSize = 15.sp)
                Text(note.preview, color = palette.secondaryText, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        note.lastResult?.let {
            Text(it, color = CalcOrange, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
        }
    }
}

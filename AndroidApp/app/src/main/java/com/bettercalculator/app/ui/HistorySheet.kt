package com.bettercalculator.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercalculator.app.data.AppViewModel
import com.bettercalculator.app.logic.HistoryEntry
import kotlinx.coroutines.launch

/** Draggable frosted history sheet (half / full height) with Edit / select / Clear All. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(vm: AppViewModel, onSelect: (HistoryEntry) -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf(emptySet<String>()) }
    var confirmClear by remember { mutableStateOf(false) }
    val history = vm.history

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheet,
        scrimColor = Color.Black.copy(alpha = 0.32f),
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.secondaryText.copy(alpha = 0.6f)) },
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
            // Header
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
                Text(
                    "History",
                    color = palette.primaryText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    modifier = Modifier.align(Alignment.Center),
                )
                Crossfade(editing, modifier = Modifier.align(Alignment.CenterStart), label = "leading") { isEditing ->
                    if (isEditing) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(CalcOrange)
                                .clickable(role = Role.Button) {
                                    haptics.light()
                                    editing = false
                                    selection = emptySet()
                                }
                                .semantics { contentDescription = "Done" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    } else {
                        PillButton("Edit", enabled = history.entries.isNotEmpty()) {
                            haptics.light()
                            editing = true
                        }
                    }
                }
                Crossfade(editing, modifier = Modifier.align(Alignment.CenterEnd), label = "trailing") { isEditing ->
                    if (isEditing) {
                        PillButton(
                            if (selection.isEmpty()) "Clear All" else "Delete (${selection.size})",
                            color = Color(0xFFFF453A),
                        ) {
                            if (selection.isEmpty()) {
                                confirmClear = true
                            } else {
                                haptics.success()
                                history.delete(selection)
                                selection = emptySet()
                                if (history.entries.isEmpty()) editing = false
                            }
                        }
                    } else {
                        FrostedCircleButton(Icons.Filled.Close, "Close", size = 36.dp, tint = palette.secondaryText) { close() }
                    }
                }
            }

            if (history.entries.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 60.dp, start = 32.dp, end = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = palette.secondaryText, modifier = Modifier.size(44.dp))
                    Text("No History", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(
                        "Calculations you complete with = will appear here.",
                        color = palette.secondaryText,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 30.dp)) {
                    history.sections.forEach { section ->
                        item(key = "header-${section.title}") {
                            Text(
                                section.title,
                                color = palette.secondaryText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp),
                            )
                        }
                        items(section.entries, key = { it.id }) { entry ->
                            HistoryRow(
                                entry = entry,
                                editing = editing,
                                selected = entry.id in selection,
                                onTap = {
                                    if (editing) {
                                        haptics.selection()
                                        selection = if (entry.id in selection) selection - entry.id else selection + entry.id
                                    } else {
                                        haptics.light()
                                        onSelect(entry)
                                        close()
                                    }
                                },
                                onDelete = { history.delete(setOf(entry.id)) },
                            )
                            if (entry.id != section.entries.last().id) {
                                HorizontalDivider(
                                    color = palette.divider,
                                    modifier = Modifier.padding(start = if (editing) 62.dp else 20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("This removes every saved calculation from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    haptics.success()
                    history.clearAll()
                    selection = emptySet()
                    editing = false
                    confirmClear = false
                }) { Text("Clear All", color = Color(0xFFFF453A)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    editing: Boolean,
    selected: Boolean,
    onTap: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    val clipboard = LocalClipboardManager.current
    var menu by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onLongClick = {
                        haptics.medium()
                        menu = true
                    },
                    onClick = onTap,
                )
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .semantics(mergeDescendants = true) { this.selected = selected },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AnimatedVisibility(editing, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                Icon(
                    if (selected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (selected) "Selected" else "Not selected",
                    tint = if (selected) CalcOrange else palette.secondaryText,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.expression, color = palette.secondaryText, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(entry.result, color = palette.primaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Copy Result") },
                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                onClick = {
                    clipboard.setText(AnnotatedString(entry.result.replace(",", "")))
                    menu = false
                },
            )
            DropdownMenuItem(
                text = { Text("Delete", color = Color(0xFFFF453A)) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = Color(0xFFFF453A)) },
                onClick = {
                    onDelete()
                    menu = false
                },
            )
        }
    }
    Spacer(Modifier.height(0.dp))
}

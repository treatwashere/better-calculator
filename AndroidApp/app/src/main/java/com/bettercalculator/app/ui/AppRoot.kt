package com.bettercalculator.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercalculator.app.data.AppViewModel
import com.bettercalculator.app.data.Appearance
import com.bettercalculator.app.data.CalculatorMode

private val CalculatorMode.icon: ImageVector
    get() = when (this) {
        CalculatorMode.BASIC -> Icons.Outlined.Calculate
        CalculatorMode.SCIENTIFIC -> Icons.Outlined.Functions
        CalculatorMode.NOTES -> Icons.Outlined.EditNote
        CalculatorMode.CONVERT -> Icons.Outlined.SwapHoriz
    }

private val Appearance.icon: ImageVector
    get() = when (this) {
        Appearance.SYSTEM -> Icons.Outlined.BrightnessMedium
        Appearance.LIGHT -> Icons.Outlined.LightMode
        Appearance.DARK -> Icons.Outlined.DarkMode
    }


@Composable
fun AppRoot(vm: AppViewModel) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var openNoteId by rememberSaveable { mutableStateOf<String?>(null) }
    var openNoteIsNew by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(palette.background)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TopControls(
                vm = vm,
                onHistory = { showHistory = true },
                onSettings = { showSettings = true },
            )
            Crossfade(vm.mode, animationSpec = tween(250), label = "mode", modifier = Modifier.weight(1f)) { mode ->
                when (mode) {
                    CalculatorMode.BASIC -> CalculatorScreen(vm, scientific = false)
                    CalculatorMode.SCIENTIFIC -> CalculatorScreen(vm, scientific = true)
                    CalculatorMode.NOTES -> NotesScreen(vm) { id, isNew ->
                        openNoteId = id
                        openNoteIsNew = isNew
                    }
                    CalculatorMode.CONVERT -> ConvertScreen(vm)
                }
            }
        }

        openNoteId?.let { id ->
            NoteEditorScreen(vm, id, focusOnOpen = openNoteIsNew) { openNoteId = null }
        }
    }

    if (showHistory) {
        HistorySheet(
            vm = vm,
            onSelect = { entry ->
                vm.act { load(entry.expression, entry.value) }
                if (vm.mode == CalculatorMode.NOTES) vm.updateMode(CalculatorMode.BASIC)
            },
            onDismiss = { showHistory = false },
        )
    }
    if (showSettings) {
        SettingsSheet(vm) { showSettings = false }
    }
}

/** Top-left History button and top-right mode menu (with a checkmark on the active mode). */
@Composable
private fun TopControls(vm: AppViewModel, onHistory: () -> Unit, onSettings: () -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FrostedCircleButton(Icons.Outlined.History, "History", onClick = onHistory)
        Spacer(Modifier.weight(1f))
        Box {
            FrostedCircleButton(Icons.Outlined.Calculate, "Calculator mode") { menuOpen = true }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = RoundedCornerShape(16.dp),
                containerColor = palette.sheet,
            ) {
                CalculatorMode.entries.forEach { mode ->
                    MenuRow(mode.title, mode.icon, checked = vm.mode == mode) {
                        menuOpen = false
                        if (vm.mode != mode) {
                            haptics.selection()
                            vm.updateMode(mode)
                        }
                    }
                }
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    "Appearance",
                    color = palette.secondaryText,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 2.dp),
                )
                Appearance.entries.forEach { item ->
                    MenuRow(item.title, item.icon, checked = vm.appearance == item) {
                        menuOpen = false
                        haptics.selection()
                        vm.updateAppearance(item)
                    }
                }
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(vertical = 4.dp))
                MenuRow("Settings & Info", Icons.Outlined.Settings, checked = null) {
                    menuOpen = false
                    onSettings()
                }
            }
        }
    }
}

@Composable
private fun MenuRow(title: String, icon: ImageVector, checked: Boolean?, onClick: () -> Unit) {
    val palette = LocalPalette.current
    DropdownMenuItem(
        text = { Text(title, color = palette.primaryText, fontSize = 17.sp, fontWeight = if (checked == true) FontWeight.SemiBold else FontWeight.Normal) },
        leadingIcon = {
            if (checked == true) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = palette.primaryText, modifier = Modifier.size(20.dp))
            } else {
                Spacer(Modifier.size(20.dp))
            }
        },
        trailingIcon = { Icon(icon, contentDescription = null, tint = palette.primaryText) },
        onClick = onClick,
    )
}

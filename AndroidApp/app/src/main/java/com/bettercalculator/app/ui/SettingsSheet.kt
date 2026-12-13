package com.bettercalculator.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercalculator.app.data.AppViewModel
import com.bettercalculator.app.data.Appearance
import kotlinx.coroutines.launch

/** Info / Settings sheet: coming-soon banner, Light/Dark toggle, haptics and data. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.secondaryText.copy(alpha = 0.6f)) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Text(
                    "Settings",
                    color = palette.primaryText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    modifier = Modifier.align(Alignment.Center),
                )
                TextButton(
                    onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) { Text("Done", color = CalcOrange, fontWeight = FontWeight.SemiBold, fontSize = 17.sp) }
            }

            ComingSoonBanner()

            SectionTitle("Appearance")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Appearance.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = vm.appearance == item,
                        onClick = {
                            haptics.selection()
                            vm.updateAppearance(item)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, Appearance.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = palette.card,
                            activeContentColor = palette.primaryText,
                            inactiveContainerColor = palette.function.copy(alpha = 0.35f),
                            inactiveContentColor = palette.primaryText,
                            activeBorderColor = palette.divider,
                            inactiveBorderColor = palette.divider,
                        ),
                        icon = {},
                    ) { Text(item.title) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Group {
                ToggleRow(
                    icon = if (palette.isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    title = "Dark Mode",
                    checked = palette.isDark,
                ) { vm.updateAppearance(if (it) Appearance.DARK else Appearance.LIGHT) }
            }
            Footnote("System follows your phone's Light & Dark setting automatically.")

            SectionTitle("Feedback")
            Group {
                ToggleRow(Icons.Outlined.Vibration, "Haptics", vm.hapticsEnabled) { vm.updateHaptics(it) }
            }

            SectionTitle("Data")
            Group {
                ValueRow(Icons.Outlined.History, "Saved Calculations", vm.history.entries.size.toString())
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 52.dp))
                ValueRow(Icons.Outlined.EditNote, "Maths Notes", vm.notes.notes.size.toString())
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 52.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = vm.history.entries.isNotEmpty()) { confirmClear = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val red = Color(0xFFFF453A).copy(alpha = if (vm.history.entries.isNotEmpty()) 1f else 0.4f)
                    Icon(Icons.Outlined.Delete, contentDescription = null, tint = red, modifier = Modifier.size(22.dp))
                    Text("Clear History", color = red, fontSize = 17.sp)
                }
            }
            Footnote("History and notes are stored privately on this phone.")

            SectionTitle("About")
            Group {
                ValueRow(null, "Version", version)
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 16.dp))
                ValueRow(null, "Currency Rates", "open.er-api.com")
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            confirmButton = {
                TextButton(onClick = {
                    haptics.success()
                    vm.history.clearAll()
                    confirmClear = false
                }) { Text("Clear History", color = Color(0xFFFF453A)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        color = LocalPalette.current.secondaryText,
        fontSize = 13.sp,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun Footnote(text: String) {
    Text(text, color = LocalPalette.current.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp))
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LocalPalette.current.card),
    ) { content() }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable {
                haptics.selection()
                onChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = CalcOrange, modifier = Modifier.size(22.dp))
        Text(title, color = palette.primaryText, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = {
                haptics.selection()
                onChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedTrackColor = Color(0xFF34C759),
                checkedThumbColor = Color.White,
                checkedBorderColor = Color.Transparent,
                uncheckedTrackColor = palette.function,
                uncheckedThumbColor = Color.White,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun ValueRow(icon: ImageVector?, title: String, value: String) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = CalcOrange, modifier = Modifier.size(22.dp))
        Text(title, color = palette.primaryText, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Text(value, color = palette.secondaryText, fontSize = 17.sp)
    }
}

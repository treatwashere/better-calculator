package com.bettercalculator.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercalculator.app.data.AppViewModel
import com.bettercalculator.app.logic.ConversionUnit
import com.bettercalculator.app.logic.Converter
import com.bettercalculator.app.logic.UnitCategory
import java.text.DateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.min

/**
 * Convert mode: currency, length, weight and temperature. The keypad feeds the top row and the
 * bottom row shows the live result.
 */
@Composable
fun ConvertScreen(vm: AppViewModel) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current

    LaunchedEffect(Unit) { vm.refreshRates() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val metrics = KeypadMetrics.make(maxWidth, maxHeight, scientific = false, reservedTop = 290.dp)
        val widthDp = maxWidth.value
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.horizontalPadding)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(metrics.spacing),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                UnitCategory.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = vm.category == item,
                        onClick = {
                            haptics.selection()
                            vm.updateCategory(item)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, UnitCategory.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = palette.card,
                            activeContentColor = palette.primaryText,
                            inactiveContainerColor = palette.function.copy(alpha = 0.35f),
                            inactiveContentColor = palette.primaryText,
                            activeBorderColor = palette.divider,
                            inactiveBorderColor = palette.divider,
                        ),
                        icon = {},
                    ) { Text(item.title, fontSize = 14.sp, maxLines = 1) }
                }
            }

            Spacer(Modifier.weight(1f))

            // Dual-row converter with the orange swap arrows on the left.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .width(40.dp)
                        .height(64.dp)
                        .pressScale(interaction, 0.85f)
                        .clickable(interaction, indication = null, role = Role.Button) {
                            haptics.medium()
                            vm.swapUnits()
                        }
                        .semantics { contentDescription = "Swap units" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.SwapVert, contentDescription = null, tint = CalcOrange, modifier = Modifier.size(30.dp))
                }
                Column(Modifier.weight(1f)) {
                    ConversionRow(
                        value = vm.calc.display,
                        unit = vm.fromUnit,
                        units = vm.category.units,
                        primary = true,
                        maxWidthDp = widthDp,
                        onSelect = { vm.selectFrom(it) },
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.divider))
                    ConversionRow(
                        value = Converter.format(vm.convert(vm.calc.currentValue), vm.category),
                        unit = vm.toUnit,
                        units = vm.category.units,
                        primary = false,
                        maxWidthDp = widthDp,
                        onSelect = { vm.selectTo(it) },
                    )
                }
            }

            // Rates footnote
            Row(
                Modifier.fillMaxWidth().height(20.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (vm.category == UnitCategory.CURRENCY) {
                    if (vm.isLoadingRates) {
                        CircularProgressIndicator(Modifier.size(12.dp), color = palette.secondaryText, strokeWidth = 1.5.dp)
                    }
                    val updated = vm.ratesUpdated
                    Text(
                        if (updated == null) "Offline estimate rates"
                        else "Rates updated " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(updated)),
                        color = palette.secondaryText,
                        fontSize = 12.sp,
                    )
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Refresh rates",
                        tint = palette.secondaryText,
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .clickable { vm.refreshRates(force = true) },
                    )
                }
            }

            StandardPad(vm, metrics)
        }
    }
}

@Composable
private fun ConversionRow(
    value: String,
    unit: ConversionUnit,
    units: List<ConversionUnit>,
    primary: Boolean,
    maxWidthDp: Float,
    onSelect: (ConversionUnit) -> Unit,
) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    var open by remember { mutableStateOf(false) }
    val color = if (primary) palette.primaryText else palette.secondaryText
    val baseSize = if (primary) 50f else 42f
    val fitted = max(18f, min(baseSize, (maxWidthDp - 180f) / (max(value.length, 1) * 0.56f)))

    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(palette.frosted)
                    .clickable(role = Role.Button) {
                        haptics.light()
                        open = true
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .semantics { contentDescription = "Unit ${unit.name}" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(unit.id, color = color, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                units.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.menuTitle) },
                        leadingIcon = {
                            if (item == unit) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = CalcOrange)
                            else Spacer(Modifier.size(24.dp))
                        },
                        onClick = {
                            haptics.selection()
                            onSelect(item)
                            open = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(value, color = color, fontSize = fitted.sp, fontWeight = FontWeight.Thin, maxLines = 1, softWrap = false)
            Text(unit.name, color = palette.secondaryText, fontSize = 12.sp)
        }
    }
}

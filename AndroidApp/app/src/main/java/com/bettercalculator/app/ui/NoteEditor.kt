package com.bettercalculator.app.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercalculator.app.data.AppViewModel
import com.bettercalculator.app.logic.MathNoteProcessor

private val accessorySymbols = listOf("+", "−", "×", "÷", "=", "(", ")", "^", "√", "%", "π")

/** Full-screen note editor: solves `… =` lines as you type and shows answers in orange. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(vm: AppViewModel, noteId: String, focusOnOpen: Boolean, onClose: () -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var value by remember {
        val initial = MathNoteProcessor.process(vm.notes.note(noteId)?.body ?: "", null)
        mutableStateOf(TextFieldValue(initial.text, TextRange(initial.text.length)))
    }
    var resultCount by remember { mutableIntStateOf(MathNoteProcessor.process(value.text, null).resultRanges.size) }
    val transformation = remember(palette) { MathNoteTransformation(palette.primaryText) }

    fun onEdit(edited: TextFieldValue) {
        val output = MathNoteProcessor.process(edited.text, edited.selection.start)
        value = if (output.text == edited.text) {
            edited // keep the keyboard's composing state when nothing was solved
        } else {
            TextFieldValue(output.text, TextRange(output.cursor))
        }
        if (output.resultRanges.size > resultCount) haptics.light()
        resultCount = output.resultRanges.size
        vm.notes.update(noteId, value.text)
    }

    fun close() {
        haptics.light()
        vm.notes.update(noteId, value.text)
        vm.notes.removeIfBlank(noteId)
        onClose()
    }

    BackHandler { close() }

    LaunchedEffect(focusOnOpen) {
        if (focusOnOpen) focusRequester.requestFocus()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Top bar
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { close() }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBackIos, contentDescription = null, tint = CalcOrange, modifier = Modifier.size(18.dp))
                Text("Maths Notes", color = CalcOrange, fontSize = 17.sp)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(enabled = value.text.isNotEmpty(), role = Role.Button) {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, value.text)
                        context.startActivity(Intent.createChooser(send, null))
                    }
                    .semantics { contentDescription = "Share" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, tint = CalcOrange.copy(alpha = if (value.text.isNotEmpty()) 1f else 0.4f))
            }
            Text(
                "Done",
                color = CalcOrange,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { focusManager.clearFocus() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        // Editor
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .clickable(indication = null, interactionSource = null) { focusRequester.requestFocus() },
        ) {
            BasicTextField(
                value = value,
                onValueChange = ::onEdit,
                textStyle = TextStyle(color = palette.primaryText, fontSize = 20.sp, lineHeight = 28.sp),
                cursorBrush = SolidColor(CalcOrange),
                visualTransformation = transformation,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .focusRequester(focusRequester),
            )
        }

        // Maths symbols above the keyboard
        if (WindowInsets.isImeVisible) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(palette.card)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                accessorySymbols.forEach { symbol ->
                    val isEquals = symbol == "="
                    Box(
                        Modifier
                            .height(36.dp)
                            .widthIn(min = 46.dp)
                            .clip(CircleShape)
                            .background(if (isEquals) CalcOrange else palette.function.copy(alpha = 0.5f))
                            .clickable(role = Role.Button) {
                                haptics.light()
                                val start = value.selection.min
                                val end = value.selection.max
                                val text = value.text.substring(0, start) + symbol + value.text.substring(end)
                                onEdit(TextFieldValue(text, TextRange(start + symbol.length)))
                            }
                            .padding(horizontal = 14.dp)
                            .semantics { contentDescription = symbol },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(symbol, color = if (isEquals) Color.White else palette.primaryText, fontSize = 19.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/** Bold first line as the title, and computed answers in orange. */
private class MathNoteTransformation(private val textColor: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val styled = buildAnnotatedString {
            append(raw)
            val firstLineEnd = raw.indexOf('\n').let { if (it < 0) raw.length else it }
            if (firstLineEnd > 0) {
                addStyle(SpanStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = textColor), 0, firstLineEnd)
            }
            MathNoteProcessor.process(raw, null).resultRanges.forEach { range ->
                if (range.last < raw.length) {
                    addStyle(SpanStyle(color = CalcOrange, fontWeight = FontWeight.SemiBold), range.first, range.last + 1)
                }
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    override fun equals(other: Any?) = other is MathNoteTransformation && other.textColor == textColor
    override fun hashCode() = textColor.hashCode()
}

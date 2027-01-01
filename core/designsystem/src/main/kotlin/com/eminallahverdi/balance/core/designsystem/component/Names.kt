package com.eminallahverdi.balance.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.designsystem.R
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.caseKey
import com.eminallahverdi.balance.core.model.namesIn
import com.eminallahverdi.balance.core.model.namesTyped

/** Names offered above the keyboard. */
private const val NAMES_OFFERED = 8

/** Someone already in, with a × that takes them off. */
@Composable
fun PickedNameChip(name: String, onRemove: () -> Unit) {
    BtChip(
        text = name,
        selected = true,
        onClick = onRemove,
        outlined = true,
        trailing = { Icon(Icons.Rounded.Close, stringResource(R.string.ds_names_remove, name), tint = BtTheme.colors.textSecondary, modifier = Modifier.size(16.dp)) },
    )
}

/**
 * The bar over the phone's keyboard for naming several people, one at a time: Add takes the name typed and leaves the bar
 * ready for the next, and with nothing typed the button is Done. A comma or an "and" takes the name before it too, so
 * several can be typed in one go. [onAdd] gets what was taken, and [onTyped] what's still in the bar, which closing the
 * keyboard takes as well. Anyone in [known] and not [picked] is offered above it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NamesBar(picked: List<String>, known: List<String>, onAdd: (List<String>) -> Unit, onTyped: (String) -> Unit, onDone: () -> Unit) {
    val c = BtTheme.colors
    // The field's own text, not what comes back from the view model a frame later, which would undo fast typing.
    var field by remember { mutableStateOf(TextFieldValue()) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val add by rememberUpdatedState(onAdd)
    val done by rememberUpdatedState(onDone)

    fun show(text: String) {
        field = TextFieldValue(text, TextRange(text.length))
        onTyped(text)
    }
    fun change(value: TextFieldValue) {
        val typed = namesTyped(value.text)
        if (typed.rest == value.text) {
            field = value
            onTyped(value.text)
        } else {
            if (typed.done.isNotEmpty()) add(typed.done)
            show(typed.rest)
        }
    }
    fun take() {
        namesIn(field.text).takeIf { it.isNotEmpty() }?.let { add(it) }
        show("")
    }
    fun finish() {
        take()
        focusManager.clearFocus(force = true)
        done()
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // Back hides the keyboard before the app hears about it, so its going away is what ends the typing.
    val keyboardOpen = WindowInsets.isImeVisible
    var hasOpened by remember { mutableStateOf(false) }
    LaunchedEffect(keyboardOpen) { if (keyboardOpen) hasOpened = true else if (hasOpened) finish() }

    val inAlready = picked.map { it.caseKey() }.toSet()
    val typed = field.text.trim().caseKey()
    val offered = known.filter { it.caseKey() !in inAlready && it.caseKey().startsWith(typed) }.take(NAMES_OFFERED)
    Column(Modifier.fillMaxWidth().background(c.bgSurface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderStrong))
        if (offered.isNotEmpty()) {
            Row(Modifier.padding(top = 10.dp).fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                offered.forEach { name -> BtChip(name, selected = false, onClick = { add(listOf(name)); show("") }) }
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(c.bgSurfaceRaised)
                    .border(1.dp, c.accentFill, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Person, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f)) {
                    if (field.text.isEmpty()) Text(stringResource(if (picked.isEmpty()) R.string.ds_names_first else R.string.ds_names_next), style = BtTheme.type.body, color = c.textMuted, maxLines = 1)
                    BasicTextField(
                        value = field,
                        onValueChange = ::change,
                        singleLine = true,
                        textStyle = BtTheme.type.body.copy(color = c.textPrimary),
                        cursorBrush = SolidColor(c.accentFill),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (field.text.isBlank()) finish() else take() }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
            }
            if (field.text.isBlank()) {
                BarButton(stringResource(R.string.ds_names_done), Icons.Rounded.Check, onClick = ::finish)
            } else {
                BarButton(stringResource(R.string.ds_names_add), Icons.Rounded.Add, onClick = ::take)
            }
        }
    }
}

/** The button at the end of a bar over the keyboard. It ends what's being typed, never the entry: that's the number pad's Add. */
@Composable
fun BarButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    val c = BtTheme.colors
    Row(
        Modifier.height(44.dp).clip(BtShapes.full).background(c.accentFill).clickable(role = Role.Button, onClick = onClick).padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = c.accentOn, modifier = Modifier.size(20.dp))
        Text(text, style = BtTheme.type.bodyStrong, color = c.accentOn)
    }
}

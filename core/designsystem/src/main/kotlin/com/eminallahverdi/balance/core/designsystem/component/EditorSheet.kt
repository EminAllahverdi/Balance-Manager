package com.eminallahverdi.balance.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.designsystem.R
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme

/**
 * The state of a sheet the user types into. While [hasUnsaved] is true, swiping it down, tapping outside it and Back leave
 * it where it is (a swipe springs back) and call [onAskToDiscard] instead, so an accidental swipe never loses what was
 * typed. With nothing typed it closes as any sheet does.
 *
 * A sheet that handles Back itself, with `shouldDismissOnBackPress = false`, checks [hasUnsaved] in its own handler:
 * hiding a sheet from code isn't stopped here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberEditorSheetState(hasUnsaved: Boolean, onAskToDiscard: () -> Unit): SheetState {
    val unsaved by rememberUpdatedState(hasUnsaved)
    val ask by rememberUpdatedState(onAskToDiscard)
    // One lambda for the sheet's whole life: the state is remembered with it as a key, and a new one would reset the sheet.
    val confirm = remember {
        { value: SheetValue ->
            if (value == SheetValue.Hidden && unsaved) {
                ask()
                false
            } else {
                true
            }
        }
    }
    return rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = confirm)
}

/**
 * Asked when a sheet with something typed in it is closed. [title] names what would be lost ("Discard this payment?"),
 * [summary] says which one when there's a line for it. Keep editing sits on the right, under the thumb, so a second
 * accidental tap loses nothing. Show it outside the sheet: a dialog made inside one sticks to the sheet's window.
 */
@Composable
fun DiscardDialog(title: String, onKeepEditing: () -> Unit, onDiscard: () -> Unit, summary: String? = null) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!summary.isNullOrBlank()) {
                    Text(summary, style = BtTheme.type.bodyStrong, color = BtTheme.colors.textPrimary)
                }
                Text(stringResource(R.string.ds_discard_text))
            }
        },
        confirmButton = { TextButton(onClick = onKeepEditing) { Text(stringResource(R.string.ds_keep_editing)) } },
        dismissButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.ds_discard)) } },
    )
}

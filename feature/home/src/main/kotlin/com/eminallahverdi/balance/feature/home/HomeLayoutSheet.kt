package com.eminallahverdi.balance.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.designsystem.component.BtCard
import com.eminallahverdi.balance.core.designsystem.component.OptionRow
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme

/** The last row on Home: a way to change how it looks without going through Settings. */
@Composable
internal fun EditHomeRow(onClick: () -> Unit) {
    val c = BtTheme.colors
    BtCard(Modifier.clip(BtShapes.md).clickable(role = Role.Button, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(Icons.Rounded.Edit, null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.home_edit_home), style = BtTheme.type.bodyStrong, color = c.textPrimary)
                Text(stringResource(R.string.home_edit_home_caption), style = BtTheme.type.caption, color = c.textSecondary)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * How Home lays out the accounts and the people: each in one row or a grid of four. A pick shows behind the sheet
 * straight away and the sheet stays open for the other; the same choices are in Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeLayoutSheet(accountsGrid: Boolean, peopleGrid: Boolean, onAccountsGrid: (Boolean) -> Unit, onPeopleGrid: (Boolean) -> Unit, onClose: () -> Unit) {
    val c = BtTheme.colors
    val one = stringResource(R.string.home_one_row)
    val four = stringResource(R.string.home_grid_of_four)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bgSurface) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.home_layout_title), style = BtTheme.type.titleMedium, color = c.textPrimary, modifier = Modifier.padding(bottom = 4.dp))
            Overline(stringResource(R.string.home_layout_accounts), Modifier.padding(start = 4.dp, top = 4.dp))
            OptionRow(text = one, selected = !accountsGrid, onClick = { onAccountsGrid(false) })
            OptionRow(text = four, selected = accountsGrid, onClick = { onAccountsGrid(true) })
            Overline(stringResource(R.string.home_layout_people), Modifier.padding(start = 4.dp, top = 12.dp))
            OptionRow(text = one, selected = !peopleGrid, onClick = { onPeopleGrid(false) })
            OptionRow(text = four, selected = peopleGrid, onClick = { onPeopleGrid(true) })
            Text(stringResource(R.string.home_layout_note), style = BtTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        }
    }
}

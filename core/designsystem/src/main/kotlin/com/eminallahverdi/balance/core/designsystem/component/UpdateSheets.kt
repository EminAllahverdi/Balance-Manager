package com.eminallahverdi.balance.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.common.Language
import com.eminallahverdi.balance.core.designsystem.R
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.ChangeKind
import com.eminallahverdi.balance.core.model.WhatsNewItem
import kotlinx.coroutines.launch

/** Each kind of change has one icon, so a release of any length never runs short of them. */
private val ChangeKind.icon: ImageVector
    get() = when (this) {
        ChangeKind.NEW -> Icons.Rounded.AutoAwesome
        ChangeKind.BETTER -> Icons.AutoMirrored.Rounded.TrendingUp
        ChangeKind.FIXED -> Icons.Rounded.Build
    }

/** A release's changes, each in the language showing. Names in them are written as the app shows them, in both. */
@Composable
fun WhatsNewList(items: List<WhatsNewItem>, modifier: Modifier = Modifier) {
    // Read so a language picked while it shows changes it too.
    val language by Language.flow.collectAsState()
    val azerbaijani = remember(language) { Language.isAzerbaijani }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Overline(stringResource(R.string.ds_whats_new))
        items.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(item.kind.icon, null, tint = BtTheme.colors.accentText, modifier = Modifier.size(20.dp))
                Text(item.text(azerbaijani), style = BtTheme.type.body, color = BtTheme.colors.textPrimary, modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * A newer version: what it brings, and Download, which opens it in the browser that installs it over this one. The list
 * scrolls when it's long, and the buttons stay at the bottom.
 */
@Composable
fun UpdateSheet(
    newVersion: String,
    currentVersion: String,
    released: String?,
    items: List<WhatsNewItem>,
    onDownload: () -> Unit,
    onLater: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val current = stringResource(R.string.ds_update_current, currentVersion)
    ReleaseSheet(
        icon = Icons.Rounded.SystemUpdate,
        title = stringResource(R.string.ds_update_out, newVersion),
        subtitle = if (released != null) stringResource(R.string.ds_update_released, current, released) else current,
        items = items,
        onClose = onClose,
        note = stringResource(R.string.ds_update_keeps),
    ) { close ->
        PrimaryButton(stringResource(R.string.ds_update_download, newVersion), onClick = { close(onDownload) }, icon = Icons.Rounded.Download)
        if (onLater != null) {
            SecondaryButton(stringResource(R.string.ds_update_later), onClick = { close(onLater) })
            Text(
                stringResource(R.string.ds_update_later_note),
                style = BtTheme.type.caption,
                color = BtTheme.colors.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** What this version brought, shown once after an update, and again from Settings. */
@Composable
fun WhatsNewSheet(version: String, items: List<WhatsNewItem>, onClose: () -> Unit) {
    ReleaseSheet(
        icon = Icons.Rounded.Celebration,
        title = stringResource(R.string.ds_whats_new_in, version),
        subtitle = stringResource(R.string.ds_whats_new_kept),
        items = items,
        onClose = onClose,
    ) { close ->
        PrimaryButton(stringResource(R.string.ds_got_it), onClick = { close {} })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReleaseSheet(
    icon: ImageVector,
    title: String,
    subtitle: String,
    items: List<WhatsNewItem>,
    onClose: () -> Unit,
    note: String? = null,
    buttons: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit,
) {
    val c = BtTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close = { then: () -> Unit ->
        then()
        scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() }
        Unit
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState, containerColor = c.bgSurface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(52.dp).clip(BtShapes.md).background(c.accentFill.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = c.accentText, modifier = Modifier.size(28.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = BtTheme.type.titleMedium, color = c.textPrimary)
                    Text(subtitle, style = BtTheme.type.caption, color = c.textSecondary)
                }
            }
            // Only this part scrolls, so a long release never pushes the buttons off the screen.
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (items.isNotEmpty()) WhatsNewList(items)
                if (note != null) Text(note, style = BtTheme.type.caption, color = c.textSecondary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons(close) }
        }
    }
}

package com.eminallahverdi.balance.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.data.AppUpdates
import com.eminallahverdi.balance.core.data.AvailableUpdate
import com.eminallahverdi.balance.core.datastore.UserPreferencesRepository
import com.eminallahverdi.balance.core.designsystem.R as DsR
import com.eminallahverdi.balance.core.model.Tour
import com.eminallahverdi.balance.core.model.TourProgress
import com.eminallahverdi.balance.core.designsystem.component.UpdateSheet
import com.eminallahverdi.balance.core.designsystem.component.WhatsNewSheet
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.map

/** Help: the tours, a newer version, what this one brought, and when GitHub was last asked. */
@HiltViewModel
class HelpViewModel @Inject constructor(private val updates: AppUpdates, prefs: UserPreferencesRepository) : ViewModel() {
    val available = updates.available
    val checkedAtMillis = updates.checkedAtMillis
    val installed: String get() = updates.installed.label
    val thisVersion = updates.thisVersion
    val tours = prefs.preferences.map { it.tours }
}

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

/**
 * Get to know Cibim, always here whether or not Home still shows it, and what this version brought, again, for anyone
 * who closed it after updating (nothing when this build has no notes).
 */
@Composable
internal fun HelpRows(onOpenTours: () -> Unit, vm: HelpViewModel = hiltViewModel()) {
    val tours by vm.tours.collectAsStateWithLifecycle(TourProgress())
    SettingRow(
        icon = Icons.Rounded.Explore,
        title = stringResource(DsR.string.ds_tours_title),
        caption = stringResource(R.string.settings_tours_caption, Tour.entries.size, tours.doneCount),
        onClick = onOpenTours,
    ) { Chevron() }
    val section = vm.thisVersion ?: return
    var open by rememberSaveable { mutableStateOf(false) }
    Divider()
    SettingRow(icon = Icons.Rounded.Celebration, title = stringResource(R.string.settings_whats_new_in, vm.installed), onClick = { open = true }) { Chevron() }
    if (open) WhatsNewSheet(vm.installed, section.items) { open = false }
}

/** Kept here even after Later hid it from Home, until the newer version is installed. */
@Composable
internal fun UpdateRow(vm: HelpViewModel = hiltViewModel()) {
    val update by vm.available.collectAsStateWithLifecycle(null)
    val shown = update ?: return
    UpdateRowFor(shown, vm.installed)
}

@Composable
private fun UpdateRowFor(update: AvailableUpdate, installed: String) {
    val c = BtTheme.colors
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, c.accentFill, BtShapes.md)
            .background(c.bgSurface, BtShapes.md)
            .clickable(role = Role.Button) { open = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Rounded.SystemUpdate, null, tint = c.accentText, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.settings_update_to, update.label), style = BtTheme.type.bodyStrong, color = c.textPrimary)
            Text(stringResource(R.string.settings_update_current, installed), style = BtTheme.type.caption, color = c.textSecondary)
        }
        Chevron()
    }
    if (open) {
        UpdateSheet(
            newVersion = update.label,
            currentVersion = installed,
            released = update.publishedAtMillis?.let { DateLabels.dayMonth(it.toLocalDate()) },
            items = update.items,
            onDownload = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.url))) },
            // Later is for Home; here the row is the reminder.
            onLater = null,
            onClose = { open = false },
        )
    }
}

/** "checked today", or the day GitHub was last asked; nothing before it's been asked once. */
@Composable
internal fun checkedLabel(vm: HelpViewModel = hiltViewModel()): String? {
    val at by vm.checkedAtMillis.collectAsStateWithLifecycle(null)
    val day = at?.toLocalDate() ?: return null
    return if (day == LocalDate.now()) stringResource(R.string.settings_checked_today) else stringResource(R.string.settings_checked_on, DateLabels.dayMonth(day))
}

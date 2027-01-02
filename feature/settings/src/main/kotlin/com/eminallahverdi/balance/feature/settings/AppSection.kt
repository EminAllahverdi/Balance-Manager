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
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.data.AppUpdates
import com.eminallahverdi.balance.core.data.AvailableUpdate
import com.eminallahverdi.balance.core.data.UpdateCheck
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Where Check for updates is: waiting to be tapped, asking, or showing what the last tap came to. */
internal enum class CheckStep { REST, ASKING, NEWER, NEWEST, OFFLINE, NO_ANSWER }

internal fun UpdateCheck.step(): CheckStep = when (this) {
    UpdateCheck.NEWER -> CheckStep.NEWER
    UpdateCheck.NEWEST -> CheckStep.NEWEST
    UpdateCheck.OFFLINE -> CheckStep.OFFLINE
    UpdateCheck.NO_ANSWER -> CheckStep.NO_ANSWER
}

/** Help: the tours, a newer version and asking for one, what this one brought, and when GitHub last answered. */
@HiltViewModel
class HelpViewModel @Inject constructor(private val updates: AppUpdates, prefs: UserPreferencesRepository) : ViewModel() {
    val available = updates.available
    val checkedAtMillis = updates.checkedAtMillis
    val installed: String get() = updates.installed.label
    val thisVersion = updates.thisVersion
    val tours = prefs.preferences.map { it.tours }

    private val _step = MutableStateFlow(CheckStep.REST)
    internal val step: StateFlow<CheckStep> = _step.asStateFlow()

    fun check() {
        if (_step.value == CheckStep.ASKING) return
        _step.value = CheckStep.ASKING
        viewModelScope.launch { _step.value = updates.checkNow().step() }
    }

    /** As the sheet of a known version opens, in case one newer still has come out since. */
    fun checkQuietly() { viewModelScope.launch { updates.checkNow() } }

    /** "Just now" and a failed try are only true for a moment, so leaving the page puts the row back at rest. */
    fun rest() { if (_step.value != CheckStep.ASKING) _step.value = CheckStep.REST }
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

/**
 * Asking for a newer version, or the one that's out: kept here even after Later hid it from Home, until it's installed.
 * One found by asking opens its sheet by itself, since that's what the tap was for.
 */
@Composable
internal fun UpdateRow(vm: HelpViewModel = hiltViewModel()) {
    val update by vm.available.collectAsStateWithLifecycle(null)
    val checkedAt by vm.checkedAtMillis.collectAsStateWithLifecycle(null)
    val step by vm.step.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(step) {
        if (step == CheckStep.NEWER) {
            open = true
            vm.rest()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.rest() }
    val shown = update
    if (shown == null) {
        CheckRow(step, checkedAt, vm::check)
    } else {
        UpdateRowFor(shown, vm.installed, open, onOpen = { open = true; vm.checkQuietly() }, onClose = { open = false })
    }
}

@Composable
private fun CheckRow(step: CheckStep, checkedAtMillis: Long?, onCheck: () -> Unit) {
    val c = BtTheme.colors
    val failed = step == CheckStep.OFFLINE || step == CheckStep.NO_ANSWER
    val asking = step == CheckStep.ASKING
    val title = when {
        asking -> R.string.settings_checking
        step == CheckStep.NEWEST -> R.string.settings_newest_version
        failed -> R.string.settings_check_failed
        else -> R.string.settings_check_updates
    }
    val caption = when (step) {
        CheckStep.ASKING -> stringResource(R.string.settings_asking_github)
        CheckStep.NEWEST -> stringResource(R.string.settings_checked_just_now)
        CheckStep.OFFLINE -> stringResource(R.string.settings_check_offline)
        CheckStep.NO_ANSWER -> stringResource(R.string.settings_check_no_answer)
        CheckStep.REST, CheckStep.NEWER -> checkedAtMillis?.let { stringResource(R.string.settings_last_checked, backupTime(it)) } ?: stringResource(R.string.settings_not_checked)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(BtShapes.md)
            .background(c.bgSurface)
            .clickable(enabled = !asking, role = Role.Button, onClick = onCheck)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val icon = when {
            step == CheckStep.NEWEST -> Icons.Rounded.CheckCircleOutline
            failed -> Icons.Rounded.CloudOff
            else -> Icons.Rounded.SystemUpdate
        }
        val tint = when {
            step == CheckStep.NEWEST -> c.accentText
            failed -> c.statusWarning
            else -> c.textSecondary
        }
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = BtTheme.type.bodyStrong, color = c.textPrimary)
            Text(caption, style = BtTheme.type.caption, color = c.textSecondary)
        }
        if (asking) {
            CircularProgressIndicator(Modifier.padding(1.dp).size(20.dp), color = c.accentText, strokeWidth = 2.5.dp, trackColor = c.bgSurfaceHigh)
        } else {
            Icon(Icons.Rounded.Refresh, null, tint = c.accentText, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun UpdateRowFor(update: AvailableUpdate, installed: String, open: Boolean, onOpen: () -> Unit, onClose: () -> Unit) {
    val c = BtTheme.colors
    val context = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, c.accentFill, BtShapes.md)
            .background(c.bgSurface, BtShapes.md)
            .clickable(role = Role.Button, onClick = onOpen)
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
            onClose = onClose,
        )
    }
}

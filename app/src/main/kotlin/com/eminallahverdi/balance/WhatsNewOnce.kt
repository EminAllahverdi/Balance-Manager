package com.eminallahverdi.balance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eminallahverdi.balance.core.data.AppUpdates
import com.eminallahverdi.balance.core.designsystem.component.WhatsNewSheet
import kotlinx.coroutines.launch

/** What this version brought, the first time the app opens after an update. Settings › Help shows it again. */
@Composable
fun WhatsNewOnce(updates: AppUpdates) {
    val pending by updates.pendingWhatsNew.collectAsStateWithLifecycle(null)
    val section = pending ?: return
    val scope = rememberCoroutineScope()
    WhatsNewSheet(updates.installed.label, section.items) { scope.launch { updates.markWhatsNewSeen() } }
}

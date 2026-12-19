package com.eminallahverdi.balance.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.designsystem.R
import com.eminallahverdi.balance.core.model.Tour

/** What each tour is called, here so Home's card, Settings and the tours themselves name it the same way. */
@get:StringRes
val Tour.titleRes: Int
    get() = when (this) {
        Tour.ACCOUNTS -> R.string.ds_tour_accounts
        Tour.ADDING -> R.string.ds_tour_adding
        Tour.BANK -> R.string.ds_tour_bank
        Tour.DEBTS -> R.string.ds_tour_debts
        Tour.REPORTS -> R.string.ds_tour_reports
        Tour.PLANNED -> R.string.ds_tour_planned
        Tour.QUICKER -> R.string.ds_tour_quicker
    }

/** The places a tour's Show me can light, marked with [tourTarget] by the screens they're on, in whichever module. */
object TourSpots {
    const val ADD = "add"
    const val ACCOUNTS_ADD = "accounts.add"
    const val ACCOUNTS_TRANSFER = "accounts.transfer"
    const val ACCOUNTS_LOANS = "accounts.loans"
    const val ACCOUNTS_RECURRING = "accounts.recurring"
    const val ACCOUNTS_PLANNED = "accounts.planned"
    const val SETTINGS_BANK = "settings.bank"
    const val REPORTS_TABS = "reports.tabs"
}

/**
 * Which place is lit, and where each marked place is on screen. One for the app: only the main screen shows a tour, and
 * a place that leaves the screen takes its bounds with it, so a stale one is never lit.
 */
object TourSpotlight {
    var lit: String? by mutableStateOf(null)
    val bounds = mutableStateMapOf<String, Rect>()
}

/**
 * Marks this as [key], for Show me to light. While it's lit it scrolls itself into view. A screen with a lazy list also
 * scrolls the item there itself, since an item that's off screen isn't composed and can't mark anything.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tourTarget(key: String): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val lit = TourSpotlight.lit == key
    LaunchedEffect(lit) {
        // With room below it for the tip, so the place isn't left on the screen's bottom edge.
        if (lit) requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + with(density) { TIP_ROOM.toPx() }))
    }
    DisposableEffect(key) { onDispose { TourSpotlight.bounds.remove(key) } }
    bringIntoViewRequester(requester).onGloballyPositioned { coordinates ->
        size = coordinates.size
        val box = coordinates.boundsInWindow()
        if (TourSpotlight.bounds[key] != box) TourSpotlight.bounds[key] = box
    }
}

/** How much of the screen a tip needs under the place it's about. */
private val TIP_ROOM = 220.dp

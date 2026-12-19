package com.eminallahverdi.balance.feature.tour

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.eminallahverdi.balance.core.designsystem.component.TourSpots
import com.eminallahverdi.balance.core.model.Tour

/** One page of a tour: what it shows playing, and two lines on what it means. */
internal class TourPage(@StringRes val title: Int, @StringRes val body: Int, val scene: @Composable () -> Unit)

/** One thing Show me lights on the real screen, with a tip beside it. */
internal class SpotStep(val key: String, @StringRes val title: Int, @StringRes val body: Int)

/** The screen Show me opens for a tour. */
enum class TourPlace { HOME, ACCOUNTS, REPORTS, SETTINGS }

/** Where Show me goes, or null for a tour about what lives outside the app, like widgets. */
val Tour.place: TourPlace?
    get() = when (this) {
        Tour.ACCOUNTS, Tour.DEBTS, Tour.PLANNED -> TourPlace.ACCOUNTS
        Tour.ADDING -> TourPlace.HOME
        Tour.BANK -> TourPlace.SETTINGS
        Tour.REPORTS -> TourPlace.REPORTS
        Tour.QUICKER -> null
    }

@get:StringRes
internal val Tour.caption: Int
    get() = when (this) {
        Tour.ACCOUNTS -> R.string.tour_caption_accounts
        Tour.ADDING -> R.string.tour_caption_adding
        Tour.BANK -> R.string.tour_caption_bank
        Tour.DEBTS -> R.string.tour_caption_debts
        Tour.REPORTS -> R.string.tour_caption_reports
        Tour.PLANNED -> R.string.tour_caption_planned
        Tour.QUICKER -> R.string.tour_caption_quicker
    }

/** The tour's icon and colour, for its tile in the list. */
internal val Tour.tile: Pair<ImageVector, Long>
    get() = when (this) {
        Tour.ACCOUNTS -> Icons.Rounded.AccountBalanceWallet to SceneColours.BLUE
        Tour.ADDING -> Icons.Rounded.Add to SceneColours.GREEN
        Tour.BANK -> Icons.Rounded.Notifications to SceneColours.AMBER
        Tour.DEBTS -> Icons.Rounded.Handshake to SceneColours.VIOLET
        Tour.REPORTS -> Icons.Rounded.BarChart to SceneColours.PINK
        Tour.PLANNED -> Icons.Rounded.EventRepeat to SceneColours.TEAL
        Tour.QUICKER -> Icons.Rounded.Widgets to SceneColours.ORANGE
    }

internal val Tour.pages: List<TourPage>
    get() = when (this) {
        Tour.ACCOUNTS -> listOf(
            TourPage(R.string.tour_accounts_1_title, R.string.tour_accounts_1_body) { AccountsScene() },
            TourPage(R.string.tour_accounts_2_title, R.string.tour_accounts_2_body) { TransferScene() },
        )
        Tour.ADDING -> listOf(
            TourPage(R.string.tour_adding_1_title, R.string.tour_adding_1_body) { AddScene() },
            TourPage(R.string.tour_adding_2_title, R.string.tour_adding_2_body) { TabsScene() },
        )
        Tour.BANK -> listOf(
            TourPage(R.string.tour_bank_1_title, R.string.tour_bank_1_body) { BankScene() },
            TourPage(R.string.tour_bank_2_title, R.string.tour_bank_2_body) { BankAppsScene() },
        )
        Tour.DEBTS -> listOf(
            TourPage(R.string.tour_debts_1_title, R.string.tour_debts_1_body) { DebtScene() },
            TourPage(R.string.tour_debts_2_title, R.string.tour_debts_2_body) { SplitLoanScene() },
        )
        Tour.REPORTS -> listOf(
            TourPage(R.string.tour_reports_1_title, R.string.tour_reports_1_body) { BarsScene() },
            TourPage(R.string.tour_reports_2_title, R.string.tour_reports_2_body) { PaceScene() },
            TourPage(R.string.tour_reports_3_title, R.string.tour_reports_3_body) { ReceiptScene() },
        )
        Tour.PLANNED -> listOf(
            TourPage(R.string.tour_planned_1_title, R.string.tour_planned_1_body) { RecurringScene() },
            TourPage(R.string.tour_planned_2_title, R.string.tour_planned_2_body) { PlannedScene() },
        )
        Tour.QUICKER -> listOf(
            TourPage(R.string.tour_quicker_1_title, R.string.tour_quicker_1_body) { WidgetScene() },
            TourPage(R.string.tour_quicker_2_title, R.string.tour_quicker_2_body) { VoiceScene() },
            TourPage(R.string.tour_quicker_3_title, R.string.tour_quicker_3_body) { TileScene() },
        )
    }

internal val Tour.spots: List<SpotStep>
    get() = when (this) {
        Tour.ACCOUNTS -> listOf(
            SpotStep(TourSpots.ACCOUNTS_ADD, R.string.tour_spot_accounts_add_title, R.string.tour_spot_accounts_add_body),
            SpotStep(TourSpots.ACCOUNTS_TRANSFER, R.string.tour_spot_accounts_transfer_title, R.string.tour_spot_accounts_transfer_body),
        )
        Tour.ADDING -> listOf(SpotStep(TourSpots.ADD, R.string.tour_spot_add_title, R.string.tour_spot_add_body))
        Tour.BANK -> listOf(SpotStep(TourSpots.SETTINGS_BANK, R.string.tour_spot_bank_title, R.string.tour_spot_bank_body))
        Tour.DEBTS -> listOf(SpotStep(TourSpots.ACCOUNTS_LOANS, R.string.tour_spot_loans_title, R.string.tour_spot_loans_body))
        Tour.REPORTS -> listOf(SpotStep(TourSpots.REPORTS_TABS, R.string.tour_spot_reports_title, R.string.tour_spot_reports_body))
        Tour.PLANNED -> listOf(
            SpotStep(TourSpots.ACCOUNTS_RECURRING, R.string.tour_spot_recurring_title, R.string.tour_spot_recurring_body),
            SpotStep(TourSpots.ACCOUNTS_PLANNED, R.string.tour_spot_planned_title, R.string.tour_spot_planned_body),
        )
        Tour.QUICKER -> emptyList()
    }

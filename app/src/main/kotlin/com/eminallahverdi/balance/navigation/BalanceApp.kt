package com.eminallahverdi.balance.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.DateRange
import com.eminallahverdi.balance.core.model.TransactionKind
import com.eminallahverdi.balance.feature.accounts.AccountsRoute
import com.eminallahverdi.balance.feature.accounts.DeleteAccountRoute
import com.eminallahverdi.balance.feature.catalog.CatalogRoute
import com.eminallahverdi.balance.feature.catalog.RemoveCategoryRoute
import com.eminallahverdi.balance.feature.confirm.ConfirmRoute
import com.eminallahverdi.balance.feature.history.HistoryRoute
import com.eminallahverdi.balance.feature.home.HomeRoute
import com.eminallahverdi.balance.feature.loans.LoansRoute
import com.eminallahverdi.balance.feature.receipts.ReceiptEntry
import com.eminallahverdi.balance.feature.recurring.PlannedRoute
import com.eminallahverdi.balance.feature.recurring.RecurringRoute
import com.eminallahverdi.balance.feature.settings.SettingsRoute
import com.eminallahverdi.balance.feature.tour.TourHost
import com.eminallahverdi.balance.feature.tour.TourPlace
import kotlinx.serialization.Serializable

@Serializable data object HomeDestination
@Serializable data object HistoryDestination
@Serializable data object InsightsDestination
@Serializable data object AccountsDestination
@Serializable data object SettingsDestination
@Serializable data object CatalogDestination
@Serializable data object RecurringDestination
@Serializable data object PlannedDestination
@Serializable data object LoansDestination
@Serializable data object ConfirmDestination

/**
 * History narrowed to what was tapped: a month and a category or person on Home, or a category in the period Reports showed,
 * [from] to [to] as epoch days. A list of one kind, like all transfers, has no month: it starts on all time. The names match
 * the ARG_ keys in HistoryViewModel.
 */
@Serializable data class TransactionsDestination(
    val categoryId: Long? = null,
    val personId: Long? = null,
    val month: String? = null,
    val kind: String? = null,
    val from: Long? = null,
    val to: Long? = null,
    val accountId: Long? = null,
)

/** The name matches ARG_ACCOUNT in DeleteAccountViewModel. */
@Serializable data class DeleteAccountDestination(val accountId: Long)

/** The name matches ARG_CATEGORY in RemoveCategoryViewModel. */
@Serializable data class RemoveCategoryDestination(val categoryId: Long)

/**
 * The main shell: the tab content above the bottom bar. [onAdd] opens quick add, [onTransfer] the same sheet on Transfer,
 * [onOpenTransaction] it to edit, [onAddPayment] it filled in from a reminder and [onAddReceipt] from a scanned receipt.
 * [openRecurring] goes to the reminders, when one is tapped.
 */
@Composable
fun BalanceApp(
    onAdd: () -> Unit,
    onTransfer: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onAddPayment: (Long) -> Unit,
    onEditPending: (Long) -> Unit,
    onDebtPending: (Long) -> Unit,
    onAddReceipt: (ReceiptEntry) -> Unit,
    openRecurring: Boolean,
    onRecurringOpened: () -> Unit,
    openConfirm: Boolean,
    onConfirmOpened: () -> Unit,
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    LaunchedEffect(openRecurring, backStack != null) {
        if (openRecurring && backStack != null) {
            nav.navigate(RecurringDestination) { launchSingleTop = true }
            onRecurringOpened()
        }
    }
    LaunchedEffect(openConfirm, backStack != null) {
        if (openConfirm && backStack != null) {
            nav.navigate(ConfirmDestination) { launchSingleTop = true }
            onConfirmOpened()
        }
    }
    val destination = backStack?.destination
    val isSelected = { tab: TopLevelTab -> destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }
    fun goToTab(route: Any) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    // Get to know Cibim's list, opened from Home's card or Settings.
    var toursOpen by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(BtTheme.colors.bgCanvas)) {
        NavHost(
            navController = nav,
            startDestination = HomeDestination,
            modifier = Modifier.weight(1f).statusBarsPadding(),
            enterTransition = { slideIntoContainer(forwardDirection()) },
            exitTransition = { slideOutOfContainer(forwardDirection()) },
            popEnterTransition = { slideIntoContainer(SlideDirection.End) },
            popExitTransition = { slideOutOfContainer(SlideDirection.End) },
        ) {
            composable<HomeDestination> {
                HomeRoute(
                    onOpenSettings = { nav.navigate(SettingsDestination) { launchSingleTop = true } },
                    onOpenTransactions = { categoryId, personId, month ->
                        nav.navigate(TransactionsDestination(categoryId, personId, month.toString())) { launchSingleTop = true }
                    },
                    onOpenAccount = { accountId, month -> nav.navigate(TransactionsDestination(month = month.toString(), accountId = accountId)) { launchSingleTop = true } },
                    onOpenRecurring = { nav.navigate(RecurringDestination) { launchSingleTop = true } },
                    onOpenPlanned = { nav.navigate(PlannedDestination) { launchSingleTop = true } },
                    onOpenConfirm = { nav.navigate(ConfirmDestination) { launchSingleTop = true } },
                    onOpenTours = { toursOpen = true },
                )
            }
            composable<HistoryDestination> { HistoryRoute(onOpen = onOpenTransaction) }
            composable<TransactionsDestination> { HistoryRoute(onOpen = onOpenTransaction, onBack = { nav.popBackStack() }) }
            composable<InsightsDestination> {
                ReportsRoute(
                    onAddReceipt = onAddReceipt,
                    onOpenCategory = { categoryId, range ->
                        nav.navigate(TransactionsDestination(categoryId = categoryId, from = range.start.toEpochDay(), to = range.endInclusive.toEpochDay())) { launchSingleTop = true }
                    },
                )
            }
            composable<AccountsDestination> {
                AccountsRoute(
                    onTransfer = onTransfer,
                    onOpenTransaction = onOpenTransaction,
                    onOpenLoans = { nav.navigate(LoansDestination) { launchSingleTop = true } },
                    onDeleteArchived = { id -> nav.navigate(DeleteAccountDestination(id)) { launchSingleTop = true } },
                    onSeeAllTransfers = { nav.navigate(TransactionsDestination(kind = TransactionKind.TRANSFER.name)) { launchSingleTop = true } },
                    onOpenRecurring = { nav.navigate(RecurringDestination) { launchSingleTop = true } },
                    onOpenPlanned = { nav.navigate(PlannedDestination) { launchSingleTop = true } },
                )
            }
            composable<DeleteAccountDestination> { DeleteAccountRoute(onBack = { nav.popBackStack() }, onOpen = onOpenTransaction) }
            composable<LoansDestination> { LoansRoute(onBack = { nav.popBackStack() }, onOpenTransaction = onOpenTransaction) }
            composable<ConfirmDestination> { ConfirmRoute(onBack = { nav.popBackStack() }, onEdit = onEditPending, onDebt = onDebtPending, onOpenDebts = { nav.navigate(LoansDestination) { launchSingleTop = true } }) }
            composable<SettingsDestination> {
                SettingsRoute(
                    onBack = { nav.popBackStack() },
                    onOpenCatalog = { nav.navigate(CatalogDestination) { launchSingleTop = true } },
                    onOpenConfirm = { nav.navigate(ConfirmDestination) { launchSingleTop = true } },
                    onOpenTours = { toursOpen = true },
                )
            }
            composable<CatalogDestination> {
                CatalogRoute(onBack = { nav.popBackStack() }, onRemoveCategory = { id -> nav.navigate(RemoveCategoryDestination(id)) { launchSingleTop = true } })
            }
            composable<RemoveCategoryDestination> {
                RemoveCategoryRoute(
                    onBack = { nav.popBackStack() },
                    // Every entry it has, whenever it was: the whole of what would move.
                    onOpenCategory = { id -> nav.navigate(TransactionsDestination(categoryId = id, from = DateRange.ALL_TIME.start.toEpochDay(), to = DateRange.ALL_TIME.endInclusive.toEpochDay())) { launchSingleTop = true } },
                )
            }
            composable<RecurringDestination> { RecurringRoute(onBack = { nav.popBackStack() }, onAddPayment = onAddPayment) }
            composable<PlannedDestination> { PlannedRoute(onBack = { nav.popBackStack() }) }
        }
        // Settings and its sub-screens are full screen.
        if (destination == null || TopLevelTab.entries.any(isSelected)) {
            BottomBar(
                isSelected = isSelected,
                onSelect = { tab -> goToTab(tab.route) },
                onAdd = onAdd,
            )
        }
    }
    // Over everything, the bar included, so Show me can light the + too.
    TourHost(
        open = toursOpen,
        onClose = { toursOpen = false },
        onShowMe = { place ->
            // Whatever was open over Home, like Settings, goes, so a tab tapped afterwards doesn't bring it back.
            // A page inside a tab opens over it instead.
            if (place != TourPlace.SETTINGS && place != TourPlace.LOANS) nav.popBackStack(nav.graph.findStartDestination().id, inclusive = false)
            when (place) {
                TourPlace.HOME -> goToTab(HomeDestination)
                TourPlace.ACCOUNTS -> goToTab(AccountsDestination)
                TourPlace.LOANS -> nav.navigate(LoansDestination) { launchSingleTop = true }
                TourPlace.REPORTS -> goToTab(InsightsDestination)
                TourPlace.SETTINGS -> nav.navigate(SettingsDestination) { launchSingleTop = true }
            }
        },
        onShown = { place ->
            if (place == TourPlace.LOANS) nav.popBackStack<LoansDestination>(inclusive = true)
            toursOpen = true
        },
    )
    }
}

/** New screens come in from the end, except a tab to the left of the current one. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.forwardDirection(): SlideDirection {
    val from = TopLevelTab.entries.indexOfFirst { initialState.destination.hasRoute(it.route::class) }
    val to = TopLevelTab.entries.indexOfFirst { targetState.destination.hasRoute(it.route::class) }
    return if (to in 0 until from) SlideDirection.End else SlideDirection.Start
}

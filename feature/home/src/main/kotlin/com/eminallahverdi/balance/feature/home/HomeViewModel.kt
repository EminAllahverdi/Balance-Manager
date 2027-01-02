package com.eminallahverdi.balance.feature.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.UiText
import com.eminallahverdi.balance.core.common.uiText
import com.eminallahverdi.balance.core.data.AppUpdates
import com.eminallahverdi.balance.core.data.AvailableUpdate
import com.eminallahverdi.balance.core.data.BankAlertRepository
import com.eminallahverdi.balance.core.data.CatalogRepository
import com.eminallahverdi.balance.core.data.PlannedRepository
import com.eminallahverdi.balance.core.data.RecurringRepository
import com.eminallahverdi.balance.core.data.TransactionRepository
import com.eminallahverdi.balance.core.datastore.BackupProblem
import com.eminallahverdi.balance.core.datastore.UserPreferences
import com.eminallahverdi.balance.core.datastore.UserPreferencesRepository
import com.eminallahverdi.balance.core.model.AccountBalance
import com.eminallahverdi.balance.core.model.DateRange
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.MonthSummary
import com.eminallahverdi.balance.core.model.Person
import com.eminallahverdi.balance.core.model.SpendingCalculator
import com.eminallahverdi.balance.core.model.SpentSpan
import com.eminallahverdi.balance.core.model.TourProgress
import com.eminallahverdi.balance.core.model.isBackupOverdue
import com.eminallahverdi.balance.core.model.sum
import com.eminallahverdi.balance.core.model.toPayBy
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HomeView { CATEGORY, PERSON }

data class SpanTotals(val spent: Money, val income: Money)

data class HomeUiState(
    val loading: Boolean = true,
    val view: HomeView = HomeView.CATEGORY,
    val hideAmounts: Boolean = false,
    val total: Money = Money.ZERO,
    val balances: List<AccountBalance> = emptyList(),
    /** Accounts left out of the total, which the grid shows muted after the rest. */
    val otherBalances: List<AccountBalance> = emptyList(),
    /** Four accounts at a time in a grid that pages sideways, instead of one row. */
    val accountsGrid: Boolean = false,
    val peopleGrid: Boolean = false,
    val expandedPersonId: Long? = null,
    /** Recurring payments waiting to be confirmed. */
    val duePayments: Int = 0,
    /** Bank payments waiting on To confirm. */
    val toConfirm: Int = 0,
    /** Planned payments still to pay this month, which the total doesn't know about yet. */
    val plannedToPay: Money = Money.ZERO,
    val showChart: Boolean = false,
    val chartIncome: Boolean = false,
    /** What Spent and Income cover on the month that's running. */
    val spentSpan: SpentSpan = SpentSpan.MONTH,
    /** Set while the data isn't safely in Drive. */
    val backupWarning: UiText? = null,
    /** A newer Cibim, unless Later hid it from Home. */
    val update: AvailableUpdate? = null,
)

/** Says nothing with backups off: that's a choice, and Settings shows it. */
private fun backupWarning(p: UserPreferences, now: Instant): UiText? {
    val last = p.lastBackupAt?.let(Instant::ofEpochMilli)
    return when {
        !p.driveBackupEnabled -> null
        p.backupProblem == BackupProblem.SIGN_IN -> uiText(R.string.home_backup_sign_in)
        !isBackupOverdue(now, last) -> null
        last == null -> uiText(R.string.home_not_backed_up)
        else -> uiText(R.string.home_not_backed_up_since, DateLabels.dayMonth(last.atZone(ZoneId.systemDefault()).toLocalDate()))
    }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalog: CatalogRepository,
    private val transactions: TransactionRepository,
    recurring: RecurringRepository,
    bankAlerts: BankAlertRepository,
    planned: PlannedRepository,
    private val prefs: UserPreferencesRepository,
    private val updates: AppUpdates,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** This build, as the update sheet names it. */
    val installedVersion: String get() = updates.installed.label

    private val view = MutableStateFlow(HomeView.CATEGORY)
    private val expanded = MutableStateFlow<Long?>(null)

    /**
     * The pie chart, its income side, and what Spent covers. They last while the app is open, even if Android stops it in
     * the background, and closing it for good brings back the balance and the month. What's set up once, like the grids,
     * is a preference instead.
     */
    private val look = combine(
        savedState.getStateFlow(KEY_CHART, false),
        savedState.getStateFlow(KEY_CHART_INCOME, false),
        savedState.getStateFlow(KEY_SPAN, SpentSpan.MONTH.name),
    ) { chart, income, span -> HomeLook(chart, income, SpentSpan.valueOf(span)) }

    /** One month's figures. Each page of the month pager collects its own. */
    fun summary(month: YearMonth): Flow<MonthSummary> {
        val range = DateRange.month(month)
        return combine(transactions.observeDetails(range), catalog.people) { details, people ->
            SpendingCalculator.summarize(range, details, people.filterNot { it.isArchived })
        }
    }

    val state: StateFlow<HomeUiState> = combine(
        transactions.balances,
        prefs.preferences,
        combine(view, expanded, look) { v, e, l -> Triple(v, e, l) },
        combine(recurring.payments, bankAlerts.waitingCount, planned.statuses, updates.available) { payments, waiting, plans, update -> Quad(payments, waiting, plans, update) },
    ) { balances, p, (v, e, look), (payments, waiting, plans, update) ->
        val included = balances.filter { it.account.includeInTotal }
        val today = LocalDate.now()
        HomeUiState(
            loading = false,
            view = v,
            hideAmounts = p.hideAmountsInApp,
            total = included.map { it.balance }.sum(),
            balances = included,
            otherBalances = balances.filterNot { it.account.includeInTotal },
            accountsGrid = p.homeAccountsGrid,
            peopleGrid = p.homePeopleGrid,
            expandedPersonId = e,
            duePayments = payments.count { it.isDue(today) },
            toConfirm = waiting,
            plannedToPay = plans.toPayBy(YearMonth.from(today)).map { it.payment.amount }.sum(),
            showChart = look.chart,
            chartIncome = look.chartIncome,
            spentSpan = look.spentSpan,
            backupWarning = backupWarning(p, Instant.now()),
            update = update?.takeUnless { it.hiddenOnHome },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /**
     * Spent and income today, this week and this month, for the card and the sheet that picks between them. The week can
     * reach back into last month, so this watches its own days rather than a month page's.
     */
    val spanTotals: StateFlow<Map<SpentSpan, SpanTotals>> = run {
        val ranges = SpentSpan.entries.associateWith { it.range(LocalDate.now()) }
        val all = DateRange(ranges.values.minOf { it.start }, ranges.values.maxOf { it.endInclusive })
        transactions.observeDetails(all).map { details ->
            ranges.mapValues { (_, range) -> SpendingCalculator.summarize(range, details, emptyList()).let { SpanTotals(it.spent, it.income) } }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** As its sheet opens: asks again, so it never offers one that a newer release has replaced since. */
    fun updateOpened() { viewModelScope.launch { updates.checkNow() } }

    /** Later: Home leaves this release alone until a newer one is out. */
    fun updateLater(tag: String) { viewModelScope.launch { updates.later(tag) } }

    /** Get to know Cibim. Hidden until read, so the card doesn't flash up for someone who's hidden it. */
    val tours = prefs.preferences.map { it.tours }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TourProgress(hiddenFromHome = true))
    fun hideTours() { viewModelScope.launch { prefs.setToursHiddenFromHome(true) } }

    fun setView(v: HomeView) = view.update { v }
    /** The order people have everywhere: Home's cards and rows, quick add's For whom, History's filter. */
    fun reorderPeople(ordered: List<Person>) { viewModelScope.launch { catalog.reorderPeople(ordered) } }
    fun setSpentSpan(span: SpentSpan) { savedState[KEY_SPAN] = span.name }
    fun togglePerson(id: Long) = expanded.update { if (it == id) null else id }
    fun setAccountsGrid(grid: Boolean) { viewModelScope.launch { prefs.setHomeAccountsGrid(grid) } }
    fun setPeopleGrid(grid: Boolean) { viewModelScope.launch { prefs.setHomePeopleGrid(grid) } }
    fun setShowChart(show: Boolean) { savedState[KEY_CHART] = show }
    fun setChartIncome(income: Boolean) { savedState[KEY_CHART_INCOME] = income }

    /** The same setting as Settings' "Hide amounts", so it holds across the app and after a restart. */
    fun toggleHideAmounts() {
        viewModelScope.launch { prefs.setHideAmounts(!prefs.current().hideAmountsInApp) }
    }
}

private const val KEY_CHART = "chart"
private const val KEY_CHART_INCOME = "chartIncome"
private const val KEY_SPAN = "spentSpan"

/** How Home's card was left, for as long as the app is open. */
private data class HomeLook(val chart: Boolean, val chartIncome: Boolean, val spentSpan: SpentSpan)

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

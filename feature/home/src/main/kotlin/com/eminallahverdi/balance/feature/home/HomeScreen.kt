package com.eminallahverdi.balance.feature.home

import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.IconButton
import androidx.compose.foundation.shape.CircleShape
import com.eminallahverdi.balance.core.designsystem.R as DsR
import com.eminallahverdi.balance.core.designsystem.component.titleRes
import com.eminallahverdi.balance.core.model.Tour
import com.eminallahverdi.balance.core.model.TourProgress
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.ui.platform.LocalContext
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.data.AvailableUpdate
import com.eminallahverdi.balance.core.designsystem.component.UpdateSheet
import java.time.Instant
import java.time.ZoneId
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.designsystem.component.BtCard
import com.eminallahverdi.balance.core.designsystem.component.BtIconButton
import com.eminallahverdi.balance.core.designsystem.component.CategoryTile
import com.eminallahverdi.balance.core.designsystem.component.ChoiceSheet
import com.eminallahverdi.balance.core.designsystem.component.DonutChart
import com.eminallahverdi.balance.core.designsystem.component.FittedAmount
import com.eminallahverdi.balance.core.designsystem.component.MONTH_PAGES
import com.eminallahverdi.balance.core.designsystem.component.MonthPicker
import com.eminallahverdi.balance.core.designsystem.component.MonthTitle
import com.eminallahverdi.balance.core.designsystem.component.OptionRow
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.component.PersonAvatar
import com.eminallahverdi.balance.core.designsystem.component.PersonDot
import com.eminallahverdi.balance.core.designsystem.component.SegmentedToggle
import com.eminallahverdi.balance.core.designsystem.component.SplitBar
import com.eminallahverdi.balance.core.designsystem.component.moved
import com.eminallahverdi.balance.core.designsystem.component.rememberReorderState
import com.eminallahverdi.balance.core.designsystem.component.reorderItem
import com.eminallahverdi.balance.core.designsystem.component.reorderOnLongPress
import com.eminallahverdi.balance.core.designsystem.component.text
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.CategorySpending
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.MonthSummary
import com.eminallahverdi.balance.core.model.PersonSpending
import com.eminallahverdi.balance.core.model.PieSlice
import com.eminallahverdi.balance.core.model.Share
import com.eminallahverdi.balance.core.model.SpentSpan
import com.eminallahverdi.balance.core.model.pieSlices
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

/** How far back Home can swipe. The last page is the current month. */

private val CHART_SIZE = 136.dp
private val HEADER_TOP = 16.dp
private val HEADER_ROW = 44.dp
private val HEADER_GAP = 14.dp

/** [onOpenTransactions] opens a month's transactions, narrowed to a category, a person, or both; [onOpenAccount] one account's. */
@Composable
fun HomeRoute(
    onOpenSettings: () -> Unit,
    onOpenTransactions: (categoryId: Long?, personId: Long?, month: YearMonth) -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenConfirm: () -> Unit,
    onOpenAccount: (accountId: Long, month: YearMonth) -> Unit = { _, _ -> },
    onOpenPlanned: () -> Unit = {},
    onOpenTours: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val thisMonth = remember { YearMonth.now() }
    val pager = rememberPagerState(initialPage = MONTH_PAGES - 1) { MONTH_PAGES }
    val scope = rememberCoroutineScope()
    var pickingMonth by rememberSaveable { mutableStateOf(false) }
    fun monthOf(page: Int) = thisMonth.minusMonths((MONTH_PAGES - 1 - page).toLong())
    fun pageOf(month: YearMonth) = MONTH_PAGES - 1 - ChronoUnit.MONTHS.between(month, thisMonth).toInt()

    Box(Modifier.fillMaxSize().background(BtTheme.colors.bgCanvas)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { page ->
            val month = monthOf(page)
            Box(Modifier.fillMaxSize()) {
                MonthPage(month, state, viewModel, onOpenRecurring, onOpenConfirm, onOpenSettings, { id -> onOpenAccount(id, month) }, onOpenPlanned, onOpenTours) { categoryId, personId -> onOpenTransactions(categoryId, personId, month) }
                // On the page, so its name moves with the swipe and a swipe that starts on it is a swipe of the page.
                MonthTitle(month, onClick = { pickingMonth = true }, Modifier.padding(start = 16.dp, top = HEADER_TOP).height(HEADER_ROW))
            }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = HEADER_TOP).height(HEADER_ROW), verticalAlignment = Alignment.CenterVertically) {
            BtIconButton(Icons.Rounded.Settings, stringResource(R.string.home_settings), onOpenSettings)
        }
    }
    if (pickingMonth) {
        ChoiceSheet(stringResource(R.string.home_month), onClose = { pickingMonth = false }) { choose ->
            MonthPicker(monthOf(pager.currentPage)) { month -> choose { scope.launch { pager.animateScrollToPage(pageOf(month)) } } }
        }
    }
}

@Composable
private fun MonthPage(
    month: YearMonth,
    state: HomeUiState,
    vm: HomeViewModel,
    onOpenRecurring: () -> Unit,
    onOpenConfirm: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: (Long) -> Unit,
    onOpenPlanned: () -> Unit,
    onOpenTours: () -> Unit,
    onOpen: (categoryId: Long?, personId: Long?) -> Unit,
) {
    val c = BtTheme.colors
    val summary by remember(month) { vm.summary(month) }.collectAsStateWithLifecycle(null)
    val isCurrent = month == YearMonth.now()
    // The eye covers what you have and what comes in. Spending stays visible.
    fun money(m: Money) = MoneyFormat.format(m)
    fun income(m: Money) = if (state.hideAmounts) MoneyFormat.HIDDEN else MoneyFormat.format(m)
    // A balance can go below zero; totals of spending can't.
    fun balance(m: Money) = if (state.hideAmounts) MoneyFormat.HIDDEN else MoneyFormat.format(m, signed = true)
    val spanTotals by vm.spanTotals.collectAsStateWithLifecycle()
    val tours by vm.tours.collectAsStateWithLifecycle()
    // A past month is always the whole month.
    val span = if (isCurrent) state.spentSpan else SpentSpan.MONTH
    var pickingSpan by rememberSaveable { mutableStateOf(false) }
    if (pickingSpan) SpanSheet(span, spanTotals, vm::setSpentSpan) { pickingSpan = false }
    var editingHome by rememberSaveable { mutableStateOf(false) }
    if (editingHome) HomeLayoutSheet(state.accountsGrid, state.peopleGrid, vm::setAccountsGrid, vm::setPeopleGrid) { editingHome = false }

    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    // People in the order they have everywhere. Holding one lifts it to drag; letting go saves the order.
    var personOrder by remember(summary?.byPerson) { mutableStateOf(summary?.byPerson.orEmpty()) }
    val reorder = rememberReorderState(
        list = listState,
        onMove = { from, to -> personOrder = personOrder.moved(from, to) { it.person.id } },
        onDrop = { vm.reorderPeople(personOrder.map { it.person }) },
    )

    LazyColumn(
        Modifier.fillMaxSize().padding(top = HEADER_TOP + HEADER_ROW + HEADER_GAP),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            BtCard(bordered = true, shape = BtShapes.lg, modifier = Modifier.animateContentSize()) {
                Box {
                    if (state.showChart) {
                        MonthChart(summary, state.chartIncome, state.hideAmounts, vm::setChartIncome)
                    } else {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Balances are what you have today, so they'd be wrong beside a past month's figures.
                            if (isCurrent) {
                                Overline(stringResource(R.string.home_total_balance))
                                Column {
                                    Text(balance(state.total), style = BtTheme.type.amountDisplay, color = c.textPrimary)
                                    // One line, close under the total, and only while something planned is still to pay this month.
                                    if (!state.plannedToPay.isZero) {
                                        PlannedLine(balance(state.total - state.plannedToPay), money(state.plannedToPay), onOpenPlanned)
                                    }
                                }
                                if (state.accountsGrid) {
                                    AccountGrid(state.balances, state.otherBalances, ::balance, onOpenAccount)
                                } else LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.balances, key = { it.account.id }) { b ->
                                        Row(
                                            Modifier.clip(BtShapes.full).clickable(role = Role.Button) { onOpenAccount(b.account.id) }.background(c.bgSurfaceHigh).padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            PersonDot(b.account.color, 6.dp)
                                            Text(b.account.name, style = BtTheme.type.caption, color = c.textSecondary)
                                            Text(balance(b.balance), style = BtTheme.type.amountSmall, color = c.textPrimary)
                                        }
                                    }
                                }
                                Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDefault))
                            } else {
                                // Keeps the figures below the chart button.
                                Overline(stringResource(R.string.home_month_summary))
                            }
                            // The month that's running can show today or this week instead; the rows below stay the month's.
                            val shown = if (span == SpentSpan.MONTH) SpanTotals(summary?.spent ?: Money.ZERO, summary?.income ?: Money.ZERO) else spanTotals[span] ?: SpanTotals(Money.ZERO, Money.ZERO)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Stat(
                                    label = when {
                                        !isCurrent -> stringResource(R.string.home_spent)
                                        span == SpentSpan.TODAY -> stringResource(R.string.home_spent_today)
                                        span == SpentSpan.WEEK -> stringResource(R.string.home_spent_this_week)
                                        else -> stringResource(R.string.home_spent_this_month)
                                    },
                                    value = money(shown.spent),
                                    icon = Icons.AutoMirrored.Rounded.TrendingDown,
                                    tint = c.moneyExpense,
                                    modifier = Modifier.weight(1f),
                                    onClick = if (isCurrent) ({ pickingSpan = true }) else null,
                                )
                                Stat(
                                    label = when (span) {
                                        SpentSpan.TODAY -> stringResource(R.string.home_income_today)
                                        SpentSpan.WEEK -> stringResource(R.string.home_income_this_week)
                                        SpentSpan.MONTH -> stringResource(R.string.home_income)
                                    },
                                    value = income(shown.income),
                                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                    tint = c.moneyIncome,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    // The eye sits on the card because everything it hides is on it or under it.
                    Row(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BtIconButton(if (state.hideAmounts) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, stringResource(R.string.home_show_hide_amounts), vm::toggleHideAmounts)
                        BtIconButton(
                            icon = if (state.showChart) Icons.Rounded.AccountBalanceWallet else Icons.Rounded.PieChart,
                            contentDescription = if (state.showChart) stringResource(R.string.home_show_the_balance) else stringResource(R.string.home_show_pie),
                            onClick = { vm.setShowChart(!state.showChart) },
                        )
                    }
                }
            }
        }
        if (isCurrent && tours.showOnHome) {
            item(key = "tours") { ToursCard(tours, onOpenTours, vm::hideTours) }
        }
        val update = state.update
        if (isCurrent && update != null) {
            item(key = "update") { UpdateNotice(update, vm.installedVersion, onOpened = vm::updateOpened, onLater = { vm.updateLater(update.tag) }) }
        }
        val backupWarning = state.backupWarning
        if (isCurrent && backupWarning != null) {
            item(key = "backup") { HomeNotice(Icons.Rounded.CloudOff, backupWarning.text(), onOpenSettings) }
        }
        if (isCurrent && state.toConfirm > 0) {
            item(key = "confirm") { HomeNotice(Icons.Rounded.Notifications, stringResource(R.string.home_n_to_confirm, state.toConfirm), onOpenConfirm) }
        }
        if (isCurrent && state.duePayments > 0) {
            item(key = "due") { HomeNotice(Icons.Rounded.EventRepeat, pluralStringResource(R.plurals.home_payments_due, state.duePayments, state.duePayments), onOpenRecurring) }
        }
        val people = summary?.byPerson.orEmpty().filter { it.total.minor > 0 }
        if (people.isNotEmpty()) {
            item(key = "people") {
                PersonStrip(
                    people = people,
                    grid = state.peopleGrid,
                    money = ::money,
                    onOpen = { id -> onOpen(null, id) },
                    onDrop = { ids -> vm.reorderPeople(reorderWithin(summary?.byPerson.orEmpty().map { it.person }, ids)) },
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.home_spending), style = BtTheme.type.titleMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
                SegmentedToggle(listOf(stringResource(R.string.home_category), stringResource(R.string.home_person)), state.view.ordinal, { vm.setView(HomeView.entries[it]) })
            }
        }
        val loaded = summary
        if (loaded == null) {
            // Still loading: an empty message here would flash on every swipe.
        } else if (loaded.spent.isZero) {
            item {
                val message = if (isCurrent) stringResource(R.string.home_nothing_spent_first) else stringResource(R.string.home_nothing_spent_month)
                Text(message, style = BtTheme.type.body, color = c.textMuted, modifier = Modifier.padding(vertical = 24.dp))
            }
        } else if (state.view == HomeView.CATEGORY) {
            items(loaded.byCategory, key = { "c" + it.category.id }) { row -> CategoryRow(row, ::money) { onOpen(row.category.id, null) } }
        } else {
            // Keyed by the id alone, as the reorder looks for, so a held person can be dragged up or down.
            items(personOrder, key = { it.person.id }) { row ->
                val id = row.person.id
                PersonRow(
                    item = row,
                    lifted = reorder.draggingId == id,
                    modifier = Modifier.reorderOnLongPress(reorder, id) { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }.reorderItem(reorder, id),
                    expanded = state.expandedPersonId == row.person.id,
                    money = ::money,
                    onToggle = { vm.togglePerson(row.person.id) },
                    onOpen = { categoryId -> onOpen(categoryId, row.person.id) },
                )
            }
        }
        if (loaded != null) {
            item(key = "edit") { EditHomeButton { editingHome = true } }
        }
    }
}

/**
 * Get to know Cibim, for everyone until they've taken every tour or hidden it with the cross. It says how far they are and
 * which tour comes next; Settings always has the tours, so hiding it loses nothing.
 */
@Composable
private fun ToursCard(progress: TourProgress, onOpen: () -> Unit, onHide: () -> Unit) {
    val c = BtTheme.colors
    val next = progress.next ?: return
    val total = Tour.entries.size
    BtCard(Modifier.clip(BtShapes.md).clickable(role = Role.Button, onClick = onOpen)) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(c.accentFill.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Explore, null, tint = c.accentText, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(DsR.string.ds_tours_title), style = BtTheme.type.bodyStrong, color = c.textPrimary)
                    val nextName = stringResource(next.titleRes)
                    Text(
                        if (progress.doneCount == 0) stringResource(R.string.home_tours_start, total, nextName)
                        else stringResource(R.string.home_tours_next, progress.doneCount, total, nextName),
                        style = BtTheme.type.caption,
                        color = c.textSecondary,
                    )
                }
                IconButton(onClick = onHide) { Icon(Icons.Rounded.Close, stringResource(R.string.home_tours_hide), tint = c.textMuted, modifier = Modifier.size(20.dp)) }
            }
            Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tour.entries.forEach { tour ->
                    Box(Modifier.weight(1f).height(5.dp).clip(BtShapes.full).background(if (tour in progress.done) c.accentFill else c.bgSurfaceHigh))
                }
            }
        }
    }
}

/** A newer Cibim, set apart by its outline: it's about the app, not the money. It opens what it brings, and Download. */
@Composable
private fun UpdateNotice(update: AvailableUpdate, installed: String, onOpened: () -> Unit, onLater: () -> Unit) {
    val c = BtTheme.colors
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(BtShapes.md)
            .border(1.dp, c.accentFill, BtShapes.md)
            .background(c.bgSurface)
            .clickable(role = Role.Button) { open = true; onOpened() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.SystemUpdate, null, tint = c.accentText, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.home_update_out, update.label), style = BtTheme.type.bodyStrong, color = c.textPrimary)
            Text(stringResource(R.string.home_update_current, installed), style = BtTheme.type.caption, color = c.textSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
    }
    if (open) {
        UpdateSheet(
            newVersion = update.label,
            currentVersion = installed,
            released = update.publishedAtMillis?.let { DateLabels.dayMonth(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()) },
            items = update.items,
            onDownload = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.url))) },
            onLater = onLater,
            onClose = { open = false },
        )
    }
}

@Composable
private fun HomeNotice(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    val c = BtTheme.colors
    BtCard(Modifier.clip(BtShapes.md).clickable(role = Role.Button, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, null, tint = c.statusWarning, modifier = Modifier.size(22.dp))
            Text(text, style = BtTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
        }
    }
}

/** Where the month's money went or came from. The eye covers income, so that side stays an empty ring until it's shown. */
@Composable
private fun MonthChart(summary: MonthSummary?, income: Boolean, hideAmounts: Boolean, onSelect: (Boolean) -> Unit) {
    val c = BtTheme.colors
    val hidden = income && hideAmounts
    val shares = when {
        hidden -> emptyList()
        income -> summary?.incomeByCategory.orEmpty()
        else -> summary?.byCategory.orEmpty().map { Share(it.category, it.total) }
    }
    val slices = pieSlices(shares)
    val total = (if (income) summary?.income else summary?.spent) ?: Money.ZERO
    val amount = if (hidden) MoneyFormat.HIDDEN else MoneyFormat.format(total)
    val fallback = c.textMuted.toArgb().toLong()
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SegmentedToggle(listOf(stringResource(R.string.home_expenses), stringResource(R.string.home_income)), if (income) 1 else 0, { onSelect(it == 1) })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            DonutChart(
                slices = slices.map { (it.category?.color ?: fallback) to it.amount.minor },
                description = stringResource(if (income) R.string.home_income_amount else R.string.home_spent_amount, amount),
                modifier = Modifier.size(CHART_SIZE),
            ) {
                Column(Modifier.padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FittedAmount(amount, BtTheme.type.amountSmall)
                    Text(if (income) stringResource(R.string.home_income) else stringResource(R.string.home_spent), style = BtTheme.type.caption, color = c.textMuted)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    hidden -> Text(stringResource(R.string.home_tap_eye_income), style = BtTheme.type.caption, color = c.textMuted)
                    slices.isEmpty() -> Text(if (income) stringResource(R.string.home_no_income_month) else stringResource(R.string.home_nothing_spent_short), style = BtTheme.type.caption, color = c.textMuted)
                    else -> slices.forEach { SliceRow(it, fallback) }
                }
            }
        }
    }
}

@Composable
private fun SliceRow(slice: PieSlice, fallback: Long) {
    val c = BtTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PersonDot(slice.category?.color ?: fallback, 8.dp)
        Text(slice.category?.name ?: stringResource(R.string.home_the_rest), style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(if (slice.percent == 0L) "<1%" else "${slice.percent}%", style = BtTheme.type.caption, color = c.textPrimary)
    }
}

/** A figure with its label. One that can [onClick] has a chevron by its label and opens a sheet. */
@Composable
private fun Stat(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: (() -> Unit)? = null) {
    val c = BtTheme.colors
    val tap = if (onClick == null) Modifier else Modifier.clip(BtShapes.sm).clickable(onClickLabel = stringResource(R.string.home_change_period), role = Role.Button, onClick = onClick)
    Column(modifier.then(tap), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
            Text(label, style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (onClick != null) Icon(Icons.Rounded.ExpandMore, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
        }
        FittedAmount(value, BtTheme.type.amountLarge)
    }
}

/** Today, this week or this month, each with what was spent in it. Home remembers the pick. */
@Composable
private fun SpanSheet(selected: SpentSpan, totals: Map<SpentSpan, SpanTotals>, onPick: (SpentSpan) -> Unit, onClose: () -> Unit) {
    val c = BtTheme.colors
    ChoiceSheet(stringResource(R.string.home_show_spending_for), onClose = onClose) { choose ->
        SpentSpan.entries.forEach { span ->
            OptionRow(
                text = when (span) {
                    SpentSpan.TODAY -> stringResource(R.string.home_span_today)
                    SpentSpan.WEEK -> stringResource(R.string.home_span_week)
                    SpentSpan.MONTH -> stringResource(R.string.home_span_month)
                },
                selected = span == selected,
                onClick = { choose { onPick(span) } },
                trailing = { totals[span]?.let { Text(MoneyFormat.format(it.spent), style = BtTheme.type.amountSmall, color = c.textSecondary) } },
            )
        }
        Text(stringResource(R.string.home_span_week_note), style = BtTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
    }
}

@Composable
private fun CategoryRow(item: CategorySpending, money: (Money) -> String, onClick: () -> Unit) {
    val c = BtTheme.colors
    BtCard(Modifier.clip(BtShapes.md).clickable(role = Role.Button, onClick = onClick)) {
        Column(Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CategoryTile(item.category.icon, item.category.color)
                Column(Modifier.weight(1f)) {
                    Text(item.category.name, style = BtTheme.type.bodyStrong, color = c.textPrimary)
                    Text(item.byPerson.joinToString(" · ") { it.key.name }, style = BtTheme.type.caption, color = c.textMuted, maxLines = 1)
                }
                Text(money(item.total), style = BtTheme.type.amountMedium, color = c.textPrimary)
                Icon(Icons.Rounded.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
            }
            SplitBar(item.byPerson.map { it.key.color to it.amount.minor }, Modifier.padding(end = 6.dp))
        }
    }
}

@Composable
private fun PersonRow(
    item: PersonSpending,
    expanded: Boolean,
    money: (Money) -> String,
    onToggle: () -> Unit,
    onOpen: (categoryId: Long?) -> Unit,
    lifted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val c = BtTheme.colors
    BtCard(bordered = expanded, modifier = modifier.lifted(lifted).clip(BtShapes.md).clickable(onClick = onToggle)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PersonAvatar(item.person)
                Column(Modifier.weight(1f)) {
                    Text(item.person.name, style = BtTheme.type.bodyStrong, color = c.textPrimary)
                    val count = item.byCategory.size
                    Text(if (count == 0) stringResource(R.string.home_no_spending_month) else pluralStringResource(R.plurals.home_categories, count, count), style = BtTheme.type.caption, color = c.textMuted)
                }
                Text(money(item.total), style = BtTheme.type.amountMedium, color = c.textPrimary)
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = c.textMuted)
            }
            SplitBar(item.byCategory.map { it.key.color to it.amount.minor })
            if (expanded) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDefault))
                item.byCategory.forEach { share ->
                    Row(
                        Modifier.fillMaxWidth().clip(BtShapes.sm).clickable(role = Role.Button) { onOpen(share.key.id) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CategoryTile(share.key.icon, share.key.color, size = 28.dp, iconSize = 16.dp, corner = 8.dp)
                        Text(share.key.name, style = BtTheme.type.label, color = c.textPrimary, modifier = Modifier.weight(1f))
                        Text(money(share.amount), style = BtTheme.type.amountSmall, color = c.textPrimary)
                        val pct = if (item.total.minor > 0) share.amount.minor * 100 / item.total.minor else 0
                        Text("$pct%", style = BtTheme.type.caption, color = c.textMuted, modifier = Modifier.width(36.dp))
                        Icon(Icons.Rounded.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                    }
                }
                if (item.byCategory.isNotEmpty()) {
                    Text(
                        stringResource(R.string.home_see_all_for, item.person.name),
                        style = BtTheme.type.label,
                        color = c.accentText,
                        modifier = Modifier.fillMaxWidth().clip(BtShapes.sm).clickable(role = Role.Button) { onOpen(null) }.padding(vertical = 12.dp),
                    )
                }
            }
        }
    }
}

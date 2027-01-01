package com.eminallahverdi.balance.feature.loans

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.designsystem.component.BtCard
import com.eminallahverdi.balance.core.designsystem.component.BtChip
import com.eminallahverdi.balance.core.designsystem.component.BtIconButton
import com.eminallahverdi.balance.core.designsystem.component.CategoryTile
import com.eminallahverdi.balance.core.designsystem.component.FittedAmount
import com.eminallahverdi.balance.core.designsystem.component.FloatingAddButton
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.component.TourSpotlight
import com.eminallahverdi.balance.core.designsystem.component.TourSpots
import com.eminallahverdi.balance.core.designsystem.component.initialOf
import com.eminallahverdi.balance.core.designsystem.component.tourTarget
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.Debt
import com.eminallahverdi.balance.core.model.DebtBalance
import com.eminallahverdi.balance.core.model.DebtDirection
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.RecurringPayment
import com.eminallahverdi.balance.core.model.lastLoanPayment
import com.eminallahverdi.balance.core.model.caseKey
import com.eminallahverdi.balance.core.model.interestLeft
import java.time.LocalDate

private const val LOAN_COLOR = 0xFFF5B544
private const val DUE_SOON_DAYS = 7L

@Composable
fun LoansRoute(onBack: () -> Unit, onOpenTransaction: (Long) -> Unit = {}, viewModel: LoansViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = BtTheme.colors
    // A loan tapped opens its own page in this one's place.
    state.pageLoan?.let { loan ->
        LoanPageScreen(loan, state, viewModel, onOpenTransaction)
        return
    }

    val lit = TourSpotlight.lit
    val listState = rememberLazyListState()
    // Show me on paying back lights the first person, with a made-up one when there are no debts yet.
    val example = lit == TourSpots.LOANS_PERSON && !state.loading && state.openDebts.isEmpty()
    LaunchedEffect(lit, example) {
        if (lit != TourSpots.LOANS_PERSON) return@LaunchedEffect
        val loans = if (state.loans.isEmpty()) 0 else state.loans.size + 2
        val cards = if (state.cards.isEmpty()) 0 else state.cards.size + 1
        val hint = if (state.isEmpty) 1 else 0
        // The heading over the first person, after the title and whatever else is on the page.
        listState.animateScrollToItem(1 + hint + loans + cards)
    }

    Box(Modifier.fillMaxSize().background(c.bgCanvas)) {
        // The bottom padding keeps the last row clear of the add button.
        LazyColumn(
            Modifier.fillMaxSize().navigationBarsPadding(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BtIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.loans_back), onBack)
                    Text(stringResource(R.string.loans_debts), style = BtTheme.type.titleLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
                }
            }
            if (!state.loading && state.isEmpty) {
                item {
                    Text(
                        stringResource(R.string.loans_hint),
                        style = BtTheme.type.body,
                        color = c.textMuted,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
            if (state.loans.isNotEmpty()) {
                item { Summary(state) }
                item(key = "bank") { Overline(stringResource(R.string.loans_bank_loans), Modifier.padding(top = 4.dp, start = 4.dp)) }
                items(state.loans, key = { "l${it.id}" }) { loan -> LoanCard(loan, state, onClick = { viewModel.openLoan(loan) }) }
            }
            if (state.cards.isNotEmpty()) {
                item(key = "cards") { Overline(stringResource(R.string.loans_cards), Modifier.padding(top = 4.dp, start = 4.dp)) }
                items(state.cards, key = { "c${it.account.id}" }) { CardRow(it) }
            }
            if (state.openDebts.isNotEmpty()) {
                item(key = "people") { Overline(stringResource(R.string.loans_people), Modifier.padding(top = 4.dp, start = 4.dp)) }
                itemsIndexed(state.openDebts, key = { _, it -> "p${it.name.caseKey()}${it.direction}" }) { i, person ->
                    Box(if (i == 0) Modifier.tourTarget(TourSpots.LOANS_PERSON) else Modifier) {
                        PersonCard(person, state, onRename = { viewModel.openRename(person.name) }, onPay = viewModel::openPay)
                    }
                }
            } else if (example) {
                item(key = "example") {
                    Box(Modifier.tourTarget(TourSpots.LOANS_PERSON, example = true)) {
                        // The eye hides what's really owed, and nobody owes this.
                        PersonCard(exampleDebt(state.today), state.copy(hideAmounts = false), onRename = {}, onPay = {}, example = true)
                    }
                }
            }
        }
        FloatingAddButton(
            stringResource(R.string.loans_new_loan_or_debt),
            viewModel::openNew,
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp).tourTarget(TourSpots.LOANS_ADD),
        )
        AnimatedVisibility(
            lit == TourSpots.LOANS_KINDS,
            Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) { AddSheetShown() }
    }

    when (val sheet = state.sheet) {
        LoansSheet.New -> NewEntrySheet(viewModel)
        // On a loan's page the editor is its Settings tab, not a sheet.
        is LoansSheet.Loan -> if (state.page == null) LoanEditorSheet(sheet.draft, state, viewModel)
        is LoansSheet.NewDebt -> DebtPage(sheet.draft, state, viewModel)
        is LoansSheet.NewBill -> BillPage(sheet.draft, state, viewModel)
        is LoansSheet.Pay -> PayPage(sheet.draft, state, viewModel)
        is LoansSheet.Rename -> RenameSheet(sheet, state, viewModel)
        null -> Unit
    }
}

/** The Add sheet as Show me shows it: on the page, not in a window of its own, which would cover the spotlight. */
@Composable
private fun AddSheetShown() {
    val c = BtTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(c.bgSurface)
            .navigationBarsPadding()
            // The ring is drawn this much outside what it's round, so it lands on the sheet's own edge.
            .padding(8.dp)
            .tourTarget(TourSpots.LOANS_KINDS)
            .padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 36.dp, height = 4.dp).clip(BtShapes.full).background(c.borderStrong))
        Text(stringResource(R.string.loans_add), style = BtTheme.type.titleMedium, color = c.textPrimary)
        NewEntryKinds(onLoan = {}, onBill = {}, onDebt = {})
    }
}

/** Who Show me shows paying back when nobody owes anything yet. Never saved, and marked as an example on its card. */
internal fun exampleDebt(today: LocalDate): PersonDebts {
    val debt = Debt(id = 0, counterparty = "Leyla", direction = DebtDirection.OWED_TO_ME, amount = Money(40_00), date = today)
    return PersonDebts(debt.counterparty, debt.direction, listOf(DebtBalance(debt, paid = Money.ZERO)))
}

@Composable
private fun Summary(state: LoansUiState) {
    val c = BtTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(BtShapes.md).background(c.bgSurfaceRaised).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline(stringResource(R.string.loans_due_in, DateLabels.monthName(state.today)))
            FittedAmount(MoneyFormat.format(state.dueThisMonth), BtTheme.type.amountLarge)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline(stringResource(R.string.loans_still_to_pay))
            FittedAmount(MoneyFormat.format(state.stillToPay), BtTheme.type.amountMedium)
        }
    }
}

@Composable
private fun LoanCard(loan: RecurringPayment, state: LoansUiState, onClick: () -> Unit) {
    val c = BtTheme.colors
    val terms = loan.loan ?: return
    val last = loan.lastLoanPayment.takeIf { it != loan.amount }
    val subtitle = when {
        loan.isFinished -> stringResource(R.string.loans_paid_off)
        last != null -> stringResource(R.string.loans_last_payment, MoneyFormat.format(last))
        else -> stringResource(R.string.loans_monthly_from, state.accounts.firstOrNull { it.id == loan.accountId }?.name.orEmpty())
    }
    val dueSoon = !loan.isFinished && !loan.nextDate.isAfter(state.today.plusDays(DUE_SOON_DAYS))
    BtCard(Modifier.clip(BtShapes.md).clickable(onClick = onClick), bordered = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CategoryTile("account_balance", LOAN_COLOR)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(loan.name, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(MoneyFormat.format(loan.amount), style = BtTheme.type.amountMedium, color = c.textPrimary)
                    Text(stringResource(R.string.loans_per_month), style = BtTheme.type.caption, color = c.textSecondary)
                }
            }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(BtShapes.full).background(c.bgSurfaceHigh)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(terms.progress).clip(BtShapes.full).background(c.accentFill))
            }
            if (!loan.isFinished) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val left = terms.paymentsLeft
                    Text(
                        pluralStringResource(R.plurals.loans_payments_left_amount, left, left, MoneyFormat.format(loan.stillToPay)),
                        style = BtTheme.type.caption,
                        color = c.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    val tint = if (dueSoon) c.statusWarning else c.textSecondary
                    Icon(Icons.Rounded.Schedule, null, tint = tint, modifier = Modifier.size(14.dp))
                    Text(" ${DateLabels.relative(loan.nextDate, state.today)}", style = BtTheme.type.caption, color = tint)
                }
                loan.interestLeft?.let { interest ->
                    Text(stringResource(R.string.loans_about_interest_that, MoneyFormat.format(interest)), style = BtTheme.type.caption, color = c.textMuted)
                }
            }
        }
    }
}

@Composable
private fun CardRow(card: CardUse) {
    val c = BtTheme.colors
    BtCard {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryTile(card.account.icon, card.account.color)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(card.account.name, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.loans_used_this_month), style = BtTheme.type.caption, color = c.textSecondary)
            }
            Text(MoneyFormat.format(card.used), style = BtTheme.type.amountMedium, color = c.textPrimary)
        }
    }
}

@Composable
private fun PersonCard(person: PersonDebts, state: LoansUiState, onRename: () -> Unit, onPay: (List<DebtBalance>) -> Unit, example: Boolean = false) {
    val c = BtTheme.colors
    val iOwe = person.direction == DebtDirection.I_OWE
    BtCard {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.loans_change_the_name)) { onRename() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(40.dp).clip(BtShapes.full).background(c.bgSurfaceHigh), contentAlignment = Alignment.Center) {
                    Text(initialOf(person.name), style = BtTheme.type.bodyStrong, color = c.textPrimary)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(person.name, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (example) {
                            Text(
                                stringResource(R.string.loans_example),
                                style = BtTheme.type.label.copy(fontSize = 11.sp, lineHeight = 16.sp),
                                color = c.textSecondary,
                                modifier = Modifier.clip(BtShapes.full).background(c.bgSurfaceHigh).padding(horizontal = 8.dp, vertical = 1.dp),
                            )
                        } else {
                            Icon(Icons.Rounded.Edit, null, tint = c.textMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(if (iOwe) stringResource(R.string.loans_i_owe) else stringResource(R.string.loans_owes_me), style = BtTheme.type.caption, color = if (iOwe) c.moneyExpense else c.moneyIncome)
                }
                Text(amount(person.total, person.isSensitive, state), style = BtTheme.type.amountMedium, color = c.textPrimary)
            }
            person.debts.forEach { balance ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDefault))
                DebtRow(balance, state, iOwe, onPay = { onPay(listOf(balance)) })
            }
            if (person.debts.size > 1) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDefault))
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.End) {
                    val total = amount(person.total, person.isSensitive, state)
                    BtChip(stringResource(if (iOwe) R.string.loans_pay_all else R.string.loans_received_all, total), selected = true, onClick = { onPay(person.debts) })
                }
            }
        }
    }
}

@Composable
private fun DebtRow(balance: DebtBalance, state: LoansUiState, iOwe: Boolean, onPay: () -> Unit) {
    val c = BtTheme.colors
    val debt = balance.debt
    val title = debt.note.ifBlank { state.category(debt.categoryId)?.name ?: if (iOwe) stringResource(R.string.loans_borrowed) else stringResource(R.string.loans_lent) }
    // With no note the title already is the category, so only what's above it is left to say.
    val where = if (debt.note.isBlank()) state.category(state.category(debt.categoryId)?.parentId)?.name else state.categoryPath(debt.categoryId)
    val plan = balance.paymentsLeft?.takeIf { it > 0 }?.let { n ->
        val count = pluralStringResource(R.plurals.loans_payments_n, n, n)
        if (state.hideAmounts && debt.isPlainLoan) stringResource(R.string.loans_left_suffix, count) else stringResource(R.string.loans_n_of_amount, count, MoneyFormat.format(balance.nextPayment))
    }
    val details = listOfNotNull(where, plan, DateLabels.relative(debt.date, state.today)).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPay).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = BtTheme.type.body, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(details, style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(amount(balance.left, debt.movesMoney, state), style = BtTheme.type.amountSmall, color = c.textPrimary)
        BtChip(if (iOwe) stringResource(R.string.loans_pay) else stringResource(R.string.loans_received), selected = false, onClick = onPay)
    }
}

/** A share of lunch is spending, which the eye leaves visible. A plain loan moves balances, so it hides. */
private fun amount(money: Money, sensitive: Boolean, state: LoansUiState): String =
    if (state.hideAmounts && sensitive) MoneyFormat.HIDDEN else MoneyFormat.format(money)

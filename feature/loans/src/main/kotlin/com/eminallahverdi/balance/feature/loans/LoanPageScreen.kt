package com.eminallahverdi.balance.feature.loans

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.designsystem.component.BtCard
import com.eminallahverdi.balance.core.designsystem.component.BtIconButton
import com.eminallahverdi.balance.core.designsystem.component.FittedAmount
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.component.SegmentedToggle
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.LoanInstalment
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.RecurringPayment
import com.eminallahverdi.balance.core.model.formatRate
import com.eminallahverdi.balance.core.model.sum

/**
 * A loan's own page: what's left and how far along, then its Payments (the next one, those to come, those paid, each with
 * its day) or its Settings, the loan editor. Tapping a paid one opens the entry that paid it.
 */
@Composable
internal fun LoanPageScreen(loan: RecurringPayment, state: LoansUiState, vm: LoansViewModel, onOpenTransaction: (Long) -> Unit) {
    val c = BtTheme.colors
    val settings = state.page?.settings == true
    BackHandler { vm.closeLoan() }
    LazyColumn(
        Modifier.fillMaxSize().background(c.bgCanvas).navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BtIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.loans_back), vm::closeLoan)
                Text(loan.name, style = BtTheme.type.titleLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
        item {
            SegmentedToggle(
                options = listOf(stringResource(R.string.loans_payments), stringResource(R.string.loans_settings)),
                selected = if (settings) 1 else 0,
                onSelect = { if (it == 0) vm.showPayments() else vm.showSettings() },
                fill = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (settings) {
            val draft = (state.sheet as? LoansSheet.Loan)?.draft
            if (draft != null) item { LoanEditorSheet(draft, state, vm, inline = true) }
            return@LazyColumn
        }
        item { LoanSummary(loan, state) }
        val schedule = state.schedule ?: return@LazyColumn
        val term = loan.loan?.term ?: 0
        schedule.next?.let { next ->
            item { Group(stringResource(R.string.loans_next), null, listOf(next)) { InstalmentRow(it, term, isNext = true, onOpenTransaction) } }
        }
        if (schedule.toCome.isNotEmpty()) {
            item {
                Group(stringResource(R.string.loans_to_come, schedule.toCome.size), schedule.toCome.map { it.amount }.sum(), schedule.toCome) { InstalmentRow(it, term, isNext = false, onOpenTransaction) }
            }
        }
        if (schedule.paid.isNotEmpty()) {
            item {
                Group(stringResource(R.string.loans_paid_n, schedule.paid.size), schedule.paid.map { it.amount }.sum(), schedule.paid) { InstalmentRow(it, term, isNext = false, onOpenTransaction) }
            }
        }
    }
}

/** What's left, what was borrowed when it's known, and how far along, as Loans & debts sums its loans up. */
@Composable
private fun LoanSummary(loan: RecurringPayment, state: LoansUiState) {
    val c = BtTheme.colors
    val terms = loan.loan ?: return
    BtCard(Modifier.fillMaxWidth()) {
        Column(Modifier.background(c.bgSurfaceRaised).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Overline(stringResource(R.string.loans_left_to_pay_title))
                    FittedAmount(MoneyFormat.format(loan.stillToPay), BtTheme.type.amountLarge)
                }
                terms.principal?.let { borrowed ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Overline(stringResource(R.string.loans_borrowed_title))
                        FittedAmount(MoneyFormat.format(borrowed), BtTheme.type.amountMedium)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(BtShapes.full).background(c.bgSurfaceHigh)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(terms.progress).clip(BtShapes.full).background(c.accentFill))
            }
            val account = state.accounts.firstOrNull { it.id == loan.accountId }?.name
            val parts = listOfNotNull(
                stringResource(R.string.loans_paid_of, terms.paymentsMade, terms.term),
                terms.annualRateBp?.let { stringResource(R.string.loans_rate_a_year, formatRate(it)) },
                account?.let { stringResource(R.string.loans_from_account, it) },
            )
            Text(parts.joinToString(" · "), style = BtTheme.type.caption, color = c.textSecondary)
        }
    }
}

/** A titled group of payments in one card, as History groups a day, with what they come to beside its title. */
@Composable
private fun Group(title: String, total: Money?, rows: List<LoanInstalment>, row: @Composable (LoanInstalment) -> Unit) {
    val c = BtTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(horizontal = 4.dp)) {
            Overline(title, Modifier.weight(1f))
            total?.let { Text(MoneyFormat.format(it), style = BtTheme.type.caption, color = c.textSecondary) }
        }
        BtCard {
            Column {
                rows.forEachIndexed { i, instalment ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDefault))
                    row(instalment)
                }
            }
        }
    }
}

/** One payment: its day, what it is or when and from where it was paid, and its amount. A paid one opens its entry. */
@Composable
private fun InstalmentRow(p: LoanInstalment, term: Int, isNext: Boolean, onOpenTransaction: (Long) -> Unit) {
    val c = BtTheme.colors
    val entry = p.paidBy
    val muted = !p.isPaid && !isNext
    val (icon, tint) = when {
        p.isPaid -> Icons.Rounded.CheckCircle to c.moneyIncome
        isNext -> Icons.Rounded.Schedule to c.statusWarning
        else -> null as ImageVector? to c.textMuted
    }
    val caption = when {
        entry != null -> stringResource(R.string.loans_paid_on_from, DateLabels.dayMonth(entry.transaction.date), entry.account.name)
        p.paidBefore -> stringResource(R.string.loans_paid_before)
        p.number == term && term > 1 -> stringResource(R.string.loans_payment_last, p.number)
        else -> stringResource(R.string.loans_payment_n_of, p.number, term)
    }
    Row(
        Modifier.fillMaxWidth().then(if (entry != null) Modifier.clickable { onOpenTransaction(entry.transaction.id) } else Modifier).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon?.let { Icon(it, null, tint = tint, modifier = Modifier.size(20.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (isNext) DateLabels.relative(p.due) else DateLabels.dayMonth(p.due),
                style = BtTheme.type.bodyStrong,
                color = if (muted) c.textMuted else c.textPrimary,
            )
            Text(caption, style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(MoneyFormat.format(p.amount), style = BtTheme.type.amountSmall, color = if (muted) c.textMuted else c.textPrimary)
    }
}

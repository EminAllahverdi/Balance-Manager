package com.eminallahverdi.balance.feature.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.common.joinNames
import com.eminallahverdi.balance.core.designsystem.component.BtCard
import com.eminallahverdi.balance.core.designsystem.component.BtChip
import com.eminallahverdi.balance.core.designsystem.component.BtIconButton
import com.eminallahverdi.balance.core.designsystem.component.CategoryTile
import com.eminallahverdi.balance.core.designsystem.component.DebtKindStyle
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.component.PickedNameChip
import com.eminallahverdi.balance.core.designsystem.component.initialOf
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.DebtDirection
import com.eminallahverdi.balance.core.model.DebtType
import com.eminallahverdi.balance.core.model.OwedTo
import com.eminallahverdi.balance.core.model.PendingEntry
import com.eminallahverdi.balance.core.model.TransactionKind
import com.eminallahverdi.balance.core.model.caseKey
import com.eminallahverdi.balance.core.model.evenShare
import java.time.ZoneId


/** A kind that doesn't fit the bank payment: still there, so nothing moves, but plainly not for this one. */
private const val DISABLED_ALPHA = 0.3f

/** The four new kinds, in the order the tab shows them. */
private val NEW_DEBTS = listOf(DebtType.PAID_FOR_OTHERS, DebtType.PAID_FOR_ME, DebtType.LENT, DebtType.BORROWED)

internal val DebtType.label: String
    @Composable get() = when (this) {
        DebtType.PAID_FOR_OTHERS -> stringResource(R.string.quickadd_i_paid_for_others)
        DebtType.PAID_FOR_ME -> stringResource(R.string.quickadd_they_paid_for_me)
        DebtType.LENT -> stringResource(R.string.quickadd_i_lent)
        DebtType.BORROWED -> stringResource(R.string.quickadd_i_borrowed)
        DebtType.PAID_BACK -> stringResource(R.string.quickadd_paid_back)
    }

internal val DebtType.icon: String
    get() = when (this) {
        DebtType.PAID_FOR_OTHERS -> DebtKindStyle.PAID_FOR_OTHERS_ICON
        DebtType.PAID_FOR_ME -> DebtKindStyle.PAID_FOR_ME_ICON
        DebtType.LENT -> DebtKindStyle.LENT_ICON
        DebtType.BORROWED -> DebtKindStyle.BORROWED_ICON
        DebtType.PAID_BACK -> DebtKindStyle.PAID_BACK_ICON
    }

/** Each kind's own colour, the same as on Loans & debts' Add sheet, so it's recognised before it's read. */
internal val DebtType.colour: Long
    get() = when (this) {
        DebtType.PAID_FOR_OTHERS -> DebtKindStyle.PAID_FOR_OTHERS_COLOUR
        DebtType.PAID_FOR_ME -> DebtKindStyle.PAID_FOR_ME_COLOUR
        DebtType.LENT -> DebtKindStyle.LENT_COLOUR
        DebtType.BORROWED -> DebtKindStyle.BORROWED_COLOUR
        DebtType.PAID_BACK -> DebtKindStyle.PAID_BACK_COLOUR
    }

/** Payments a loan between people is paid back in: once, or monthly over a few. */
private val PARTS = listOf<Int?>(null, 2, 3, 6, 12)

/**
 * The Debt tab: start a new one of the four kinds, or pay someone back, or say they paid. People are one line each, with
 * what's left between you, so a payback is two taps and the amount.
 */
@Composable
internal fun DebtStep(state: QuickAddUiState, vm: QuickAddViewModel, onVoice: (() -> Unit)?, modifier: Modifier) {
    val c = BtTheme.colors
    Column(modifier.verticalScroll(rememberScrollState())) {
        state.pending?.let { BankSource(it) }
        Row(verticalAlignment = Alignment.Bottom) {
            Box(Modifier.weight(1f)) { KindToggle(state, vm) }
            onVoice?.let { BtIconButton(Icons.Rounded.Mic, stringResource(R.string.quickadd_add_by_voice), it, Modifier.padding(end = 16.dp)) }
        }
        val flow = state.bankFlow
        Overline(
            stringResource(
                when (flow) {
                    null -> R.string.quickadd_new_debts
                    BankFlow.OUT -> R.string.quickadd_new_debts_money_left
                    BankFlow.IN -> R.string.quickadd_new_debts_money_came
                },
            ),
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
        )
        val allowed = state.newDebts
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // The order never changes, so each kind stays where the thumb knows it; those that don't fit fade out.
            NEW_DEBTS.forEach { type -> DebtKindCell(type, type in allowed, Modifier.weight(1f)) { vm.pickDebt(type) } }
        }
        if (flow != null) {
            Text(
                stringResource(if (flow == BankFlow.OUT) R.string.quickadd_debts_money_left_hint else R.string.quickadd_debts_money_came_hint),
                style = BtTheme.type.caption,
                color = c.textMuted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }
        val owed = state.owedLines
        if (owed.isNotEmpty()) {
            Overline(
                stringResource(
                    when (flow) {
                        null -> R.string.quickadd_paid_back
                        BankFlow.OUT -> R.string.quickadd_i_paid_someone_back
                        BankFlow.IN -> R.string.quickadd_they_paid_me_back
                    },
                ),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
            )
            BtCard(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp), shape = BtShapes.md) {
                Column {
                    owed.forEachIndexed { i, line ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDefault))
                        OwedRow(line) { vm.payBack(line) }
                    }
                }
            }
        } else {
            Text(
                stringResource(R.string.quickadd_debts_hint),
                style = BtTheme.type.caption,
                color = c.textMuted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 20.dp),
            )
        }
    }
}

/** Where a bank payment came from: the app, the time and what the notification called it, with how much moved and which way. */
@Composable
internal fun BankSource(entry: PendingEntry) {
    val c = BtTheme.colors
    val posted = entry.postedAt.atZone(ZoneId.systemDefault())
    val income = entry.kind == TransactionKind.INCOME
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().clip(BtShapes.md).background(c.bgSurfaceRaised).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.Notifications, null, tint = c.accentText, modifier = Modifier.size(16.dp))
        Text(
            listOf(entry.source, DateLabels.timeOfDay(posted.hour * 60 + posted.minute), entry.merchant).filter { it.isNotBlank() }.joinToString(" · "),
            style = BtTheme.type.caption,
            color = c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text((if (income) "+" else "") + MoneyFormat.format(entry.amount), style = BtTheme.type.amountSmall, color = if (income) c.moneyIncome else c.textPrimary)
    }
}

@Composable
private fun DebtKindCell(type: DebtType, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = BtTheme.colors
    Column(
        modifier.clip(BtShapes.md).clickable(enabled = enabled, role = Role.Button, onClick = onClick).alpha(if (enabled) 1f else DISABLED_ALPHA),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.padding(3.dp)) { CategoryTile(type.icon, type.colour, size = 60.dp, iconSize = 28.dp, corner = 18.dp) }
        Text(type.label, style = BtTheme.type.caption.copy(lineHeight = 15.sp), color = c.textSecondary, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Someone and what's left between you, with Pay when it's the user who owes and Received when it's them. */
@Composable
private fun OwedRow(line: OwedTo, onClick: () -> Unit) {
    val c = BtTheme.colors
    val iOwe = line.direction == DebtDirection.I_OWE
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(BtShapes.full).background(c.bgSurfaceHigh), contentAlignment = Alignment.Center) {
            Text(initialOf(line.name), style = BtTheme.type.bodyStrong, color = c.textPrimary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(line.name, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (iOwe) stringResource(R.string.quickadd_i_owe) else stringResource(R.string.quickadd_owes_me), style = BtTheme.type.caption, color = if (iOwe) c.moneyExpense else c.moneyIncome)
        }
        Text(MoneyFormat.format(line.left), style = BtTheme.type.amountSmall, color = c.textPrimary)
        BtChip(if (iOwe) stringResource(R.string.quickadd_pay) else stringResource(R.string.quickadd_received), selected = false, onClick = onClick)
    }
}

/**
 * The top of a debt's page: its kind, which taps back to the Debt tab, and the account money leaves or comes into. A
 * share someone paid for you moves no money until it's paid back, so it has no account here.
 */
@Composable
internal fun DebtHeader(state: QuickAddUiState, vm: QuickAddViewModel) {
    val c = BtTheme.colors
    val debt = state.debt ?: return
    val owed = debt.owed
    val title = when {
        owed == null -> debt.type.label
        owed.direction == DebtDirection.I_OWE -> stringResource(R.string.quickadd_pay_back_named, owed.name)
        else -> stringResource(R.string.quickadd_named_paid_back, owed.name)
    }
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 44.dp).clip(BtShapes.md).clickable(role = Role.Button, onClickLabel = stringResource(R.string.quickadd_pick_another_kind), onClick = vm::showDebtKinds),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CategoryTile(debt.type.icon, debt.type.colour)
            Text(title, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Rounded.ExpandMore, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
        }
        if (debt.type != DebtType.PAID_FOR_ME) {
            val into = debt.type == DebtType.BORROWED || (owed != null && owed.direction == DebtDirection.OWED_TO_ME)
            AccountPicker(label = if (into) stringResource(R.string.quickadd_into) else stringResource(R.string.quickadd_from), accounts = state.accounts, selected = state.account, onSelect = vm::selectAccount)
        }
    }
}

/** A bill or a share of one keeps the category page's header; this line under it says which of the two it is. */
@Composable
internal fun DebtKindLine(state: QuickAddUiState, vm: QuickAddViewModel) {
    val c = BtTheme.colors
    val debt = state.debt ?: return
    Row(
        Modifier.padding(start = 16.dp, top = 4.dp).heightIn(min = 36.dp).clip(BtShapes.full).clickable(role = Role.Button, onClickLabel = stringResource(R.string.quickadd_pick_another_kind), onClick = vm::showDebtKinds).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CategoryTile(debt.type.icon, debt.type.colour, size = 24.dp, iconSize = 14.dp, corner = 8.dp)
        Text(debt.type.label, style = BtTheme.type.label, color = c.textSecondary)
        Icon(Icons.Rounded.ExpandMore, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
    }
}

/** What saving will do with the money, in plain words, under the amount. */
@Composable
internal fun DebtCaption(state: QuickAddUiState) {
    val debt = state.debt ?: return
    val amount = state.amount
    val who = debt.who.trim()
    val account = state.account?.name.orEmpty()
    val text = when (debt.type) {
        DebtType.LENT -> stringResource(R.string.quickadd_lent_leaves, account) + amount?.let {
            val sum = MoneyFormat.format(it)
            " " + if (who.isEmpty()) stringResource(R.string.quickadd_they_owe_you_amount, sum) else stringResource(R.string.quickadd_who_owes_you_amount, who, sum)
        }.orEmpty()
        DebtType.BORROWED -> stringResource(R.string.quickadd_borrowed_comes_into, account)
        DebtType.PAID_FOR_ME -> stringResource(R.string.quickadd_paid_for_me_nothing_moves)
        DebtType.PAID_FOR_OTHERS -> {
            val share = debt.shareOf(amount)
            val names = debt.names
            when {
                amount == null -> stringResource(R.string.quickadd_bill_leaves, account)
                share >= amount -> stringResource(R.string.quickadd_share_not_whole)
                !debt.splitEvenly -> stringResource(R.string.quickadd_bill_leaves_later, account)
                names.isEmpty() -> stringResource(R.string.quickadd_bill_add_who, account)
                else -> pluralStringResource(R.plurals.quickadd_share_and_who_owes, names.size, MoneyFormat.format(share), joinNames(names), MoneyFormat.format(amount - share))
            }
        }
        DebtType.PAID_BACK -> {
            val owed = debt.owed ?: return
            val over = amount != null && amount > owed.left
            when {
                over -> stringResource(R.string.quickadd_more_than_left, MoneyFormat.format(owed.left))
                owed.direction == DebtDirection.I_OWE -> stringResource(R.string.quickadd_left_to_pay_oldest, MoneyFormat.format(owed.left))
                else -> stringResource(R.string.quickadd_left_to_come_back, MoneyFormat.format(owed.left), account)
            }
        }
    }
    val warn = debt.type == DebtType.PAID_BACK && amount != null && debt.owed != null && amount > debt.owed.left ||
        debt.type == DebtType.PAID_FOR_OTHERS && amount != null && debt.shareOf(amount) >= amount
    Text(text, style = BtTheme.type.caption, color = if (warn) BtTheme.colors.statusWarning else BtTheme.colors.textSecondary, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp))
}

/** Who it's with: names used before as chips, and the pencil for a new one. A bill can name several, added one at a time, each with a ×. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebtWho(state: QuickAddUiState, vm: QuickAddViewModel) {
    val debt = state.debt ?: return
    val picked = debt.names.map { it.caseKey() }.toSet()
    // Everyone on a bill always shows, however many; names used before fill what's left of the row.
    val shown = debt.names + state.knownNames.filterNot { it.caseKey() in picked }.take((WHO_CHIPS - debt.names.size).coerceAtLeast(0))
    val bill = debt.type == DebtType.PAID_FOR_OTHERS
    Section(if (bill) stringResource(R.string.quickadd_who_owes_you) else stringResource(R.string.quickadd_who)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            shown.forEach { name ->
                if (bill && name.caseKey() in picked) PickedNameChip(name) { vm.pickName(name) } else BtChip(name, name.caseKey() in picked, { vm.pickName(name) }, outlined = true)
            }
            IconChip(if (bill) Icons.Rounded.PersonAdd else Icons.Rounded.Edit, stringResource(R.string.quickadd_type_a_name), selected = state.typing == QuickAddText.NAME) { vm.startTyping(QuickAddText.NAME) }
        }
    }
}

private const val WHO_CHIPS = 8

/** Money lent or borrowed: back at once, or monthly over a few payments, which Loans & debts then counts down. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebtParts(state: QuickAddUiState, vm: QuickAddViewModel) {
    val debt = state.debt ?: return
    Section(stringResource(R.string.quickadd_paid_back_in)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PARTS.forEach { parts ->
                val label = if (parts == null) stringResource(R.string.quickadd_one_go) else pluralStringResource(R.plurals.quickadd_months, parts, parts)
                BtChip(label, debt.parts == parts || (parts == null && debt.parts == 1), { vm.setParts(parts) }, outlined = true)
            }
        }
    }
}

/** A bill's own share: an even split with everyone named, counting the user, which follows as people are added; or not known yet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebtShare(state: QuickAddUiState, vm: QuickAddViewModel) {
    val debt = state.debt ?: return
    val amount = state.amount
    val others = debt.names.size
    val even = amount?.takeIf { others > 0 }?.let { evenShare(it, others) }
    Section(stringResource(R.string.quickadd_your_share)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val split = even?.let { stringResource(R.string.quickadd_split_by, others + 1, MoneyFormat.format(it)) } ?: stringResource(R.string.quickadd_split_evenly)
            BtChip(split, debt.splitEvenly, { vm.setSplitEvenly(true) }, outlined = true)
            BtChip(stringResource(R.string.quickadd_not_yet), !debt.splitEvenly, { vm.setSplitEvenly(false) }, outlined = true)
        }
    }
    Spacer(Modifier.height(2.dp))
}

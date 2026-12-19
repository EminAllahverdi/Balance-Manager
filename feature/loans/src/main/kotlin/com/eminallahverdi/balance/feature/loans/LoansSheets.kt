package com.eminallahverdi.balance.feature.loans

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.designsystem.component.DiscardDialog
import com.eminallahverdi.balance.core.designsystem.component.rememberEditorSheetState
import com.eminallahverdi.balance.core.designsystem.component.BtChip
import com.eminallahverdi.balance.core.designsystem.component.BtDatePickerDialog
import com.eminallahverdi.balance.core.designsystem.component.BtTextField
import com.eminallahverdi.balance.core.designsystem.component.CategoryChipRow
import com.eminallahverdi.balance.core.designsystem.component.CategoryTile
import com.eminallahverdi.balance.core.designsystem.component.ChoiceSheet
import com.eminallahverdi.balance.core.designsystem.component.EditorField
import com.eminallahverdi.balance.core.designsystem.component.EditorTitle
import com.eminallahverdi.balance.core.designsystem.component.OptionRow
import com.eminallahverdi.balance.core.designsystem.component.PersonDot
import com.eminallahverdi.balance.core.designsystem.component.PrimaryButton
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.RecurringPayment
import com.eminallahverdi.balance.core.model.interestLeft
import com.eminallahverdi.balance.core.model.totalCost
import java.time.LocalDate

private val AmountKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
private val NumberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
private val NameKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetFrame(onDismiss: () -> Unit, unsaved: Boolean, discardTitle: String, content: @Composable ColumnScope.() -> Unit) {
    var askDiscard by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberEditorSheetState(hasUnsaved = unsaved, onAskToDiscard = { askDiscard = true }),
        containerColor = BtTheme.colors.bgSurface,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
    // Outside the sheet, so it isn't drawn in the sheet's window. Discard drops the sheet at once, the dialog being on top.
    if (askDiscard) DiscardDialog(discardTitle, onKeepEditing = { askDiscard = false }, onDiscard = { askDiscard = false; onDismiss() })
}

/** What a sheet held when it opened, to tell whether anything has been changed since. */
@Composable
private fun <T> atOpening(value: T): T = remember { value }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LoanEditorSheet(draft: LoanDraft, state: LoansUiState, vm: LoansViewModel, inline: Boolean = false) {
    val subCategories = state.subCategoriesOf(draft.categoryId)
    var confirmRemove by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }

    // On a loan's own page it's the Settings tab, in the page; anywhere else a sheet.
    val body: @Composable ColumnScope.() -> Unit = {
        if (!inline) {
            EditorTitle(if (draft.isNew) stringResource(R.string.loans_new_loan) else stringResource(R.string.loans_edit_loan), onRemove = if (draft.isNew) null else ({ confirmRemove = true })) {
                CategoryTile("account_balance", 0xFFF5B544)
            }
        }
        BtTextField(draft.name, stringResource(R.string.loans_name_like_car_loan), { vm.updateLoan { copy(name = it) } })
        // Labels, not placeholders: filled in, these are bare numbers.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorField(stringResource(R.string.loans_amount_borrowed), Modifier.weight(1f)) {
                BtTextField(draft.principalText, stringResource(R.string.loans_optional), { vm.updateLoan { copy(principalText = it) } }, keyboardOptions = AmountKeyboard)
            }
            EditorField(stringResource(R.string.loans_interest_a_year), Modifier.weight(1f)) {
                BtTextField(draft.rateText, stringResource(R.string.loans_optional), { vm.updateLoan { copy(rateText = it) } }, keyboardOptions = AmountKeyboard)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorField(stringResource(R.string.loans_months_in_all), Modifier.weight(1f)) {
                BtTextField(draft.termText, "0", { vm.updateLoan { copy(termText = it) } }, keyboardOptions = NumberKeyboard)
            }
            EditorField(stringResource(R.string.loans_already_paid), Modifier.weight(1f)) {
                BtTextField(draft.paymentsMadeText, "0", { vm.updateLoan { copy(paymentsMadeText = it) } }, keyboardOptions = NumberKeyboard)
            }
        }
        EditorField(stringResource(R.string.loans_monthly_payment)) {
            BtTextField(draft.amountText, "${MoneyFormat.SYMBOL}0.00", { vm.updateLoan { copy(amountText = it) } }, keyboardOptions = AmountKeyboard)
        }
        draft.suggestedAmount?.let { suggested ->
            BtChip(stringResource(R.string.loans_use_suggested, MoneyFormat.format(suggested)), selected = false, onClick = { vm.updateLoan { copy(amountText = suggested.toFieldText()) } })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorField(stringResource(R.string.loans_last_payment_if_different), Modifier.weight(1f)) {
                // Empty, it shows what the borrowed amount and rate work out to, which is what the loan uses.
                BtTextField(draft.lastAmountText, (draft.impliedLast ?: draft.amount)?.let(MoneyFormat::format) ?: "${MoneyFormat.SYMBOL}0.00", { vm.updateLoan { copy(lastAmountText = it) } }, keyboardOptions = AmountKeyboard)
            }
            EditorField(stringResource(R.string.loans_commission), Modifier.weight(1f)) {
                BtTextField(draft.commissionText, stringResource(R.string.loans_optional), { vm.updateLoan { copy(commissionText = it) } }, keyboardOptions = AmountKeyboard)
            }
        }
        EditorField(stringResource(R.string.loans_category)) { CategoryChipRow(state.topCategories, draft.categoryId, vm::selectLoanCategory) }
        if (subCategories.isNotEmpty()) {
            EditorField(stringResource(R.string.loans_sub_category)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    subCategories.forEach { sub -> BtChip(sub.name, sub.id == draft.subCategoryId, { vm.selectLoanSubCategory(sub) }) }
                }
            }
        }
        // Any expense filed there counts as a payment, so the loan wants a category of its own.
        Text(stringResource(R.string.loans_category_counts), style = BtTheme.type.caption, color = BtTheme.colors.textMuted, modifier = Modifier.padding(start = 4.dp))
        EditorField(stringResource(R.string.loans_payments_from)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountChips(state, draft.accountId) { id -> vm.updateLoan { copy(accountId = id) } }
                Text(stringResource(R.string.loans_loan_moves_no_money), style = BtTheme.type.caption, color = BtTheme.colors.textSecondary)
            }
        }
        EditorField(stringResource(R.string.loans_next_payment)) { DateChip(draft.nextDate, state.today) { pickDate = true } }
        draft.preview?.let { LoanSums(it) }
        PrimaryButton(stringResource(R.string.loans_save), vm::saveLoan, enabled = draft.canSave)
        if (inline && !draft.isNew) {
            Text(
                stringResource(R.string.loans_remove_loan),
                style = BtTheme.type.label,
                color = BtTheme.colors.moneyExpense,
                modifier = Modifier.align(Alignment.CenterHorizontally).clip(BtShapes.full).clickable { confirmRemove = true }.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
    if (inline) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp), content = body) else SheetFrame(vm::closeSheet, unsaved = draft != atOpening(draft), discardTitle = stringResource(if (draft.isNew) R.string.loans_discard_loan_q else R.string.loans_discard_changes_q), content = body)

    // Outside the sheet: a dialog created inside it takes on the sheet's window and sticks to the bottom edge.
    if (pickDate) {
        BtDatePickerDialog(draft.nextDate, onPick = { date -> vm.updateLoan { copy(nextDate = date, anchorDay = date.dayOfMonth) } }, onClose = { pickDate = false }, earliest = state.today)
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.loans_remove_named, draft.name)) },
            text = { Text(stringResource(R.string.loans_remove_loan_text)) },
            confirmButton = { TextButton(onClick = { confirmRemove = false; vm.removeLoan() }) { Text(stringResource(R.string.loans_remove)) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.loans_cancel)) } },
        )
    }
}

/** What's left on the loan as typed, and how much of it is interest once the rate is known. */
@Composable
private fun LoanSums(loan: RecurringPayment) {
    val c = BtTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(BtShapes.md).background(c.bgSurfaceRaised).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.loans_left_to_pay, MoneyFormat.format(loan.stillToPay)), style = BtTheme.type.bodyStrong, color = c.textPrimary)
        loan.interestLeft?.let { Text(stringResource(R.string.loans_about_interest_it, MoneyFormat.format(it)), style = BtTheme.type.caption, color = c.textSecondary) }
        loan.totalCost?.let { Text(stringResource(R.string.loans_interest_commission_total, MoneyFormat.format(it)), style = BtTheme.type.caption, color = c.textSecondary) }
    }
}

/** A new name for someone outside the household, on every debt with them, so a typo doesn't mean starting again. */
@Composable
internal fun RenameSheet(rename: LoansSheet.Rename, state: LoansUiState, vm: LoansViewModel) {
    val c = BtTheme.colors
    val count = state.debts.count { it.debt.counterparty.trim().equals(rename.from.trim(), ignoreCase = true) }
    // Someone else already called this: their debts come together, which is how a second spelling is folded in.
    val joining = state.knownNames.firstOrNull { it.equals(rename.text.trim(), ignoreCase = true) && !it.equals(rename.from.trim(), ignoreCase = true) }
    SheetFrame(vm::closeSheet, unsaved = rename.text != atOpening(rename.text), discardTitle = stringResource(R.string.loans_discard_changes_q)) {
        EditorTitle(stringResource(R.string.loans_change_the_name)) { CategoryTile("handshake", 0xFF8A94A3) }
        BtTextField(rename.text, stringResource(R.string.loans_name), vm::updateRename, keyboardOptions = NameKeyboard)
        Text(
            buildString {
                append(pluralStringResource(R.plurals.loans_rename_changes, count, count, rename.from))
                if (joining != null) append(" " + stringResource(R.string.loans_rename_join, joining))
            },
            style = BtTheme.type.caption,
            color = c.textSecondary,
        )
        PrimaryButton(stringResource(R.string.loans_save), vm::saveRename, enabled = rename.canSave)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountChips(state: LoansUiState, selected: Long?, onSelect: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.activeAccounts.forEach { account ->
            BtChip(account.name, account.id == selected, { onSelect(account.id) }, leading = { PersonDot(account.color) })
        }
    }
}

@Composable
private fun DateChip(date: LocalDate, today: LocalDate, onClick: () -> Unit) {
    BtChip(
        text = DateLabels.relative(date, today),
        selected = false,
        onClick = onClick,
        leading = { Icon(Icons.Rounded.CalendarMonth, null, tint = BtTheme.colors.textSecondary, modifier = Modifier.size(18.dp)) },
    )
}

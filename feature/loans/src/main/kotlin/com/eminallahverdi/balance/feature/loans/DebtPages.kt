package com.eminallahverdi.balance.feature.loans

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.common.joinNames
import com.eminallahverdi.balance.core.designsystem.component.BtChip
import com.eminallahverdi.balance.core.designsystem.component.BtDatePickerDialog
import com.eminallahverdi.balance.core.designsystem.component.BtTextField
import com.eminallahverdi.balance.core.designsystem.component.CategoryChipRow
import com.eminallahverdi.balance.core.designsystem.component.CategoryTile
import com.eminallahverdi.balance.core.designsystem.component.ChoiceSheet
import com.eminallahverdi.balance.core.designsystem.component.DebtKindStyle
import com.eminallahverdi.balance.core.designsystem.component.DiscardDialog
import com.eminallahverdi.balance.core.designsystem.component.NamesBar
import com.eminallahverdi.balance.core.designsystem.component.OptionRow
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.component.PersonDot
import com.eminallahverdi.balance.core.designsystem.component.PickedNameChip
import com.eminallahverdi.balance.core.designsystem.component.PrimaryButton
import com.eminallahverdi.balance.core.designsystem.component.initialOf
import com.eminallahverdi.balance.core.designsystem.component.rememberEditorSheetState
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.DebtDirection
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.caseKey
import com.eminallahverdi.balance.core.model.namesIn
import java.time.LocalDate

/** Where a kind's money goes when it's added, shown under it on the Add sheet. */
private enum class Flow { OUT, IN, NONE, MONTHLY }

/**
 * Loans & debts' Add sheet: a bank loan, then the four kinds with people, each with its own icon and colour, what it's
 * for, and where the money goes. Each opens its page in this sheet's place.
 */
@Composable
internal fun NewEntrySheet(vm: LoansViewModel) {
    ChoiceSheet(stringResource(R.string.loans_add), onClose = vm::closeSheet) { _ ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Overline(stringResource(R.string.loans_with_your_bank))
            KindCard {
                KindRow(DebtKindStyle.BANK_LOAN_ICON, DebtKindStyle.BANK_LOAN_COLOUR, R.string.loans_bank_loan, R.string.loans_bank_loan_caption, Flow.MONTHLY, vm::newLoan)
            }
            Overline(stringResource(R.string.loans_with_people), Modifier.padding(top = 8.dp))
            KindCard {
                KindRow(DebtKindStyle.PAID_FOR_OTHERS_ICON, DebtKindStyle.PAID_FOR_OTHERS_COLOUR, R.string.loans_i_paid_for_others, R.string.loans_i_paid_for_others_caption, Flow.OUT, vm::newBill)
                Divider()
                KindRow(DebtKindStyle.PAID_FOR_ME_ICON, DebtKindStyle.PAID_FOR_ME_COLOUR, R.string.loans_they_paid_for_me, R.string.loans_they_paid_for_me_caption, Flow.NONE) { vm.newDebt(DebtKind.PAID_FOR_ME) }
                Divider()
                KindRow(DebtKindStyle.BORROWED_ICON, DebtKindStyle.BORROWED_COLOUR, R.string.loans_i_borrowed_money, R.string.loans_i_borrowed_money_caption, Flow.IN) { vm.newDebt(DebtKind.BORROWED) }
                Divider()
                KindRow(DebtKindStyle.LENT_ICON, DebtKindStyle.LENT_COLOUR, R.string.loans_i_lent_money, R.string.loans_i_lent_money_caption, Flow.OUT) { vm.newDebt(DebtKind.LENT) }
            }
        }
    }
}

@Composable
private fun KindCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(BtShapes.md).background(BtTheme.colors.bgSurfaceRaised), content = content)
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(BtTheme.colors.borderDefault))

@Composable
private fun KindRow(icon: String, colour: Long, title: Int, caption: Int, flow: Flow, onClick: () -> Unit) {
    val c = BtTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryTile(icon, colour)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(stringResource(title), style = BtTheme.type.bodyStrong, color = c.textPrimary)
            Text(stringResource(caption), style = BtTheme.type.caption, color = c.textSecondary)
            FlowLine(flow)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun FlowLine(flow: Flow) {
    val c = BtTheme.colors
    val (icon, colour, text) = when (flow) {
        Flow.OUT -> Triple(Icons.AutoMirrored.Rounded.CallMade, c.moneyExpense, R.string.loans_flow_out)
        Flow.IN -> Triple(Icons.AutoMirrored.Rounded.CallReceived, c.moneyIncome, R.string.loans_flow_in)
        Flow.NONE -> Triple(Icons.Rounded.Pause, c.textMuted, R.string.loans_flow_none)
        Flow.MONTHLY -> Triple(Icons.Rounded.EventRepeat, c.textSecondary, R.string.loans_flow_monthly)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, tint = colour, modifier = Modifier.size(14.dp))
        Text(stringResource(text), style = BtTheme.type.label.copy(fontSize = 12.sp, lineHeight = 16.sp), color = colour)
    }
}

/** What the phone's keyboard is open for on a debt's page, in place of the keypad. */
internal enum class DebtTyping { NAME, SHARE, MERCHANT, NOTE, PAID_BEFORE, PARTS }

/** Amount keys, as in quick add: one point, two decimals, no leading zero, and no more than ten characters. */
internal fun typedAmount(text: String, key: Char): String = when {
    key == '.' && text.contains('.') -> text
    key == '.' && text.isEmpty() -> "0."
    key.isDigit() && text.contains('.') && text.substringAfter('.').length >= 2 -> text
    key.isDigit() && text == "0" -> key.toString()
    text.length >= 10 -> text
    else -> text + key
}

/** Names picked on a bill, toggled one at a time, kept in the order they were picked. */
internal fun toggledName(who: String, name: String): String {
    val names = namesIn(who)
    val next = if (names.any { it.caseKey() == name.caseKey() }) names.filterNot { it.caseKey() == name.caseKey() } else names + name
    return joinNames(next)
}

/**
 * A debt's page, laid out like + : the kind at the top, which goes back to the Add sheet, the account money moves in or
 * out of, the amount big, each field under its own label, and the keypad. A field that needs words opens the phone's
 * keyboard in the keypad's place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DebtPageFrame(
    vm: LoansViewModel,
    unsaved: Boolean,
    discardTitle: String,
    header: @Composable () -> Unit,
    amountText: String,
    caption: @Composable () -> Unit,
    typing: DebtTyping?,
    typingBar: @Composable () -> Unit,
    action: String,
    canSave: Boolean,
    onSave: () -> Unit,
    fields: @Composable ColumnScope.() -> Unit,
) {
    var askDiscard by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = vm::closeSheet,
        sheetState = rememberEditorSheetState(hasUnsaved = unsaved, onAskToDiscard = { askDiscard = true }),
        containerColor = BtTheme.colors.bgSurface,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            header()
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                AmountLine(amountText, cursor = typing == null)
                caption()
                fields()
            }
            if (typing == null) {
                AmountKeypad(
                    onKey = { vm.keyAmount(it) },
                    onBackspace = vm::backspaceAmount,
                    onClear = vm::clearAmount,
                    action = action,
                    enabled = canSave,
                    onAction = onSave,
                )
            } else {
                typingBar()
            }
        }
    }
    if (askDiscard) DiscardDialog(discardTitle, onKeepEditing = { askDiscard = false }, onDiscard = { askDiscard = false; vm.closeSheet() })
}

@Composable
private fun KindHeader(icon: String, colour: Long, title: String, onKind: (() -> Unit)?, account: (@Composable () -> Unit)? = null) {
    val c = BtTheme.colors
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 44.dp).clip(BtShapes.md).let { m ->
                if (onKind != null) m.clickable(role = Role.Button, onClickLabel = stringResource(R.string.loans_pick_another_kind), onClick = onKind) else m
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CategoryTile(icon, colour)
            Text(title, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (onKind != null) Icon(Icons.Rounded.ExpandMore, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
        }
        account?.invoke()
    }
}

/** The account in the header's corner, which opens a sheet of accounts. */
@Composable
private fun HeaderAccount(label: String, state: LoansUiState, selected: Long?, onPick: () -> Unit) {
    val c = BtTheme.colors
    val name = state.activeAccounts.firstOrNull { it.id == selected }?.name
    Column(
        Modifier.heightIn(min = 44.dp).clip(BtShapes.md).clickable(role = Role.Button, onClick = onPick).padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center,
    ) {
        Overline(label)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name ?: "—", style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1)
            Icon(Icons.Rounded.ExpandMore, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AccountSheet(title: String, state: LoansUiState, selected: Long?, onSelect: (Long) -> Unit, onClose: () -> Unit) {
    ChoiceSheet(title, onClose = onClose) { choose ->
        state.activeAccounts.forEach { account ->
            OptionRow(account.name, selected = account.id == selected, onClick = { choose { onSelect(account.id) } }, leading = { PersonDot(account.color) })
        }
    }
}

@Composable
private fun AmountLine(text: String, cursor: Boolean) {
    val c = BtTheme.colors
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(MoneyFormat.SYMBOL + text.ifEmpty { "0" }, style = BtTheme.type.amountDisplay, color = if (text.isEmpty()) c.textMuted else c.textPrimary, maxLines = 1)
        if (cursor) Box(Modifier.width(2.dp).height(40.dp).background(c.accentFill))
    }
}

@Composable
private fun Caption(text: String, warn: Boolean = false) {
    // Two lines always, so the sheet doesn't jump as the line under the amount changes length.
    Text(text, style = BtTheme.type.caption, color = if (warn) BtTheme.colors.statusWarning else BtTheme.colors.textSecondary, minLines = 2, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Field(title: String, caption: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
        Overline(title, Modifier.padding(bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
        caption?.let { Text(it, style = BtTheme.type.caption, color = BtTheme.colors.textSecondary, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    BtChip(text, selected, onClick, outlined = true, leading = icon?.let { { Icon(it, null, tint = BtTheme.colors.textSecondary, modifier = Modifier.size(16.dp)) } })
}

/** The pencil at the end of a row of chips, for typing one that isn't there. */
@Composable
private fun PencilChip(description: String, selected: Boolean, icon: ImageVector = Icons.Rounded.Edit, onClick: () -> Unit) {
    val c = BtTheme.colors
    Box(
        Modifier.size(36.dp).clip(BtShapes.full).background(if (selected) c.accentFill.copy(alpha = 0.16f) else c.bgSurfaceRaised).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = if (selected) c.accentText else c.textSecondary, modifier = Modifier.size(18.dp)) }
}

/** Names used before, one to pick, or on a bill several, each with a × once they're in; and the last chip for a new one. */
@Composable
private fun NameChips(state: LoansUiState, who: String, many: Boolean, typing: Boolean, onPick: (String) -> Unit, onType: () -> Unit) {
    val picked = namesIn(who)
    val keys = picked.map { it.caseKey() }.toSet()
    // Names used before keep their places, so a chip never moves under the finger; one typed that's new comes first.
    val known = state.knownNames.map { it.caseKey() }.toSet()
    val typedNew = if (many) picked.filterNot { it.caseKey() in known } else listOf(who.trim()).filter { it.isNotEmpty() && it.caseKey() !in known }
    val shown = typedNew + state.knownNames.take((NAME_CHIPS - typedNew.size).coerceAtLeast(0))
    shown.forEach { name ->
        val on = if (many) name.caseKey() in keys else who.trim().caseKey() == name.caseKey()
        if (many && on) PickedNameChip(name) { onPick(name) } else Chip(name, on) { onPick(name) }
    }
    PencilChip(stringResource(R.string.loans_type_a_name), typing, if (many) Icons.Rounded.PersonAdd else Icons.Rounded.Edit, onType)
}

private const val NAME_CHIPS = 8

@Composable
private fun DateChips(date: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onCalendar: () -> Unit) {
    val yesterday = today.minusDays(1)
    Chip(DateLabels.relative(today, today), date == today, Icons.Rounded.CalendarMonth) { onPick(today) }
    Chip(DateLabels.relative(yesterday, today), date == yesterday) { onPick(yesterday) }
    // Any other day shows as itself, picked.
    if (date != today && date != yesterday) Chip(DateLabels.relative(date, today), true) { onCalendar() }
    PencilLike(Icons.Rounded.CalendarMonth, stringResource(R.string.loans_pick_a_day), onCalendar)
}

@Composable
private fun PencilLike(icon: ImageVector, description: String, onClick: () -> Unit) {
    val c = BtTheme.colors
    Box(Modifier.size(36.dp).clip(BtShapes.full).background(c.bgSurfaceRaised).clickable(role = Role.Button, onClickLabel = description, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = c.textSecondary, modifier = Modifier.size(18.dp))
    }
}

/** Once, or monthly over a few payments, and the pencil for any other number. */
@Composable
private fun PartsChips(text: String, typing: Boolean, onPick: (String) -> Unit, onType: () -> Unit) {
    Chip(stringResource(R.string.loans_once), text.isBlank() || text == "1") { onPick("") }
    PARTS.forEach { n -> Chip(n.toString(), text == n.toString()) { onPick(n.toString()) } }
    if (text.isNotBlank() && text != "1" && text.toIntOrNull() !in PARTS) Chip(text, true) { onType() }
    PencilChip(stringResource(R.string.loans_type_a_number), typing, onClick = onType)
}

private val PARTS = listOf(2, 3, 6, 12)

/** The phone's keyboard for one field, with Done to go back to the keypad, as closing the keyboard does too. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypingBar(value: String, placeholder: String, keyboard: KeyboardOptions, onChange: (String) -> Unit, onDone: () -> Unit) {
    val c = BtTheme.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val imeVisible = WindowInsets.isImeVisible
    var shown by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val done = { focusManager.clearFocus(force = true); onDone() }
    LaunchedEffect(imeVisible) {
        if (imeVisible) shown = true else if (shown) done()
    }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BtTextField(value, placeholder, onChange, Modifier.weight(1f).focusRequester(focus), keyboardOptions = keyboard)
        Box(
            Modifier.heightIn(min = 52.dp).clip(BtShapes.md).background(c.accentFill).clickable(role = Role.Button, onClick = done).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.loans_done), style = BtTheme.type.bodyStrong, color = c.accentOn) }
    }
}

private val WordsKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
private val SentenceKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
private val DecimalKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
private val NumberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)

/** The number pad, with Save (or Pay, or Add) as its tall key. */
@Composable
private fun AmountKeypad(onKey: (Char) -> Unit, onBackspace: () -> Unit, onClear: () -> Unit, action: String, enabled: Boolean, onAction: () -> Unit) {
    val c = BtTheme.colors
    val keyHeight = if (LocalConfiguration.current.screenHeightDp < SHORT_SCREEN_DP) 46.dp else 54.dp
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(3f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("123", "456", "789", ".0<").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        Box(
                            Modifier.weight(1f).height(keyHeight).clip(BtShapes.key).background(c.bgSurfaceRaised).clickable(role = Role.Button) { if (k == '<') onBackspace() else onKey(k) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (k == '<') Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.loans_delete), tint = c.textPrimary)
                            else Text(k.toString(), style = BtTheme.type.amountLarge.copy(fontSize = 24.sp), color = c.textPrimary)
                        }
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.fillMaxWidth().height(keyHeight).clip(BtShapes.key).background(c.bgSurfaceHigh).clickable(role = Role.Button, onClick = onClear),
                contentAlignment = Alignment.Center,
            ) { Text("C", style = BtTheme.type.amountLarge.copy(fontSize = 22.sp), color = c.textPrimary) }
            Column(
                Modifier.fillMaxWidth().height(keyHeight * 3 + 16.dp).clip(BtShapes.key).background(if (enabled) c.accentFill else c.bgSurfaceHigh)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onAction),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Check, null, tint = if (enabled) c.accentOn else c.textMuted, modifier = Modifier.size(28.dp))
                Text(action, style = BtTheme.type.bodyStrong, color = if (enabled) c.accentOn else c.textMuted)
            }
        }
    }
}

private const val SHORT_SCREEN_DP = 800

private val DebtKind.icon: String
    get() = when (this) {
        DebtKind.PAID_FOR_ME -> DebtKindStyle.PAID_FOR_ME_ICON
        DebtKind.BORROWED -> DebtKindStyle.BORROWED_ICON
        DebtKind.LENT -> DebtKindStyle.LENT_ICON
    }

private val DebtKind.colour: Long
    get() = when (this) {
        DebtKind.PAID_FOR_ME -> DebtKindStyle.PAID_FOR_ME_COLOUR
        DebtKind.BORROWED -> DebtKindStyle.BORROWED_COLOUR
        DebtKind.LENT -> DebtKindStyle.LENT_COLOUR
    }

/** They paid for me, I borrowed, or I lent: now, or one already running. */
@Composable
internal fun DebtPage(draft: DebtDraft, state: LoansUiState, vm: LoansViewModel) {
    val opened = remember { draft }
    var typing by remember { mutableStateOf<DebtTyping?>(null) }
    var pickAccount by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    val borrowed = draft.kind == DebtKind.BORROWED
    val subCategories = state.subCategoriesOf(draft.categoryId)
    val accountLabel = stringResource(if (borrowed) R.string.loans_into else R.string.loans_from)

    DebtPageFrame(
        vm = vm,
        unsaved = draft != opened,
        discardTitle = stringResource(R.string.loans_discard_debt_q),
        header = {
            KindHeader(draft.kind.icon, draft.kind.colour, stringResource(draft.kind.label), onKind = vm::openNew) {
                if (draft.isLoan && !draft.isRunning) HeaderAccount(accountLabel, state, draft.accountId) { pickAccount = true }
            }
        },
        amountText = draft.amountText,
        caption = {
            Caption(
                when {
                    draft.kind == DebtKind.PAID_FOR_ME -> stringResource(R.string.loans_paid_for_me_explained)
                    draft.isRunning && borrowed -> stringResource(R.string.loans_running_borrowed_explained)
                    draft.isRunning -> stringResource(R.string.loans_running_lent_explained)
                    borrowed -> stringResource(R.string.loans_borrowed_explained)
                    else -> stringResource(R.string.loans_lent_explained)
                },
            )
        },
        typing = typing,
        typingBar = {
            when (typing) {
                DebtTyping.NAME -> TypingBar(draft.counterparty, stringResource(R.string.loans_type_a_name), WordsKeyboard, { vm.updateDebt { copy(counterparty = it) } }) { typing = null }
                DebtTyping.PAID_BEFORE -> TypingBar(draft.paidBeforeText, "${MoneyFormat.SYMBOL}0.00", DecimalKeyboard, { vm.updateDebt { copy(paidBeforeText = it) } }) { typing = null }
                DebtTyping.PARTS -> TypingBar(draft.paymentsLeftText, stringResource(R.string.loans_optional_like_5), NumberKeyboard, { vm.updateDebt { copy(paymentsLeftText = it.filter(Char::isDigit).take(3)) } }) { typing = null }
                else -> TypingBar(draft.note, stringResource(R.string.loans_note_like_friday_lunch), SentenceKeyboard, { vm.updateDebt { copy(note = it) } }) { typing = null }
            }
        },
        action = stringResource(R.string.loans_add),
        canSave = draft.canSave,
        onSave = vm::saveDebt,
    ) {
        val whoTitle = when (draft.kind) {
            DebtKind.PAID_FOR_ME -> R.string.loans_who_paid
            DebtKind.BORROWED -> R.string.loans_from_whom
            DebtKind.LENT -> R.string.loans_to_whom
        }
        Field(stringResource(whoTitle)) {
            NameChips(state, draft.counterparty, many = false, typing = typing == DebtTyping.NAME, onPick = { name -> vm.updateDebt { copy(counterparty = name) } }) { typing = DebtTyping.NAME }
        }
        if (draft.kind == DebtKind.PAID_FOR_ME) {
            Column(Modifier.padding(start = 16.dp, top = 14.dp)) {
                Overline(stringResource(R.string.loans_category), Modifier.padding(bottom = 8.dp))
                CategoryChipRow(state.topCategories, draft.categoryId, vm::selectDebtCategory)
            }
            if (subCategories.isNotEmpty()) {
                Field(stringResource(R.string.loans_sub_category)) {
                    subCategories.forEach { sub -> Chip(sub.name, sub.id == draft.subCategoryId) { vm.selectDebtSubCategory(sub) } }
                }
            }
            Field(stringResource(R.string.loans_date_and_note)) {
                DateChips(draft.date, state.today, { d -> vm.updateDebt { copy(date = d) } }) { pickDate = true }
                NoteChip(draft.note, typing == DebtTyping.NOTE) { typing = DebtTyping.NOTE }
            }
        } else {
            Field(stringResource(R.string.loans_started)) {
                Chip(DateLabels.relative(draft.date, state.today), !draft.running, Icons.Rounded.CalendarMonth) {
                    if (draft.running) vm.updateDebt { copy(running = false) } else pickDate = true
                }
                Chip(stringResource(R.string.loans_already_running), draft.running, Icons.Rounded.History) { vm.updateDebt { copy(running = true) } }
            }
            if (draft.isRunning) {
                val paid = Money.parse(draft.paidBeforeText)?.takeIf { it.minor > 0 }
                Field(stringResource(if (borrowed) R.string.loans_paid_back_so_far else R.string.loans_paid_back_to_you_so_far)) {
                    Chip(stringResource(R.string.loans_nothing_yet), paid == null && draft.paidBeforeText.isBlank()) { vm.updateDebt { copy(paidBeforeText = "") } }
                    if (draft.paidBeforeText.isNotBlank()) Chip(paid?.let(MoneyFormat::format) ?: draft.paidBeforeText, true) { typing = DebtTyping.PAID_BEFORE }
                    PencilChip(stringResource(R.string.loans_type_an_amount), typing == DebtTyping.PAID_BEFORE) { typing = DebtTyping.PAID_BEFORE }
                }
            }
            val partsCaption = draft.left?.let { left ->
                val plan = draft.monthly?.let { " · " + stringResource(R.string.loans_a_month, MoneyFormat.format(it)) }.orEmpty()
                if (draft.isRunning || plan.isNotEmpty()) stringResource(R.string.loans_left_suffix, MoneyFormat.format(left)) + plan else null
            } ?: if (draft.amount != null && draft.isRunning) stringResource(R.string.loans_paid_more_than_lent) else null
            Field(stringResource(if (draft.isRunning) R.string.loans_payments_left else R.string.loans_pay_back_in_parts), partsCaption) {
                PartsChips(draft.paymentsLeftText, typing == DebtTyping.PARTS, { n -> vm.updateDebt { copy(paymentsLeftText = n) } }) { typing = DebtTyping.PARTS }
            }
            Field(stringResource(R.string.loans_note_title)) { NoteChip(draft.note, typing == DebtTyping.NOTE) { typing = DebtTyping.NOTE } }
        }
        Box(Modifier.height(4.dp))
    }

    if (pickAccount) AccountSheet(accountLabel, state, draft.accountId, { id -> vm.updateDebt { copy(accountId = id) } }) { pickAccount = false }
    if (pickDate) BtDatePickerDialog(draft.date, onPick = { d -> vm.updateDebt { copy(date = d, running = false) } }, onClose = { pickDate = false }, latest = state.today)
}

@Composable
private fun NoteChip(note: String, typing: Boolean, onClick: () -> Unit) {
    Chip(note.trim().ifEmpty { stringResource(R.string.loans_note_title) }.let { if (it.length > NOTE_CHIP_CHARS) it.take(NOTE_CHIP_CHARS) + "…" else it }, typing || note.isNotBlank(), Icons.Rounded.Notes, onClick)
}

private const val NOTE_CHIP_CHARS = 24

/** A bill paid for others: the whole of it leaves the account, the user's share is spending, and the rest is owed back. */
@Composable
internal fun BillPage(draft: BillDraft, state: LoansUiState, vm: LoansViewModel) {
    val opened = remember { draft }
    var typing by remember { mutableStateOf<DebtTyping?>(null) }
    var pickAccount by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    val subCategories = state.subCategoriesOf(draft.categoryId)
    val accountLabel = stringResource(R.string.loans_from)
    val even = draft.evenSplit

    DebtPageFrame(
        vm = vm,
        unsaved = draft != opened,
        discardTitle = stringResource(R.string.loans_discard_bill_q),
        header = {
            KindHeader(DebtKindStyle.PAID_FOR_OTHERS_ICON, DebtKindStyle.PAID_FOR_OTHERS_COLOUR, stringResource(R.string.loans_i_paid_for_others), onKind = vm::openNew) {
                HeaderAccount(accountLabel, state, draft.accountId) { pickAccount = true }
            }
        },
        amountText = draft.totalText,
        caption = { BillCaption(draft, state.activeAccounts.firstOrNull { it.id == draft.accountId }?.name.orEmpty()) },
        typing = typing,
        typingBar = {
            when (typing) {
                DebtTyping.NAME -> NamesBar(draft.others, state.knownNames, vm::addToBill, { vm.updateBill { copy(nameTyped = it) } }) { typing = null }
                DebtTyping.SHARE -> TypingBar(draft.mineText, "${MoneyFormat.SYMBOL}0.00", DecimalKeyboard, { vm.updateBill { copy(mineText = it) } }) { typing = null }
                DebtTyping.MERCHANT -> TypingBar(draft.merchant, stringResource(R.string.loans_where_like_araz), WordsKeyboard, { vm.updateBill { copy(merchant = it) } }) { typing = null }
                else -> TypingBar(draft.note, stringResource(R.string.loans_note_like_friday_lunch), SentenceKeyboard, { vm.updateBill { copy(note = it) } }) { typing = null }
            }
        },
        action = stringResource(R.string.loans_add),
        canSave = draft.canSave,
        onSave = vm::saveBill,
    ) {
        Field(stringResource(R.string.loans_who_else)) {
            NameChips(state, draft.who, many = true, typing = typing == DebtTyping.NAME, onPick = { name -> vm.updateBill { copy(who = toggledName(who, name)) } }) { typing = DebtTyping.NAME }
        }
        Field(stringResource(R.string.loans_my_share)) {
            // Even comes first and follows the amount and everyone added, so the split never has to be picked again.
            Chip(even?.let { stringResource(R.string.loans_even_amount, MoneyFormat.format(it)) } ?: stringResource(R.string.loans_even), draft.share == BillShare.EVEN) { vm.updateBill { copy(share = BillShare.EVEN) } }
            Chip(stringResource(R.string.loans_later), draft.share == BillShare.LATER) { vm.updateBill { copy(share = BillShare.LATER) } }
            val other = draft.share == BillShare.OTHER
            val named = draft.mineText.takeIf { other && it.isNotBlank() }?.let { text -> draft.mine?.let { stringResource(R.string.loans_other_named, MoneyFormat.format(it)) } ?: text }
            Chip(named ?: stringResource(R.string.loans_other_amount), other) {
                vm.updateBill { copy(share = BillShare.OTHER) }
                typing = DebtTyping.SHARE
            }
        }
        Column(Modifier.padding(start = 16.dp, top = 14.dp)) {
            Overline(stringResource(R.string.loans_category), Modifier.padding(bottom = 8.dp))
            CategoryChipRow(state.topCategories, draft.categoryId, vm::selectBillCategory)
        }
        if (subCategories.isNotEmpty()) {
            Field(stringResource(R.string.loans_sub_category)) {
                subCategories.forEach { sub -> Chip(sub.name, sub.id == draft.subCategoryId) { vm.selectBillSubCategory(sub) } }
            }
        }
        Field(stringResource(R.string.loans_for_whom)) {
            state.activePeople.forEach { person ->
                BtChip(person.name, person.id == draft.personId, { vm.updateBill { copy(personId = person.id) } }, outlined = true, leading = { PersonDot(person.color) })
            }
        }
        Field(stringResource(R.string.loans_shop_date_note)) {
            Chip(draft.merchant.trim().ifEmpty { stringResource(R.string.loans_shop) }, typing == DebtTyping.MERCHANT || draft.merchant.isNotBlank(), Icons.Rounded.Storefront) { typing = DebtTyping.MERCHANT }
            DateChips(draft.date, state.today, { d -> vm.updateBill { copy(date = d) } }) { pickDate = true }
            NoteChip(draft.note, typing == DebtTyping.NOTE) { typing = DebtTyping.NOTE }
        }
        Box(Modifier.height(4.dp))
    }

    if (pickAccount) AccountSheet(accountLabel, state, draft.accountId, { id -> vm.updateBill { copy(accountId = id) } }) { pickAccount = false }
    if (pickDate) BtDatePickerDialog(draft.date, onPick = { d -> vm.updateBill { copy(date = d) } }, onClose = { pickDate = false }, latest = state.today)
}

/** What saving will do with the money, in plain words, so the split is never a surprise. */
@Composable
private fun BillCaption(draft: BillDraft, account: String) {
    val mine = draft.mine
    val owed = draft.owed
    val total = draft.total
    val warn = mine == null || (total != null && owed == null)
    Caption(
        when {
            total == null -> stringResource(R.string.loans_bill_explained)
            mine == null -> stringResource(R.string.loans_not_an_amount)
            owed == null -> stringResource(R.string.loans_share_not_whole)
            draft.share == BillShare.EVEN && draft.others.isEmpty() -> stringResource(R.string.loans_bill_add_who, account)
            !mine.isZero && draft.others.isNotEmpty() -> pluralStringResource(R.plurals.loans_share_and_who_owes, draft.others.size, MoneyFormat.format(mine), joinNames(draft.others), MoneyFormat.format(owed))
            else -> stringResource(R.string.loans_share_leave_empty)
        },
        warn = warn,
    )
}

/**
 * Paying back one debt, or being paid back: the amount with the keypad, All or Half, the account and the day. Of a bill
 * paid for others, what isn't coming back can be marked as the user's share instead.
 */
@Composable
internal fun PayPage(draft: PayDraft, state: LoansUiState, vm: LoansViewModel) {
    if (!draft.isSingle) {
        PayAllPage(draft, state, vm)
        return
    }
    val c = BtTheme.colors
    val balance = draft.debts.single()
    val debt = balance.debt
    val iOwe = debt.direction == DebtDirection.I_OWE
    val openedText = remember { draft.amountText }
    var confirmRemove by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    val accountTitle = stringResource(if (iOwe) R.string.loans_from else R.string.loans_into)
    val typed = positiveAmount(draft.amountText)
    val canRemove = !balance.hasRepayments

    DebtPageFrame(
        vm = vm,
        unsaved = draft.amountText != openedText,
        discardTitle = stringResource(R.string.loans_discard_payment_q),
        header = {
            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (debt.isPaidForOthers) CategoryTile(DebtKindStyle.PAID_FOR_OTHERS_ICON, DebtKindStyle.PAID_FOR_OTHERS_COLOUR) else Initial(debt.counterparty)
                Text(
                    stringResource(if (iOwe) R.string.loans_pay_back_named else R.string.loans_named_paid_back, debt.counterparty),
                    style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (canRemove) {
                    Box(Modifier.heightIn(min = 44.dp).clip(BtShapes.full).clickable(role = Role.Button) { confirmRemove = true }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.loans_remove), style = BtTheme.type.label, color = c.moneyExpense)
                    }
                }
            }
        },
        amountText = draft.amountText,
        caption = {
            val where = state.categoryPath(debt.categoryId)
            val over = typed != null && typed > balance.left
            Caption(
                when {
                    over -> stringResource(R.string.loans_more_than_left, MoneyFormat.format(balance.left))
                    else -> {
                        val what = when {
                            where != null && iOwe -> stringResource(R.string.loans_an_expense_in, where)
                            iOwe -> stringResource(R.string.loans_a_debt_payment)
                            else -> stringResource(R.string.loans_back_into_named, state.activeAccounts.firstOrNull { it.id == draft.accountId }?.name.orEmpty())
                        }
                        val after = typed?.let { balance.left - it }
                        what + " " + when {
                            after == null -> ""
                            after.isZero -> stringResource(if (iOwe) R.string.loans_nothing_left_to_pay else R.string.loans_nothing_left_to_come)
                            else -> stringResource(R.string.loans_left_after, MoneyFormat.format(after))
                        }
                    }
                }.trim(),
                warn = over,
            )
        },
        typing = null,
        typingBar = {},
        action = stringResource(if (iOwe) R.string.loans_pay else R.string.loans_add),
        canSave = draft.canPay,
        onSave = vm::confirmPay,
    ) {
        val left = balance.left
        val half = Money(left.minor / 2)
        Field(stringResource(R.string.loans_how_much)) {
            Chip(stringResource(R.string.loans_all_amount, MoneyFormat.format(left)), typed == left) { vm.updatePay { copy(amountText = left.toFieldText()) } }
            if (half.minor > 0 && half != left) Chip(stringResource(R.string.loans_half_amount, MoneyFormat.format(half)), typed == half) { vm.updatePay { copy(amountText = half.toFieldText()) } }
        }
        Field(accountTitle) {
            state.activeAccounts.forEach { account ->
                BtChip(account.name, account.id == draft.accountId, { vm.updatePay { copy(accountId = account.id) } }, outlined = true, leading = { PersonDot(account.color) })
            }
        }
        Field(stringResource(R.string.loans_date)) { DateChips(draft.date, state.today, { d -> vm.updatePay { copy(date = d) } }) { pickDate = true } }
        if (draft.canMarkShare && typed != null) {
            Field(stringResource(R.string.loans_not_coming_back), stringResource(R.string.loans_share_spending_explained, state.categoryPath(debt.categoryId).orEmpty())) {
                Chip(stringResource(R.string.loans_is_my_share, MoneyFormat.format(typed)), false, Icons.Rounded.Person, vm::markShare)
            }
        }
        Box(Modifier.height(4.dp))
    }

    if (pickDate) BtDatePickerDialog(draft.date, onPick = { d -> vm.updatePay { copy(date = d) } }, onClose = { pickDate = false }, latest = state.today)
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.loans_remove_debt_q)) },
            text = { Text(stringResource(R.string.loans_remove_debt_text)) },
            confirmButton = { TextButton(onClick = { confirmRemove = false; vm.removeDebt(debt) }) { Text(stringResource(R.string.loans_remove)) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.loans_cancel)) } },
        )
    }
}

@Composable
private fun Initial(name: String) {
    val c = BtTheme.colors
    Box(Modifier.size(40.dp).clip(BtShapes.full).background(c.bgSurfaceHigh), contentAlignment = Alignment.Center) {
        Text(initialOf(name), style = BtTheme.type.bodyStrong, color = c.textPrimary)
    }
}

/** Paying back everything with someone: what it pays, each in full and as its own entry, then the account and the day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PayAllPage(draft: PayDraft, state: LoansUiState, vm: LoansViewModel) {
    val c = BtTheme.colors
    val first = draft.debts.first().debt
    val iOwe = first.direction == DebtDirection.I_OWE
    var pickDate by remember { mutableStateOf(false) }
    val total = draft.total
    ModalBottomSheet(onDismissRequest = vm::closeSheet, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bgSurface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(horizontal = 16.dp).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Initial(first.counterparty)
                Text(
                    stringResource(if (iOwe) R.string.loans_pay_back_everything_named else R.string.loans_named_paid_back_everything, first.counterparty),
                    style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                total?.let(MoneyFormat::format) ?: "",
                style = BtTheme.type.amountDisplay, color = c.textPrimary, maxLines = 1,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
            )
            Caption(stringResource(R.string.loans_each_on_its_own))
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                Overline(stringResource(R.string.loans_what_this_pays), Modifier.padding(bottom = 8.dp))
                KindCard {
                    Column {
                        draft.debts.forEachIndexed { i, balance ->
                            if (i > 0) Divider()
                            val where = state.categoryPath(balance.debt.categoryId)
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    // Titled as on the list: its note, else its category, else what kind of loan it is.
                                    val title = balance.debt.note.ifBlank { state.category(balance.debt.categoryId)?.name ?: stringResource(if (iOwe) R.string.loans_borrowed else R.string.loans_lent) }
                                    Text(title, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val counts = when {
                                        where != null && iOwe -> stringResource(R.string.loans_an_expense_in, where)
                                        iOwe -> stringResource(R.string.loans_a_debt_payment)
                                        else -> stringResource(R.string.loans_back_not_income)
                                    }
                                    Text("${DateLabels.dayMonth(balance.debt.date)} · $counts", style = BtTheme.type.caption, color = c.textSecondary)
                                }
                                Text(MoneyFormat.format(balance.left), style = BtTheme.type.amountSmall, color = c.textPrimary)
                            }
                        }
                    }
                }
            }
            Field(stringResource(if (iOwe) R.string.loans_from else R.string.loans_into)) {
                state.activeAccounts.forEach { account ->
                    BtChip(account.name, account.id == draft.accountId, { vm.updatePay { copy(accountId = account.id) } }, outlined = true, leading = { PersonDot(account.color) })
                }
            }
            Field(stringResource(R.string.loans_date)) { DateChips(draft.date, state.today, { d -> vm.updatePay { copy(date = d) } }) { pickDate = true } }
            val action = stringResource(if (iOwe) R.string.loans_pay else R.string.loans_add)
            PrimaryButton(
                if (total != null) stringResource(R.string.loans_action_amount, action, MoneyFormat.format(total)) else action,
                vm::confirmPay,
                Modifier.padding(16.dp),
                enabled = draft.canPay,
            )
        }
    }
    if (pickDate) BtDatePickerDialog(draft.date, onPick = { d -> vm.updatePay { copy(date = d) } }, onClose = { pickDate = false }, latest = state.today)
}

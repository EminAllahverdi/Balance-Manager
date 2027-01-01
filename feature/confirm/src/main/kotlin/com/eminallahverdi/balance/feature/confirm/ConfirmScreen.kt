package com.eminallahverdi.balance.feature.confirm

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.data.PendingItem
import com.eminallahverdi.balance.core.data.UnreadNotification
import com.eminallahverdi.balance.core.designsystem.component.BtCard
import com.eminallahverdi.balance.core.designsystem.component.BtChip
import com.eminallahverdi.balance.core.designsystem.component.BtIconButton
import com.eminallahverdi.balance.core.designsystem.component.BtSwitch
import com.eminallahverdi.balance.core.designsystem.component.CategoryTile
import com.eminallahverdi.balance.core.designsystem.component.ChoiceSheet
import com.eminallahverdi.balance.core.designsystem.component.OptionRow
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.component.PersonDot
import com.eminallahverdi.balance.core.designsystem.component.TileWithPerson
import com.eminallahverdi.balance.core.designsystem.component.UndoneTile
import com.eminallahverdi.balance.core.designsystem.component.text
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.TransactionKind
import com.eminallahverdi.balance.core.model.showHidden
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Ready-made entries read from bank notifications. [onEdit] opens one in quick add, and [onDebt] opens it there on the Debt
 * tab, for a bill split with friends, money lent or borrowed, or a payback. Swiping one left skips it. [onOpenDebts] opens
 * Loans & debts, for a payment saved as a debt that the bank then cancelled.
 */
@Composable
fun ConfirmRoute(onBack: () -> Unit, onEdit: (Long) -> Unit, onDebt: (Long) -> Unit, onOpenDebts: () -> Unit, viewModel: ConfirmViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = BtTheme.colors
    LaunchedEffect(state.skipped) {
        if (state.skipped != null) {
            delay(UNDO_MILLIS)
            viewModel.forgetSkipped()
        }
    }
    LaunchedEffect(state.deleted) {
        if (state.deleted != null) {
            delay(UNDO_MILLIS)
            viewModel.forgetDeleted()
        }
    }
    val firstWaiting = state.rows.firstOrNull { it.isWaiting && !it.isCancellation }?.item?.entry?.id
    Box(Modifier.fillMaxSize().background(c.bgCanvas).navigationBarsPadding()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BtIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.confirm_back), onBack)
                    Text(stringResource(R.string.confirm_to_confirm), style = BtTheme.type.titleLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
                    if (state.waiting > 0) BtChip(stringResource(R.string.confirm_n_new, state.waiting), selected = false, onClick = {})
                }
            }
            item {
                Text(hint(state), style = BtTheme.type.caption, color = c.textSecondary, modifier = Modifier.padding(horizontal = 4.dp))
            }
            items(state.rows, key = { it.item.entry.id }) { row ->
                if (row.isCancellation) {
                    CancelledCard(row.item, state.hideAmounts, viewModel, onOpenDebts)
                } else if (row.isWaiting) {
                    SwipeToSkip(row.item, nudge = state.swipeHint && row.item.entry.id == firstWaiting, onSkip = viewModel::skip) {
                        EntryCard(row, state.hideAmounts, viewModel, onEdit, onDebt)
                    }
                } else {
                    EntryCard(row, state.hideAmounts, viewModel, onEdit, onDebt)
                }
            }
            if (state.listening) item(key = "auto") { AutoConfirmRow(state.autoConfirm, viewModel::setAutoConfirm) }
            if (state.unread.isNotEmpty()) {
                item(key = "unread") {
                    Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Overline(stringResource(R.string.confirm_not_read))
                        Text(
                            stringResource(R.string.confirm_not_read_hint),
                            style = BtTheme.type.caption,
                            color = c.textSecondary,
                        )
                    }
                }
                items(state.unread, key = { "u${it.postedAt.toEpochMilli()}${it.title.hashCode()}${it.text.hashCode()}" }) { UnreadCard(it) }
            }
        }
        // Undo first: it's about what the user just did. The hint waits until it's gone.
        val skipped = state.skipped
        val deleted = state.deleted
        when {
            deleted != null -> {
                val entry = deleted.item.cancelled?.entry
                val amount = entry?.transaction?.amount?.takeUnless { state.hideAmounts && entry.transaction.kind != TransactionKind.EXPENSE }?.let(MoneyFormat::format) ?: MoneyFormat.HIDDEN
                BottomNote(
                    stringResource(R.string.confirm_deleted_back_up, deleted.item.cancelledName(), entry?.account?.name.orEmpty(), amount),
                    Icons.Rounded.Delete,
                    stringResource(R.string.confirm_undo),
                    viewModel::undoDelete,
                )
            }
            skipped != null && skipped.entry.isCancellation -> BottomNote(stringResource(R.string.confirm_kept, skipped.cancelledName()), Icons.Rounded.Check, stringResource(R.string.confirm_undo), viewModel::undoSkip)
            skipped != null -> BottomNote(
                stringResource(R.string.confirm_skipped, skipped.guess.merchantName.ifBlank { skipped.entry.merchant.ifBlank { skipped.entry.source } }, MoneyFormat.format(skipped.entry.amount)),
                Icons.Rounded.SkipNext,
                stringResource(R.string.confirm_undo),
                viewModel::undoSkip,
            )
            state.swipeHint -> BottomNote(stringResource(R.string.confirm_swipe_hint), Icons.Rounded.SwipeLeft, stringResource(R.string.confirm_got_it), viewModel::dismissSwipeHint)
        }
    }
    state.choosingFor?.let { row ->
        val name = row.item.guess.merchantName.ifBlank { row.item.entry.merchant.ifBlank { row.item.entry.source } }
        ChoiceSheet(stringResource(R.string.confirm_for_whom, name), onClose = viewModel::closePersons) { choose ->
            state.people.forEach { person ->
                OptionRow(
                    text = person.name,
                    selected = person.id == row.person?.id,
                    onClick = { choose { viewModel.pickPerson(person.id) } },
                    leading = { PersonDot(person.color, 10.dp) },
                )
            }
        }
    }
    if (state.askingAutoConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::declineAutoConfirm,
            title = { Text(stringResource(R.string.confirm_auto_confirm_q)) },
            text = {
                Text(stringResource(R.string.confirm_auto_confirm_text))
            },
            confirmButton = { TextButton(onClick = viewModel::acceptAutoConfirm) { Text(stringResource(R.string.confirm_turn_on)) } },
            dismissButton = { TextButton(onClick = viewModel::declineAutoConfirm) { Text(stringResource(R.string.confirm_cancel)) } },
        )
    }
}

@Composable
private fun hint(state: ConfirmUiState): String = when {
    !state.listening -> stringResource(R.string.confirm_intro_off)
    state.rows.isEmpty() -> stringResource(R.string.confirm_intro_empty)
    else -> stringResource(R.string.confirm_intro_rows)
}

@Composable
private fun EntryCard(row: ConfirmRow, hideAmounts: Boolean, vm: ConfirmViewModel, onEdit: (Long) -> Unit, onDebt: (Long) -> Unit) {
    val c = BtTheme.colors
    val entry = row.item.entry
    val tileCategory = row.category ?: row.parent
    val posted = entry.postedAt.atZone(ZoneId.systemDefault())
    val income = entry.kind == TransactionKind.INCOME
    BtCard(if (row.isWaiting) Modifier else Modifier.alpha(0.55f), bordered = row.isWaiting) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Notifications, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                Text(
                    "${entry.source} · ${DateLabels.timeOfDay(posted.hour * 60 + posted.minute)}",
                    style = BtTheme.type.caption,
                    color = c.textSecondary,
                    maxLines = 1,
                )
                Text(
                    entry.merchant,
                    style = BtTheme.type.caption.copy(fontFamily = FontFamily.Monospace),
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Who it's for, on the tile's corner, so it's checked at a glance; tapping it changes who without opening Edit.
                val person = row.person.takeIf { row.category != null && !row.isTransfer }
                TileWithPerson(person, onClick = { vm.choosePerson(row) }.takeIf { person != null && row.isWaiting }, onClickLabel = stringResource(R.string.confirm_change_who)) {
                    CategoryTile(tileCategory?.icon ?: if (row.isTransfer) "swap_horiz" else "notifications", tileCategory?.color ?: 0xFF8A94A3)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(row.title.text(), style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(row.caption.map { it.text() }.joinToString(" · "), style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // Why it was guessed so, to judge a suggestion at a glance.
                    row.item.guess.reason?.takeIf { row.item.guess.isSuggested && row.category != null && row.isWaiting }?.let { reason ->
                        Text(reason.text(), style = BtTheme.type.caption, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(
                    if (hideAmounts && entry.kind != TransactionKind.EXPENSE) MoneyFormat.HIDDEN else (if (income) "+" else "") + MoneyFormat.format(entry.amount),
                    style = BtTheme.type.amountMedium,
                    color = if (income) c.moneyIncome else c.textPrimary,
                )
            }
            if (row.isWaiting) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardButton(stringResource(R.string.confirm_edit), Icons.Rounded.Edit, false, { onEdit(entry.id) }, Modifier.weight(1f))
                    // A cash withdrawal is money moving to the cash account, never a debt.
                    if (!row.isTransfer) {
                        BtChip(
                            stringResource(R.string.confirm_debt),
                            selected = false,
                            onClick = { onDebt(entry.id) },
                            modifier = Modifier.weight(1f).border(1.dp, c.accentFill, BtShapes.full),
                            leading = { Icon(Icons.Rounded.Handshake, null, tint = c.accentText, modifier = Modifier.size(16.dp)) },
                        )
                    }
                    if (row.canConfirm) {
                        CardButton(stringResource(R.string.confirm_confirm), Icons.Rounded.Check, true, { vm.confirm(entry.id) }, Modifier.weight(1.4f))
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = c.moneyIncome, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.confirm_added), style = BtTheme.type.caption, color = c.textSecondary)
                }
            }
        }
    }
}

/** What a cancelled payment was added as: its shop, or Cash withdrawal. */
@Composable
private fun PendingItem.cancelledName(): String {
    val payment = cancelled?.payment ?: entry
    if (payment.kind == TransactionKind.TRANSFER) return stringResource(R.string.confirm_cash_withdrawal)
    return cancelled?.entry?.merchant?.name ?: guess.merchantName.ifBlank { payment.merchant.ifBlank { payment.source } }
}

/**
 * A payment that was added, and then cancelled by the bank. It stands in for both notifications, and asks the one thing
 * left: whether the entry goes too. One saved as a debt may have paybacks by now, so it's taken out on its own page.
 */
@Composable
private fun CancelledCard(item: PendingItem, hideAmounts: Boolean, vm: ConfirmViewModel, onOpenDebts: () -> Unit) {
    val c = BtTheme.colors
    val posted = item.entry.postedAt.atZone(ZoneId.systemDefault())
    val added = item.cancelled?.entry
    BtCard(bordered = true) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Notifications, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                Text("${item.entry.source} · ${DateLabels.timeOfDay(posted.hour * 60 + posted.minute)}", style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1)
                Text(
                    item.entry.merchant,
                    style = BtTheme.type.caption.copy(fontFamily = FontFamily.Monospace),
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UndoneTile()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.confirm_was_cancelled, item.cancelledName()), style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val savedAt = added?.transaction?.createdAt?.atZone(ZoneId.systemDefault())
                    Text(
                        if (savedAt == null) stringResource(R.string.confirm_added_as_debt) else stringResource(R.string.confirm_you_added_it, DateLabels.daysAgo(savedAt.toLocalDate()), DateLabels.timeOfDay(savedAt.hour * 60 + savedAt.minute)),
                        style = BtTheme.type.caption,
                        color = c.textSecondary,
                    )
                    if (added != null) {
                        val to = added.toAccount
                        val where = if (to != null) "${added.account.name} → ${to.name}" else listOfNotNull(added.category?.name, added.account.name).joinToString(" · ")
                        Text(where, style = BtTheme.type.caption, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                val hidden = hideAmounts && item.cancelled?.payment?.kind != TransactionKind.EXPENSE
                Text(
                    if (hidden) MoneyFormat.HIDDEN else MoneyFormat.format(item.entry.amount),
                    style = BtTheme.type.amountMedium,
                    color = c.textMuted,
                    textDecoration = TextDecoration.LineThrough,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BtChip(stringResource(R.string.confirm_keep_it), selected = false, onClick = { vm.keep(item) }, modifier = Modifier.weight(1f))
                if (added != null) {
                    CardButton(stringResource(R.string.confirm_delete_entry), Icons.Rounded.Delete, true, { vm.deleteCancelled(item) }, Modifier.weight(1.4f))
                } else {
                    CardButton(stringResource(R.string.confirm_open_debts), Icons.Rounded.Handshake, true, onOpenDebts, Modifier.weight(1.4f))
                }
            }
        }
    }
}

/** How long Undo stays after a payment is skipped. */
private const val UNDO_MILLIS = 4_000L

/** How far a row has to go before letting go skips it. A quick flick skips too. */
private const val SKIP_THRESHOLD = 0.4f

/** How far the top card slides, the first time, to show that it swipes. */
private val NUDGE = 96.dp

/**
 * A payment swiped left is skipped. It moves no money, so it goes without a question, and Undo brings it back. With
 * [nudge], the card slides a little twice and back, so it's clear it can be swiped without the card saying so.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToSkip(item: PendingItem, nudge: Boolean, onSkip: (PendingItem) -> Unit, content: @Composable () -> Unit) {
    val current by rememberUpdatedState(item)
    val skipLabel = stringResource(R.string.confirm_skip)
    val swipe = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onSkip(current)
            value == SwipeToDismissBoxValue.EndToStart
        },
        positionalThreshold = { width -> width * SKIP_THRESHOLD },
    )
    val shift = remember { Animatable(0f) }
    val far = with(LocalDensity.current) { -NUDGE.toPx() }
    LaunchedEffect(nudge) {
        if (!nudge) return@LaunchedEffect
        delay(600)
        repeat(2) {
            shift.animateTo(far, tween(450, easing = FastOutSlowInEasing))
            delay(350)
            shift.animateTo(0f, tween(450, easing = FastOutSlowInEasing))
            delay(500)
        }
    }
    SwipeToDismissBox(
        state = swipe,
        // Only while it moves: at rest the card covers it.
        backgroundContent = { if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart || shift.value != 0f) SkipBehind(skipLabel) },
        enableDismissFromStartToEnd = false,
        modifier = Modifier.clip(BtShapes.md).semantics { customActions = listOf(CustomAccessibilityAction(skipLabel) { onSkip(current); true }) },
    ) {
        Box(Modifier.offset { IntOffset(shift.value.roundToInt(), 0) }) { content() }
    }
}

/** What a swipe uncovers: Skip, in plain colours, since nothing is lost. */
@Composable
private fun SkipBehind(label: String) {
    val c = BtTheme.colors
    Row(
        Modifier.fillMaxSize().background(c.bgSurfaceHigh).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
    ) {
        Icon(Icons.Rounded.SkipNext, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
        Text(label, style = BtTheme.type.label, color = c.textSecondary)
    }
}

/** A line over the bottom of the page: what was skipped with Undo, or the first-time hint with Got it. */
@Composable
private fun BoxScope.BottomNote(text: String, icon: ImageVector, action: String, onAction: () -> Unit) {
    val c = BtTheme.colors
    Row(
        Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 24.dp).fillMaxWidth().clip(BtShapes.sm).background(c.bgSurfaceHigh).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = c.accentText, modifier = Modifier.size(20.dp))
        Text(text, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(vertical = 14.dp))
        Text(
            action,
            style = BtTheme.type.label,
            color = c.accentText,
            modifier = Modifier.clickable(role = Role.Button, onClick = onAction).padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}

/** A notification that wasn't read: why, and its text as it really is, hidden characters written out. */
@Composable
private fun UnreadCard(unread: UnreadNotification) {
    val c = BtTheme.colors
    val context = LocalContext.current
    val posted = unread.postedAt.atZone(ZoneId.systemDefault())
    val shown = listOf(unread.title, unread.text).filter { it.isNotBlank() }.joinToString("\n") { showHidden(it) }
    BtCard(bordered = true) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Notifications, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                Text("${unread.source} · ${DateLabels.timeOfDay(posted.hour * 60 + posted.minute)}", style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1)
            }
            Text(unread.why, style = BtTheme.type.bodyStrong, color = c.textPrimary)
            Text(shown, style = BtTheme.type.caption.copy(fontFamily = FontFamily.Monospace), color = c.textSecondary)
            CardButton(stringResource(R.string.confirm_copy), Icons.Rounded.ContentCopy, false, { copyReport(context, unread) }, Modifier.fillMaxWidth())
        }
    }
}

private fun copyReport(context: Context, unread: UnreadNotification) {
    val report = "Not read: ${unread.why}\nApp: ${unread.source}\nTitle: ${showHidden(unread.title)}\nText:\n${showHidden(unread.text)}"
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Bank notification", report))
    // Android 13 and up confirm a copy themselves.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, context.getString(R.string.confirm_copied), Toast.LENGTH_SHORT).show()
}

@Composable
private fun CardButton(text: String, icon: ImageVector, primary: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val tint = if (primary) BtTheme.colors.accentOn else BtTheme.colors.textSecondary
    BtChip(text, selected = primary, onClick = onClick, modifier = modifier, leading = { Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp)) })
}

@Composable
private fun AutoConfirmRow(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val c = BtTheme.colors
    BtCard {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.Bolt, null, tint = c.accentText, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.confirm_auto_confirm), style = BtTheme.type.bodyStrong, color = c.textPrimary)
                Text(stringResource(R.string.confirm_auto_confirm_caption), style = BtTheme.type.caption, color = c.textSecondary)
            }
            BtSwitch(enabled, onChange)
        }
    }
}

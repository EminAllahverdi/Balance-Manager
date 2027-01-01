package com.eminallahverdi.balance.feature.recurring

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.designsystem.component.BtCard
import com.eminallahverdi.balance.core.designsystem.component.BtChip
import com.eminallahverdi.balance.core.designsystem.component.BtIconButton
import com.eminallahverdi.balance.core.designsystem.component.CategoryTile
import com.eminallahverdi.balance.core.designsystem.component.FloatingAddButton
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.RecurringFrequency
import com.eminallahverdi.balance.core.model.RecurringPayment
import com.eminallahverdi.balance.core.model.RepeatingPayment

internal val RecurringFrequency.label: String
    @Composable get() = when (this) {
        RecurringFrequency.WEEKLY -> stringResource(R.string.recurring_weekly)
        RecurringFrequency.MONTHLY -> stringResource(R.string.recurring_monthly)
        RecurringFrequency.YEARLY -> stringResource(R.string.recurring_yearly)
    }

/** Reminders for what repeats. [onAddPayment] opens quick add filled in from a payment, for the user to save themselves. */
@Composable
fun RecurringRoute(onBack: () -> Unit, onAddPayment: (Long) -> Unit, viewModel: RecurringViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = BtTheme.colors
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Box(Modifier.fillMaxSize().background(c.bgCanvas)) {
        // The bottom padding keeps the last row clear of the add button.
        LazyColumn(
            Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BtIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.recurring_back), onBack)
                    Text(stringResource(R.string.recurring_payments), style = BtTheme.type.titleLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }
            if (!state.loading && state.payments.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.recurring_hint),
                        style = BtTheme.type.body,
                        color = c.textMuted,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
            if (state.payments.isNotEmpty()) {
                item {
                    val count = state.payments.size
                    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Overline(pluralStringResource(R.plurals.recurring_about_a_month, count, count))
                        Text(MoneyFormat.format(state.monthlyCost), style = BtTheme.type.amountLarge, color = c.textPrimary)
                    }
                }
            }
            if (state.due.isNotEmpty()) {
                item(key = "due") { Overline(stringResource(R.string.recurring_due), Modifier.padding(top = 8.dp, start = 4.dp)) }
                items(state.due, key = { "d${it.id}" }) { payment -> DueCard(payment, state, viewModel, onAddPayment) }
            }
            if (state.upcoming.isNotEmpty()) {
                item(key = "upcoming") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Overline(stringResource(R.string.recurring_upcoming), Modifier.padding(top = 8.dp, start = 4.dp))
                        BtCard {
                            Column {
                                state.upcoming.forEachIndexed { i, payment ->
                                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDefault))
                                    PaymentRow(payment, state, Modifier.clickable { viewModel.edit(payment) })
                                }
                            }
                        }
                    }
                }
            }
            if (state.repeats.isNotEmpty()) {
                item(key = "repeats") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Overline(stringResource(R.string.recurring_seen_repeating), Modifier.padding(top = 8.dp, start = 4.dp))
                        BtCard {
                            Column {
                                state.repeats.forEachIndexed { i, repeat ->
                                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDefault))
                                    RepeatRow(repeat, state, viewModel)
                                }
                            }
                        }
                        Text(stringResource(R.string.recurring_seen_repeating_hint), style = BtTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
        }
        FloatingAddButton(stringResource(R.string.recurring_add_a_payment), viewModel::newPayment, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp))
    }

    state.editor?.let { draft ->
        RecurringEditorSheet(draft, state, viewModel) {
            // The reminder is the point of a payment, so this is when to ask. Android only shows it once.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            viewModel.saveEditor()
        }
    }
}

@Composable
private fun DueCard(payment: RecurringPayment, state: RecurringUiState, vm: RecurringViewModel, onAddPayment: (Long) -> Unit) {
    BtCard(bordered = true) {
        Column {
            PaymentRow(payment, state, Modifier.clickable { vm.edit(payment) })
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                BtChip(stringResource(R.string.recurring_skip), selected = false, onClick = { vm.skip(payment) })
                BtChip(stringResource(R.string.recurring_add), selected = true, onClick = { onAddPayment(payment.id) })
            }
        }
    }
}

/**
 * A shop paid about the same at a steady pace: how often and how many times, with Add, which opens the editor filled in
 * to check and save, and No, which stops offering it.
 */
@Composable
private fun RepeatRow(repeat: RepeatingPayment, state: RecurringUiState, vm: RecurringViewModel) {
    val c = BtTheme.colors
    val category = state.category(repeat.categoryId)
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryTile(category?.icon ?: "event_repeat", category?.color ?: 0xFF8A94A3)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(repeat.shop, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${repeat.frequency.label} · ${pluralStringResource(R.plurals.recurring_times_running, repeat.times, repeat.times)} · ${DateLabels.relative(repeat.lastDate, state.today)}",
                    style = BtTheme.type.caption,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(MoneyFormat.format(repeat.amount), style = BtTheme.type.amountMedium, color = c.textPrimary)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            BtChip(stringResource(R.string.recurring_not_recurring), selected = false, onClick = { vm.dismiss(repeat) })
            BtChip(stringResource(R.string.recurring_add), selected = true, onClick = { vm.adopt(repeat) })
        }
    }
}

@Composable
private fun PaymentRow(payment: RecurringPayment, state: RecurringUiState, modifier: Modifier = Modifier) {
    val c = BtTheme.colors
    val category = state.category(payment.categoryId)
    val meta = listOfNotNull(
        payment.frequency.label,
        DateLabels.relative(payment.nextDate, state.today),
        state.account(payment.accountId)?.name,
    ).joinToString(" · ")
    Row(
        modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryTile(category?.icon ?: "more_horiz", category?.color ?: 0xFF8A94A3)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(payment.name, style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(MoneyFormat.format(payment.amountDue), style = BtTheme.type.amountMedium, color = c.textPrimary)
    }
}

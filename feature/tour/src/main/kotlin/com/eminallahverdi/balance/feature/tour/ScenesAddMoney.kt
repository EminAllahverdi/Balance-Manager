package com.eminallahverdi.balance.feature.tour

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme

/** Accounts, 1: three accounts arrive, the total counts them up, and a tap stars the first. */
@Composable
internal fun AccountsScene() {
    val c = BtTheme.colors
    val t = rememberLoop(5600, still = 0.8f)
    val rows = listOf(
        Triple("credit_card", R.string.tour_s_card, 124_050L) to SceneColours.BLUE,
        Triple("payments", R.string.tour_s_cash, 18_000L) to SceneColours.GREEN,
        Triple("savings", R.string.tour_s_savings, 50_000L) to SceneColours.YELLOW,
    )
    fun arrival(i: Int) = t.from(0.08f + 0.12f * i, 0.2f + 0.12f * i)
    val total = rows.indices.sumOf { (rows[it].first.third * arrival(it)).toLong() }
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f)), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Overline(stringResource(R.string.tour_s_total), Modifier.weight(1f))
                Text(money(total), style = BtTheme.type.amountLarge, color = c.textPrimary)
            }
            rows.forEachIndexed { i, (row, colour) ->
                val p = arrival(i)
                MiniCard(Modifier.fillMaxWidth().alpha(p).offset(y = (14 * (1 - p)).dp)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniTile(row.first, colour, size = 30.dp)
                        Text(stringResource(row.second), style = BtTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f))
                        Text(money(row.third), style = BtTheme.type.amountSmall, color = c.textPrimary)
                        val starred = i == 0 && t > 0.6f
                        Icon(
                            if (starred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            null,
                            tint = if (starred) c.accentFill else c.textMuted,
                            modifier = Modifier.size(20.dp).then(if (i == 0) Modifier.tapAt(t, 0.56f, c.textPrimary) else Modifier),
                        )
                    }
                }
            }
        }
    }
}

/** Accounts, 2: ₼50 travels from the card to cash, both balances change, and it's labelled as not spending. */
@Composable
internal fun TransferScene() {
    val c = BtTheme.colors
    val t = rememberLoop(5600, still = 0.8f)
    val moved = t > 0.56f
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f)), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccountBox("credit_card", SceneColours.BLUE, R.string.tour_s_card, if (moved) 115_000 else 120_000, Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
                    AccountBox("payments", SceneColours.GREEN, R.string.tour_s_cash, if (moved) 13_000 else 8_000, Modifier.weight(1f))
                }
                // ₼50 on its way, from the middle of one box to the middle of the other.
                val travel = t.from(0.22f, 0.56f)
                val half = maxWidth / 4
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .offset(x = lerp(-half.value, half.value, travel).dp)
                        .alpha(t.shown(0.18f, 0.56f, 0.03f))
                        .clip(BtShapes.full)
                        .background(c.accentFill)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) { Text(money(5_000), style = BtTheme.type.amountSmall, color = c.accentOn) }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.alpha(t.from(0.6f, 0.68f)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.SwapHoriz, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.tour_s_not_spending), style = BtTheme.type.label, color = c.textSecondary)
            }
        }
    }
}

@Composable
private fun AccountBox(icon: String, colour: Long, name: Int, minor: Long, modifier: Modifier) {
    val c = BtTheme.colors
    MiniCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniTile(icon, colour, size = 30.dp)
            Text(stringResource(name), style = BtTheme.type.label, color = c.textSecondary)
            Text(money(minor), style = BtTheme.type.amountMedium, color = c.textPrimary)
        }
    }
}

/** Adding, 1: a category tapped, the amount typed, Save, added. */
@Composable
internal fun AddScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.62f)
    val tiles = listOf(
        "shopping_cart" to R.string.tour_s_groceries, "local_cafe" to R.string.tour_s_cafe, "local_taxi" to R.string.tour_s_transport,
        "medical_services" to R.string.tour_s_health, "shopping_bag" to R.string.tour_s_shopping, "bolt" to R.string.tour_s_bills,
        "directions_car" to R.string.tour_s_car, "redeem" to R.string.tour_s_gifts,
    )
    val colours = listOf(SceneColours.GREEN, SceneColours.ORANGE, SceneColours.YELLOW, SceneColours.RED, SceneColours.PINK, SceneColours.AMBER, SceneColours.BLUE, SceneColours.VIOLET)
    Stage {
        // The grid of categories, Groceries tapped.
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.3f)), verticalArrangement = Arrangement.SpaceEvenly) {
            tiles.chunked(4).forEachIndexed { r, line ->
                Row(Modifier.fillMaxWidth()) {
                    line.forEachIndexed { i, (icon, name) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(if (r == 0 && i == 0) Modifier.tapAt(t, 0.2f, c.textPrimary) else Modifier) { MiniTile(icon, colours[r * 4 + i], size = 44.dp) }
                            Text(stringResource(name), style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        // The amount, typed a key at a time, then Save.
        val typed = when {
            t < 0.42f -> ""
            t < 0.47f -> "1"
            t < 0.52f -> "12"
            t < 0.57f -> "12.4"
            else -> "12.40"
        }
        Column(Modifier.fillMaxSize().alpha(t.shown(0.34f, 0.72f)), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniTile("shopping_cart", SceneColours.GREEN, size = 34.dp)
                Text(stringResource(R.string.tour_s_groceries), style = BtTheme.type.bodyStrong, color = c.textPrimary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("₼$typed", style = BtTheme.type.amountDisplay, color = c.textPrimary)
                // The caret, blinking while it waits for keys.
                if (((t * 30).toInt() % 2 == 0) || typed.isNotEmpty()) Box(Modifier.padding(start = 2.dp).width(2.dp).height(40.dp).background(c.accentFill))
            }
            MiniPill(stringResource(R.string.tour_s_save), Modifier.fillMaxWidth().tapAt(t, 0.66f, c.accentOn), filled = true)
        }
        Added(t.shown(0.75f, 0.94f), stringResource(R.string.tour_s_added, money(1_240), stringResource(R.string.tour_s_groceries)))
    }
}

/** A tick and what was added, in the middle of the stage. */
@Composable
internal fun Added(alpha: Float, text: String) {
    val c = BtTheme.colors
    Column(Modifier.fillMaxSize().alpha(alpha), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.CheckCircle, null, tint = c.moneyIncome, modifier = Modifier.size(44.dp).offset(y = (8 * (1 - alpha)).dp))
        Spacer(Modifier.height(10.dp))
        Text(text, style = BtTheme.type.bodyStrong, color = c.textPrimary)
    }
}

/** Adding, 2: the same sheet, a tab at a time: expense, income, transfer, debt. */
@Composable
internal fun TabsScene() {
    val c = BtTheme.colors
    val t = rememberLoop(8000, still = 0.1f)
    val tabs = listOf(R.string.tour_s_expense, R.string.tour_s_income, R.string.tour_s_transfer, R.string.tour_s_debt)
    val index = (t * 4).toInt().coerceIn(0, 3)
    val local = t * 4 - index
    data class Line(val icon: String, val colour: Long, val name: String, val minor: Long, val tone: androidx.compose.ui.graphics.Color)
    val lines = listOf(
        Line("shopping_cart", SceneColours.GREEN, stringResource(R.string.tour_s_groceries), 1_240, c.moneyExpense),
        Line("payments", SceneColours.TEAL, stringResource(R.string.tour_s_salary), 150_000, c.moneyIncome),
        Line("swap_horiz", SceneColours.BLUE, stringResource(R.string.tour_s_card_to_cash), 5_000, c.textPrimary),
        Line("handshake", SceneColours.VIOLET, stringResource(R.string.tour_s_leyla_owes), 2_000, c.textPrimary),
    )
    Stage {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(38.dp).clip(BtShapes.full).background(c.bgSurface)) {
                val width = maxWidth / 4
                // The pill slides from the tab before at the start of each quarter.
                val slide = if (index == 0) 1f else local.from(0f, 0.12f)
                val position = if (index == 0) 0f else lerp((index - 1).toFloat(), index.toFloat(), slide)
                Box(Modifier.offset(x = width * position).width(width).fillMaxHeight().padding(3.dp).clip(BtShapes.full).background(c.bgSurfaceHigh))
                Row(Modifier.fillMaxSize()) {
                    tabs.forEachIndexed { i, label ->
                        Box(Modifier.weight(1f).fillMaxHeight().tapAt(t, i * 0.25f + 0.005f, c.textPrimary), contentAlignment = Alignment.Center) {
                            Text(stringResource(label), style = BtTheme.type.label, color = if (i == index) c.textPrimary else c.textMuted, maxLines = 1)
                        }
                    }
                }
            }
            val line = lines[index]
            val shown = local.shown(0.06f, 0.9f, 0.08f)
            MiniCard(Modifier.fillMaxWidth().alpha(shown).offset(y = (10 * (1 - shown)).dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniTile(line.icon, line.colour, size = 40.dp)
                    Text(line.name, style = BtTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(money(line.minor), style = BtTheme.type.amountMedium, color = line.tone)
                }
            }
        }
    }
}

/** Bank, 1: the bank's notification, the ready-made entry with its guess, Confirm, added. */
@Composable
internal fun BankScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.5f)
    Stage {
        val note = t.shown(0f, 0.3f)
        MiniCard(Modifier.fillMaxWidth().alpha(note).offset(y = (-30 * (1 - t.from(0f, 0.08f))).dp), raised = true) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.AccountBalance, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                Column {
                    Text(stringResource(R.string.tour_s_bank_now), style = BtTheme.type.caption, color = c.textSecondary)
                    Text(stringResource(R.string.tour_s_bank_text), style = BtTheme.type.label, color = c.textPrimary)
                }
            }
        }
        val card = t.shown(0.3f, 0.66f)
        MiniCard(Modifier.align(Alignment.BottomCenter).fillMaxWidth().alpha(card).offset(y = (40 * (1 - t.from(0.3f, 0.42f))).dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniTile("shopping_cart", SceneColours.GREEN, size = 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.tour_s_shop_line), style = BtTheme.type.bodyStrong, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.tour_s_who_from), style = BtTheme.type.caption, color = c.textSecondary)
                    }
                    Text(money(1_240), style = BtTheme.type.amountMedium, color = c.textPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniPill(stringResource(R.string.tour_s_edit), Modifier.weight(1f))
                    MiniPill(stringResource(R.string.tour_s_debt), Modifier.weight(1f))
                    MiniPill(stringResource(R.string.tour_s_confirm), Modifier.weight(1.4f).tapAt(t, 0.55f, c.accentOn), filled = true, icon = Icons.Rounded.Check)
                }
            }
        }
        Added(t.shown(0.7f, 0.94f), stringResource(R.string.tour_s_added, money(1_240), stringResource(R.string.tour_s_groceries)))
    }
}

/** Bank, 2: the switch turned on, the bank's app picked, and it stays on the phone. */
@Composable
internal fun BankAppsScene() {
    val c = BtTheme.colors
    val t = rememberLoop(5600, still = 0.8f)
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Notifications, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.tour_s_bank_switch), style = BtTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f))
                    MiniSwitch(t.from(0.2f, 0.26f), Modifier.tapAt(t, 0.18f, c.textPrimary))
                }
            }
            val apps = listOf(R.string.tour_s_your_bank to "account_balance", R.string.tour_s_messages to "smartphone", R.string.tour_s_wallet to "account_balance_wallet")
            MiniCard(Modifier.fillMaxWidth().alpha(t.from(0.3f, 0.38f))) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    apps.forEachIndexed { i, (name, icon) ->
                        val picked = i == 0 && t > 0.52f
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniTile(icon, if (i == 0) SceneColours.BLUE else 0xFF8A94A3, size = 26.dp)
                            Text(stringResource(name), style = BtTheme.type.label, color = c.textPrimary, modifier = Modifier.weight(1f))
                            Icon(
                                if (picked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                null,
                                tint = if (picked) c.accentFill else c.textMuted,
                                modifier = Modifier.size(20.dp).then(if (i == 0) Modifier.tapAt(t, 0.5f, c.textPrimary) else Modifier),
                            )
                        }
                    }
                }
            }
            Row(Modifier.alpha(t.from(0.62f, 0.7f)).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Lock, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.tour_s_on_phone), style = BtTheme.type.caption, color = c.textSecondary)
            }
        }
    }
}

/** A switch drawn small, [on] from 0 (off) to 1. */
@Composable
internal fun MiniSwitch(on: Float, modifier: Modifier = Modifier) {
    val c = BtTheme.colors
    Box(modifier.width(40.dp).height(24.dp).clip(BtShapes.full).background(androidx.compose.ui.graphics.lerp(c.bgSurfaceHigh, c.accentFill, on)).padding(3.dp)) {
        Box(
            Modifier
                .offset(x = (16 * on).dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(androidx.compose.ui.graphics.lerp(c.textMuted, c.accentOn, on)),
        )
    }
}

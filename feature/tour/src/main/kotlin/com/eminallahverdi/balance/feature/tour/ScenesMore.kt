package com.eminallahverdi.balance.feature.tour

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.component.toColor
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import kotlin.math.sin

/** Debts, 1: Leyla owes ₼40, pays back part, then the rest, and the bar fills. */
@Composable
internal fun DebtScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.5f)
    val paid = 0.375f * t.from(0.36f, 0.46f) + 0.625f * t.from(0.66f, 0.76f)
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f)), verticalArrangement = Arrangement.Center) {
            MiniCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(SceneColours.TEAL.toColor()), contentAlignment = Alignment.Center) {
                            Text("L", style = BtTheme.type.titleMedium, color = Color(0xFF0B0D10))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Leyla", style = BtTheme.type.bodyStrong, color = c.textPrimary)
                            val status = when {
                                t < 0.4f -> stringResource(R.string.tour_s_owes_you, money(4_000))
                                t < 0.7f -> stringResource(R.string.tour_s_left, money(2_500))
                                else -> stringResource(R.string.tour_s_settled)
                            }
                            Text(status, style = BtTheme.type.caption, color = if (t >= 0.7f) c.moneyIncome else c.textSecondary)
                        }
                        if (t < 0.7f) {
                            MiniPill(stringResource(R.string.tour_s_pay), Modifier.tapAt(t, 0.3f, c.accentOn).tapAt(t, 0.6f, c.accentOn), filled = true)
                        } else {
                            Icon(Icons.Rounded.CheckCircle, null, tint = c.moneyIncome, modifier = Modifier.size(28.dp).scale(0.6f + 0.4f * t.from(0.7f, 0.76f)))
                        }
                    }
                    Bar(paid)
                }
            }
        }
    }
}

/** How much of something is done, as a lime bar on grey. */
@Composable
private fun Bar(done: Float, modifier: Modifier = Modifier) {
    val c = BtTheme.colors
    Box(modifier.fillMaxWidth().height(8.dp).clip(BtShapes.full).background(c.bgSurfaceHigh)) {
        Box(Modifier.fillMaxWidth(done.coerceIn(0f, 1f)).fillMaxHeight().clip(BtShapes.full).background(c.accentFill))
    }
}

/** Debts, 2: a dinner split three ways, only your share spending; a loan moving on by one payment. */
@Composable
internal fun SplitLoanScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.8f)
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f)), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniTile("restaurant", SceneColours.ORANGE, size = 32.dp)
                Text(stringResource(R.string.tour_s_dinner), style = BtTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f))
                Text(money(9_000), style = BtTheme.type.amountMedium, color = c.textPrimary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(stringResource(R.string.tour_s_you), "Leyla", "Murad").forEachIndexed { i, name ->
                    val p = t.from(0.12f + 0.08f * i, 0.22f + 0.08f * i)
                    val mine = i == 0
                    Column(
                        Modifier
                            .weight(1f)
                            .alpha(p)
                            .offset(y = (10 * (1 - p)).dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.bgSurface)
                            .border(1.dp, if (mine) c.accentFill else c.borderDefault, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(name, style = BtTheme.type.caption, color = c.textSecondary, maxLines = 1)
                        Text(money(3_000), style = BtTheme.type.amountSmall, color = c.textPrimary)
                        if (mine) Text(stringResource(R.string.tour_s_your_share), style = BtTheme.type.caption, color = c.accentText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            val moved = t > 0.62f
            MiniCard(Modifier.fillMaxWidth().alpha(t.from(0.42f, 0.5f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniTile("directions_car", SceneColours.BLUE, size = 28.dp)
                        Text(stringResource(R.string.tour_s_car_loan), style = BtTheme.type.label, color = c.textPrimary, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.tour_s_paid_of, if (moved) 8 else 7, 12), style = BtTheme.type.caption, color = c.textSecondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(12) { i ->
                            val fill = when {
                                i < 7 -> 1f
                                i == 7 -> t.from(0.55f, 0.62f)
                                else -> 0f
                            }
                            Box(Modifier.weight(1f).height(8.dp).clip(BtShapes.full).background(androidx.compose.ui.graphics.lerp(c.bgSurfaceHigh, c.accentFill, fill)))
                        }
                    }
                }
            }
        }
    }
}

/** Reports, 1: bars by person grow, one is tapped, the rest step back and it shows its total. */
@Composable
internal fun BarsScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.7f)
    val heights = listOf(0.45f, 0.7f, 0.55f, 0.9f, 0.6f, 0.35f)
    val people = listOf(0xFF5B9DFF, 0xFFFF7AB6, 0xFFFFB547)
    val shares = listOf(0.5f, 0.3f, 0.2f)
    val picked = t > 0.5f
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f))) {
            Box(Modifier.fillMaxWidth().height(28.dp)) {
                Text(
                    money(82_000),
                    style = BtTheme.type.amountSmall,
                    color = c.textPrimary,
                    modifier = Modifier.align(Alignment.Center).alpha(t.from(0.5f, 0.58f)),
                )
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                heights.forEachIndexed { i, h ->
                    val grow = t.from(0.02f + 0.05f * i, 0.26f + 0.05f * i)
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(h * grow)
                            .alpha(if (picked && i != 3) 0.3f else 1f)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .then(if (i == 3) Modifier.tapAt(t, 0.44f, c.textPrimary) else Modifier),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        shares.forEachIndexed { s, share -> Box(Modifier.fillMaxWidth().weight(share).background(people[s].toColor())) }
                    }
                }
            }
        }
    }
}

/** Reports, 2: this month's spending drawn day by day over last month's dashed line, stopping at today. */
@Composable
internal fun PaceScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.8f)
    val last = listOf(0f, 40f, 90f, 120f, 170f, 230f, 260f, 300f, 360f, 410f, 450f, 520f, 560f, 600f, 650f, 700f, 760f, 800f, 850f, 900f, 960f, 1000f, 1050f, 1100f, 1150f, 1190f, 1250f, 1300f, 1340f, 1400f)
    val now = listOf(0f, 60f, 110f, 180f, 200f, 260f, 330f, 380f, 420f, 500f, 560f, 600f, 690f, 740f, 800f, 860f, 920f, 980f, 1050f, 1110f, 1160f, 1240f)
    val drawn = t.linear(0.05f, 0.6f)
    val lime = c.accentFill
    val dashed = c.textMuted
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f))) {
            Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.tour_s_so_far, money(124_000)), style = BtTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.alpha(t.from(0.6f, 0.68f)).weight(1f))
                Text(stringResource(R.string.tour_s_last_month), style = BtTheme.type.caption, color = c.textMuted)
            }
            Canvas(Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp)) {
                val top = 1400f
                fun point(i: Int, v: Float) = Offset(size.width * i / (last.size - 1), size.height * (1 - v / top))
                val back = Path().apply { last.forEachIndexed { i, v -> if (i == 0) moveTo(point(i, v).x, point(i, v).y) else lineTo(point(i, v).x, point(i, v).y) } }
                drawPath(back, dashed, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
                // As far as the clock has reached, between one day and the next.
                val reach = drawn * (now.size - 1)
                val whole = reach.toInt()
                val path = Path()
                var tip = point(0, now[0])
                path.moveTo(tip.x, tip.y)
                for (i in 1..whole) { tip = point(i, now[i]); path.lineTo(tip.x, tip.y) }
                if (whole < now.size - 1) {
                    val f = reach - whole
                    val a = point(whole, now[whole])
                    val b = point(whole + 1, now[whole + 1])
                    tip = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
                    path.lineTo(tip.x, tip.y)
                }
                drawPath(path, lime, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(lime, 5.dp.toPx(), tip)
            }
        }
    }
}

/** Reports, 3: a receipt's QR code scanned, then what was bought, item by item, by group. */
@Composable
internal fun ReceiptScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.8f)
    val paper = Color(0xFFF4F1EA)
    val ink = Color(0xFF1B1D22)
    val items = listOf(
        Triple(R.string.tour_s_milk, 240L, SceneColours.BLUE),
        Triple(R.string.tour_s_bread, 90L, SceneColours.AMBER),
        Triple(R.string.tour_s_apples, 315L, SceneColours.GREEN),
        Triple(R.string.tour_s_cheese, 620L, SceneColours.BLUE),
    )
    Stage {
        Row(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f)), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                Modifier.width(104.dp).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(paper).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(3) { Box(Modifier.fillMaxWidth(if (it == 1) 0.6f else 0.9f).height(4.dp).background(ink.copy(alpha = 0.25f))) }
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val cells = 9
                        val cell = size.width / cells
                        for (x in 0 until cells) for (y in 0 until cells) {
                            val corner = (x < 3 && y < 3) || (x > 5 && y < 3) || (x < 3 && y > 5)
                            if (corner || (x * 7 + y * 3 + x * y) % 3 == 0) drawRect(ink, Offset(x * cell, y * cell), androidx.compose.ui.geometry.Size(cell, cell))
                        }
                        // The scanner's line, sweeping down once.
                        val scan = t.linear(0.12f, 0.38f)
                        if (scan > 0f && scan < 1f) drawLine(Color(0xFF4ADE9B), Offset(-6f, size.height * scan), Offset(size.width + 6f, size.height * scan), 3.dp.toPx())
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                items.forEachIndexed { i, (name, minor, colour) ->
                    val p = t.from(0.42f + 0.07f * i, 0.5f + 0.07f * i)
                    Row(Modifier.alpha(p).offset(x = (12 * (1 - p)).dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(colour.toColor()))
                        Text(stringResource(name), style = BtTheme.type.label, color = c.textPrimary, modifier = Modifier.weight(1f))
                        Text(money(minor), style = BtTheme.type.amountSmall, color = c.textPrimary)
                    }
                }
            }
        }
    }
}

/** Planned, 1: rent due today, Add opens + filled in, Add there, and the reminder is paid. */
@Composable
internal fun RecurringScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.85f)
    val paid = t > 0.64f
    Stage {
        MiniCard(Modifier.fillMaxWidth().alpha(t.shown(0f, 0.93f))) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniTile("home", SceneColours.VIOLET, size = 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.tour_s_rent), style = BtTheme.type.bodyStrong, color = c.textPrimary)
                    Text(
                        stringResource(if (paid) R.string.tour_s_paid else R.string.tour_s_due_today),
                        style = BtTheme.type.caption,
                        color = if (paid) c.moneyIncome else c.statusWarning,
                    )
                }
                Text(money(50_000), style = BtTheme.type.amountMedium, color = c.textPrimary)
                if (paid) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = c.moneyIncome, modifier = Modifier.size(26.dp))
                } else {
                    MiniPill(stringResource(R.string.tour_s_add), Modifier.tapAt(t, 0.24f, c.textPrimary))
                }
            }
        }
        // Quick add, opened by Add with the reminder's name and amount.
        val sheet = t.from(0.3f, 0.42f) * (1f - t.from(0.62f, 0.7f))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().offset(y = (130 * (1 - sheet)).dp).alpha(if (sheet > 0f) 1f else 0f)) {
            MiniCard(Modifier.fillMaxWidth(), raised = true) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniTile("home", SceneColours.VIOLET, size = 30.dp)
                        Text(stringResource(R.string.tour_s_rent), style = BtTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f))
                        Text(money(50_000), style = BtTheme.type.amountLarge, color = c.textPrimary)
                    }
                    MiniPill(stringResource(R.string.tour_s_add), Modifier.fillMaxWidth().tapAt(t, 0.56f, c.accentOn), filled = true)
                }
            }
        }
    }
}

/** Planned, 2: two payments planned for the month, and the line under the total says what's left after them. */
@Composable
internal fun PlannedScene() {
    val c = BtTheme.colors
    val t = rememberLoop(5600, still = 0.85f)
    val planned = listOf(Triple(R.string.tour_s_school_trip, 12_000L, "school"), Triple(R.string.tour_s_car_service, 18_000L, "directions_car"))
    val left = 240_000L - (30_000 * t.from(0.5f, 0.7f)).toLong()
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Overline(stringResource(R.string.tour_s_total_balance))
                    Text(money(240_000), style = BtTheme.type.amountLarge, color = c.textPrimary)
                    Text(stringResource(R.string.tour_s_after_planned, money(left)), style = BtTheme.type.label, color = c.accentText, modifier = Modifier.alpha(t.from(0.46f, 0.52f)))
                }
            }
            planned.forEachIndexed { i, (name, minor, icon) ->
                val p = t.from(0.1f + 0.14f * i, 0.2f + 0.14f * i)
                Row(Modifier.alpha(p).offset(y = (10 * (1 - p)).dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniTile(icon, if (i == 0) SceneColours.YELLOW else SceneColours.BLUE, size = 28.dp)
                    Text(stringResource(name), style = BtTheme.type.label, color = c.textPrimary, modifier = Modifier.weight(1f))
                    Text(money(minor), style = BtTheme.type.amountSmall, color = c.textPrimary)
                }
            }
        }
    }
}

/** A phone's home screen, for the scenes about what works outside the app. */
@Composable
private fun PhoneScreen(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(Brush.verticalGradient(listOf(Color(0xFF3B2F6B), Color(0xFF14323A)))),
    ) { content() }
}

/** Quicker, 1: the widget on the home screen, a category tapped, quick add over it. */
@Composable
internal fun WidgetScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6000, still = 0.3f)
    val tiles = listOf("shopping_cart" to SceneColours.GREEN, "local_cafe" to SceneColours.ORANGE, "local_taxi" to SceneColours.YELLOW, "local_pharmacy" to SceneColours.RED)
    Stage {
        Box(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f))) {
            PhoneScreen {
                MiniCard(Modifier.padding(12.dp).fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.tour_s_today), style = BtTheme.type.label, color = c.textSecondary, modifier = Modifier.weight(1f))
                            Text(money(1_840), style = BtTheme.type.amountMedium, color = c.textPrimary)
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            tiles.forEachIndexed { i, (icon, colour) ->
                                Box(if (i == 1) Modifier.tapAt(t, 0.34f, c.textPrimary) else Modifier) { MiniTile(icon, colour, size = 40.dp) }
                            }
                        }
                    }
                }
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    repeat(4) { Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.22f))) }
                }
            }
            val sheet = t.from(0.42f, 0.54f)
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().offset(y = (120 * (1 - sheet)).dp).alpha(if (sheet > 0f) 1f else 0f)) {
                MiniCard(Modifier.fillMaxWidth(), raised = true) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniTile("local_cafe", SceneColours.ORANGE, size = 32.dp)
                        Text(stringResource(R.string.tour_s_cafe), style = BtTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f))
                        Text("₼", style = BtTheme.type.amountLarge, color = c.textPrimary)
                        Box(Modifier.width(2.dp).height(28.dp).background(c.accentFill).alpha(if ((t * 30).toInt() % 2 == 0) 1f else 0f))
                    }
                }
            }
        }
    }
}

/** Quicker, 2: the mic listens, what was said appears, and quick add is filled in from it. */
@Composable
internal fun VoiceScene() {
    val c = BtTheme.colors
    val t = rememberLoop(6400, still = 0.62f)
    val heard = stringResource(R.string.tour_s_heard)
    val listening = t < 0.46f
    Stage {
        Column(Modifier.fillMaxSize().alpha(t.shown(0f, 0.72f)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                if (listening) {
                    val pulse = (sin(t * 40f) + 1f) / 2f
                    Box(Modifier.size(64.dp).scale(0.8f + 0.2f * pulse).clip(CircleShape).background(c.accentFill.copy(alpha = 0.25f)))
                }
                Box(Modifier.size(48.dp).clip(CircleShape).background(c.accentFill), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Mic, null, tint = c.accentOn, modifier = Modifier.size(26.dp))
                }
            }
            Text(heard.take((heard.length * t.linear(0.08f, 0.4f)).toInt()), style = BtTheme.type.titleMedium, color = c.textPrimary)
            MiniCard(Modifier.fillMaxWidth().alpha(t.from(0.48f, 0.56f)).offset(y = (12 * (1 - t.from(0.48f, 0.56f))).dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniTile("restaurant", SceneColours.ORANGE, size = 32.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.tour_s_lunch), style = BtTheme.type.bodyStrong, color = c.textPrimary)
                        Text(stringResource(R.string.tour_s_cafe), style = BtTheme.type.caption, color = c.textSecondary)
                    }
                    Text(money(800), style = BtTheme.type.amountMedium, color = c.textPrimary)
                    MiniPill(stringResource(R.string.tour_s_add), Modifier.tapAt(t, 0.66f, c.accentOn), filled = true)
                }
            }
        }
        Added(t.shown(0.75f, 0.94f), stringResource(R.string.tour_s_added, money(800), stringResource(R.string.tour_s_lunch)))
    }
}

/** Quicker, 3: the Quick Settings shade pulled down, Cibim's tile tapped, quick add over whatever was open. */
@Composable
internal fun TileScene() {
    val c = BtTheme.colors
    val t = rememberLoop(5600, still = 0.3f)
    Stage {
        Box(Modifier.fillMaxSize().alpha(t.shown(0f, 0.93f)).clip(RoundedCornerShape(14.dp)).background(c.bgSurface)) {
            // Whatever was open: a few grey lines.
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0.7f, 0.9f, 0.5f, 0.8f, 0.6f).forEach { Box(Modifier.fillMaxWidth(it).height(8.dp).clip(BtShapes.full).background(c.bgSurfaceHigh)) }
            }
            val shade = t.from(0.04f, 0.18f) * (1f - t.from(0.42f, 0.5f))
            Column(
                Modifier
                    .fillMaxWidth()
                    .offset(y = (-150 * (1 - shade)).dp)
                    .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
                    .background(c.bgSurfaceHigh)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(Icons.Rounded.Wifi, Icons.Rounded.Bluetooth, Icons.Rounded.FlashlightOn).forEach { icon ->
                        Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp)).background(c.bgSurface), contentAlignment = Alignment.Center) {
                            Icon(icon, null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
                        }
                    }
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp)).background(c.accentFill).tapAt(t, 0.34f, c.accentOn),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Add, null, tint = c.accentOn, modifier = Modifier.size(24.dp)) }
                }
                Text(stringResource(R.string.tour_s_add_expense), style = BtTheme.type.caption, color = c.textSecondary, modifier = Modifier.align(Alignment.End))
            }
            val sheet = t.from(0.48f, 0.6f)
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().offset(y = (130 * (1 - sheet)).dp).alpha(if (sheet > 0f) 1f else 0f)) {
                MiniCard(Modifier.fillMaxWidth(), raised = true) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("shopping_cart" to SceneColours.GREEN, "local_cafe" to SceneColours.ORANGE, "local_taxi" to SceneColours.YELLOW, "bolt" to SceneColours.AMBER).forEach { (icon, colour) ->
                            MiniTile(icon, colour, size = 40.dp)
                        }
                    }
                }
            }
        }
    }
}

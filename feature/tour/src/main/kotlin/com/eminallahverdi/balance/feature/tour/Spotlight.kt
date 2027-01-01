package com.eminallahverdi.balance.feature.tour

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.designsystem.component.TourSpotlight
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Show me on the real screen: everything dimmed but [step]'s place, ringed in lime, with its tip beside it. The screen
 * underneath is the real one, but taps don't reach it while it's lit: a tap on the lit place or Next moves on, and Back
 * leaves. A place that hasn't appeared after a moment, like a row far down a list, gets its tip in the middle instead.
 */
@Composable
internal fun SpotlightOverlay(step: SpotStep, label: String, last: Boolean, onNext: () -> Unit, onExit: () -> Unit) {
    val c = BtTheme.colors
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var waited by remember(step.key) { mutableStateOf(false) }
    LaunchedEffect(step.key) {
        delay(MISSING_AFTER_MS)
        waited = true
    }
    BackHandler(onBack = onExit)

    val pad = with(density) { 8.dp.toPx() }
    val target = TourSpotlight.bounds[step.key]?.translate(-origin)?.inflate(pad)?.let { box ->
        // What's lit along with it reaches from one side of the screen to the other, so only its height counts.
        val along = step.with?.let(TourSpotlight.bounds::get)?.translate(-origin)
        if (along == null) box else Rect(box.left, minOf(box.top, along.top), box.right, maxOf(box.bottom, along.bottom))
    }
    // A page slides in, so nothing shows until its control has come to rest. The hole then opens right on it, and follows it
    // if it moves. Only from one step to the next, with both in sight, does it glide.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(target) {
        if (target == null) settled = false else if (!settled) { delay(SETTLE_MS); settled = true }
    }
    val shown = remember { arrayOfNulls<Rect>(1) }
    val from = remember(step.key) { arrayOf(shown[0]) }
    val glide = remember(step.key) { Animatable(if (from[0] == null) 1f else 0f) }
    LaunchedEffect(step.key) { glide.animateTo(1f, tween(MOVE_MS)) }
    // Out of sight for even a moment, as when the next place is on another page: it opens there instead of crossing over.
    if (target == null) from[0] = null
    val edge = with(density) { 2.dp.toPx() }
    // A place as wide as the screen, like a sheet, keeps its ring on the screen.
    val hole = target?.let { to -> from[0]?.let { lerp(it, to, glide.value) } ?: to }?.let { box ->
        if (size == IntSize.Zero) box else Rect(maxOf(box.left, edge), maxOf(box.top, edge), minOf(box.right, size.width - edge), minOf(box.bottom, size.height - edge))
    }
    SideEffect { shown[0] = hole }
    val visible by animateFloatAsState(if (settled || waited) 1f else 0f, tween(MOVE_MS), label = "shown")
    val scrim = c.scrim.copy(alpha = maxOf(c.scrim.alpha, 0.62f))
    val ring = c.accentFill

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow(); size = it.size }
            .pointerInput(step.key, hole) {
                detectTapGestures { tap -> if (hole != null && hole.contains(tap)) onNext() }
            },
    ) {
        Canvas(Modifier.fillMaxSize().alpha(visible).graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            drawRect(scrim)
            if (hole != null) {
                val corner = CornerRadius(step.corner.toPx())
                drawRoundRect(scrim, hole.topLeft, hole.size, corner, blendMode = BlendMode.Clear)
                drawRoundRect(ring, hole.topLeft, hole.size, corner, style = Stroke(2.dp.toPx()))
            }
        }
        if (target != null || waited) {
            TipPlacement(hole, Modifier.alpha(visible)) {
                Column(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.bgSurfaceRaised)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(step.title), style = BtTheme.type.titleMedium, color = c.textPrimary)
                    Text(stringResource(if (step.key in TourSpotlight.examples) step.exampleBody else step.body), style = BtTheme.type.body, color = c.textSecondary)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(label, style = BtTheme.type.caption, color = c.textMuted, modifier = Modifier.weight(1f))
                        Box(
                            Modifier
                                .height(36.dp)
                                .clip(BtShapes.full)
                                .background(c.accentFill)
                                .clickable(role = Role.Button, onClick = onNext)
                                .padding(horizontal = 18.dp),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            Text(stringResource(if (last) R.string.tour_done else R.string.tour_next), style = BtTheme.type.label, color = c.accentOn)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Puts the tip under the lit place when it fits there, else above it, and in the middle when nothing's lit. A place too tall
 * for either keeps its top in sight, with the tip over its foot.
 */
@Composable
private fun TipPlacement(hole: Rect?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val gap = with(density) { 12.dp.toPx() }
    // Clear of the phone's own bars, or the tip's button ends up under them.
    val top = WindowInsets.statusBars.getTop(density)
    val bottomBar = WindowInsets.navigationBars.getBottom(density)
    Layout(content, modifier.fillMaxSize()) { measurables, constraints ->
        val tip = measurables.first().measure(constraints.copy(minHeight = 0))
        val bottom = constraints.maxHeight - bottomBar
        val y = when {
            hole == null -> (constraints.maxHeight - tip.height) / 2f
            hole.bottom + gap + tip.height < bottom -> hole.bottom + gap
            hole.top - gap - tip.height >= top -> hole.top - gap - tip.height
            else -> (bottom - gap - tip.height).coerceAtLeast(0f)
        }
        layout(constraints.maxWidth, constraints.maxHeight) { tip.place(0, y.roundToInt()) }
    }
}

private const val MOVE_MS = 260
private const val SETTLE_MS = 60L
private const val MISSING_AFTER_MS = 1500L

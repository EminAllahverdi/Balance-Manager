package com.eminallahverdi.balance.feature.tour

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.common.MoneyFormat
import com.eminallahverdi.balance.core.designsystem.component.CategoryTile
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.Money
import kotlin.math.min

/*
 * What the tours' animations are made of. Each scene is a small drawing of the real screens, in the app's own colours and
 * type, played on a loop by a clock that runs from 0 to 1. Times inside a scene are fractions of its loop, so a scene
 * reads as a short script: this appears at 0.1, the tap lands at 0.55, everything fades at 0.95.
 */

/** How tall every scene is, so the sheet doesn't move as its pages swipe by. */
internal val STAGE_HEIGHT = 236.dp

/**
 * The scene's clock, 0 to 1 over [periodMs] and round again. With animations turned off on the phone, it stops at
 * [still], a moment chosen to show what the scene is about.
 */
@Composable
internal fun rememberLoop(periodMs: Int, still: Float): Float {
    val context = LocalContext.current
    val animationsOff = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    if (animationsOff) return still
    val transition = rememberInfiniteTransition(label = "scene")
    val t by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = "clock")
    return t
}

/** 0 before [start], 1 after [end], eased in between. */
internal fun Float.from(start: Float, end: Float): Float = FastOutSlowInEasing.transform(((this - start) / (end - start)).coerceIn(0f, 1f))

/** The same, without easing, for counting and drawing lines. */
internal fun Float.linear(start: Float, end: Float): Float = ((this - start) / (end - start)).coerceIn(0f, 1f)

/** Fully there between [showAt] and [hideAt], fading over [fade] on each side. */
internal fun Float.shown(showAt: Float, hideAt: Float = 0.95f, fade: Float = 0.04f): Float = min(from(showAt, showAt + fade), 1f - from(hideAt, hideAt + fade))

/** An amount the way the app writes it, from qəpik. */
internal fun money(minor: Long): String = MoneyFormat.format(Money(minor))

/** A finger landing on this at [at]: a ring that grows and fades over a short moment, drawn over whatever it's on. */
internal fun Modifier.tapAt(t: Float, at: Float, color: Color): Modifier = drawWithContent {
    drawContent()
    val p = t.linear(at, at + 0.07f)
    if (p > 0f && p < 1f) {
        val radius = 18.dp.toPx() * (0.7f + 0.6f * p)
        drawCircle(color.copy(alpha = 0.28f * (1f - p)), radius)
        drawCircle(color.copy(alpha = 0.6f * (1f - p)), radius, style = Stroke(2.dp.toPx()))
    }
}

/** Where a scene plays: a window onto a small piece of the app. */
@Composable
internal fun Stage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = BtTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.fillMaxWidth().height(STAGE_HEIGHT).clip(shape).background(c.bgCanvas).border(1.dp, c.borderDefault, shape).padding(14.dp),
        content = content,
    )
}

/** A card inside a scene. */
@Composable
internal fun MiniCard(modifier: Modifier = Modifier, raised: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    val c = BtTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.clip(shape).background(if (raised) c.bgSurfaceHigh else c.bgSurface).border(1.dp, c.borderDefault, shape), content = content)
}

/** A button inside a scene: lime when it's the one action, grey otherwise. */
@Composable
internal fun MiniPill(text: String, modifier: Modifier = Modifier, filled: Boolean = false, icon: ImageVector? = null) {
    val c = BtTheme.colors
    Row(
        modifier.height(32.dp).clip(BtShapes.full).background(if (filled) c.accentFill else c.bgSurfaceHigh).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, tint = if (filled) c.accentOn else c.textPrimary, modifier = Modifier.size(16.dp))
        Text(text, style = BtTheme.type.label, color = if (filled) c.accentOn else c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A category's icon on its tint, as everywhere in the app. */
@Composable
internal fun MiniTile(icon: String, color: Long, size: Dp = 34.dp) {
    CategoryTile(icon, color, size = size, iconSize = size * 0.55f, corner = size * 0.3f)
}

/** Colours the scenes use for made-up categories and people, from the app's own palettes. */
internal object SceneColours {
    const val BLUE = 0xFF8AB4F8
    const val GREEN = 0xFF4ADE9B
    const val YELLOW = 0xFFFFD166
    const val ORANGE = 0xFFFF9F6E
    const val RED = 0xFFFF7A66
    const val VIOLET = 0xFFB39DFF
    const val TEAL = 0xFF6FC7D9
    const val PINK = 0xFFF49AC2
    const val AMBER = 0xFFF5B544
}

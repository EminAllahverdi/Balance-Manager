package com.eminallahverdi.balance.feature.home

import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.eminallahverdi.balance.core.designsystem.component.BtCard
import com.eminallahverdi.balance.core.designsystem.component.FittedAmount
import com.eminallahverdi.balance.core.designsystem.component.PersonDot
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.Person
import com.eminallahverdi.balance.core.model.PersonSpending

/** Person cards on a page: four across in one row, or two by two in the grid. More than that pages sideways. */
internal const val PEOPLE_PER_PAGE = 4

private const val LIFTED_SCALE = 1.04f
private val LIFTED_SHADOW = 12.dp
private val CARD_GAP = 8.dp
private val NAME_FADE = 18.dp

/** A row or card being dragged: raised over the rest, a little larger, with the accent round it. */
internal fun Modifier.lifted(on: Boolean): Modifier = composed {
    val c = BtTheme.colors
    val shadow = with(LocalDensity.current) { LIFTED_SHADOW.toPx() }
    if (!on) {
        this
    } else {
        zIndex(1f)
            .graphicsLayer {
                scaleX = LIFTED_SCALE
                scaleY = LIFTED_SCALE
                shadowElevation = shadow
                shape = BtShapes.md
            }
            .border(1.dp, c.accentFill, BtShapes.md)
    }
}

/**
 * Everyone who spent this month, each opening their entries: four at a time, in one row or, with [grid], two by two,
 * paging sideways with dots under them when there are more. Holding a card lifts it, and dragging it moves it within its
 * page; letting go hands [onDrop] the new order of that page's cards.
 */
@Composable
internal fun PersonStrip(people: List<PersonSpending>, grid: Boolean, money: (Money) -> String, onOpen: (Long) -> Unit, onDrop: (List<Long>) -> Unit) {
    if (people.isEmpty()) return
    val pages = people.chunked(PEOPLE_PER_PAGE)
    val columns = if (grid) 2 else PEOPLE_PER_PAGE
    // One page is laid out as it is: a pager of one page could still be dragged a little sideways, and stay there. In a
    // row, fewer than four share its width, as they always have.
    if (pages.size == 1) {
        PersonPage(pages.single(), if (grid) 2 else people.size, rows = if (grid) (people.size + 1) / 2 else 1, money, onOpen, onDrop)
        return
    }
    val pager = rememberPagerState { pages.size }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Every page keeps a full page's rows, so nothing below moves while swiping between them.
        HorizontalPager(pager, Modifier.fillMaxWidth(), pageSpacing = 16.dp, verticalAlignment = Alignment.Top) { page ->
            PersonPage(pages[page], columns, rows = PEOPLE_PER_PAGE / columns, money, onOpen, onDrop)
        }
        PageDots(pager.currentPage, pages.size)
    }
}

/** One page of cards, [columns] across and [rows] down, an empty place keeping a card's size without showing one. */
@Composable
private fun PersonPage(cards: List<PersonSpending>, columns: Int, rows: Int, money: (Money) -> String, onOpen: (Long) -> Unit, onDrop: (List<Long>) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val gap = with(LocalDensity.current) { CARD_GAP.toPx() }
    var order by remember(cards) { mutableStateOf(cards) }
    var dragging by remember { mutableStateOf<Long?>(null) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var slot by remember { mutableStateOf(Offset.Zero) }
    val drop by rememberUpdatedState(onDrop)

    // One layout with every card a direct child, so a card keeps its gesture while it moves to any place on the page.
    Layout(
        content = {
            order.forEach { p ->
                key(p.person.id) {
                    val id = p.person.id
                    val held = dragging == id
                    PersonCard(
                        p, money, large = columns == 2,
                        modifier = Modifier
                            .onSizeChanged { slot = Offset(it.width + gap, it.height + gap) }
                            .graphicsLayer {
                                translationX = if (held) offset.x else 0f
                                translationY = if (held) offset.y else 0f
                            }
                            .lifted(held)
                            .pointerInput(id) {
                                fun settle() {
                                    if (dragging == null) return
                                    dragging = null
                                    offset = Offset.Zero
                                    drop(order.map { it.person.id })
                                }
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        dragging = id
                                        offset = Offset.Zero
                                    },
                                    onDragEnd = ::settle,
                                    onDragCancel = ::settle,
                                ) { change, amount ->
                                    change.consume()
                                    offset += amount
                                    // Past half a card, it takes its neighbour's place and stays under the finger.
                                    val at = order.indexOfFirst { it.person.id == id }
                                    val atCol = at % columns
                                    val atRow = at / columns
                                    val toCol = atCol + step(offset.x, slot.x, atCol, columns - 1)
                                    val toRow = atRow + step(offset.y, slot.y, atRow, rows - 1)
                                    val to = (toRow * columns + toCol).coerceAtMost(order.lastIndex)
                                    if (to != at) {
                                        order = order.toMutableList().apply { add(to, removeAt(at)) }
                                        offset -= Offset((to % columns - atCol) * slot.x, (to / columns - atRow) * slot.y)
                                    }
                                }
                            },
                        onClick = { onOpen(id) },
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val gapPx = CARD_GAP.roundToPx()
        val cell = (constraints.maxWidth - gapPx * (columns - 1)) / columns
        val placeables = measurables.map { it.measure(Constraints.fixedWidth(cell)) }
        val rowHeight = placeables.maxOfOrNull { it.height } ?: 0
        layout(constraints.maxWidth, rows * rowHeight + (rows - 1) * gapPx) {
            placeables.forEachIndexed { i, card -> card.place((i % columns) * (cell + gapPx), (i / columns) * (rowHeight + gapPx)) }
        }
    }
}

/** One place along, either way, once a drag passes half a [size], and never past the first or [last] place. */
private fun step(offset: Float, size: Float, at: Int, last: Int): Int = when {
    offset > size / 2 && at < last -> 1
    offset < -size / 2 && at > 0 -> -1
    else -> 0
}

@Composable
private fun PersonCard(p: PersonSpending, money: (Money) -> String, large: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = BtTheme.colors
    BtCard(bordered = true, modifier = modifier.clip(BtShapes.md).clickable(role = Role.Button, onClick = onClick)) {
        Column(Modifier.padding(if (large) 14.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PersonDot(p.person.color)
                FadingName(p.person.name)
            }
            FittedAmount(money(p.total), if (large) BtTheme.type.amountMedium else BtTheme.type.amountSmall)
        }
    }
}

/**
 * A name on one line that, when it doesn't fit, fades out at the card's edge rather than ending in "…", and slides across
 * once when it first shows, so the whole name is seen. The page the card opens has it in full.
 */
@Composable
private fun FadingName(name: String) {
    val c = BtTheme.colors
    val style = BtTheme.type.caption
    val measurer = rememberTextMeasurer()
    var width by remember { mutableIntStateOf(0) }
    val needed = remember(name, style) { measurer.measure(name, style, maxLines = 1).size.width }
    val fits = width == 0 || needed <= width
    Box(Modifier.fillMaxWidth().onSizeChanged { width = it.width }) {
        val fade = with(LocalDensity.current) { NAME_FADE.toPx() }
        Text(
            name,
            style = style,
            color = c.textSecondary,
            maxLines = 1,
            softWrap = false,
            modifier = if (fits) Modifier else Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width),
                        blendMode = BlendMode.DstIn,
                    )
                }
                .basicMarquee(iterations = 1, initialDelayMillis = 1_200, velocity = 30.dp),
        )
    }
}

/**
 * Everyone in their order, with [shownInOrder] moved among themselves: each keeps one of the places they had, filled in
 * the new order, and everyone else stays where they were.
 */
internal fun reorderWithin(all: List<Person>, shownInOrder: List<Long>): List<Person> {
    val shown = shownInOrder.toSet()
    val next = shownInOrder.mapNotNull { id -> all.firstOrNull { it.id == id } }.iterator()
    return all.map { if (it.id in shown && next.hasNext()) next.next() else it }
}

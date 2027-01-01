package com.eminallahverdi.balance.feature.tour

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.eminallahverdi.balance.core.datastore.UserPreferencesRepository
import com.eminallahverdi.balance.core.designsystem.R as DsR
import com.eminallahverdi.balance.core.designsystem.component.PrimaryButton
import com.eminallahverdi.balance.core.designsystem.component.SecondaryButton
import com.eminallahverdi.balance.core.designsystem.component.TourSpotlight
import com.eminallahverdi.balance.core.designsystem.component.titleRes
import com.eminallahverdi.balance.core.designsystem.component.toColor
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.designsystem.theme.TILE_TINT
import com.eminallahverdi.balance.core.designsystem.theme.tileGlyph
import com.eminallahverdi.balance.core.model.Tour
import com.eminallahverdi.balance.core.model.TourProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class TourViewModel @Inject constructor(private val prefs: UserPreferencesRepository) : ViewModel() {
    val progress = prefs.preferences.map { it.tours }.stateIn(viewModelScope, SharingStarted.Eagerly, TourProgress())
    fun finished(tour: Tour) { viewModelScope.launch { prefs.setTourDone(tour) } }
    fun setHiddenFromHome(hidden: Boolean) { viewModelScope.launch { prefs.setToursHiddenFromHome(hidden) } }
}

/**
 * Get to know Cibim, over the whole main screen: the list of tours while [open], each tour's sheet, and Show me's
 * spotlight on the real screen. [onShowMe] takes the app to the screen a tour lights things on, and again when its next
 * thing is on another. [onShown] is for when Show me ends, done or left with Back, from wherever it got to: the list comes
 * back. Finishing a tour's last page, or the last thing Show me lights, marks it done.
 */
@Composable
fun TourHost(
    open: Boolean,
    onClose: () -> Unit,
    onShowMe: (TourPlace) -> Unit,
    onShown: (TourPlace) -> Unit,
    viewModel: TourViewModel = hiltViewModel(),
) {
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    var playing by rememberSaveable { mutableStateOf<String?>(null) }
    // Show me: which tour, and how far through its spots.
    var showing by rememberSaveable { mutableStateOf<String?>(null) }
    var step by rememberSaveable { mutableIntStateOf(0) }

    val tour = playing?.let(Tour::of)
    if (open && tour == null) {
        TourListSheet(
            progress = progress,
            onPlay = { playing = it.key },
            onHiddenFromHome = { hidden -> viewModel.setHiddenFromHome(hidden); if (hidden) onClose() },
            onClose = onClose,
        )
    }
    if (tour != null) {
        TourSheet(
            tour = tour,
            onDone = { viewModel.finished(tour); playing = null },
            onShowMe = { place ->
                playing = null
                onClose()
                onShowMe(place)
                showing = tour.key
                step = 0
            },
            onClose = { playing = null },
        )
    }

    val lit = showing?.let(Tour::of)
    if (lit != null) {
        val steps = lit.spots
        val current = steps.getOrNull(step)
        if (current == null) {
            showing = null
        } else {
            DisposableEffect(current.key) {
                TourSpotlight.lit = current.key
                onDispose { TourSpotlight.lit = null }
            }
            SpotlightOverlay(
                step = current,
                label = stringResource(R.string.tour_step_of, stringResource(lit.titleRes), step + 1, steps.size),
                last = step == steps.lastIndex,
                onNext = {
                    val next = steps.getOrNull(step + 1)
                    if (next == null) {
                        viewModel.finished(lit)
                        showing = null
                        onShown(current.place)
                    } else {
                        if (next.place != current.place) onShowMe(next.place)
                        step++
                    }
                },
                onExit = {
                    showing = null
                    onShown(current.place)
                },
            )
        }
    }
}

/** Every tour, with a tick on those done, and Hide from Home (or Show on Home again, once hidden). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TourListSheet(progress: TourProgress, onPlay: (Tour) -> Unit, onHiddenFromHome: (Boolean) -> Unit, onClose: () -> Unit) {
    val c = BtTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState, containerColor = c.bgSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text(stringResource(DsR.string.ds_tours_title), style = BtTheme.type.titleLarge, color = c.textPrimary)
            Text(stringResource(R.string.tour_list_intro), style = BtTheme.type.body, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
            ProgressSegments(progress)
            Column(Modifier.padding(vertical = 10.dp)) {
                Tour.entries.forEach { tour ->
                    val done = tour in progress.done
                    Row(
                        Modifier.fillMaxWidth().clip(BtShapes.md).clickable(role = Role.Button) { onPlay(tour) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        TourTile(tour)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(tour.titleRes), style = BtTheme.type.bodyStrong, color = c.textPrimary)
                            Text(stringResource(tour.caption), style = BtTheme.type.caption, color = c.textSecondary)
                        }
                        if (done) {
                            Icon(Icons.Rounded.CheckCircle, stringResource(R.string.tour_done_cd), tint = c.moneyIncome, modifier = Modifier.size(24.dp))
                        } else {
                            Icon(Icons.Rounded.PlayCircleOutline, stringResource(R.string.tour_play_cd), tint = c.accentText, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
            // Once every tour is done the card has gone from Home anyway, so there's nothing to hide or bring back.
            if (progress.next != null) {
                val hidden = progress.hiddenFromHome
                Text(
                    stringResource(if (hidden) R.string.tour_show_on_home else R.string.tour_hide_from_home),
                    style = BtTheme.type.bodyStrong,
                    color = c.textSecondary,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(BtShapes.full)
                        .clickable(role = Role.Button) { onHiddenFromHome(!hidden) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            Box(Modifier.height(12.dp))
        }
    }
}

/** One short bar per tour, lime for those done. */
@Composable
internal fun ProgressSegments(progress: TourProgress, modifier: Modifier = Modifier) {
    val c = BtTheme.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Tour.entries.forEach { tour ->
            Box(Modifier.weight(1f).height(5.dp).clip(BtShapes.full).background(if (tour in progress.done) c.accentFill else c.bgSurfaceHigh))
        }
    }
}

@Composable
private fun TourTile(tour: Tour) {
    val (icon, colour) = tour.tile
    val hue = colour.toColor()
    Box(Modifier.size(40.dp).clip(BtShapes.icon).background(hue.copy(alpha = TILE_TINT)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = BtTheme.colors.tileGlyph(hue), modifier = Modifier.size(22.dp))
    }
}

/** A tour: its pages, swiped or stepped through with Next, each playing its scene, and Show me when it has one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TourSheet(tour: Tour, onDone: () -> Unit, onShowMe: (TourPlace) -> Unit, onClose: () -> Unit) {
    val c = BtTheme.colors
    val pages = tour.pages
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val last = pager.currentPage == pages.lastIndex
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState, containerColor = c.bgSurface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
            HorizontalPager(pager, Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) { index ->
                val page = pages[index]
                Column {
                    // Only the page in view plays, so the others aren't drawing in the background.
                    if (index == pager.currentPage) page.scene() else Stage {}
                    Dots(pages.size, pager.currentPage, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 14.dp))
                    Text(stringResource(page.title), style = BtTheme.type.titleMedium, color = c.textPrimary)
                    Text(stringResource(page.body), style = BtTheme.type.body, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp), minLines = 4)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val place = tour.place
                if (place != null) SecondaryButton(stringResource(R.string.tour_show_me), onClick = { onShowMe(place) }, modifier = Modifier.weight(1f))
                PrimaryButton(
                    stringResource(if (last) R.string.tour_done else R.string.tour_next),
                    onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Which page is showing: the current one a lime dash, the others dots. */
@Composable
private fun Dots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val c = BtTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(count) { i ->
            Box(Modifier.height(6.dp).width(if (i == current) 18.dp else 6.dp).clip(CircleShape).background(if (i == current) c.accentFill else c.borderStrong))
        }
    }
}

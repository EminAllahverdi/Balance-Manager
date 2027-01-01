package com.eminallahverdi.balance.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.designsystem.theme.TILE_TINT
import com.eminallahverdi.balance.core.model.Person

/** How big the person on a tile's corner is: enough to tell who at a glance, small enough to leave the text alone. */
private val BADGE = 20.dp

/**
 * A category's tile with who it's for on its corner: their photo, ringed in their colour, or their initial on it. It sits
 * over the tile, never beside the text, so a long name wraps the same with it or without. With [onClick], tapping the tile
 * is for changing who.
 */
@Composable
fun TileWithPerson(person: Person?, onClick: (() -> Unit)? = null, onClickLabel: String? = null, tile: @Composable () -> Unit) {
    val tap = if (onClick != null) Modifier.clip(BtShapes.sm).clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick) else Modifier
    Box(tap) {
        tile()
        if (person != null) {
            PersonAvatar(
                person,
                Modifier.align(Alignment.BottomEnd).offset(5.dp, 5.dp).border(2.dp, BtTheme.colors.bgSurface, CircleShape),
                size = BADGE,
            )
        }
    }
}

/** The tile of a payment the bank took back: an arrow turning round, in the warning colour, where a category's would be. */
@Composable
fun UndoneTile() {
    val warning = BtTheme.colors.statusWarning
    Box(Modifier.size(40.dp).clip(BtShapes.sm).background(warning.copy(alpha = TILE_TINT)), contentAlignment = Alignment.Center) {
        Icon(Icons.AutoMirrored.Rounded.Undo, null, tint = warning, modifier = Modifier.size(22.dp))
    }
}

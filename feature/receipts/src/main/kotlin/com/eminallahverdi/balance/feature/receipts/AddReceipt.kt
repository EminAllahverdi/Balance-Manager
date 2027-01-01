package com.eminallahverdi.balance.feature.receipts

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eminallahverdi.balance.core.designsystem.component.KindCard
import com.eminallahverdi.balance.core.designsystem.component.KindDivider
import com.eminallahverdi.balance.core.designsystem.component.KindRow
import com.eminallahverdi.balance.core.designsystem.component.Overline
import com.eminallahverdi.balance.core.designsystem.component.PrimaryButton
import com.eminallahverdi.balance.core.designsystem.component.toColor
import com.eminallahverdi.balance.core.designsystem.theme.BtShapes
import com.eminallahverdi.balance.core.designsystem.theme.BtTheme
import com.eminallahverdi.balance.core.designsystem.theme.TILE_TINT
import com.eminallahverdi.balance.core.designsystem.theme.tileGlyph

private const val WITH_CODE = 0xFF6FC7D9
private const val WITHOUT_CODE = 0xFFF5B544

/**
 * The ways a receipt gets in. The three that need its code bring every item, so they sit together; reading a photo is apart,
 * in another colour, because it also starts from the gallery and the two would be mixed up.
 */
@Composable
internal fun ReceiptWays(onScan: () -> Unit, onCodePicture: () -> Unit, onTypeId: () -> Unit, onPhoto: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Overline(stringResource(R.string.receipts_every_item))
        KindCard {
            Way(Icons.Rounded.QrCodeScanner, WITH_CODE, R.string.receipts_scan_qr, R.string.receipts_scan_qr_caption, onScan)
            KindDivider()
            Way(Icons.Rounded.Image, WITH_CODE, R.string.receipts_code_picture, R.string.receipts_code_picture_caption, onCodePicture)
            KindDivider()
            Way(Icons.Rounded.Pin, WITH_CODE, R.string.receipts_type_fiscal, R.string.receipts_type_fiscal_caption, onTypeId)
        }
        Overline(stringResource(R.string.receipts_without_code), Modifier.padding(top = 8.dp))
        KindCard {
            Way(Icons.AutoMirrored.Rounded.ReceiptLong, WITHOUT_CODE, R.string.receipts_read_photo, R.string.receipts_read_photo_caption, onPhoto)
        }
    }
}

@Composable
private fun Way(icon: ImageVector, colour: Long, title: Int, caption: Int, onClick: () -> Unit) {
    KindRow(stringResource(title), stringResource(caption), onClick, tile = {
        val hue = colour.toColor()
        Box(Modifier.size(40.dp).clip(BtShapes.icon).background(hue.copy(alpha = TILE_TINT)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = BtTheme.colors.tileGlyph(hue), modifier = Modifier.size(22.dp))
        }
    })
}

/**
 * A picked picture of a receipt's QR code: what was read from it, and what the tax service said. The picture stays in view
 * through every step, and once the code is read nothing asks for it again.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CodePictureSheet(scan: ScanState.CodePicture, vm: GroceriesViewModel, onPickAnother: () -> Unit, onPhoto: () -> Unit, onOpenPage: () -> Unit) {
    val c = BtTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val (title, text) = when (scan.step) {
        CodeStep.LOOKING -> R.string.receipts_code_looking to R.string.receipts_code_looking_text
        CodeStep.ASKING -> R.string.receipts_code_found to R.string.receipts_asking_tax
        CodeStep.READING -> R.string.receipts_code_found to R.string.receipts_reading_receipt
        CodeStep.NO_CODE -> R.string.receipts_code_none to R.string.receipts_code_none_text
        CodeStep.OFFLINE -> R.string.receipts_code_offline to R.string.receipts_code_offline_text
        CodeStep.NOT_YET -> R.string.receipts_code_not_yet to R.string.receipts_code_not_yet_text
        CodeStep.REFUSED -> R.string.receipts_code_refused to R.string.receipts_code_refused_text
    }
    ModalBottomSheet(onDismissRequest = vm::closeScan, sheetState = sheetState, containerColor = c.bgSurface) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CodeThumbnail(scan.picture, scan.step, Modifier.align(Alignment.CenterHorizontally))
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(title), style = BtTheme.type.titleMedium, color = c.textPrimary, textAlign = TextAlign.Center)
                // Two lines' room, so the sheet keeps its height from one step to the next.
                Text(stringResource(text), style = BtTheme.type.body, color = c.textSecondary, textAlign = TextAlign.Center, minLines = 2)
            }
            when (scan.step) {
                CodeStep.LOOKING, CodeStep.ASKING, CodeStep.READING ->
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(BtShapes.full), color = c.accentFill, trackColor = c.bgSurfaceHigh)
                CodeStep.NO_CODE -> {
                    PrimaryButton(stringResource(R.string.receipts_pick_another), onPickAnother)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuietButton(stringResource(R.string.receipts_read_as_photo), { vm.readPhoto(scan.uri) }, Modifier.weight(1f))
                        QuietButton(stringResource(R.string.receipts_type_its_id), vm::typeId, Modifier.weight(1f))
                    }
                }
                CodeStep.OFFLINE -> {
                    PrimaryButton(stringResource(R.string.receipts_try_again), vm::askAgain)
                    QuietButton(stringResource(R.string.receipts_photo_instead), onPhoto)
                }
                CodeStep.NOT_YET -> {
                    PrimaryButton(stringResource(R.string.receipts_photo_instead), onPhoto)
                    QuietButton(stringResource(R.string.receipts_open_its_page), onOpenPage)
                }
                CodeStep.REFUSED -> {
                    PrimaryButton(stringResource(R.string.receipts_open_its_page), onOpenPage)
                    QuietButton(stringResource(R.string.receipts_photo_instead), onPhoto)
                }
            }
        }
    }
}

/** The picture, framed once its code is read: in lime while all is well, in amber when the tax service had no receipt for it. */
@Composable
private fun CodeThumbnail(picture: Bitmap?, step: CodeStep, modifier: Modifier = Modifier) {
    val c = BtTheme.colors
    val frame = when (step) {
        CodeStep.LOOKING, CodeStep.NO_CODE -> null
        CodeStep.ASKING, CodeStep.READING -> c.accentFill
        CodeStep.OFFLINE, CodeStep.NOT_YET, CodeStep.REFUSED -> c.statusWarning
    }
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.size(148.dp).clip(shape).background(c.bgSurfaceHigh)) {
        if (picture != null) Image(picture.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (frame != null) Box(Modifier.fillMaxSize().border(3.dp, frame, shape))
    }
}

/** Another way out, under the sheet's one lime button. */
@Composable
private fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = BtTheme.colors
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(BtShapes.full)
            .background(c.bgSurfaceRaised)
            .border(1.dp, c.borderStrong, BtShapes.full)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BtTheme.type.label, color = c.textPrimary, textAlign = TextAlign.Center)
    }
}

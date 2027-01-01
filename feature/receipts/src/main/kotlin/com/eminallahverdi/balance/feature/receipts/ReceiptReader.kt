package com.eminallahverdi.balance.feature.receipts

import android.graphics.Bitmap
import android.graphics.Rect
import com.eminallahverdi.balance.core.model.TextPiece
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** The width a narrow receipt picture is enlarged to before it's read: e-kassa's is 350 pixels, too small to read well. */
private const val READ_WIDTH = 1050

/** How tall a strip is read at once, and how much strips overlap so a line cut by one is whole in the next. */
private const val STRIP_HEIGHT = 1600
private const val STRIP_OVERLAP = 120

/**
 * The text on a receipt, in pieces with where each sits. e-kassa's picture is narrow and very tall, and text
 * recognition reads small type badly and shrinks a tall picture, so it's enlarged to a readable width and read in
 * strips that overlap a little; a line in an overlap is kept from one strip only.
 */
internal suspend fun readPieces(bitmap: Bitmap): List<TextPiece> = withContext(Dispatchers.Default) {
    val scale = if (bitmap.width < READ_WIDTH) READ_WIDTH.toFloat() / bitmap.width else 1f
    val big = if (scale > 1f) Bitmap.createScaledBitmap(bitmap, READ_WIDTH, (bitmap.height * scale).toInt(), true) else bitmap
    val pieces = mutableListOf<TextPiece>()
    var top = 0
    while (top < big.height) {
        val height = minOf(STRIP_HEIGHT, big.height - top)
        val strip = Bitmap.createBitmap(big, 0, top, big.width, height)
        // Keep a line from the strip it's most inside: the overlap's first half belongs to the strip above.
        val from = if (top == 0) 0 else top + STRIP_OVERLAP / 2
        val until = if (top + height >= big.height) Int.MAX_VALUE else top + height - STRIP_OVERLAP / 2
        recognise(strip).map { it.copy(top = it.top + top, bottom = it.bottom + top) }
            .filter { (it.top + it.bottom) / 2 in from until until }
            .let(pieces::addAll)
        if (strip !== big) strip.recycle()
        if (top + height >= big.height) break
        top += height - STRIP_OVERLAP
    }
    if (big !== bitmap) big.recycle()
    pieces
}

/** A QR code in a picture: what it says, and where it is when the reader knows. */
internal class CodeSeen(val text: String, val box: Rect?)

/** The QR codes on a receipt's photo. Some tills print a second one, like a car park's, so there can be several. */
internal suspend fun codesIn(bitmap: Bitmap): List<CodeSeen> = suspendCancellableCoroutine { done ->
    val reader = BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build())
    reader.process(InputImage.fromBitmap(bitmap, 0))
        .addOnSuccessListener { codes ->
            done.resume(codes.mapNotNull { code -> code.rawValue?.let { CodeSeen(it, code.boundingBox) } })
            reader.close()
        }
        .addOnFailureListener {
            done.resumeWithException(it)
            reader.close()
        }
}

/** Text recognition on the phone, line by line with where each line sits, so columns can be put back into rows. */
private suspend fun recognise(bitmap: Bitmap): List<TextPiece> = suspendCancellableCoroutine { done ->
    val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    reader.process(InputImage.fromBitmap(bitmap, 0))
        .addOnSuccessListener { text ->
            done.resume(text.textBlocks.flatMap { it.lines }.mapNotNull { line -> line.boundingBox?.let { TextPiece(it.left, it.top, it.right, it.bottom, line.text) } })
            reader.close()
        }
        .addOnFailureListener {
            done.resumeWithException(it)
            reader.close()
        }
}

package com.eminallahverdi.balance.feature.receipts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eminallahverdi.balance.core.common.Language
import com.eminallahverdi.balance.core.common.UiText
import com.eminallahverdi.balance.core.common.uiText
import com.eminallahverdi.balance.core.data.CatalogRepository
import com.eminallahverdi.balance.core.data.ReceiptLookup
import com.eminallahverdi.balance.core.data.ReceiptRepository
import com.eminallahverdi.balance.core.data.TransactionRepository
import com.eminallahverdi.balance.core.model.Category
import com.eminallahverdi.balance.core.model.CategoryType
import com.eminallahverdi.balance.core.model.DateRange
import com.eminallahverdi.balance.core.model.GroceryReport
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.ParsedReceipt
import com.eminallahverdi.balance.core.model.Receipt
import com.eminallahverdi.balance.core.model.TextPiece
import com.eminallahverdi.balance.core.model.TransactionKind
import com.eminallahverdi.balance.core.model.caseKey
import com.eminallahverdi.balance.core.model.fiscalIdFrom
import com.eminallahverdi.balance.core.model.groceryReport
import com.eminallahverdi.balance.core.model.parseReceiptText
import com.eminallahverdi.balance.core.model.rowsFrom
import com.eminallahverdi.balance.core.model.sum
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Where adding a receipt stands. Each step says what's happening, and a problem says what to do about it. */
sealed interface ScanState {
    data object Idle : ScanState
    data object Choosing : ScanState
    data object TypingId : ScanState
    data class Working(val message: UiText) : ScanState
    data class Review(val parsed: ParsedReceipt, val store: String, val fiscalId: String?, val picture: Bitmap?) : ScanState
    data class Problem(val message: UiText, val fiscalId: String? = null) : ScanState

    /** Saved. [needsEntry] when no grocery entry has its total yet, so adding one is offered. */
    data class Saved(val receipt: Receipt, val needsEntry: Boolean) : ScanState
}

data class GroceriesUiState(
    val loading: Boolean = true,
    val month: YearMonth = YearMonth.now(),
    val category: Category? = null,
    val scan: ScanState = ScanState.Idle,
    val open: Receipt? = null,
)

/** One page of the report: the month's groceries against the months before, and the receipts saved in it. */
data class GroceriesMonth(val month: YearMonth, val category: Category?, val report: GroceryReport, val receipts: List<Receipt>)

private val GROCERY_NAMES = setOf("groceries", "grocery", "market", "supermarket", "ərzaq", "erzaq", "продукты")

/** The category the user keeps groceries in: by its name, or by the shopping cart the template gives it. */
internal fun groceriesCategory(categories: List<Category>): Category? {
    val top = categories.filter { it.parentId == null && it.type == CategoryType.EXPENSE && !it.isArchived }
    return top.firstOrNull { it.name.trim().caseKey() in GROCERY_NAMES } ?: top.firstOrNull { it.icon == "shopping_cart" }
}

private const val MONTHS_COMPARED = 12L

/** The width a narrow receipt picture is enlarged to before it's read: e-kassa's is 350 pixels, too small to read well. */
private const val READ_WIDTH = 1050

/** How tall a strip is read at once, and how much strips overlap so a line cut by one is whole in the next. */
private const val STRIP_HEIGHT = 1600
private const val STRIP_OVERLAP = 120

@HiltViewModel
class GroceriesViewModel @Inject constructor(
    private val receipts: ReceiptRepository,
    private val transactions: TransactionRepository,
    catalog: CatalogRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.now())
    private val scan = MutableStateFlow<ScanState>(ScanState.Idle)
    private val open = MutableStateFlow<Receipt?>(null)

    private val categories = catalog.categories

    /** The sheets, and which month is on screen: what adding a receipt and its quick add go by. */
    val state: StateFlow<GroceriesUiState> = combine(month, categories, scan, open) { m, all, scanState, opened ->
        GroceriesUiState(loading = false, month = m, category = groceriesCategory(all), scan = scanState, open = opened)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroceriesUiState())

    /** One month's page, as Home has: each page of the swipe has its own, so a swipe shows the next month straight away. */
    fun monthPage(m: YearMonth): Flow<GroceriesMonth> = combine(
        categories,
        transactions.observeDetails(DateRange(m.minusMonths(MONTHS_COMPARED).atDay(1), m.atEndOfMonth())),
        receipts.receipts,
    ) { all, rows, saved ->
        val groceries = groceriesCategory(all)
        // Sub-categories count towards their parent, as they do everywhere else.
        val spent = rows.filter { row ->
            row.transaction.kind == TransactionKind.EXPENSE && groceries != null && (row.category?.id == groceries.id || row.parentCategory?.id == groceries.id)
        }.groupBy { YearMonth.from(it.transaction.date) }.mapValues { (_, list) -> list.map { it.transaction.amount }.sum() }
        GroceriesMonth(m, groceries, groceryReport(m, spent, saved), saved.filter { YearMonth.from(it.date) == m })
    }.flowOn(Dispatchers.Default)

    fun showMonth(next: YearMonth) {
        if (!next.isAfter(YearMonth.now())) month.value = next
    }

    fun startScan() = scan.update { ScanState.Choosing }
    fun typeId() = scan.update { ScanState.TypingId }
    fun closeScan() = scan.update { ScanState.Idle }
    fun openReceipt(receipt: Receipt?) = open.update { receipt }

    /** What the QR code held, or what was typed: the fiscal ID, alone or in the tax service's link. */
    fun lookUp(scannedOrTyped: String) {
        val fiscalId = fiscalIdFrom(scannedOrTyped)
        if (fiscalId == null) {
            scan.value = ScanState.Problem(uiText(R.string.receipts_not_ekassa))
            return
        }
        viewModelScope.launch {
            if (receipts.exists(fiscalId)) {
                scan.value = ScanState.Problem(uiText(R.string.receipts_saved_already))
                return@launch
            }
            scan.value = ScanState.Working(uiText(R.string.receipts_asking_tax))
            scan.value = when (val found = receipts.lookUp(fiscalId)) {
                is ReceiptLookup.Found -> read(BitmapFactory.decodeByteArray(found.image, 0, found.image.size), fiscalId)
                ReceiptLookup.NotFound -> ScanState.Problem(uiText(R.string.receipts_tax_not_found), fiscalId)
                ReceiptLookup.Refused -> ScanState.Problem(uiText(R.string.receipts_tax_refused), fiscalId)
                ReceiptLookup.Offline -> ScanState.Problem(uiText(R.string.receipts_tax_offline), fiscalId)
            }
        }
    }

    /** A photo or screenshot of the receipt, read on the phone. */
    fun readPhoto(uri: Uri) {
        viewModelScope.launch {
            scan.value = ScanState.Working(uiText(R.string.receipts_reading_receipt))
            val bitmap = runCatching { upright(uri) }.getOrNull()
            scan.value = if (bitmap == null) ScanState.Problem(uiText(R.string.receipts_couldnt_open_picture)) else read(bitmap, fiscalId = null)
        }
    }

    /**
     * A camera saves a photo the way the sensor sees it and notes which way up it goes. Text recognition reads the
     * picture as saved, so a receipt held upright arrives sideways and its rows can't be put together, until it's turned.
     */
    private suspend fun upright(uri: Uri): Bitmap? = withContext(Dispatchers.Default) {
        val resolver = context.contentResolver
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
        val turn = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrNull() ?: 0f
        if (turn == 0f) return@withContext bitmap
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(turn) }, true).also { if (it !== bitmap) bitmap.recycle() }
    }

    private suspend fun read(bitmap: Bitmap?, fiscalId: String?): ScanState {
        if (bitmap == null) return ScanState.Problem(uiText(R.string.receipts_picture_not_opened), fiscalId)
        scan.value = ScanState.Working(uiText(R.string.receipts_reading_receipt))
        val pieces = runCatching { readPieces(bitmap) }.getOrElse { return ScanState.Problem(uiText(R.string.receipts_couldnt_read_phone), fiscalId) }
        val rows = rowsFrom(pieces)
        val parsed = parseReceiptText(rows)
        if (parsed.items.isEmpty()) return ScanState.Problem(uiText(R.string.receipts_no_items_read), fiscalId ?: parsed.fiscalId)
        return ScanState.Review(parsed, parsed.store.orEmpty(), fiscalId ?: parsed.fiscalId, bitmap)
    }

    /** Text recognition on the phone, line by line with where each line sits, so columns can be put back into rows. */
    /**
     * The text on a receipt, in pieces with where each sits. e-kassa's picture is narrow and very tall, and text
     * recognition reads small type badly and shrinks a tall picture, so it's enlarged to a readable width and read in
     * strips that overlap a little; a line in an overlap is kept from one strip only.
     */
    private suspend fun readPieces(bitmap: Bitmap): List<TextPiece> = withContext(Dispatchers.Default) {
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

    fun renameStore(name: String) = scan.update { (it as? ScanState.Review)?.copy(store = name) ?: it }

    fun removeItem(index: Int) = scan.update { s ->
        (s as? ScanState.Review)?.let { review -> review.copy(parsed = review.parsed.copy(items = review.parsed.items.filterIndexed { i, _ -> i != index })) } ?: s
    }

    fun save() {
        val review = scan.value as? ScanState.Review ?: return
        val parsed = review.parsed
        val receipt = Receipt(
            id = 0,
            store = review.store.trim().ifEmpty { Language.wrap(context).getString(R.string.receipts_shop) },
            date = parsed.date ?: LocalDate.now(),
            total = parsed.total ?: parsed.items.map { it.total }.sum(),
            fiscalId = review.fiscalId,
            items = parsed.items,
        )
        viewModelScope.launch {
            val id = receipts.save(receipt)
            scan.value = ScanState.Saved(receipt.copy(id = id), needsEntry = !hasEntryFor(receipt))
        }
    }

    /** An expense for the receipt's total within a day of it, in any category: then it's been logged already. */
    private suspend fun hasEntryFor(receipt: Receipt): Boolean =
        transactions.observeDetails(DateRange(receipt.date.minusDays(1), receipt.date.plusDays(1))).first()
            .any { it.transaction.kind == TransactionKind.EXPENSE && it.transaction.amount == receipt.total }

    fun delete(receipt: Receipt) {
        open.value = null
        viewModelScope.launch { receipts.delete(receipt.id) }
    }

    /** The receipt's total as it would go into quick add. */
    fun entryFor(receipt: Receipt): ReceiptEntry = ReceiptEntry(receipt.total, receipt.store, receipt.date, state.value.category?.id)
}

/** What quick add opens with for a receipt: nothing is saved until the user presses Save there. */
data class ReceiptEntry(val total: Money, val store: String, val date: LocalDate, val categoryId: Long?)

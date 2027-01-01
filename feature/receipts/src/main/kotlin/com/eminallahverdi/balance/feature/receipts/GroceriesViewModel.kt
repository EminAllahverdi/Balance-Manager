package com.eminallahverdi.balance.feature.receipts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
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
import com.eminallahverdi.balance.core.model.TransactionKind
import com.eminallahverdi.balance.core.model.caseKey
import com.eminallahverdi.balance.core.model.fiscalIdFrom
import com.eminallahverdi.balance.core.model.fiscalIdInLink
import com.eminallahverdi.balance.core.model.groceryReport
import com.eminallahverdi.balance.core.model.parseReceiptText
import com.eminallahverdi.balance.core.model.rowsFrom
import com.eminallahverdi.balance.core.model.sum
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
import kotlinx.coroutines.withContext

/** Where adding a receipt stands. Each step says what's happening, and a problem says what to do about it. */
sealed interface ScanState {
    data object Idle : ScanState
    data object Choosing : ScanState
    data object TypingId : ScanState
    data class Working(val message: UiText) : ScanState
    data class Review(val parsed: ParsedReceipt, val store: String, val fiscalId: String?, val picture: Bitmap?) : ScanState
    data class Problem(val message: UiText, val fiscalId: String? = null) : ScanState

    /**
     * A picture of a receipt's QR code, picked from the gallery. [picture] is what the sheet shows: the code alone once it's
     * found, and the whole picture until then. [fiscalId] is what the code said, kept so trying again picks nothing twice.
     */
    data class CodePicture(val uri: Uri, val step: CodeStep, val picture: Bitmap? = null, val fiscalId: String? = null) : ScanState

    /** Saved. [needsEntry] when no grocery entry has its total yet, so adding one is offered. */
    data class Saved(val receipt: Receipt, val needsEntry: Boolean) : ScanState
}

/** How far a picture of a QR code has got, or why it got no further. */
enum class CodeStep {
    LOOKING, ASKING, READING, NO_CODE, OFFLINE, NOT_YET, REFUSED
}

/** Where the tax service's answer leaves a code that was read: with a receipt to read, or why there isn't one. */
internal fun ReceiptLookup.codeStep(): CodeStep = when (this) {
    is ReceiptLookup.Found -> CodeStep.READING
    ReceiptLookup.NotFound -> CodeStep.NOT_YET
    ReceiptLookup.Refused -> CodeStep.REFUSED
    ReceiptLookup.Offline -> CodeStep.OFFLINE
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

/** How much wider than the code its picture on the sheet is. */
private const val CODE_MARGIN = 1.3f

/** Some phones take photos of 50 to 200 million pixels, which need more memory than an app gets. This many read just as well. */
private const val MOST_PIXELS = 24_000_000L

/** What a picture of this size is divided by, each way, as it's opened. Android only takes powers of two. */
internal fun shrinkBy(width: Int, height: Int): Int = generateSequence(1) { it * 2 }.first { (width.toLong() / it) * (height / it) <= MOST_PIXELS }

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

    /** Reading a picture of a code and asking about it, which closing its sheet stops. */
    private var codeJob: Job? = null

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
    fun closeScan() {
        codeJob?.cancel()
        scan.value = ScanState.Idle
    }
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
                is ReceiptLookup.Found -> {
                    scan.value = ScanState.Working(uiText(R.string.receipts_reading_receipt))
                    read(found.picture(), fiscalId)
                }
                ReceiptLookup.NotFound -> ScanState.Problem(uiText(R.string.receipts_tax_not_found), fiscalId)
                ReceiptLookup.Refused -> ScanState.Problem(uiText(R.string.receipts_tax_refused), fiscalId)
                ReceiptLookup.Offline -> ScanState.Problem(uiText(R.string.receipts_tax_offline), fiscalId)
            }
        }
    }

    /** A photo or screenshot with the receipt's QR code in it. Only the code is read, and the tax service has the items. */
    fun readCode(uri: Uri) {
        codeJob?.cancel()
        codeJob = viewModelScope.launch {
            show(ScanState.CodePicture(uri, CodeStep.LOOKING))
            val bitmap = runCatching { upright(uri) }.getOrNull() ?: return@launch show(ScanState.Problem(uiText(R.string.receipts_couldnt_open_picture)))
            show(ScanState.CodePicture(uri, CodeStep.LOOKING, bitmap))
            val (code, fiscalId) = ekassaCode(bitmap) ?: return@launch show(ScanState.CodePicture(uri, CodeStep.NO_CODE, bitmap))
            if (receipts.exists(fiscalId)) return@launch show(ScanState.Problem(uiText(R.string.receipts_saved_already)))
            ask(ScanState.CodePicture(uri, CodeStep.ASKING, aroundCode(bitmap, code.box), fiscalId))
        }
    }

    /** The code was read already, so only the tax service is asked again. */
    fun askAgain() {
        val from = scan.value as? ScanState.CodePicture ?: return
        codeJob?.cancel()
        codeJob = viewModelScope.launch { ask(from) }
    }

    private suspend fun ask(from: ScanState.CodePicture) {
        val fiscalId = from.fiscalId ?: return
        show(from.copy(step = CodeStep.ASKING))
        val answer = receipts.lookUp(fiscalId)
        show(from.copy(step = answer.codeStep()))
        if (answer is ReceiptLookup.Found) show(read(answer.picture(), fiscalId))
    }

    /** Only while the sheet is open: what finishes after it's closed has nowhere to show, and mustn't bring it back. */
    private suspend fun show(next: ScanState) {
        currentCoroutineContext().ensureActive()
        scan.value = next
    }

    /** The first e-kassa code in the picture and its fiscal ID. Any other code on the receipt is passed over. */
    private suspend fun ekassaCode(bitmap: Bitmap): Pair<CodeSeen, String>? =
        runCatching { codesIn(bitmap) }.getOrDefault(emptyList()).firstNotNullOfOrNull { code -> fiscalIdInLink(code.text)?.let { code to it } }

    /** The code with a little of the paper round it, so the sheet shows what was read even from a long receipt. */
    private fun aroundCode(bitmap: Bitmap, box: Rect?): Bitmap {
        if (box == null) return bitmap
        val side = (maxOf(box.width(), box.height()) * CODE_MARGIN).toInt().coerceAtMost(minOf(bitmap.width, bitmap.height))
        if (side <= 0) return bitmap
        val left = (box.centerX() - side / 2).coerceIn(0, bitmap.width - side)
        val top = (box.centerY() - side / 2).coerceIn(0, bitmap.height - side)
        return runCatching { Bitmap.createBitmap(bitmap, left, top, side, side) }.getOrDefault(bitmap)
    }

    /**
     * A photo or screenshot of the receipt. When its QR code can be made out, the tax service is asked first: a long receipt
     * rarely fits in one photo, and its answer has every item. Without one, or without an answer, the photo itself is read.
     */
    fun readPhoto(uri: Uri) {
        viewModelScope.launch {
            scan.value = ScanState.Working(uiText(R.string.receipts_reading_receipt))
            val bitmap = runCatching { upright(uri) }.getOrNull()
            if (bitmap == null) {
                scan.value = ScanState.Problem(uiText(R.string.receipts_couldnt_open_picture))
                return@launch
            }
            val fiscalId = ekassaCode(bitmap)?.second
            if (fiscalId != null && receipts.exists(fiscalId)) {
                scan.value = ScanState.Problem(uiText(R.string.receipts_saved_already))
                return@launch
            }
            val official = fiscalId?.let {
                scan.value = ScanState.Working(uiText(R.string.receipts_asking_tax))
                (receipts.lookUp(it) as? ReceiptLookup.Found)?.picture()
            }
            scan.value = ScanState.Working(uiText(R.string.receipts_reading_receipt))
            scan.value = read(official ?: bitmap, fiscalId)
        }
    }

    private fun ReceiptLookup.Found.picture(): Bitmap? = BitmapFactory.decodeByteArray(image, 0, image.size)

    /**
     * A camera saves a photo the way the sensor sees it and notes which way up it goes. Text recognition reads the
     * picture as saved, so a receipt held upright arrives sideways and its rows can't be put together, until it's turned.
     */
    private suspend fun upright(uri: Uri): Bitmap? = withContext(Dispatchers.Default) {
        val resolver = context.contentResolver
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
        val options = BitmapFactory.Options().apply { inSampleSize = shrinkBy(size.outWidth, size.outHeight) }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return@withContext null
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
        val pieces = runCatching { readPieces(bitmap) }.getOrElse { return ScanState.Problem(uiText(R.string.receipts_couldnt_read_phone), fiscalId) }
        val rows = rowsFrom(pieces)
        val parsed = parseReceiptText(rows)
        if (parsed.items.isEmpty()) return ScanState.Problem(uiText(R.string.receipts_no_items_read), fiscalId ?: parsed.fiscalId)
        return ScanState.Review(parsed, parsed.store.orEmpty(), fiscalId ?: parsed.fiscalId, bitmap)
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

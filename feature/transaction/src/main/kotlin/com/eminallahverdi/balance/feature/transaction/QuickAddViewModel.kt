package com.eminallahverdi.balance.feature.transaction

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eminallahverdi.balance.core.common.joinNames
import com.eminallahverdi.balance.core.data.BankAlertRepository
import com.eminallahverdi.balance.core.data.CatalogRepository
import com.eminallahverdi.balance.core.data.DebtPayment
import com.eminallahverdi.balance.core.data.DebtRepository
import com.eminallahverdi.balance.core.data.DeletedEntry
import com.eminallahverdi.balance.core.data.PendingItem
import com.eminallahverdi.balance.core.data.RecurringRepository
import com.eminallahverdi.balance.core.data.Suggestion
import com.eminallahverdi.balance.core.data.TransactionRepository
import com.eminallahverdi.balance.core.datastore.UserPreferencesRepository
import com.eminallahverdi.balance.core.model.Account
import com.eminallahverdi.balance.core.model.AppEnvironment
import com.eminallahverdi.balance.core.model.Category
import com.eminallahverdi.balance.core.model.CategoryType
import com.eminallahverdi.balance.core.model.Debt
import com.eminallahverdi.balance.core.model.DebtBalance
import com.eminallahverdi.balance.core.model.DebtDirection
import com.eminallahverdi.balance.core.model.DebtType
import com.eminallahverdi.balance.core.model.Merchant
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.OwedTo
import com.eminallahverdi.balance.core.model.PendingEntry
import com.eminallahverdi.balance.core.model.PendingStatus
import com.eminallahverdi.balance.core.model.Person
import com.eminallahverdi.balance.core.model.RecurringPayment
import com.eminallahverdi.balance.core.model.SpokenEntry
import com.eminallahverdi.balance.core.model.SpokenLanguage
import com.eminallahverdi.balance.core.model.SpokenNames
import com.eminallahverdi.balance.core.model.Transaction
import com.eminallahverdi.balance.core.model.TransactionKind
import com.eminallahverdi.balance.core.model.caseKey
import com.eminallahverdi.balance.core.model.evenShare
import com.eminallahverdi.balance.core.model.isPaidEarlyBy
import com.eminallahverdi.balance.core.model.monthlyFor
import com.eminallahverdi.balance.core.model.namesIn
import com.eminallahverdi.balance.core.model.owedByPerson
import com.eminallahverdi.balance.core.model.parseBestSpokenEntry
import com.eminallahverdi.balance.core.model.payBack
import com.eminallahverdi.balance.core.model.withNames
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal const val FREQUENT_MERCHANTS = 3
private const val MERCHANT_CHIPS = 4
private const val MERCHANT_MATCHES = 3

/**
 * Category first: [CATEGORY] is the grid, [ENTRY] the one page with the amount and every detail. [DEBT] is the Debt tab's
 * own first page: the four new kinds, and who's to be paid back.
 */
enum class QuickAddStep { CATEGORY, ENTRY, DEBT }

/** What the phone's keyboard is open for, in place of the number pad. */
enum class QuickAddText { MERCHANT, NOTE, NAME, SUB_CATEGORY }

/** A sub-category named while adding an entry, under [parentId]. It's made only when the entry is saved. */
data class NewSubCategory(val parentId: Long, val name: String)

/**
 * What the Debt tab is making. [who] is one name, or several for a bill ("Sam, Alex and Kamal"), and [nameTyped] the next
 * one while it's being typed. [parts]: money lent or borrowed comes back in this many monthly payments. [splitEvenly]: the
 * user's own part of a bill is an even one, which follows the amount and who's in; otherwise it's left for later. [owed]
 * is who's being paid back, or paying back.
 */
data class QuickDebt(val type: DebtType, val who: String = "", val parts: Int? = null, val splitEvenly: Boolean = type == DebtType.PAID_FOR_OTHERS, val owed: OwedTo? = null, val nameTyped: String = "") {
    val names: List<String> get() = namesIn(who)

    /** The user's part of a bill of [total]: nothing until there's an amount and someone to split it with. */
    fun shareOf(total: Money?): Money = if (splitEvenly && total != null && names.isNotEmpty()) evenShare(total, names.size) else Money.ZERO

    /** A bill's names come one at a time, and [known] ones keep their spelling. */
    fun plus(added: List<String>, known: List<String>): QuickDebt = copy(who = joinNames(withNames(names, added, known)))
}

/**
 * What the user can type or pick on an entry, to tell whether closing it would lose anything. The category isn't here: on
 * its own it's one tap to pick again, except on an entry being changed, where a new [categoryId] is a change like any other.
 */
data class QuickAddTyped(
    val amountText: String = "",
    val merchant: String = "",
    val note: String = "",
    val who: String = "",
    val nameTyped: String = "",
    val newSub: String = "",
    val parts: Int? = null,
    val splitEvenly: Boolean = true,
    val subCategoryId: Long? = null,
    val personId: Long? = null,
    val accountId: Long? = null,
    val toAccountId: Long? = null,
    val date: LocalDate? = null,
    val categoryId: Long? = null,
) {
    /** This as the point to compare with, after the app itself turned [before] into [after]: only what it touched moves. */
    internal fun movedBy(before: QuickAddTyped, after: QuickAddTyped): QuickAddTyped {
        fun <T> moved(of: (QuickAddTyped) -> T): T = if (of(before) != of(after)) of(after) else of(this)
        return QuickAddTyped(
            amountText = moved { it.amountText },
            merchant = moved { it.merchant },
            note = moved { it.note },
            who = moved { it.who },
            nameTyped = moved { it.nameTyped },
            newSub = moved { it.newSub },
            parts = moved { it.parts },
            splitEvenly = moved { it.splitEvenly },
            subCategoryId = moved { it.subCategoryId },
            personId = moved { it.personId },
            accountId = moved { it.accountId },
            toAccountId = moved { it.toAccountId },
            date = moved { it.date },
            categoryId = moved { it.categoryId },
        )
    }
}

/** A shop used often, and the category it was last filed under. */
data class FrequentMerchant(val merchant: Merchant, val category: Category)

data class QuickAddUiState(
    val loading: Boolean = true,
    val step: QuickAddStep = QuickAddStep.CATEGORY,
    val kind: TransactionKind = TransactionKind.EXPENSE,
    val amountText: String = "",
    val accounts: List<Account> = emptyList(),
    val accountId: Long? = null,
    val toAccountId: Long? = null,
    val categories: List<Category> = emptyList(),
    val allCategories: List<Category> = emptyList(),
    val categoryId: Long? = null,
    val subCategoryId: Long? = null,
    val merchant: String = "",
    val recentMerchants: List<String> = emptyList(),
    val merchants: List<Merchant> = emptyList(),
    val typing: QuickAddText? = null,
    /** Set when the category was picked on the grid, so Back returns to it. */
    val pickedFromGrid: Boolean = false,
    val people: List<Person> = emptyList(),
    val personId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
    /** The saved transaction being changed, or null when adding a new one. */
    val editing: Transaction? = null,
    /** The reminder this entry was filled in from. Saving it moves that reminder to its next date. */
    val payment: RecurringPayment? = null,
    /** Set when this is a bank notification being edited. It keeps the bank's merchant and account when the category changes. */
    val pending: PendingEntry? = null,
    /** What the bank payment was guessed as, which comes back when its own tab is picked again, and a bill starts from. */
    val pendingCategoryId: Long? = null,
    val pendingSubCategoryId: Long? = null,
    /** Set when the bank payment was opened from the list in +, which stays open after it for the rest. */
    val openedFromList: Boolean = false,
    /** What a spoken sentence named, kept so picking a category afterwards doesn't overwrite it. */
    val spoken: SpokenEntry? = null,
    /** The sentence as it was heard, shown so the user can see what was understood. */
    val heard: String? = null,
    /** Every guess the recogniser made, the one used among them. Dev builds copy them on a long press, to see what it misread. */
    val heardGuesses: List<String> = emptyList(),
    /** Whether this is the Dev build, where the guesses can be copied. */
    val isDev: Boolean = false,
    /** On the Debt tab: what it's making, once one of its kinds is picked. */
    val debt: QuickDebt? = null,
    /** Bank loans still running, offered by name when their category is picked. */
    val loans: List<RecurringPayment> = emptyList(),
    /** Every debt and what's left of it, for the people to pay back and the names to pick from. */
    val debts: List<DebtBalance> = emptyList(),
    /** Ready-made entries from bank notifications, still waiting on To confirm, with what each would be saved as. */
    val waiting: List<PendingItem> = emptyList(),
    /** An entry just deleted because the bank cancelled its payment, named with Undo for a few seconds. */
    val deleted: DeletedEntry? = null,
    /** A bank entry just swiped away, with Undo beside its name for a few seconds. */
    val skipped: PendingItem? = null,
    /** A bank entry just added from the list while others still wait, named for a few seconds; the sheet stays open for them. */
    val added: PendingItem? = null,
    /** The eye on Home hides what came in and what moved here too, as it does on To confirm. Spending always shows. */
    val hideAmounts: Boolean = false,
    val saved: Boolean = false,
    /** What the entry held when it opened, with whatever the app has filled in since: anything beyond it is the user's own. */
    val typedAtStart: QuickAddTyped? = null,
    /** A new sub-category picked for this entry, made when it's saved. */
    val newSub: NewSubCategory? = null,
    /** What's in the text bar while a new sub-category is being named. */
    val subTyped: String = "",
) {
    val typed: QuickAddTyped
        get() = QuickAddTyped(
            amountText = amountText,
            merchant = merchant,
            note = note,
            who = debt?.who.orEmpty(),
            nameTyped = debt?.nameTyped.orEmpty(),
            newSub = newSubName ?: subTyped.trim(),
            parts = debt?.parts,
            splitEvenly = debt?.splitEvenly ?: true,
            subCategoryId = subCategoryId,
            personId = personId,
            accountId = accountId,
            toAccountId = toAccountId,
            date = date,
            categoryId = categoryId.takeIf { editing != null },
        )

    /** The new sub-category's name, while the category it was named under is still the one picked. */
    val newSubName: String? get() = newSub?.takeIf { it.parentId == categoryId }?.name

    /** Any picked category offers its sub-categories, and a + to add one, even when it has none yet. */
    val offersSubCategories: Boolean get() = category != null

    /** Sub-categories already there that hold what's typed, so the same one isn't added twice. */
    val subMatches: List<Category>
        get() = subTyped.trim().caseKey().let { typed -> if (typed.isEmpty()) emptyList() else subCategories.filter { typed in it.name.caseKey() } }

    /** What's typed isn't a sub-category of this one yet. */
    val isNewSub: Boolean get() = subTyped.isNotBlank() && subCategories.none { it.name.trim().caseKey() == subTyped.trim().caseKey() }

    /**
     * The user typed or picked something and hasn't saved it, so swiping the sheet away, tapping outside it or Back asks
     * before losing it. What the app filled in by itself, like a category's usual shop, is nothing to lose.
     */
    val hasUnsaved: Boolean get() = !loading && !saved && typedAtStart != null && typed != typedAtStart

    /**
     * What the bank sent, offered on a new entry's grid: the payment just made is usually there already, so it's checked
     * and added rather than typed again. Expense, which + opens on, has all of it, cash withdrawals and money received too,
     * so it's as many as the widget's badge says. A withdrawal has nowhere else: Transfer has no grid to list it above.
     */
    val waitingHere: List<PendingItem>
        get() = when {
            editing != null || pending != null || payment != null || spoken != null -> emptyList()
            kind == TransactionKind.EXPENSE -> waiting
            // A payment cancelled after it was added is about spending, even when the bank sends its money back as income.
            else -> waiting.filter { it.entry.kind == kind && !it.entry.isCancellation }
        }
    val amount: Money? get() = Money.parse(amountText)?.takeIf { it.minor > 0 }

    /**
     * A page with the kind tabs: a new entry's grid, the Debt tab's first page, or a transfer, which skips the grid. A bank
     * payment has them on every page, because the bank can't tell a bill split with friends, or a loan, from spending.
     */
    val showsKinds: Boolean
        get() = editing == null && payment == null &&
            (pending != null || step == QuickAddStep.CATEGORY || step == QuickAddStep.DEBT || kind == TransactionKind.TRANSFER)

    val isDebt: Boolean get() = kind == TransactionKind.DEBT

    /**
     * Loans filed under the category picked, or one of its sub-categories: offered by name where the shops are, so a
     * payment says which loan it pays. Any category can hold loans; none has to be set up for it.
     */
    val loansHere: List<RecurringPayment>
        get() {
            val top = categoryId ?: return emptyList()
            if (kind != TransactionKind.EXPENSE) return emptyList()
            return loans.filter { loan -> loan.categoryId == top || allCategories.any { it.id == loan.categoryId && it.parentId == top } }
        }

    /** The loan this payment names, once one is picked. */
    val pickedLoan: RecurringPayment? get() = loansHere.firstOrNull { it.name.trim().equals(merchant.trim(), ignoreCase = true) }

    /** Which way a bank payment's money went, or null for anything typed in. */
    val bankFlow: BankFlow? get() = pending?.flow

    /** The new debts the Debt tab can start, which for a bank payment are those that move money its way. */
    val newDebts: Set<DebtType> get() = newDebtsFor(bankFlow)

    /** Everyone owed or owing, one line each, for Paid back. For a bank payment, only those it can settle, named ones first. */
    val owedLines: List<OwedTo> get() = debts.owedByPerson().forBank(pending)

    /** Names already used, one person each even from a shared bill, so someone is picked again without retyping. */
    val knownNames: List<String> get() = debts.flatMap { namesIn(it.debt.counterparty) }.distinctBy { it.caseKey() }

    /** What a debt can be saved with: who, how much, and what it needs besides, or not more than is owed when paying back. */
    private val canSaveDebt: Boolean
        get() {
            val d = debt ?: return false
            val total = amount ?: return false
            return when (d.type) {
                DebtType.LENT, DebtType.BORROWED -> d.who.isNotBlank() && accountId != null
                DebtType.PAID_FOR_ME -> d.who.isNotBlank() && categoryId != null
                DebtType.PAID_FOR_OTHERS -> d.who.isNotBlank() && categoryId != null && accountId != null && d.shareOf(total) < total
                DebtType.PAID_BACK -> d.owed != null && accountId != null && total <= d.owed.left
            }
        }

    val category: Category? get() = allCategories.firstOrNull { it.id == categoryId }
    val subCategories: List<Category> get() = allCategories.filter { it.parentId == categoryId && !it.isArchived }
    val subCategory: Category? get() = allCategories.firstOrNull { it.id == subCategoryId }
    val person: Person? get() = people.firstOrNull { it.id == personId }
    val account: Account? get() = accounts.firstOrNull { it.id == accountId }
    val canSave: Boolean get() = if (isDebt) canSaveDebt else amount != null && accountId != null && when (kind) {
        TransactionKind.TRANSFER -> toAccountId != null && toAccountId != accountId
        else -> categoryId != null
    }
    val frequent: List<FrequentMerchant>
        get() = if (kind == TransactionKind.TRANSFER) emptyList() else frequentMerchants(merchants, allCategories, categoryType(kind))

    /** The category's usual merchants, with a typed one in front until it becomes one of them. */
    val merchantChips: List<String>
        get() {
            val typed = merchant.trim()
            val isUsual = typed.isEmpty() || recentMerchants.any { it.equals(typed, ignoreCase = true) }
            return (if (isUsual) recentMerchants else listOf(typed) + recentMerchants).take(MERCHANT_CHIPS)
        }
    val merchantMatches: List<String> get() = merchantMatches(merchants, merchant)
    val isNewMerchant: Boolean get() = merchant.isNotBlank() && merchants.none { it.name.equals(merchant.trim(), ignoreCase = true) }
}

@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val catalog: CatalogRepository,
    private val transactions: TransactionRepository,
    private val recurring: RecurringRepository,
    private val bankAlerts: BankAlertRepository,
    private val prefs: UserPreferencesRepository,
    private val debtRepository: DebtRepository,
    environment: AppEnvironment,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val _state = MutableStateFlow(QuickAddUiState(isDev = environment == AppEnvironment.DEV))
    val state: StateFlow<QuickAddUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { debtRepository.debts.collect { all -> _state.update { it.copy(debts = all) } } }
        viewModelScope.launch { prefs.preferences.collect { p -> _state.update { it.copy(hideAmounts = p.hideAmountsInApp) } } }
        viewModelScope.launch { recurring.payments.collect { all -> _state.update { it.copy(loans = all.filter { p -> p.loan != null && !p.isFinished }) } } }
        viewModelScope.launch {
            bankAlerts.items(Instant.now()).collect { items -> _state.update { it.copy(waiting = items.filter { item -> item.entry.status == PendingStatus.WAITING }) } }
        }
        val requestedKind = savedState.get<String>(ARG_KIND)?.let { runCatching { TransactionKind.valueOf(it) }.getOrNull() } ?: TransactionKind.EXPENSE
        val editingId = savedState.get<Long>(ARG_TRANSACTION)
        val requestedCategory = savedState.get<Long>(ARG_CATEGORY)
        val paymentId = savedState.get<Long>(ARG_PAYMENT)
        val pendingId = savedState.get<Long>(ARG_PENDING)
        val pendingAsDebt = savedState.get<Boolean>(ARG_PENDING_AS_DEBT) == true
        val spokenText = savedState.get<String>(ARG_SPOKEN)?.takeIf { it.isNotBlank() }
        val spokenLanguage = savedState.get<String>(ARG_SPOKEN_LANGUAGE).let { tag -> SpokenLanguage.entries.firstOrNull { it.tag == tag } } ?: SpokenLanguage.ENGLISH
        val receiptTotal = savedState.get<Long>(ARG_RECEIPT_TOTAL)
        viewModelScope.launch {
            val editing = editingId?.let { transactions.get(it) }
            if (editing != null) loadForEditing(editing)
            paymentId?.let { recurring.get(it) }?.let { loadFromPayment(it) }
            val pending = pendingId?.let { bankAlerts.entry(it) }
            pending?.let { loadFromPending(it) }
            // To confirm's Debt: the Debt tab's first page, with the bank's amount, account and day kept for whichever kind.
            val asDebt = pending != null && pendingAsDebt
            if (asDebt) _state.update { it.copy(categoryId = null, subCategoryId = null) }
            val spoken = spokenText?.let { loadFromSpeech(it, spokenLanguage) }
            if (receiptTotal != null) loadFromReceipt(Money(receiptTotal), savedState.get<String>(ARG_RECEIPT_STORE).orEmpty(), savedState.get<Long>(ARG_RECEIPT_DATE), savedState.get<Long>(ARG_RECEIPT_CATEGORY))
            val startKind = editing?.kind ?: (if (asDebt) TransactionKind.DEBT else pending?.kind) ?: spoken?.kind ?: requestedKind
            val defaultAccount = prefs.current().defaultExpenseAccountId
            combine(catalog.accounts, catalog.categories, catalog.people, catalog.merchants) { a, c, p, m -> Catalog(a, c, p, m) }
                .collect { (accounts, categories, people, merchants) ->
                    val active = accounts.filterNot { it.isArchived }
                    val firstLoad = _state.value.loading
                    val requested = topLevel(categories, startKind).firstOrNull { it.id == requestedCategory }.takeIf { firstLoad }
                    _state.update { s ->
                        val accountId = s.accountId ?: active.firstOrNull { it.id == defaultAccount }?.id ?: active.firstOrNull()?.id
                        val filled = s.copy(
                            loading = false,
                            step = if (s.loading) s.debt?.let { debtStep(it, s.categoryId) } ?: startStep(startKind, s.categoryId ?: requested?.id) else s.step,
                            kind = if (s.loading) startKind else s.kind,
                            accounts = pickableAccounts(accounts, s.editing),
                            accountId = accountId,
                            toAccountId = s.toAccountId ?: active.firstOrNull { it.id != accountId }?.id,
                            allCategories = categories,
                            categories = topLevel(categories, if (s.loading) startKind else s.kind),
                            merchants = merchants,
                            people = people.filterNot { it.isArchived },
                            personId = s.personId ?: people.firstOrNull()?.id,
                        )
                        s.byApp { filled }
                    }
                    if (firstLoad) {
                        _state.update { it.copy(typedAtStart = it.typed) }
                        if (requested != null) pick(requested, fromGrid = false) else _state.value.category?.let { loadUsualMerchants(it) }
                    }
                }
        }
    }

    private data class Catalog(val accounts: List<Account>, val categories: List<Category>, val people: List<Person>, val merchants: List<Merchant>)

    /** An entry that arrives filled in keeps its details, and only needs its category's merchants for the chips. */
    private suspend fun loadUsualMerchants(category: Category) {
        val usual = transactions.suggestFor(category, subCategoriesOf(category)).recentMerchants
        _state.update { it.copy(recentMerchants = usual) }
    }

    private fun subCategoriesOf(category: Category) = _state.value.allCategories.filter { it.parentId == category.id && !it.isArchived }

    private suspend fun loadForEditing(t: Transaction) {
        val category = catalog.categories.first().firstOrNull { it.id == t.categoryId }
        val merchant = catalog.merchants.first().firstOrNull { it.id == t.merchantId }
        _state.update {
            it.copy(
                editing = t,
                amountText = t.amount.toInputText(),
                accountId = t.accountId,
                toAccountId = t.toAccountId,
                categoryId = category?.parentId ?: category?.id,
                subCategoryId = category?.id?.takeIf { category.parentId != null },
                merchant = merchant?.name.orEmpty(),
                personId = t.personId,
                date = t.date,
                note = t.note,
            )
        }
    }

    /** A ready-made entry from a reminder. Nothing is saved until the user presses Save. */
    private suspend fun loadFromPayment(payment: RecurringPayment) {
        val category = catalog.categories.first().firstOrNull { it.id == payment.categoryId }
        _state.update {
            it.copy(
                payment = payment,
                amountText = payment.amountDue.toInputText(),
                accountId = payment.accountId,
                categoryId = category?.parentId ?: category?.id,
                subCategoryId = category?.id?.takeIf { category.parentId != null },
                merchant = payment.name,
                personId = payment.personId,
                date = payment.nextDate,
            )
        }
    }

    /** A ready-made entry from a bank notification. Nothing is saved until the user presses Save. */
    private suspend fun loadFromPending(entry: PendingEntry) {
        val guess = bankAlerts.guess(entry)
        val category = catalog.categories.first().firstOrNull { it.id == guess.categoryId }
        _state.update {
            it.copy(
                pending = entry,
                amountText = entry.amount.toInputText(),
                accountId = guess.accountId,
                toAccountId = guess.toAccountId,
                categoryId = category?.parentId ?: category?.id,
                subCategoryId = category?.id?.takeIf { category.parentId != null },
                pendingCategoryId = category?.parentId ?: category?.id,
                pendingSubCategoryId = category?.id?.takeIf { category.parentId != null },
                merchant = guess.merchantName,
                personId = guess.personId,
                date = entry.postedAt.atZone(ZoneId.systemDefault()).toLocalDate(),
            )
        }
    }

    /**
     * A sentence the user said, as the recogniser's guesses, one a line, surest first. The one that names the most is used:
     * what it named is filled in, the rest as usual, and nothing is saved until they press Save.
     */
    private suspend fun loadFromSpeech(heard: String, language: SpokenLanguage): SpokenEntry? {
        val categories = catalog.categories.first()
        val debts = debtRepository.debts.first()
        val debtNames = debts.flatMap { namesIn(it.debt.counterparty) }.distinctBy { it.caseKey() }
        val names = SpokenNames(categories, catalog.people.first(), catalog.accounts.first(), catalog.merchants.first(), transactions.categoryUse(), debtNames)
        val guesses = heard.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val (text, spoken) = parseBestSpokenEntry(guesses, names, language) ?: return null
        _state.update { it.copy(heardGuesses = guesses) }
        val category = categories.firstOrNull { it.id == spoken.categoryId }
        spoken.debt?.let { type ->
            // Paying back needs someone with a debt open; anyone else leaves the Debt tab open to pick them.
            val owed = if (type == DebtType.PAID_BACK) debts.owedByPerson().firstOrNull { line -> namesIn(line.name).any { it.equals(spoken.counterparty, ignoreCase = true) } } else null
            val debt = when {
                type != DebtType.PAID_BACK -> QuickDebt(type, who = spoken.counterparty.orEmpty())
                owed != null -> QuickDebt(type, who = owed.name, owed = owed)
                else -> null
            }
            _state.update {
                it.copy(
                    spoken = spoken,
                    heard = text,
                    debt = debt,
                    amountText = (spoken.amount ?: owed?.left)?.toInputText().orEmpty(),
                    accountId = spoken.accountId ?: it.accountId,
                    categoryId = category?.parentId ?: category?.id,
                    subCategoryId = category?.id?.takeIf { category.parentId != null },
                    date = spoken.daysAgo?.let { days -> LocalDate.now().minusDays(days.toLong()) } ?: it.date,
                )
            }
            return spoken
        }
        _state.update {
            it.copy(
                spoken = spoken,
                heard = text,
                amountText = spoken.amount?.toInputText().orEmpty(),
                accountId = spoken.accountId ?: it.accountId,
                categoryId = category?.parentId ?: category?.id,
                subCategoryId = category?.id?.takeIf { category.parentId != null },
                merchant = spoken.merchant.orEmpty(),
                personId = spoken.personId,
                date = spoken.daysAgo?.let { days -> LocalDate.now().minusDays(days.toLong()) } ?: it.date,
            )
        }
        return spoken
    }

    /** A scanned receipt: its total, shop and day, in the groceries category. Nothing is saved until the user presses Save. */
    private suspend fun loadFromReceipt(total: Money, store: String, epochDay: Long?, categoryId: Long?) {
        val category = catalog.categories.first().firstOrNull { it.id == categoryId }
        _state.update {
            it.copy(
                amountText = total.toInputText(),
                categoryId = category?.id,
                personId = category?.defaultPersonId,
                merchant = store,
                date = epochDay?.let(LocalDate::ofEpochDay) ?: it.date,
            )
        }
    }

    fun setKind(kind: TransactionKind) {
        _state.update { it.byApp { withKind(kind) } }
        _state.value.category?.let { category -> viewModelScope.launch { loadUsualMerchants(category) } }
    }

    /**
     * One of the Debt tab's four kinds. Money lent or borrowed goes straight to its page; a bill, or a share of one, picks
     * its category first, as an expense does, because some of it becomes spending. A bill from the bank starts in the
     * category it was guessed as.
     */
    fun pickDebt(type: DebtType) {
        _state.update { it.byApp { withDebt(type) } }
        _state.value.category?.takeIf { _state.value.step == QuickAddStep.ENTRY }?.let { category -> viewModelScope.launch { loadUsualMerchants(category) } }
    }

    /**
     * Paying someone back, or them paying: what's left starts in the amount, and the account is where it goes or comes from.
     * A bank payment keeps the amount the bank sent, up to what's left.
     */
    fun payBack(owed: OwedTo) = _state.update { it.byApp { payingBack(owed) } }

    /** A bank entry, opened to check: filled in as To confirm's Edit does, and saving it takes it off To confirm. */
    fun openPending(item: PendingItem) {
        viewModelScope.launch {
            loadFromPending(item.entry)
            _state.update {
                it.copy(
                    kind = item.entry.kind,
                    categories = topLevel(it.allCategories, item.entry.kind),
                    step = if (item.entry.kind == TransactionKind.TRANSFER || it.categoryId != null) QuickAddStep.ENTRY else QuickAddStep.CATEGORY,
                    pickedFromGrid = false,
                    openedFromList = true,
                    debt = null,
                )
            }
            _state.update { it.copy(typedAtStart = it.typed) }
            _state.value.category?.let { loadUsualMerchants(it) }
        }
    }

    /**
     * After a bank payment opened from the list in + is saved, as an entry or as a debt: with others still waiting the
     * sheet goes back to a new entry and names the one just added, as Add does; otherwise it closes.
     */
    private fun finishSave(s: QuickAddUiState) {
        val item = s.pending?.let { entry -> s.waiting.firstOrNull { it.entry.id == entry.id } }
        val more = s.waiting.any { it.entry.id != s.pending?.id }
        _state.update { if (s.openedFromList && item != null && more) it.freshAfter(item) else it.copy(saved = true) }
    }

    /**
     * A bank entry added as it was guessed, as To confirm's Confirm does. With others still waiting here the sheet stays
     * open for them and names the one added; the last one closes it, as Save does.
     */
    fun addPending(item: PendingItem) {
        val more = _state.value.waitingHere.any { it.entry.id != item.entry.id }
        viewModelScope.launch {
            bankAlerts.confirm(item.entry.id)
            _state.update { if (more) it.copy(added = item, skipped = null, deleted = null) else it.copy(saved = true) }
        }
    }

    /** The Added note has had its time. */
    fun forgetAdded() = _state.update { it.copy(added = null) }

    /** A bank entry skipped with a swipe, as To confirm's Skip does: it stops waiting, and [undoSkip] brings it back. */
    fun skipPending(item: PendingItem) {
        viewModelScope.launch {
            bankAlerts.skip(item.entry.id)
            _state.update { it.copy(skipped = item, added = null, deleted = null) }
        }
    }

    fun undoSkip() {
        val item = _state.value.skipped ?: return
        viewModelScope.launch {
            bankAlerts.unskip(item.entry.id)
            _state.update { it.copy(skipped = null) }
        }
    }

    /** The Undo note has had its time. */
    fun forgetSkipped() = _state.update { it.copy(skipped = null) }

    /** The entry of a payment the bank cancelled, taken out as To confirm's Delete entry does, with Undo. */
    fun deleteCancelled(item: PendingItem) {
        viewModelScope.launch {
            val gone = bankAlerts.deleteCancelled(item)
            _state.update { it.copy(deleted = gone, skipped = null, added = null) }
        }
    }

    fun undoDelete() {
        val gone = _state.value.deleted ?: return
        viewModelScope.launch {
            bankAlerts.restore(gone)
            _state.update { it.copy(deleted = null) }
        }
    }

    fun forgetDeleted() = _state.update { it.copy(deleted = null) }

    /** Back to the Debt tab's first page, as tapping the kind on an entry does. */
    fun showDebtKinds() = _state.update { it.byApp { copy(step = QuickAddStep.DEBT, debt = null, categoryId = null, subCategoryId = null, typing = null) } }

    fun setWho(text: String) = _state.update { s -> s.copy(debt = s.debt?.copy(who = text)) }

    /** A known name: one person for a loan or a share, and for a bill one more of those it's split with, or one less. */
    fun pickName(name: String) = _state.update { s ->
        val d = s.debt ?: return@update s
        val who = if (d.type != DebtType.PAID_FOR_OTHERS) {
            if (d.who.trim().equals(name, ignoreCase = true)) "" else name
        } else {
            val names = d.names
            val rest = if (names.any { it.equals(name, ignoreCase = true) }) names.filterNot { it.equals(name, ignoreCase = true) } else names + name
            joinNames(rest)
        }
        // A bill's bar stays open for the next name.
        s.copy(debt = d.copy(who = who), typing = s.typing.takeIf { d.type == DebtType.PAID_FOR_OTHERS })
    }

    /** One more name on a bill, or several typed at once. */
    fun addNames(names: List<String>) = _state.update { s -> s.copy(debt = s.debt?.plus(names, s.knownNames)) }

    fun setNameTyped(text: String) = _state.update { s -> s.copy(debt = s.debt?.copy(nameTyped = text)) }

    fun setParts(parts: Int?) = _state.update { s -> s.copy(debt = s.debt?.copy(parts = parts)) }

    fun setSplitEvenly(even: Boolean) = _state.update { s -> s.copy(debt = s.debt?.copy(splitEvenly = even)) }

    fun key(k: Char) = _state.update { s ->
        val t = s.amountText
        val next = when {
            k == '.' && (t.contains('.')) -> t
            k == '.' && t.isEmpty() -> "0."
            k.isDigit() && t.substringAfter('.', "").length >= 2 && t.contains('.') -> t
            k.isDigit() && t == "0" -> k.toString()
            t.length >= 10 -> t
            else -> t + k
        }
        s.copy(amountText = next)
    }

    fun backspace() = _state.update { it.copy(amountText = it.amountText.dropLast(1)) }
    fun clear() = _state.update { it.copy(amountText = "") }

    /** Tapping the category that's already picked goes back to the entry as it was. */
    fun selectCategory(category: Category) {
        if (category.id == _state.value.categoryId) _state.update { it.copy(step = QuickAddStep.ENTRY) } else pick(category, fromGrid = true)
    }

    /** A frequent merchant fills in what it was filed under last time, so only the amount is left. */
    fun selectFrequent(item: FrequentMerchant) {
        val top = _state.value.allCategories.firstOrNull { it.id == item.category.parentId } ?: item.category
        pick(top, fromGrid = true, frequent = item.merchant)
    }

    private fun pick(category: Category, fromGrid: Boolean, frequent: Merchant? = null) {
        _state.update { it.copy(categoryId = category.id).byApp { copy(subCategoryId = null, merchant = frequent?.name ?: merchant, step = QuickAddStep.ENTRY, pickedFromGrid = fromGrid) } }
        viewModelScope.launch {
            val suggestion = transactions.suggestFor(category, subCategoriesOf(category))
            _state.update { it.byApp { withSuggestion(suggestion, frequent) } }
        }
    }

    fun showCategories() = _state.update { it.copy(step = QuickAddStep.CATEGORY, pickedFromGrid = true, typing = null) }

    /** Back closes the keyboard first, then returns to the grid. False means there's nowhere left, so the sheet closes. */
    fun back(): Boolean {
        _state.value = _state.value.afterBack() ?: return false
        return true
    }

    fun selectSubCategory(id: Long?) = _state.update { s -> s.withSubCategory(if (s.subCategoryId == id && s.newSubName == null) null else id) }

    /** The + after the sub-categories: the text bar opens to name a new one. */
    fun startNewSubCategory() = _state.update { it.copy(typing = QuickAddText.SUB_CATEGORY, subTyped = "") }
    fun setSubTyped(text: String) = _state.update { it.copy(subTyped = text) }

    /** One that's already there, offered as the name was typed. */
    fun chooseSubCategory(id: Long) = _state.update { it.withSubCategory(id).copy(typing = null, subTyped = "") }

    /**
     * Add "…": the name typed becomes this entry's sub-category, made under the picked category when the entry is saved.
     * A name already there, in any case, picks that one instead.
     */
    fun addNewSubCategory() = _state.update { it.withTypedSub() }

    /** Tapping the new one again drops it. */
    fun clearNewSubCategory() = _state.update { it.copy(newSub = null) }
    fun selectPerson(id: Long) = _state.update { it.copy(personId = id) }
    fun selectAccount(id: Long) = _state.update { it.withAccount(id) }
    fun selectToAccount(id: Long) = _state.update { it.copy(toAccountId = id) }
    fun setMerchant(text: String) = _state.update { it.copy(merchant = text) }

    /**
     * One of the category's loans: its name as the merchant, which is what makes the payment count towards it, and its
     * payment, sub-category, person and account filled in. Tapping it again clears it.
     */
    fun pickLoan(loan: RecurringPayment) = _state.update { it.withLoan(loan) }

    /** A merchant stays optional, so tapping the selected one clears it. */
    fun toggleMerchant(name: String) = _state.update { it.copy(merchant = if (it.merchant.trim().equals(name, ignoreCase = true)) "" else name) }
    fun pickMerchant(name: String) = _state.update { it.copy(merchant = name, typing = null) }
    fun setNote(text: String) = _state.update { it.copy(note = text) }
    fun setDate(date: LocalDate) = _state.update { it.copy(date = date) }
    fun startTyping(text: QuickAddText) = _state.update { it.copy(typing = text) }

    /** Done, or the keyboard going away: what was typed is taken, and the number pad is back. Nothing is saved yet. */
    fun stopTyping() = _state.update { it.doneTyping() }

    /** The number pad's Add, or Save on an entry being changed: the one thing here that saves. */
    fun save() {
        _state.update { it.doneTyping() }
        val s = _state.value
        val amount = s.amount ?: return
        if (!s.canSave) return
        // A sub-category named here is made first, then saved with like any other. Made twice, it's found by its name.
        val newSub = s.newSubName
        val parent = s.category
        if (newSub != null && parent != null) {
            viewModelScope.launch {
                val id = catalog.subCategoryNamed(parent, newSub)
                _state.update { it.copy(subCategoryId = id, newSub = null) }
                save()
            }
            return
        }
        if (s.isDebt) {
            viewModelScope.launch {
                saveDebt(s, amount)
                // Off To confirm and out of +, so it can't be added a second time as spending.
                s.pending?.let { bankAlerts.markAddedAsDebt(it.id) }
                finishSave(s)
            }
            return
        }
        val accountId = s.accountId ?: return
        viewModelScope.launch {
            val transfer = s.kind == TransactionKind.TRANSFER
            // Read before saving: the entry going in may move the loan by itself, and it mustn't move twice.
            val loanBefore = s.pickedLoan?.takeIf { s.payment == null && s.editing == null && s.kind == TransactionKind.EXPENSE }?.let { recurring.get(it.id) }
            transactions.save(
                Transaction(
                    id = s.editing?.id ?: 0,
                    kind = s.kind,
                    amount = amount,
                    date = s.date,
                    accountId = accountId,
                    toAccountId = if (transfer) s.toAccountId else null,
                    categoryId = if (transfer) null else (s.subCategoryId ?: s.categoryId),
                    personId = if (transfer) null else s.personId,
                    note = s.note.trim(),
                    tripName = s.editing?.tripName,
                    debtId = s.editing?.debtId,
                    createdAt = s.editing?.createdAt ?: Instant.EPOCH,
                    // The bank's time, or now for an entry dated today, so guessing learns when things are paid.
                    paidAt = s.editing?.paidAt ?: s.pending?.postedAt ?: Instant.now().takeIf { s.date == LocalDate.now() },
                ),
                merchantName = if (transfer) null else s.merchant,
                externalId = s.pending?.externalId,
            )
            s.payment?.let { recurring.logged(it) }
            loanBefore?.let { payEarly(it, s.date) }
            s.pending?.let { bankAlerts.markAdded(it, s.merchant) }
            finishSave(s)
        }
    }

    /**
     * A payment picked as a loan's, made before that payment's days begin, still pays it: the owner named the loan. Paid
     * within its days, the loan moves on by itself once the entry is in. An entry this early sits before the next
     * payment's days too, so it can't count twice.
     */
    private suspend fun payEarly(loan: RecurringPayment, date: LocalDate) {
        if (!loan.isPaidEarlyBy(date)) return
        if (recurring.get(loan.id)?.nextDate == loan.nextDate) recurring.logged(loan)
    }

    /**
     * A debt goes through the same repository as Loans & debts, so the money works the same from either: a loan moves its
     * account, a share someone paid for you moves nothing until it's paid back, a bill leaves the account with the user's
     * share as spending, and a payback settles the oldest debts first.
     */
    private suspend fun saveDebt(s: QuickAddUiState, amount: Money) {
        val d = s.debt ?: return
        val note = s.note.trim()
        val categoryId = s.subCategoryId ?: s.categoryId
        when (d.type) {
            DebtType.LENT, DebtType.BORROWED -> debtRepository.add(
                Debt(0, d.who.trim(), d.type.direction, amount, note = note, date = s.date, monthly = d.parts?.takeIf { it > 1 }?.let { monthlyFor(amount, it) }),
                s.accountId,
            )
            DebtType.PAID_FOR_ME -> debtRepository.add(
                Debt(0, d.who.trim(), DebtDirection.I_OWE, amount, categoryId = categoryId, note = note.ifBlank { s.merchant.trim() }, date = s.date),
                accountId = null,
            )
            DebtType.PAID_FOR_OTHERS -> debtRepository.addPaidForOthers(
                Debt(0, d.who.trim(), DebtDirection.OWED_TO_ME, amount, categoryId = categoryId, note = note.ifBlank { s.merchant.trim() }, date = s.date),
                s.accountId ?: return,
                d.shareOf(amount),
                s.merchant.trim().takeIf { it.isNotEmpty() },
                s.personId,
            )
            DebtType.PAID_BACK -> {
                val owed = d.owed ?: return
                val payments = payBack(amount, owed.debts).map { (balance, part) -> DebtPayment(balance.debt, part, s.personFor(balance.debt)) }
                debtRepository.pay(payments, s.accountId ?: return, s.date)
            }
        }
    }

    fun delete() {
        val id = _state.value.editing?.id ?: return
        viewModelScope.launch {
            transactions.delete(id)
            _state.update { it.copy(saved = true) }
        }
    }

    companion object {
        const val ARG_KIND = "kind"

        /** Set to edit a saved transaction instead of adding one. */
        const val ARG_TRANSACTION = "transactionId"

        /** Set to start with this category picked, as a one-tap category on the widget does. */
        const val ARG_CATEGORY = "categoryId"

        /** Set to start filled in from a recurring payment's reminder. */
        const val ARG_PAYMENT = "paymentId"

        /** Set to start filled in from what the user said, in the language [ARG_SPOKEN_LANGUAGE] names. */
        const val ARG_SPOKEN = "spoken"
        const val ARG_SPOKEN_LANGUAGE = "spokenLanguage"

        /** Set to start filled in from a scanned receipt: its total, shop, day (epochDay) and the groceries category. */
        const val ARG_RECEIPT_TOTAL = "receiptTotal"
        const val ARG_RECEIPT_STORE = "receiptStore"
        const val ARG_RECEIPT_DATE = "receiptDate"
        const val ARG_RECEIPT_CATEGORY = "receiptCategory"

        /** Set to start filled in from a bank notification on To confirm. */
        const val ARG_PENDING = "pendingId"

        /** With [ARG_PENDING]: start on the Debt tab, as To confirm's Debt does. */
        const val ARG_PENDING_AS_DEBT = "pendingAsDebt"
    }
}

private fun categoryType(kind: TransactionKind) = if (kind == TransactionKind.INCOME) CategoryType.INCOME else CategoryType.EXPENSE

internal fun topLevel(all: List<Category>, kind: TransactionKind): List<Category> =
    all.filter { it.parentId == null && it.type == categoryType(kind) && !it.isArchived }

/**
 * Another tab. What was typed or sent stays: amount, account, day, shop and note. The category belongs to a tab, so it
 * goes, except that going back to a bank payment's own tab brings back what it was guessed as.
 */
internal fun QuickAddUiState.withKind(kind: TransactionKind): QuickAddUiState {
    if (kind == this.kind) return this
    val own = pending?.kind == kind
    val categoryId = if (own) pendingCategoryId else null
    return withDistinctAccounts().copy(
        kind = kind,
        categories = topLevel(allCategories, kind),
        categoryId = categoryId,
        subCategoryId = if (own) pendingSubCategoryId else null,
        step = startStep(kind, categoryId),
        pickedFromGrid = false,
        debt = null,
        typing = null,
    )
}

/** One of the Debt tab's kinds. A bill paid by card starts in the category the bank payment was guessed as. */
internal fun QuickAddUiState.withDebt(type: DebtType): QuickAddUiState {
    val keep = pendingCategoryId.takeIf { type == DebtType.PAID_FOR_OTHERS && pending?.kind == TransactionKind.EXPENSE }
    return copy(
        debt = QuickDebt(type),
        categoryId = keep,
        subCategoryId = keep?.let { pendingSubCategoryId },
        step = if (type.hasCategory && keep == null) QuickAddStep.CATEGORY else QuickAddStep.ENTRY,
        pickedFromGrid = false,
    )
}

/** A new entry again, on the grid, naming [added] for a few seconds, with the rest of the bank's payments above it. */
internal fun QuickAddUiState.freshAfter(added: PendingItem): QuickAddUiState = copy(
    step = QuickAddStep.CATEGORY,
    kind = TransactionKind.EXPENSE,
    categories = topLevel(allCategories, TransactionKind.EXPENSE),
    amountText = "",
    categoryId = null,
    subCategoryId = null,
    merchant = "",
    recentMerchants = emptyList(),
    typing = null,
    pickedFromGrid = false,
    date = LocalDate.now(),
    note = "",
    pending = null,
    pendingCategoryId = null,
    pendingSubCategoryId = null,
    openedFromList = false,
    debt = null,
    added = added,
    skipped = null,
).let { it.copy(typedAtStart = it.typed) }

/**
 * A [change] the app makes by itself, like a category's usual shop, person and account, or what's left to pay back. What it
 * touches becomes part of what the entry started with, so closing asks only about what the user typed or picked.
 */
internal inline fun QuickAddUiState.byApp(change: QuickAddUiState.() -> QuickAddUiState): QuickAddUiState {
    val after = change()
    return after.copy(typedAtStart = typedAtStart?.movedBy(typed, after.typed))
}

/** Paying [owed] back, or being paid by them, with what's left filled in. */
internal fun QuickAddUiState.payingBack(owed: OwedTo): QuickAddUiState = copy(
    debt = QuickDebt(DebtType.PAID_BACK, who = owed.name, owed = owed),
    amountText = bankPayBack(pending?.amount, owed.left).toInputText(),
    categoryId = null,
    step = QuickAddStep.ENTRY,
)

/**
 * A transfer has no category, and an entry that arrives with one goes straight to its page. A debt starts on the Debt
 * tab's own page. Everything else starts on the grid.
 */
internal fun startStep(kind: TransactionKind, categoryId: Long?): QuickAddStep = when {
    kind == TransactionKind.DEBT -> QuickAddStep.DEBT
    kind == TransactionKind.TRANSFER || categoryId != null -> QuickAddStep.ENTRY
    else -> QuickAddStep.CATEGORY
}

/** Where a debt that arrives filled in, as a spoken one does, opens: its page, or the grid when it still needs a category. */
internal fun debtStep(debt: QuickDebt, categoryId: Long?): QuickAddStep =
    if (debt.type.hasCategory && categoryId == null) QuickAddStep.CATEGORY else QuickAddStep.ENTRY

/**
 * What's being typed, taken: each text is a small step of its own inside the entry, and ending it never saves the entry. A
 * sub-category's name becomes this entry's sub-category, and a bill's half-typed name one of its people.
 */
internal fun QuickAddUiState.doneTyping(): QuickAddUiState = when (typing) {
    QuickAddText.SUB_CATEGORY -> withTypedSub()
    QuickAddText.NAME -> copy(debt = debt?.let { d -> if (d.nameTyped.isBlank()) d else d.plus(namesIn(d.nameTyped), knownNames).copy(nameTyped = "") }, typing = null)
    else -> copy(typing = null)
}

/** The name typed in the sub-category bar as this entry's sub-category: one already there by that name, in any case, or a new one made on save. */
internal fun QuickAddUiState.withTypedSub(): QuickAddUiState {
    val name = subTyped.trim()
    val parentId = categoryId
    val same = subCategories.firstOrNull { it.name.trim().caseKey() == name.caseKey() }
    return when {
        name.isEmpty() || parentId == null -> copy(typing = null, subTyped = "")
        same != null -> withSubCategory(same.id).copy(typing = null, subTyped = "")
        else -> copy(newSub = NewSubCategory(parentId, name), subCategoryId = null, typing = null, subTyped = "")
    }
}

internal fun QuickAddUiState.withSubCategory(id: Long?): QuickAddUiState {
    val override = allCategories.firstOrNull { it.id == id }?.defaultPersonId
    return copy(subCategoryId = id, newSub = null, personId = override?.takeIf { p -> people.any { it.id == p } } ?: personId)
}

/** One step back: the keyboard, then the grid, then, on the Debt tab, its first page. Null means there's nowhere left. */
internal fun QuickAddUiState.afterBack(): QuickAddUiState? = when {
    typing != null -> doneTyping()
    step == QuickAddStep.ENTRY && pickedFromGrid -> copy(step = QuickAddStep.CATEGORY)
    isDebt && step != QuickAddStep.DEBT && editing == null -> byApp { copy(step = QuickAddStep.DEBT, debt = null, categoryId = null, subCategoryId = null) }
    else -> null
}

/** Who a paid-back share is spending for: whoever its category is usually for, or who the page has picked. */
internal fun QuickAddUiState.personFor(debt: Debt): Long? {
    val category = allCategories.firstOrNull { it.id == debt.categoryId } ?: return personId
    return category.defaultPersonId ?: allCategories.firstOrNull { it.id == category.parentId }?.defaultPersonId ?: personId
}

/** The category's last entry, or a frequent merchant's own last use. A bank notification keeps its merchant and account. */
internal fun QuickAddUiState.withSuggestion(suggestion: Suggestion, frequent: Merchant? = null): QuickAddUiState {
    // What the user said outranks what's usual for the category.
    val person = spoken?.personId ?: frequent?.lastPersonId ?: suggestion.personId
    val account = spoken?.accountId ?: frequent?.lastAccountId ?: suggestion.accountId
    return copy(
        subCategoryId = if (frequent == null) suggestion.subCategoryId else frequent.lastCategoryId?.takeIf { id -> subCategories.any { it.id == id } },
        merchant = frequent?.name ?: if (pending != null || spoken?.merchant != null) merchant else suggestion.merchantName.orEmpty(),
        recentMerchants = suggestion.recentMerchants,
        personId = person?.takeIf { id -> people.any { it.id == id } } ?: people.firstOrNull()?.id,
        accountId = account?.takeIf { id -> pending == null && accounts.any { it.id == id } } ?: accountId,
    )
}

/** The shops used most, skipping any whose category was archived. */
internal fun frequentMerchants(merchants: List<Merchant>, categories: List<Category>, type: CategoryType): List<FrequentMerchant> {
    val active = categories.filterNot { it.isArchived }.associateBy(Category::id)
    return merchants.sortedByDescending { it.useCount }
        .mapNotNull { merchant ->
            val category = active[merchant.lastCategoryId]?.takeIf { it.type == type && (it.parentId == null || it.parentId in active) }
            category?.let { FrequentMerchant(merchant, it) }
        }
        .take(FREQUENT_MERCHANTS)
}

/** Merchants from every category that match what's typed, so a new spelling doesn't start a second one. */
internal fun merchantMatches(merchants: List<Merchant>, typed: String): List<String> {
    val text = typed.trim()
    if (text.isEmpty()) return emptyList()
    return merchants.filter { it.name.contains(text, ignoreCase = true) && !it.name.equals(text, ignoreCase = true) }
        .sortedWith(compareByDescending<Merchant> { it.name.startsWith(text, ignoreCase = true) }.thenByDescending { it.useCount })
        .map { it.name }
        .take(MERCHANT_MATCHES)
}

/** An entry on an archived account still shows it, so nothing reads blank and the entry can be moved off it. Nothing new can use one. */
internal fun pickableAccounts(accounts: List<Account>, editing: Transaction?): List<Account> =
    accounts.filter { !it.isArchived || it.id == editing?.accountId || it.id == editing?.toAccountId }

/** Picking the account on the other side of a transfer swaps them, so Save never dims for no visible reason. */
internal fun QuickAddUiState.withAccount(id: Long): QuickAddUiState =
    copy(accountId = id, toAccountId = if (id == toAccountId) accountId else toAccountId)

/** A category's suggestion can land From on To's account while the transfer fields are out of sight. */
internal fun QuickAddUiState.withDistinctAccounts(): QuickAddUiState =
    if (toAccountId != accountId) this else copy(toAccountId = accounts.firstOrNull { it.id != accountId }?.id)

/** What the keypad would have typed: 4.40 is "4.40", 12.00 is "12". */
internal fun Money.toInputText(): String {
    val fraction = minor % 100
    return if (fraction == 0L) "${minor / 100}" else "${minor / 100}.${fraction.toString().padStart(2, '0')}"
}

/** [loan] picked on the entry page, or cleared when it already was. */
internal fun QuickAddUiState.withLoan(loan: RecurringPayment): QuickAddUiState {
    if (pickedLoan?.id == loan.id) return copy(merchant = "")
    val sub = allCategories.firstOrNull { it.id == loan.categoryId && it.parentId != null }
    return copy(
        merchant = loan.name,
        amountText = loan.amountDue.toInputText(),
        subCategoryId = sub?.id ?: subCategoryId,
        personId = loan.personId?.takeIf { p -> people.any { it.id == p } } ?: personId,
        accountId = loan.accountId.takeIf { a -> accounts.any { it.id == a && !it.isArchived } } ?: accountId,
    )
}

/** What a payment of [amount] does to [loan]: which payment it is, and what's left after it. */
internal fun loanPaymentFacts(loan: RecurringPayment, amount: Money?): Pair<Pair<Int, Int>, Money>? {
    val terms = loan.loan ?: return null
    val paid = amount ?: loan.amountDue
    val left = loan.stillToPay - paid
    return (terms.paymentsMade + 1 to terms.term) to (if (left.isNegative) Money.ZERO else left)
}

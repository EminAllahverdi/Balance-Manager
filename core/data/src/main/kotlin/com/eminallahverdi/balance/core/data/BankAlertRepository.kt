package com.eminallahverdi.balance.core.data

import androidx.room.withTransaction
import com.eminallahverdi.balance.core.database.BalanceDatabase
import com.eminallahverdi.balance.core.database.dao.MerchantDao
import com.eminallahverdi.balance.core.database.dao.PendingEntryDao
import com.eminallahverdi.balance.core.database.entity.MerchantAliasEntity
import com.eminallahverdi.balance.core.database.entity.PendingEntryEntity
import com.eminallahverdi.balance.core.database.entity.TransactionEntity
import com.eminallahverdi.balance.core.datastore.UserPreferences
import com.eminallahverdi.balance.core.datastore.UserPreferencesRepository
import com.eminallahverdi.balance.core.model.Account
import com.eminallahverdi.balance.core.model.BankAlert
import com.eminallahverdi.balance.core.model.CANCELS_UNKNOWN
import com.eminallahverdi.balance.core.model.Category
import com.eminallahverdi.balance.core.model.DateRange
import com.eminallahverdi.balance.core.model.EntryGuess
import com.eminallahverdi.balance.core.model.Merchant
import com.eminallahverdi.balance.core.model.PendingEntry
import com.eminallahverdi.balance.core.model.PendingStatus
import com.eminallahverdi.balance.core.model.RecurringPayment
import com.eminallahverdi.balance.core.model.Transaction
import com.eminallahverdi.balance.core.model.TransactionDetails
import com.eminallahverdi.balance.core.model.TransactionKind
import com.eminallahverdi.balance.core.model.cancellationOf
import com.eminallahverdi.balance.core.model.caseKey
import com.eminallahverdi.balance.core.model.guessFor
import com.eminallahverdi.balance.core.model.parseBankNotification
import com.eminallahverdi.balance.core.model.paymentUndoneBy
import com.eminallahverdi.balance.core.model.whyNotRead
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Tells MainActivity to open To confirm, from the launcher shortcut or the widget. */
const val EXTRA_OPEN_CONFIRM = "openConfirm"

private const val DAYS_TO_REMEMBER_FINISHED = 30L

/** [cancelled] is set when the bank took back a payment already added: then this is about that entry, not a new one. */
data class PendingItem(val entry: PendingEntry, val guess: EntryGuess, val cancelled: CancelledEntry? = null)

/** A [payment] the bank cancelled after it was added, and the [entry] it became. None when it was saved as a debt. */
data class CancelledEntry(val payment: PendingEntry, val entry: TransactionDetails?)

/** An entry taken out because the bank cancelled its payment, whole, so Undo puts back exactly what was there. */
class RemovedEntry internal constructor(internal val cancellationId: Long, internal val paymentId: Long, internal val entry: TransactionEntity)

/** An entry just deleted because its payment was cancelled: what the line with Undo says, and what Undo puts back. */
data class DeletedEntry(val removed: RemovedEntry, val item: PendingItem)

/** A notification from a picked bank app that wasn't read, and why. Kept in memory only, so it never reaches a backup. */
data class UnreadNotification(val source: String, val title: String, val text: String, val postedAt: Instant, val why: String)

private const val UNREAD_TO_KEEP = 10

private class Known(val aliases: Map<String, Long>, val merchants: List<Merchant>, val categories: List<Category>, val payments: List<RecurringPayment>, val history: List<TransactionDetails>)

/** How far back guessing looks at the owner's entries: long enough for a habit, short enough to follow a change of one. */
private const val DAYS_OF_HISTORY = 180L

/**
 * Turns bank notifications into ready-made entries. Nothing reaches the list until the user confirms it, with one
 * exception they have to accept first: auto-confirm, for merchants they've confirmed before.
 */
@Singleton
class BankAlertRepository @Inject constructor(
    private val db: BalanceDatabase,
    private val dao: PendingEntryDao,
    private val merchantDao: MerchantDao,
    private val transactions: TransactionRepository,
    private val catalog: CatalogRepository,
    private val recurring: RecurringRepository,
    private val preferences: UserPreferencesRepository,
) {
    val waitingCount: Flow<Int> = dao.observeWaitingCount()

    /** One notification at a time: a bank can send a payment and its cancellation in the same moment, and the second has to see the first. */
    private val reading = Mutex()

    private val skipped = MutableStateFlow<List<UnreadNotification>>(emptyList())

    /** The last few notifications from picked bank apps that weren't read, newest first, since the app started. */
    val unread: StateFlow<List<UnreadNotification>> = skipped.asStateFlow()

    /** Everything waiting, and what was added since [since], with what each would be saved as. */
    fun items(since: Instant): Flow<List<PendingItem>> {
        val known = combine(dao.observeAliases(), catalog.merchants, catalog.categories, recurring.payments, recentHistory()) { aliases, merchants, categories, payments, history ->
            Known(aliases.associate { it.raw to it.merchantId }, merchants, categories, payments, history)
        }
        return combine(dao.observe(since.toEpochMilli()), dao.observeCancelled(), known, catalog.accounts, preferences.preferences) { entries, cancelled, k, accounts, settings ->
            val defaultAccount = defaultAccountId(settings, accounts)
            val undone = cancelled.associate { row -> row.payment.id to CancelledEntry(row.payment.toModel(), row.transactionId?.let { id -> k.history.firstOrNull { it.transaction.id == id } }) }
            // A payment and its cancellation are one thing to decide, so the payment's own Added card steps aside for it.
            // A cancellation whose payment hasn't been read along with it yet is a frame too early.
            entries.map { it.toModel() }.filterNot { it.id in undone || it.isCancellation && it.cancels !in undone }.map { entry ->
                PendingItem(entry, guessFor(entry, k.aliases, k.merchants, k.categories, defaultAccount, k.payments, accounts, k.history).chosenFor(entry), entry.cancels?.let(undone::get))
            }
        }
    }

    /** The owner's entries of the last months, which guessing learns their habits from. */
    private fun recentHistory(): Flow<List<TransactionDetails>> {
        val today = LocalDate.now()
        return transactions.observeDetails(DateRange(today.minusDays(DAYS_OF_HISTORY), today.plusDays(1)))
    }

    suspend fun entry(id: Long): PendingEntry? = dao.get(id)?.toModel()

    suspend fun guess(entry: PendingEntry): EntryGuess {
        val aliases = dao.observeAliases().first().associate { it.raw to it.merchantId }
        val accounts = catalog.accounts.first()
        val defaultAccount = defaultAccountId(preferences.current(), accounts)
        return guessFor(entry, aliases, catalog.merchants.first(), catalog.categories.first(), defaultAccount, recurring.payments.first(), accounts, recentHistory().first()).chosenFor(entry)
    }

    /** Remembers which apps send notifications, so bank apps can be picked from them. Only their names. */
    suspend fun noteApps(packages: Set<String>) {
        val settings = preferences.current()
        if (settings.bankNotificationsEnabled && !settings.seenApps.containsAll(packages)) preferences.addSeenApps(packages)
    }

    /** One notification, from any app. It's only read if bank notifications are on and the user picked this app. */
    suspend fun receive(packageName: String, source: String, title: String, text: String, postedAt: Instant, setAside: String? = null) =
        reading.withLock { read(packageName, source, title, text, postedAt, setAside) }

    private suspend fun read(packageName: String, source: String, title: String, text: String, postedAt: Instant, setAside: String?) {
        val settings = preferences.current()
        if (!settings.bankNotificationsEnabled) return
        noteApps(setOf(packageName))
        if (packageName !in settings.bankApps) return
        if (setAside != null) {
            // A group's own summary usually has no text, and says nothing worth showing.
            if (title.isNotBlank() || text.isNotBlank()) rememberUnread(UnreadNotification(source, title, text, postedAt, setAside))
            return
        }
        val alert = parseBankNotification(title, text, appName = source)
        if (alert == null) {
            whyNotRead(title, text, appName = source)?.let { rememberUnread(UnreadNotification(source, title, text, postedAt, it)) }
            return
        }
        val row = PendingEntryEntity(
            externalId = fingerprint(packageName, title, text, postedAt),
            source = source,
            amountMinor = alert.amount.minor,
            kind = alert.kind.name,
            merchant = alert.merchant,
            title = title.takeUnless { it.equals(source, ignoreCase = true) }.orEmpty(),
            postedAt = postedAt.toEpochMilli(),
            status = PendingStatus.WAITING.name,
            cardEnding = alert.cardEnding,
        )
        if (alert.undoes != null) {
            settle(alert, row)?.let { rememberUnread(UnreadNotification(source, title, text, postedAt, it)) }
            return
        }
        val id = db.withTransaction {
            val id = dao.insert(row)
            if (id != -1L) cancellationOf(row.copy(id = id).toModel(), around(row.postedAt))?.let { cancellation ->
                dao.setStatus(id, PendingStatus.SKIPPED.name)
                dao.settleCancellation(cancellation.id, paymentId = id)
            }
            id
        }
        if (id == -1L || dao.get(id)?.status != PendingStatus.WAITING.name) return
        dao.deleteFinishedBefore(postedAt.minus(DAYS_TO_REMEMBER_FINISHED, ChronoUnit.DAYS).toEpochMilli())
        // The one thing that adds an entry unasked, and only after the user accepted it, for merchants they've confirmed themselves.
        if (settings.autoConfirmKnownMerchants) entry(id)?.let { if (guess(it).isKnown) confirm(id) }
    }

    /**
     * A payment that was cancelled, declined or given back moved no money in the end, so the two never wait side by side:
     *  - one still waiting is skipped with its cancellation, and so is one that hasn't come yet, once it does;
     *  - one already added leaves the cancellation waiting alone, to ask about the entry, which only the user can take out;
     *  - with nothing to match, a refusal is left out, and money that came back waits as income.
     *
     * Both stay remembered, so the same two notifications read again change nothing. Returns why it isn't on the page, or
     * null when it is.
     */
    private suspend fun settle(alert: BankAlert, row: PendingEntryEntity): String? = db.withTransaction {
        // Seen before: what it was about was settled then, and another payment of the same amount may be waiting now.
        dao.byExternalId(row.externalId)?.let { return@withTransaction whyLeftOut(it) }
        val undone = paymentUndoneBy(alert, Instant.ofEpochMilli(row.postedAt), around(row.postedAt))
        val asks = when (undone?.status) {
            PendingStatus.ADDED -> undone.savedAsDebt || db.transactionDao().byExternalId(undone.externalId) != null
            null -> alert.kind == TransactionKind.INCOME
            else -> false
        }
        val saved = row.copy(cancels = undone?.id ?: CANCELS_UNKNOWN, status = (if (asks) PendingStatus.WAITING else PendingStatus.SKIPPED).name)
        dao.insert(saved)
        if (undone?.status == PendingStatus.WAITING) dao.setStatus(undone.id, PendingStatus.SKIPPED.name)
        whyLeftOut(saved)
    }

    private suspend fun whyLeftOut(cancellation: PendingEntryEntity): String? = when {
        cancellation.status != PendingStatus.SKIPPED.name -> null
        // Left out by the user.
        cancellation.cancels == null || cancellation.cancels == CANCELS_UNKNOWN && cancellation.kind == TransactionKind.INCOME.name -> null
        cancellation.cancels == CANCELS_UNKNOWN -> "It says a payment was cancelled or declined, so no money moved."
        dao.get(cancellation.cancels ?: 0)?.status == PendingStatus.SKIPPED.name -> "It says a payment was cancelled or given back, so that payment was taken off To confirm."
        else -> "It says a payment was cancelled or given back. That payment isn't waiting, so there was nothing to take off."
    }

    /** What the bank said in the days a cancellation at [postedAt], or a payment cancelled then, can be about. */
    private suspend fun around(postedAt: Long): List<PendingEntry> {
        val days = ChronoUnit.DAYS.duration.multipliedBy(DAYS_TO_REMEMBER_FINISHED).toMillis()
        return dao.between(postedAt - days, postedAt + days).map { it.toModel() }
    }

    /** Takes out the entry a cancelled payment became. Neither is left to ask about, and [restore] puts both back. */
    suspend fun deleteCancelled(item: PendingItem): DeletedEntry? = db.withTransaction {
        val cancellation = dao.get(item.entry.id)?.takeIf { it.status == PendingStatus.WAITING.name } ?: return@withTransaction null
        val payment = cancellation.cancels?.let { dao.get(it) } ?: return@withTransaction null
        val entry = db.transactionDao().byExternalId(payment.externalId) ?: return@withTransaction null
        db.transactionDao().delete(entry.id)
        dao.setStatus(payment.id, PendingStatus.SKIPPED.name)
        dao.setStatus(cancellation.id, PendingStatus.SKIPPED.name)
        DeletedEntry(RemovedEntry(cancellation.id, payment.id, entry), item)
    }

    suspend fun restore(deleted: DeletedEntry) = db.withTransaction {
        db.transactionDao().upsert(deleted.removed.entry)
        dao.setStatus(deleted.removed.paymentId, PendingStatus.ADDED.name)
        dao.setStatus(deleted.removed.cancellationId, PendingStatus.WAITING.name)
    }

    private fun rememberUnread(unread: UnreadNotification) = skipped.update { list ->
        (listOf(unread) + list.filterNot { it.title == unread.title && it.text == unread.text && it.postedAt == unread.postedAt })
            .sortedByDescending { it.postedAt }
            .take(UNREAD_TO_KEEP)
    }

    /** Saves the entry as guessed. A merchant with no category yet has to go through quick add. */
    suspend fun confirm(id: Long) {
        val entry = entry(id)?.takeIf { it.status == PendingStatus.WAITING && !it.isCancellation } ?: return
        val guess = guess(entry)
        if (entry.kind == TransactionKind.TRANSFER) return confirmTransfer(entry, guess)
        val categoryId = guess.categoryId ?: return
        val accountId = guess.accountId ?: return
        val personId = guess.personId ?: catalog.people.first().firstOrNull { !it.isArchived }?.id
        db.withTransaction {
            transactions.save(
                Transaction(
                    id = 0,
                    kind = entry.kind,
                    amount = entry.amount,
                    date = entry.postedAt.atZone(ZoneId.systemDefault()).toLocalDate(),
                    accountId = accountId,
                    categoryId = categoryId,
                    personId = personId,
                    paidAt = entry.postedAt,
                ),
                merchantName = guess.merchantName,
                externalId = entry.externalId,
            )
            markAdded(entry, guess.merchantName)
        }
    }

    /** Money between two accounts: no category, no person, and nothing to teach, because the place it happened isn't a merchant. */
    private suspend fun confirmTransfer(entry: PendingEntry, guess: EntryGuess) {
        val accountId = guess.accountId ?: return
        val toAccountId = guess.toAccountId ?: return
        db.withTransaction {
            transactions.save(
                Transaction(
                    id = 0,
                    kind = entry.kind,
                    amount = entry.amount,
                    date = entry.postedAt.atZone(ZoneId.systemDefault()).toLocalDate(),
                    accountId = accountId,
                    toAccountId = toAccountId,
                    paidAt = entry.postedAt,
                ),
                merchantName = null,
                externalId = entry.externalId,
            )
            dao.setStatus(entry.id, PendingStatus.ADDED.name)
        }
    }

    /** Teaches the merchant as well, which is what makes it known next time. Quick add calls this after saving an edited entry. */
    suspend fun markAdded(entry: PendingEntry, merchantName: String) {
        dao.setStatus(entry.id, PendingStatus.ADDED.name)
        dao.askAboutCancellationOf(entry.id)
        if (entry.merchant.isBlank()) return
        merchantDao.findByName(merchantName.trim())?.let { dao.upsertAlias(MerchantAliasEntity(entry.merchant.caseKey(), it.id)) }
    }

    /**
     * Saved as a debt instead, from quick add's Debt tab. It's done with as Added is, but teaches no merchant: a friend's
     * name on a transfer isn't a shop.
     */
    suspend fun markAddedAsDebt(id: Long) = db.withTransaction {
        dao.setSavedAsDebt(id)
        dao.askAboutCancellationOf(id)
    }

    /** Leaves a payment out, or for a cancellation keeps the entry it's about. */
    suspend fun skip(id: Long) = dao.setStatus(id, PendingStatus.SKIPPED.name)

    /** Who it's for, picked on To confirm without opening it. Confirm and quick add use it from then on. */
    suspend fun setPerson(id: Long, personId: Long) = dao.setPerson(id, personId)

    /** Takes back a skip made a moment ago, so the entry waits on To confirm again. */
    suspend fun unskip(id: Long) = dao.setStatus(id, PendingStatus.WAITING.name)

    private fun defaultAccountId(settings: UserPreferences, accounts: List<Account>): Long? {
        val active = accounts.filterNot { it.isArchived }
        return active.firstOrNull { it.id == settings.defaultExpenseAccountId }?.id ?: active.firstOrNull()?.id
    }

    /** The same notification posted again gets the same value. Two equal payments don't, as their times differ. */
    private fun fingerprint(packageName: String, title: String, text: String, postedAt: Instant): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$packageName|$title|$text|${postedAt.toEpochMilli()}".toByteArray())
            .joinToString("") { "%02x".format(it) }
}

/** The person the owner picked for a waiting payment wins over the one guessed. */
private fun EntryGuess.chosenFor(entry: PendingEntry): EntryGuess = entry.personId?.let { copy(personId = it) } ?: this

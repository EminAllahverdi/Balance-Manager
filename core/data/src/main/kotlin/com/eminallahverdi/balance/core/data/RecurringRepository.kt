package com.eminallahverdi.balance.core.data

import com.eminallahverdi.balance.core.database.dao.RecurringPaymentDao
import com.eminallahverdi.balance.core.model.DateRange
import com.eminallahverdi.balance.core.model.RecurringPayment
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Reminders for payments that repeat. Nothing here adds a transaction: the owner wants every entry to be their own. */
@Singleton
class RecurringRepository @Inject constructor(
    private val dao: RecurringPaymentDao,
    private val transactions: TransactionRepository,
) {
    val payments: Flow<List<RecurringPayment>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    suspend fun get(id: Long): RecurringPayment? = dao.get(id)?.toModel()
    suspend fun save(payment: RecurringPayment): Long = dao.upsert(payment.toEntity())
    suspend fun remove(id: Long) = dao.delete(id)

    /** Moves on once this date's entry is saved, which counts towards a loan. */
    suspend fun logged(payment: RecurringPayment) {
        dao.upsert(payment.logged().toEntity())
    }

    /** Moves past a date it didn't happen, which doesn't count towards a loan. */
    suspend fun skip(payment: RecurringPayment) {
        dao.upsert(payment.advanced().toEntity())
    }

    /**
     * Moves past payments whose entry is already in the list, so a reminder only shows for one that's missing. One paid a
     * few days early is settled as soon as it's in, so a loan's progress moves on the day it's paid.
     */
    suspend fun settleLogged(today: LocalDate = LocalDate.now()) {
        dao.dueBy(today.plusDays(EARLY_WINDOW_DAYS).toEpochDay()).map { it.toModel() }.forEach { payment ->
            var next = payment
            while (next.isOpen(today) && isLogged(next, today)) next = next.logged()
            if (next != payment) dao.upsert(next.toEntity())
        }
    }

    private companion object {
        /** The furthest ahead a payment's days begin, as [RecurringPayment.firstLoggedDay] has them for a monthly one. */
        const val EARLY_WINDOW_DAYS = 10L
    }

    /** A loan sharing its category with another counts only payments that name it, so one entry never moves both. */
    private suspend fun isLogged(payment: RecurringPayment, today: LocalDate): Boolean {
        val alone = payment.loan == null || payments.first().count { it.loan != null && !it.isFinished && it.categoryId == payment.categoryId } <= 1
        return transactions.observeDetails(DateRange(payment.firstLoggedDay, today)).first().any { payment.isLoggedBy(it, alone) }
    }

    suspend fun due(today: LocalDate = LocalDate.now()): List<RecurringPayment> =
        dao.dueBy(today.toEpochDay()).map { it.toModel() }.filter { it.isDue(today) }
}

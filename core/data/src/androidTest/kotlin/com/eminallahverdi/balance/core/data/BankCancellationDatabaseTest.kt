package com.eminallahverdi.balance.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eminallahverdi.balance.core.database.BalanceDatabase
import com.eminallahverdi.balance.core.database.entity.AccountEntity
import com.eminallahverdi.balance.core.database.entity.CategoryEntity
import com.eminallahverdi.balance.core.database.entity.PersonEntity
import com.eminallahverdi.balance.core.datastore.UserPreferencesRepository
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.PendingStatus
import com.eminallahverdi.balance.core.model.Transaction
import com.eminallahverdi.balance.core.model.TransactionKind
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A bank that says a payment was made and then that it was cancelled. Every shop, card and sum here is invented. */
@RunWith(AndroidJUnit4::class)
class BankCancellationDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val file = File(context.cacheDir, "bank-cancellation-${System.nanoTime()}.preferences_pb")
    private val noon = Instant.parse("2026-12-20T12:00:00Z")
    private lateinit var db: BalanceDatabase
    private lateinit var preferences: UserPreferencesRepository
    private lateinit var bank: BankAlertRepository
    private lateinit var transactions: TransactionRepository

    @Before fun setUp() = runBlocking<Unit> {
        db = Room.inMemoryDatabaseBuilder(context, BalanceDatabase::class.java).build()
        val catalog = CatalogRepository(db, db.personDao(), db.categoryDao(), db.accountDao(), db.merchantDao(), db.transactionDao(), db.recurringPaymentDao(), db.debtDao(), db.plannedPaymentDao())
        transactions = TransactionRepository(db.transactionDao(), db.merchantDao(), db.debtDao(), catalog)
        preferences = UserPreferencesRepository(PreferenceDataStoreFactory.create(scope = scope) { file })
        bank = BankAlertRepository(db, db.pendingEntryDao(), db.merchantDao(), transactions, catalog, RecurringRepository(db.recurringPaymentDao(), transactions), preferences)
        db.accountDao().upsert(AccountEntity(name = "Card", type = "DEBIT_CARD", icon = "credit_card", color = 0))
        db.categoryDao().upsert(CategoryEntity(name = "Eating out", type = "EXPENSE", icon = "restaurant", color = 0))
        db.personDao().upsert(PersonEntity(name = "Sam", color = 0))
        preferences.setBankNotifications(true)
        preferences.setBankApp("bank", true)
    }

    @After fun tearDown() {
        db.close()
        scope.cancel()
        file.delete()
    }

    private suspend fun says(title: String, minute: Long, shop: String = "DONER EVI") =
        bank.receive("bank", "Bank", title, "$shop\nKart: **1234\nBalans: 90.00₼", noon.plusSeconds(minute * 60))

    private suspend fun items() = bank.items(noon.minusSeconds(3600)).first()
    private suspend fun waiting() = items().filter { it.entry.status == PendingStatus.WAITING }.map { it.entry }
    private suspend fun entries() = transactions.observeLatest().first()

    /** Adds the payment that's waiting the way quick add does, and teaches its shop. */
    private suspend fun addIt() {
        val payment = waiting().single()
        transactions.save(
            Transaction(0, TransactionKind.EXPENSE, payment.amount, LocalDate.now(), accountId = 1, categoryId = 1, personId = 1, paidAt = payment.postedAt),
            merchantName = "Doner Evi",
            externalId = payment.externalId,
        )
        bank.markAdded(payment, "Doner Evi")
    }

    @Test fun a_cancelled_payment_leaves_nothing_to_confirm_and_says_so() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        assertThat(waiting()).hasSize(1)
        says("Ləğv edildi: 18.50₼", minute = 1)
        assertThat(waiting()).isEmpty()
        assertThat(bank.unread.value.single().why).contains("cancelled or given back")
    }

    @Test fun paying_again_after_a_refusal_stays_even_when_the_shade_is_read_again() = runBlocking<Unit> {
        suspend fun all() {
            says("Ödəniş: -18.50₼", minute = 0)
            says("İmtina: -18.50₼", minute = 1)
            says("Ödəniş: -18.50₼", minute = 2)
        }
        all()
        assertThat(waiting().single().postedAt).isEqualTo(noon.plusSeconds(120))
        all()
        assertThat(waiting().single().postedAt).isEqualTo(noon.plusSeconds(120))
    }

    @Test fun two_equal_payments_lose_only_one_to_a_cancellation_read_twice() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        says("Ödəniş: -18.50₼", minute = 1)
        says("Ləğv edildi: 18.50₼", minute = 2)
        says("Ləğv edildi: 18.50₼", minute = 2)
        assertThat(waiting().single().postedAt).isEqualTo(noon)
    }

    @Test fun a_refusal_with_no_payment_before_it_adds_nothing() = runBlocking<Unit> {
        says("İmtina: -18.50₼", minute = 0)
        assertThat(waiting()).isEmpty()
        assertThat(bank.unread.value.single().why).contains("no money moved")
    }

    @Test fun another_shops_payment_of_the_same_amount_is_left_alone() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0, shop = "YASHIL BAZAR")
        says("İmtina: -18.50₼", minute = 1)
        assertThat(waiting().single().merchant).isEqualTo("YASHIL BAZAR")
    }

    @Test fun money_given_back_with_no_payment_to_match_still_waits_as_income() = runBlocking<Unit> {
        says("Geri qaytarma: +18.50₼", minute = 0)
        assertThat(waiting()).hasSize(1)
    }

    @Test fun a_cancellation_that_comes_first_takes_its_payment_with_it() = runBlocking<Unit> {
        says("Ləğv edildi: 18.50₼", minute = 1)
        says("Ödəniş: -18.50₼", minute = 1)
        assertThat(items()).isEmpty()
        // Money back waits as income until its payment comes, and then neither does.
        says("Geri qaytarma: +7.00₼", minute = 3, shop = "YASHIL BAZAR")
        assertThat(waiting()).hasSize(1)
        says("Ödəniş: -7.00₼", minute = 3, shop = "YASHIL BAZAR")
        assertThat(items()).isEmpty()
        assertThat(bank.waitingCount.first()).isEqualTo(0)
    }

    @Test fun both_sent_in_the_same_moment_leave_nothing() = runBlocking<Unit> {
        repeat(10) { n ->
            listOf(
                launch(Dispatchers.IO) { says("Ödəniş: -${n + 1}.50₼", minute = n.toLong()) },
                launch(Dispatchers.IO) { says("Ləğv edildi: ${n + 1}.50₼", minute = n.toLong()) },
            ).joinAll()
        }
        assertThat(items()).isEmpty()
    }

    @Test fun a_payment_already_added_and_its_cancellation_are_one_thing_on_the_page() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        addIt()
        assertThat(items().single().entry.status).isEqualTo(PendingStatus.ADDED)
        says("Ləğv edildi: 18.50₼", minute = 1)
        val asked = items().single()
        assertThat(asked.entry.isCancellation).isTrue()
        assertThat(asked.cancelled!!.entry!!.merchant!!.name).isEqualTo("Doner Evi")
        assertThat(bank.waitingCount.first()).isEqualTo(1)
        // It's nothing to add, so confirming it does nothing.
        bank.confirm(asked.entry.id)
        assertThat(entries()).hasSize(1)
    }

    @Test fun deleting_the_entry_settles_it_and_undo_puts_back_exactly_what_was_there() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        addIt()
        val before = entries().single().transaction
        says("Ləğv edildi: 18.50₼", minute = 1)
        val deleted = bank.deleteCancelled(items().single())!!
        assertThat(entries()).isEmpty()
        assertThat(items()).isEmpty()
        assertThat(transactions.balances.first().single().balance).isEqualTo(Money.ZERO)
        bank.restore(deleted)
        assertThat(entries().single().transaction).isEqualTo(before)
        assertThat(items().single().entry.isCancellation).isTrue()
    }

    @Test fun keeping_the_entry_leaves_it_added_and_asks_no_more() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        addIt()
        says("Ləğv edildi: 18.50₼", minute = 1)
        bank.skip(items().single().entry.id)
        assertThat(items().single().entry.status).isEqualTo(PendingStatus.ADDED)
        assertThat(entries()).hasSize(1)
        says("Ləğv edildi: 18.50₼", minute = 1)
        assertThat(waiting()).isEmpty()
    }

    @Test fun nothing_is_asked_about_an_entry_already_deleted() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        addIt()
        says("Ləğv edildi: 18.50₼", minute = 1)
        transactions.delete(entries().single().transaction.id)
        assertThat(waiting()).isEmpty()
        assertThat(bank.waitingCount.first()).isEqualTo(0)
        // Deleted before the bank says so, the same.
        says("Ödəniş: -9.00₼", minute = 5)
        addIt()
        transactions.delete(entries().single().transaction.id)
        says("Ləğv edildi: 9.00₼", minute = 6)
        assertThat(waiting()).isEmpty()
    }

    @Test fun a_payment_cancelled_while_its_page_was_open_is_asked_about_once_its_added() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        val open = waiting().single()
        says("Ləğv edildi: 18.50₼", minute = 1)
        assertThat(waiting()).isEmpty()
        transactions.save(Transaction(0, TransactionKind.EXPENSE, open.amount, LocalDate.now(), accountId = 1, categoryId = 1, personId = 1), "Doner Evi", open.externalId)
        bank.markAdded(open, "Doner Evi")
        assertThat(items().single().entry.isCancellation).isTrue()
    }

    @Test fun one_auto_confirmed_and_then_cancelled_is_one_card_and_money_back_is_never_auto_added() = runBlocking<Unit> {
        says("Ödəniş: -5.00₼", minute = 0)
        addIt()
        preferences.setAutoConfirmKnownMerchants(true)
        says("Ödəniş: -18.50₼", minute = 1)
        assertThat(entries()).hasSize(2)
        says("Ləğv edildi: 18.50₼", minute = 1)
        assertThat(waiting().single().isCancellation).isTrue()
        says("Geri qaytarma: +44.00₼", minute = 2)
        assertThat(entries()).hasSize(2)
    }

    @Test fun money_back_for_a_payment_that_was_skipped_is_left_out_too() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        bank.skip(waiting().single().id)
        says("Geri qaytarma: +18.50₼", minute = 1)
        assertThat(items()).isEmpty()
    }

    @Test fun a_payment_saved_as_a_debt_asks_without_an_entry_to_delete() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        bank.markAddedAsDebt(waiting().single().id)
        says("Ləğv edildi: 18.50₼", minute = 1)
        val asked = items().single()
        assertThat(asked.entry.isCancellation).isTrue()
        assertThat(asked.cancelled!!.entry).isNull()
        assertThat(bank.deleteCancelled(asked)).isNull()
        bank.skip(asked.entry.id)
        assertThat(waiting()).isEmpty()
    }
}

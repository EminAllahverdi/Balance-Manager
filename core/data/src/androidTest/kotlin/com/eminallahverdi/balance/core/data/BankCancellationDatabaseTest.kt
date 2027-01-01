package com.eminallahverdi.balance.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eminallahverdi.balance.core.database.BalanceDatabase
import com.eminallahverdi.balance.core.database.entity.AccountEntity
import com.eminallahverdi.balance.core.datastore.UserPreferencesRepository
import com.eminallahverdi.balance.core.model.PendingStatus
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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
    private lateinit var bank: BankAlertRepository

    @Before fun setUp() = runBlocking<Unit> {
        db = Room.inMemoryDatabaseBuilder(context, BalanceDatabase::class.java).build()
        val catalog = CatalogRepository(db, db.personDao(), db.categoryDao(), db.accountDao(), db.merchantDao(), db.transactionDao(), db.recurringPaymentDao(), db.debtDao(), db.plannedPaymentDao())
        val transactions = TransactionRepository(db.transactionDao(), db.merchantDao(), db.debtDao(), catalog)
        val preferences = UserPreferencesRepository(PreferenceDataStoreFactory.create(scope = scope) { file })
        bank = BankAlertRepository(db, db.pendingEntryDao(), db.merchantDao(), transactions, catalog, RecurringRepository(db.recurringPaymentDao(), transactions), preferences)
        db.accountDao().upsert(AccountEntity(name = "Card", type = "DEBIT_CARD", icon = "credit_card", color = 0))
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

    private suspend fun waiting() = bank.items(noon).first().filter { it.entry.status == PendingStatus.WAITING }.map { it.entry }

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

    @Test fun a_payment_already_added_keeps_its_cancellation_on_the_page() = runBlocking<Unit> {
        says("Ödəniş: -18.50₼", minute = 0)
        bank.markAddedAsDebt(waiting().single().id)
        says("Ləğv edildi: 18.50₼", minute = 1)
        assertThat(waiting()).hasSize(1)
    }
}

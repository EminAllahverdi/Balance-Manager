package com.eminallahverdi.balance.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eminallahverdi.balance.core.database.BalanceDatabase
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.Receipt
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/** One receipt has two IDs: the printed one, and a longer one in its QR code that starts with it. Both here are invented. */
@RunWith(AndroidJUnit4::class)
class ReceiptDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun a_receipt_added_by_its_code_or_its_printed_id_is_the_same_one() = runBlocking<Unit> {
        val printed = "7MbR5E7xNh2Y"
        val inCode = printed + "aBcDeFgH1234iJkLmNoP5678qRsTuVwX"
        for ((saved, asked) in listOf(inCode to printed, printed to inCode, printed to printed)) {
            val db = Room.inMemoryDatabaseBuilder(context, BalanceDatabase::class.java).build()
            val receipts = ReceiptRepository(db, db.receiptDao(), Dispatchers.IO)
            receipts.save(Receipt(0, "Yashil Bazar", LocalDate.of(2026, 12, 20), Money(5_00), saved, emptyList()))
            assertThat(receipts.exists(asked)).isTrue()
            assertThat(receipts.exists("8MbR5E7xNh2Y")).isFalse()
            db.close()
        }
    }
}

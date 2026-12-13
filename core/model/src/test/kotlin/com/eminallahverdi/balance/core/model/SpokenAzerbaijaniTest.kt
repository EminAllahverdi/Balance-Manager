package com.eminallahverdi.balance.core.model

import com.eminallahverdi.balance.core.model.SpokenLanguage.AZERBAIJANI
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Sentences as an Azerbaijani recogniser writes them, against names kept in English, as many users keep them. */
class SpokenAzerbaijaniTest {
    private val e = CategoryType.EXPENSE
    private val groceries = Category(1, "Groceries", e, icon = "shopping_cart", color = 0, defaultPersonId = 3)
    private val shopping = Category(2, "Shopping", e, icon = "shopping_bag", color = 0, defaultPersonId = 1)
    private val food = Category(3, "Food out", e, icon = "restaurant", color = 0, defaultPersonId = 1)
    private val lunch = Category(31, "Lunch", e, parentId = 3, icon = "lunch_dining", color = 0)
    private val salary = Category(9, "Salary", CategoryType.INCOME, icon = "payments", color = 0, defaultPersonId = 1)
    private val names = SpokenNames(
        categories = listOf(groceries, shopping, food, lunch, salary),
        people = listOf(Person(1, "Alex", 0, sortOrder = 0), Person(3, "Family", 0, sortOrder = 1)),
        accounts = listOf(
            Account(1, "Card", AccountType.DEBIT_CARD, "credit_card", 0),
            Account(2, "Cash", AccountType.CASH, "payments", 0),
        ),
        merchants = listOf(
            Merchant(1, "Bravo", lastCategoryId = 1, lastAccountId = 1, lastPersonId = 3, useCount = 30),
            Merchant(2, "Mall", lastCategoryId = 2, lastAccountId = 1, lastPersonId = 1, useCount = 4),
        ),
        categoryUse = mapOf(1L to 40, 2L to 5),
    )

    private fun az(text: String, with: SpokenNames = names) = parseSpokenEntry(text, with, AZERBAIJANI)

    @Test fun `alış-veriş is the groceries used most, however it's written`() {
        listOf("50 AZN alış-veriş üçün xərc əlavə et", "50 azn alış veriş üçün xərc əlavə et", "alışverişə 50 manat").forEach {
            val spoken = az(it)
            assertThat(spoken.amount).isEqualTo(Money(50_00))
            assertThat(spoken.categoryId).isEqualTo(1)
            assertThat(spoken.kind).isEqualTo(TransactionKind.EXPENSE)
            assertThat(spoken.merchant).isNull()
        }
    }

    @Test fun `the shop decides what alış-veriş was`() {
        assertThat(az("Bravodan alış-veriş 20 manat").categoryId).isEqualTo(1)
        assertThat(az("Malldan alış-veriş 20 manat").categoryId).isEqualTo(2)
    }

    @Test fun `a name said exactly beats the shop`() {
        assertThat(az("Bravodan shopping 20 manat").categoryId).isEqualTo(2)
    }

    @Test fun `an English name said the Azerbaijani way, and cash however it's written`() {
        val spoken = az("lanç üçün 5 manat nəğd ödədim")
        assertThat(spoken.amount).isEqualTo(Money(5_00))
        assertThat(spoken.categoryId).isEqualTo(31)
        assertThat(spoken.accountId).isEqualTo(2)
        assertThat(spoken.personId).isEqualTo(1)
        assertThat(az("şoppinqə 30 manat").categoryId).isEqualTo(2)
        assertThat(az("qroseri 12 manat kartla").let { it.categoryId to it.accountId }).isEqualTo(1L to 1L)
    }

    @Test fun `amounts with tam, yarım and qəpik`() {
        assertThat(az("5 tam onda 4 manat").amount).isEqualTo(Money(5_40))
        assertThat(az("beş tam onda dörd manat").amount).isEqualTo(Money(5_40))
        assertThat(az("iki tam yüzdə on beş manat").amount).isEqualTo(Money(2_15))
        assertThat(az("5 tam 45 manat").amount).isEqualTo(Money(5_45))
        assertThat(az("20 manat 50 qəpik").amount).isEqualTo(Money(20_50))
        assertThat(az("beş yarım manat").amount).isEqualTo(Money(5_50))
        assertThat(az("on manat yarım").amount).isEqualTo(Money(10_50))
        assertThat(az("50 qəpik").amount).isEqualTo(Money(50))
    }

    @Test fun `words that say what to do never become a shop`() {
        assertThat(az("hesabımdan 10 manat xərc yaz").merchant).isNull()
        assertThat(az("10 manat ödəniş əlavə et").merchant).isNull()
    }

    @Test fun `a kind of place is not a shop`() {
        val spoken = az("kafedə 5 tam onda 4 manat nəğd ödədim")
        assertThat(spoken.merchant).isNull()
        assertThat(spoken.amount).isEqualTo(Money(5_40))
        assertThat(az("marketdən 12 manat").let { it.merchant to it.categoryId }).isEqualTo(null to 1L)
    }

    @Test fun `income said in Azerbaijani`() {
        assertThat(az("maaş gəldi 1500 manat").let { it.kind to it.categoryId }).isEqualTo(TransactionKind.INCOME to 9L)
        assertThat(az("100 manat qazandım").kind).isEqualTo(TransactionKind.INCOME)
    }

    @Test fun `of the recogniser's guesses, the one that names the most`() {
        val (said, spoken) = parseBestSpokenEntry(listOf("50 a z n alış", "50 AZN alış-veriş nəğd", "elli"), names, AZERBAIJANI)!!
        assertThat(said).isEqualTo("50 AZN alış-veriş nəğd")
        assertThat(spoken.categoryId).isEqualTo(1)
        assertThat(spoken.accountId).isEqualTo(2)
    }

    @Test fun `alike guesses keep the one the recogniser was surest of`() {
        assertThat(parseBestSpokenEntry(listOf("Bravo 5 manat", "Bravo 6 manat"), names, AZERBAIJANI)!!.first).isEqualTo("Bravo 5 manat")
    }
}

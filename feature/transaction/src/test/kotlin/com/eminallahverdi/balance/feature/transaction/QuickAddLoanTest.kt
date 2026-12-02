package com.eminallahverdi.balance.feature.transaction

import com.eminallahverdi.balance.core.model.Account
import com.eminallahverdi.balance.core.model.AccountType
import com.eminallahverdi.balance.core.model.Category
import com.eminallahverdi.balance.core.model.CategoryType
import com.eminallahverdi.balance.core.model.LoanTerms
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.Person
import com.eminallahverdi.balance.core.model.RecurringFrequency
import com.eminallahverdi.balance.core.model.RecurringPayment
import com.eminallahverdi.balance.core.model.TransactionKind
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

/** Picking which loan a payment pays, in a category any user made: nothing has to be set up as a loan category. */
class QuickAddLoanTest {
    private val loans = Category(1, "Loans", CategoryType.EXPENSE, icon = "account_balance", color = 0)
    private val car = Category(2, "Car", CategoryType.EXPENSE, icon = "directions_car", color = 0)
    private val carLoan = Category(3, "Car loan", CategoryType.EXPENSE, parentId = 2, icon = "account_balance", color = 0)
    private val card = Account(1, "Card", AccountType.DEBIT_CARD, "payments", 0)
    private val cash = Account(2, "Cash", AccountType.CASH, "payments", 0)
    private val me = Person(1, "Me", 0)

    private fun loan(id: Long, name: String, categoryId: Long, made: Int, left: Int, monthly: Long, last: Long? = null) = RecurringPayment(
        id, name, Money(monthly), accountId = 2, categoryId = categoryId, personId = 1, RecurringFrequency.MONTHLY, LocalDate.of(2027, 1, 1),
        loan = LoanTerms(made, left, last?.let(::Money)),
    )

    private val atb = loan(1, "ATB loan", 1, made = 6, left = 30, monthly = 168_829)
    private val school = loan(2, "School loan", 1, made = 6, left = 6, monthly = 100_000, last = 50_000)
    private val carPayments = loan(3, "Car", 3, made = 1, left = 11, monthly = 30_000)

    private val state = QuickAddUiState(
        loading = false, step = QuickAddStep.ENTRY, kind = TransactionKind.EXPENSE, allCategories = listOf(loans, car, carLoan),
        accounts = listOf(card, cash), accountId = 1, people = listOf(me), loans = listOf(atb, school, carPayments),
    )

    @Test fun `a category's loans are offered, and a parent's take in its sub-categories'`() {
        assertThat(state.copy(categoryId = 1).loansHere).containsExactly(atb, school).inOrder()
        assertThat(state.copy(categoryId = 2).loansHere).containsExactly(carPayments)
    }

    @Test fun `none outside spending, or in a category without loans`() {
        assertThat(state.copy(categoryId = 1, kind = TransactionKind.INCOME).loansHere).isEmpty()
        assertThat(state.copy(categoryId = 9).loansHere).isEmpty()
    }

    @Test fun `picking one names it and fills in its payment, account and sub-category`() {
        val picked = state.copy(categoryId = 2).withLoan(carPayments)
        assertThat(picked.merchant).isEqualTo("Car")
        assertThat(picked.amountText).isEqualTo("300")
        assertThat(picked.accountId).isEqualTo(2)
        assertThat(picked.subCategoryId).isEqualTo(3)
        assertThat(picked.pickedLoan).isEqualTo(carPayments)
    }

    @Test fun `picking it again clears it`() {
        val picked = state.copy(categoryId = 1).withLoan(school)
        assertThat(picked.withLoan(school).pickedLoan).isNull()
    }

    @Test fun `it says which payment it is and what's left after it`() {
        val facts = loanPaymentFacts(school, Money(100_000))!!
        assertThat(facts.first).isEqualTo(7 to 12)
        assertThat(facts.second).isEqualTo(Money(450_000))
    }
}

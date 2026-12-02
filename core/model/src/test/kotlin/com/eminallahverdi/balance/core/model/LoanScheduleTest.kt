package com.eminallahverdi.balance.core.model

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

/** A loan's page: what's next, what's to come and what's paid, matched to the entries that paid it. Made-up figures. */
class LoanScheduleTest {
    private val card = Account(1, "Card", AccountType.DEBIT_CARD, "payments", 0)
    private val school = RecurringPayment(
        1, "School loan", Money(100_000), accountId = 1, categoryId = 5, personId = null, RecurringFrequency.MONTHLY, LocalDate.of(2027, 1, 1),
        loan = LoanTerms(paymentsMade = 6, paymentsLeft = 6, principal = Money(1_150_000), annualRateBp = 0),
    )

    private fun paid(on: LocalDate, merchant: String? = "School loan", categoryId: Long = 5, id: Long = on.toEpochDay()) = TransactionDetails(
        Transaction(id, TransactionKind.EXPENSE, Money(100_000), on, 1, categoryId = categoryId), card, null, null, null, null, merchant?.let { Merchant(id, it) },
    )

    @Test fun `next, to come and the last at its own amount`() {
        val s = loanSchedule(school, emptyList(), aloneInCategory = true)
        assertThat(s.next).isEqualTo(LoanInstalment(7, LocalDate.of(2027, 1, 1), Money(100_000)))
        assertThat(s.toCome.map { it.number }).containsExactly(8, 9, 10, 11, 12).inOrder()
        assertThat(s.toCome.last()).isEqualTo(LoanInstalment(12, LocalDate.of(2027, 6, 1), Money(50_000)))
    }

    @Test fun `paid ones are matched to their entries, newest first, and older ones were paid before`() {
        val entries = listOf(paid(LocalDate.of(2026, 11, 2)), paid(LocalDate.of(2026, 12, 1)), paid(LocalDate.of(2026, 10, 1)))
        val s = loanSchedule(school, entries, aloneInCategory = true)
        assertThat(s.paid.map { it.number }).containsExactly(6, 5, 4, 3, 2, 1).inOrder()
        assertThat(s.paid[0].paidBy?.transaction?.date).isEqualTo(LocalDate.of(2026, 12, 1))
        assertThat(s.paid[0].due).isEqualTo(LocalDate.of(2026, 12, 1))
        assertThat(s.paid[2].paidBy?.transaction?.date).isEqualTo(LocalDate.of(2026, 10, 1))
        assertThat(s.paid.drop(3).all { it.paidBefore }).isTrue()
    }

    @Test fun `with another loan in its category, only entries naming it are its payments`() {
        val entries = listOf(paid(LocalDate.of(2026, 12, 1), merchant = null), paid(LocalDate.of(2026, 11, 1)))
        val s = loanSchedule(school, entries, aloneInCategory = false)
        assertThat(s.paid.count { it.paidBy != null }).isEqualTo(1)
        assertThat(loanSchedule(school, entries, aloneInCategory = true).paid.count { it.paidBy != null }).isEqualTo(2)
    }

    @Test fun `a day past the month's end falls on its last day`() {
        val on31 = school.copy(nextDate = LocalDate.of(2027, 1, 31), anchorDay = 31)
        assertThat(loanSchedule(on31, emptyList(), true).toCome.first().due).isEqualTo(LocalDate.of(2027, 2, 28))
    }

    @Test fun `a payment on the 2nd or the 30th counts towards one due on the 7th, and one earlier moves it by itself`() {
        val on7th = school.copy(nextDate = LocalDate.of(2027, 1, 7), anchorDay = 7)
        val entry = { on: LocalDate -> paid(on) }
        assertThat(on7th.isLoggedBy(entry(LocalDate.of(2027, 1, 2)), aloneInCategory = false)).isTrue()
        assertThat(on7th.isLoggedBy(entry(LocalDate.of(2026, 12, 30)), aloneInCategory = false)).isTrue()
        assertThat(on7th.isPaidEarlyBy(LocalDate.of(2026, 12, 30))).isFalse()
        assertThat(on7th.isPaidEarlyBy(LocalDate.of(2026, 12, 20))).isTrue()
        // Once moved on, the early entry sits before the next payment's days, so it can't count again.
        assertThat(on7th.logged().isLoggedBy(entry(LocalDate.of(2026, 12, 20)), aloneInCategory = false)).isFalse()
    }
}

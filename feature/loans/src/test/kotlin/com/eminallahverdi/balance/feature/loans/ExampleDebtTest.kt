package com.eminallahverdi.balance.feature.loans

import com.eminallahverdi.balance.core.model.Money
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class ExampleDebtTest {
    @Test fun `the made-up debt is one loan, all of it still owed, so its card has the one button`() {
        val example = exampleDebt(LocalDate.of(2027, 1, 2))
        assertThat(example.debts).hasSize(1)
        assertThat(example.debts.single().debt.isPlainLoan).isTrue()
        assertThat(example.total).isEqualTo(Money(40_00))
        assertThat(listOf(example.debts.single()).groupedByPerson()).containsExactly(example)
    }
}

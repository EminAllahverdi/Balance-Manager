package com.eminallahverdi.balance.feature.loans

import com.eminallahverdi.balance.core.model.Money
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

/** The keypad and name chips on a debt's page, with invented names. */
class DebtPagesTest {
    private fun keys(vararg k: Char) = k.fold("") { text, key -> typedAmount(text, key) }

    @Test fun `the keypad types an amount the way quick add does`() {
        assertThat(keys('1', '5', '.', '4', '0')).isEqualTo("15.40")
        assertThat(keys('.', '5')).isEqualTo("0.5")
        assertThat(keys('0', '7')).isEqualTo("7")
        assertThat(keys('1', '.', '2', '.', '3', '4', '5')).isEqualTo("1.23")
        assertThat(keys(*"12345678901".toCharArray())).isEqualTo("1234567890")
    }

    @Test fun `picking names on a bill adds and removes them, whatever their case`() {
        assertThat(toggledName("", "Leyla")).isEqualTo("Leyla")
        assertThat(toggledName("Leyla", "Murad")).isEqualTo("Leyla and Murad")
        assertThat(toggledName("Leyla, Murad and Kamal", "murad")).isEqualTo("Leyla and Kamal")
        assertThat(toggledName("Leyla", "Leyla")).isEqualTo("")
    }

    @Test fun `a loan already running moves no money and keeps what was paid back`() {
        val draft = DebtDraft(kind = DebtKind.LENT, counterparty = "Leyla", amountText = "1000", running = true, paidBeforeText = "400", paymentsLeftText = "6", accountId = 3, date = LocalDate.of(2026, 12, 19))
        assertThat(draft.canSave).isTrue()
        assertThat(draft.openingAccount).isNull()
        assertThat(draft.left).isEqualTo(Money(600_00))
        assertThat(draft.monthly).isEqualTo(Money(100_00))
        assertThat(draft.toDebt()!!.paidBefore).isEqualTo(Money(400_00))
    }

    @Test fun `paying back all of a running loan before adding it can't be saved`() {
        val draft = DebtDraft(kind = DebtKind.BORROWED, counterparty = "Murad", amountText = "300", running = true, paidBeforeText = "300", date = LocalDate.of(2026, 12, 19))
        assertThat(draft.left).isNull()
        assertThat(draft.canSave).isFalse()
    }

    @Test fun `money borrowed today comes into the account picked`() {
        val draft = DebtDraft(kind = DebtKind.BORROWED, counterparty = "Murad", amountText = "300", paymentsLeftText = "3", accountId = 3, date = LocalDate.of(2026, 12, 19))
        assertThat(draft.openingAccount).isEqualTo(3L)
        assertThat(draft.monthly).isEqualTo(Money(100_00))
    }
}

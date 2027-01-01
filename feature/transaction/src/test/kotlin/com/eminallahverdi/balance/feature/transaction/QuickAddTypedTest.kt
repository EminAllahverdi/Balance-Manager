package com.eminallahverdi.balance.feature.transaction

import com.eminallahverdi.balance.core.data.Suggestion
import com.eminallahverdi.balance.core.model.Account
import com.eminallahverdi.balance.core.model.AccountType
import com.eminallahverdi.balance.core.model.Category
import com.eminallahverdi.balance.core.model.CategoryType
import com.eminallahverdi.balance.core.model.Debt
import com.eminallahverdi.balance.core.model.DebtBalance
import com.eminallahverdi.balance.core.model.DebtDirection
import com.eminallahverdi.balance.core.model.DebtType
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.OwedTo
import com.eminallahverdi.balance.core.model.Person
import com.eminallahverdi.balance.core.model.Transaction
import com.eminallahverdi.balance.core.model.TransactionKind
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

/** Whether closing quick add asks first, and the sub-category named while adding. */
class QuickAddTypedTest {
    private val food = Category(1, "Food out", CategoryType.EXPENSE, icon = "restaurant", color = 0)
    private val lunch = Category(2, "Lunch", CategoryType.EXPENSE, parentId = 1, icon = "restaurant", color = 0)
    private val health = Category(3, "Health", CategoryType.EXPENSE, icon = "medical_services", color = 0)
    private val opened = QuickAddUiState(loading = false, allCategories = listOf(food, lunch, health), categoryId = 1, step = QuickAddStep.ENTRY)
        .let { it.copy(typedAtStart = it.typed) }

    @Test fun `nothing typed closes without asking`() {
        assertThat(opened.hasUnsaved).isFalse()
    }

    @Test fun `an amount, a shop or a note typed asks first`() {
        assertThat(opened.copy(amountText = "12").hasUnsaved).isTrue()
        assertThat(opened.copy(merchant = "Cafe").hasUnsaved).isTrue()
        assertThat(opened.copy(note = "with friends").hasUnsaved).isTrue()
    }

    @Test fun `typing back to what it was is nothing typed`() {
        val filled = opened.copy(amountText = "9.10").let { it.copy(typedAtStart = it.typed) }
        assertThat(filled.copy(amountText = "5").hasUnsaved).isTrue()
        assertThat(filled.copy(amountText = "9.10").hasUnsaved).isFalse()
    }

    /** What the category was last used with, filled in by the app once it's picked. */
    private val usual = Suggestion(subCategoryId = 2, merchantName = "Cafe", personId = 1, accountId = 1, recentMerchants = listOf("Cafe"))
    private val fromGrid = QuickAddUiState(
        loading = false,
        allCategories = listOf(food, lunch, health),
        people = listOf(Person(1, "Leyla", 0), Person(2, "Murad", 0)),
        accounts = listOf(Account(1, "Card", AccountType.DEBIT_CARD, icon = "credit_card", color = 0), Account(2, "Cash", AccountType.CASH, icon = "payments", color = 0)),
        personId = 2,
        accountId = 2,
    ).let { it.copy(typedAtStart = it.typed) }
    private val picked = fromGrid.copy(categoryId = 1, step = QuickAddStep.ENTRY, pickedFromGrid = true).byApp { withSuggestion(usual) }

    @Test fun `picking a category asks nothing, though the app filled in its usual shop, person and account`() {
        assertThat(picked.merchant).isEqualTo("Cafe")
        assertThat(picked.personId).isEqualTo(1)
        assertThat(picked.subCategoryId).isEqualTo(2)
        assertThat(picked.hasUnsaved).isFalse()
        assertThat(picked.afterBack()!!.hasUnsaved).isFalse()
    }

    @Test fun `one change after the app filled it in asks`() {
        assertThat(picked.copy(amountText = "4").hasUnsaved).isTrue()
        assertThat(picked.copy(merchant = "").hasUnsaved).isTrue()
        assertThat(picked.copy(personId = 2).hasUnsaved).isTrue()
        assertThat(picked.withAccount(2).hasUnsaved).isTrue()
        assertThat(picked.copy(date = picked.date.minusDays(1)).hasUnsaved).isTrue()
        assertThat(picked.withSubCategory(null).hasUnsaved).isTrue()
    }

    @Test fun `what was typed still counts after another category is picked`() {
        val other = picked.copy(amountText = "4", categoryId = 3).byApp { withSuggestion(Suggestion(null, "Pharmacy", 2, 2, emptyList())) }
        assertThat(other.merchant).isEqualTo("Pharmacy")
        assertThat(other.hasUnsaved).isTrue()
        assertThat(other.copy(amountText = "").hasUnsaved).isFalse()
    }

    /** Someone owed 20, with nothing paid back yet. */
    private val owed = OwedTo("Kamal", DebtDirection.I_OWE, listOf(DebtBalance(Debt(1, "Kamal", DebtDirection.I_OWE, Money(2_000), date = LocalDate.of(2026, 12, 1)), paid = Money.ZERO)))

    @Test fun `paying someone back fills in what's left, which is nothing to lose`() {
        val debts = fromGrid.byApp { withKind(TransactionKind.DEBT) }
        val paying = debts.byApp { payingBack(owed) }
        assertThat(paying.amountText).isEqualTo("20")
        assertThat(paying.hasUnsaved).isFalse()
        assertThat(paying.copy(amountText = "5").hasUnsaved).isTrue()
        assertThat(paying.afterBack()!!.hasUnsaved).isFalse()
    }

    @Test fun `switching tabs and picking a kind of debt is nothing to lose, a name is`() {
        val lent = fromGrid.byApp { withKind(TransactionKind.DEBT) }.byApp { withDebt(DebtType.LENT) }
        assertThat(lent.hasUnsaved).isFalse()
        assertThat(lent.copy(debt = lent.debt!!.copy(who = "Kamal")).hasUnsaved).isTrue()
    }

    @Test fun `a new category on an entry being changed is a change`() {
        val entry = Transaction(7, TransactionKind.EXPENSE, Money(440), LocalDate.of(2026, 12, 1), accountId = 1, categoryId = 1)
        val changing = fromGrid.copy(editing = entry, categoryId = 1).let { it.copy(typedAtStart = it.typed) }
        assertThat(changing.hasUnsaved).isFalse()
        assertThat(changing.copy(categoryId = 3).hasUnsaved).isTrue()
    }

    @Test fun `once saved it never asks`() {
        assertThat(opened.copy(amountText = "12", saved = true).hasUnsaved).isFalse()
    }

    @Test fun `a new sub-category asks first too`() {
        assertThat(opened.copy(newSub = NewSubCategory(1, "Coffee")).hasUnsaved).isTrue()
    }

    @Test fun `any picked category offers sub-categories, even with none yet`() {
        assertThat(opened.offersSubCategories).isTrue()
        assertThat(opened.copy(categoryId = 3).offersSubCategories).isTrue()
        assertThat(opened.copy(categoryId = null).offersSubCategories).isFalse()
    }

    @Test fun `a name already there is offered, not added again`() {
        val typing = opened.copy(subTyped = "lun")
        assertThat(typing.subMatches).containsExactly(lunch)
        assertThat(typing.isNewSub).isTrue()
        assertThat(opened.copy(subTyped = "LUNCH ").isNewSub).isFalse()
    }

    @Test fun `Done takes what's typed and never saves the entry`() {
        val coffee = opened.copy(typing = QuickAddText.SUB_CATEGORY, subTyped = " Coffee ").doneTyping()
        assertThat(coffee.newSubName).isEqualTo("Coffee")
        assertThat(coffee.typing).isNull()
        assertThat(coffee.saved).isFalse()
        assertThat(opened.copy(typing = QuickAddText.SUB_CATEGORY, subTyped = "lunch").doneTyping().subCategoryId).isEqualTo(2)
        // Nothing typed: the sub-category picked before stays.
        assertThat(opened.copy(typing = QuickAddText.SUB_CATEGORY, subCategoryId = 2).doneTyping().subCategoryId).isEqualTo(2)
        val note = opened.copy(typing = QuickAddText.NOTE, note = "with friends").doneTyping()
        assertThat(note.note).isEqualTo("with friends")
        assertThat(note.saved).isFalse()
    }

    @Test fun `Back takes what's typed, as Done does`() {
        assertThat(opened.copy(typing = QuickAddText.SUB_CATEGORY, subTyped = "Coffee").afterBack()!!.newSubName).isEqualTo("Coffee")
    }

    @Test fun `people are added to a bill one at a time, and the split follows`() {
        val bill = opened.copy(amountText = "90", debt = QuickDebt(DebtType.PAID_FOR_OTHERS), typing = QuickAddText.NAME)
        assertThat(bill.debt!!.shareOf(Money(90_00))).isEqualTo(Money.ZERO)
        val one = bill.copy(debt = bill.debt!!.plus(listOf("Leyla"), known = emptyList()))
        assertThat(one.debt!!.shareOf(Money(90_00))).isEqualTo(Money(45_00))
        // Murad was typed and not added yet when the keyboard went.
        val two = one.copy(debt = one.debt!!.copy(nameTyped = "Murad")).doneTyping()
        assertThat(two.debt!!.names).containsExactly("Leyla", "Murad").inOrder()
        assertThat(two.debt!!.nameTyped).isEmpty()
        assertThat(two.debt!!.shareOf(Money(90_00))).isEqualTo(Money(30_00))
        assertThat(two.debt!!.copy(splitEvenly = false).shareOf(Money(90_00))).isEqualTo(Money.ZERO)
    }

    @Test fun `a new sub-category belongs to the category it was named under`() {
        val named = opened.copy(newSub = NewSubCategory(1, "Coffee"))
        assertThat(named.newSubName).isEqualTo("Coffee")
        assertThat(named.copy(categoryId = 3).newSubName).isNull()
    }
}

package com.eminallahverdi.balance.feature.transaction

import com.eminallahverdi.balance.core.model.Category
import com.eminallahverdi.balance.core.model.CategoryType
import com.google.common.truth.Truth.assertThat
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

    @Test fun `a new sub-category belongs to the category it was named under`() {
        val named = opened.copy(newSub = NewSubCategory(1, "Coffee"))
        assertThat(named.newSubName).isEqualTo("Coffee")
        assertThat(named.copy(categoryId = 3).newSubName).isNull()
    }
}

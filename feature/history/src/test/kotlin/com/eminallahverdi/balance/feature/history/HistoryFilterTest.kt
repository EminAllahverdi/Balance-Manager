package com.eminallahverdi.balance.feature.history

import com.eminallahverdi.balance.core.common.DateLabels
import com.eminallahverdi.balance.core.common.rawText
import com.eminallahverdi.balance.core.common.uiText
import com.eminallahverdi.balance.core.designsystem.component.label
import com.eminallahverdi.balance.core.model.Account
import com.eminallahverdi.balance.core.model.AccountType
import com.eminallahverdi.balance.core.model.Category
import com.eminallahverdi.balance.core.model.CategoryType
import com.eminallahverdi.balance.core.model.DateRange
import com.eminallahverdi.balance.core.model.Debt
import com.eminallahverdi.balance.core.model.DebtDirection
import com.eminallahverdi.balance.core.model.DebtEntryRole
import com.eminallahverdi.balance.core.model.Merchant
import com.eminallahverdi.balance.core.model.Money
import com.eminallahverdi.balance.core.model.Person
import com.eminallahverdi.balance.core.model.Transaction
import com.eminallahverdi.balance.core.model.TransactionDetails
import com.eminallahverdi.balance.core.model.TransactionKind
import com.eminallahverdi.balance.core.model.sum
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Test

class HistoryFilterTest {
    private val card = Account(1, "Card", AccountType.DEBIT_CARD, "payments", 0)
    private val cash = Account(2, "Cash", AccountType.CASH, "payments", 0)
    private val me = Person(1, "Me", 0)
    private val transport = Category(10, "Transport", CategoryType.EXPENSE, icon = "local_taxi", color = 0xFF111111)
    private val taxi = Category(11, "Taxi", CategoryType.EXPENSE, parentId = 10, icon = "local_taxi", color = 0xFF111111)
    private val bolt = Merchant(1, "Bolt")

    private fun row(
        amount: Long = 770,
        kind: TransactionKind = TransactionKind.EXPENSE,
        category: Category? = taxi,
        parent: Category? = transport,
        toAccount: Account? = null,
        note: String = "",
        merchant: Merchant? = bolt,
    ) = TransactionDetails(
        transaction = Transaction(1, kind, Money(amount), LocalDate.of(2026, 10, 31), accountId = card.id, toAccountId = toAccount?.id, note = note),
        account = card,
        toAccount = toAccount,
        category = category,
        parentCategory = parent,
        person = me,
        merchant = merchant,
    )

    @Test fun `opens on this month with nothing narrowed by default`() {
        val filter = initialFilter(month = null, categoryId = null, personId = null)
        assertThat(filter).isEqualTo(HistoryFilter())
    }

    @Test fun `all the transfers start on all time, and keep only transfers`() {
        val filter = initialFilter(month = null, categoryId = null, personId = null, kind = "TRANSFER")
        assertThat(filter.month).isNull()
        assertThat(filter.kind).isEqualTo(TransactionKind.TRANSFER)
        assertThat(filter.matches(row(kind = TransactionKind.TRANSFER, category = null, parent = null, toAccount = cash))).isTrue()
        assertThat(filter.matches(row())).isFalse()
        assertThat(filter.emptyMessage(YearMonth.now())).isEqualTo(uiText(R.string.history_no_transfers_yet))
    }

    @Test fun `a list of only transfers totals what moved`() {
        val moves = listOf(row(500_00, TransactionKind.TRANSFER, null, null, cash), row(250_00, TransactionKind.TRANSFER, null, null, cash))
        assertThat(moves.headlineTotal()).isEqualTo(Money(750_00))
        assertThat(moves.hasSpending()).isFalse()
    }

    @Test fun `opens on what was tapped on Home`() {
        val filter = initialFilter(month = "2026-10", categoryId = transport.id, personId = me.id)
        assertThat(filter.month).isEqualTo(YearMonth.of(2026, 10))
        assertThat(filter.categoryId).isEqualTo(transport.id)
        assertThat(filter.personId).isEqualTo(me.id)
        assertThat(filter.matches(row())).isTrue()
    }

    @Test fun `an empty list says what's actually true`() {
        val now = YearMonth.of(2026, 11)
        assertThat(HistoryFilter(month = null).emptyMessage(now)).isEqualTo(uiText(R.string.history_nothing_yet_first))
        assertThat(HistoryFilter(month = now).emptyMessage(now)).isEqualTo(uiText(R.string.history_nothing_this_month))
        assertThat(HistoryFilter(month = YearMonth.of(2025, 10)).emptyMessage(now)).isEqualTo(uiText(R.string.history_nothing_in, "October 2025"))
        assertThat(HistoryFilter(month = YearMonth.of(2025, 10), personId = 1).emptyMessage(now)).isEqualTo(uiText(R.string.history_nothing_matches))
    }

    @Test fun `search finds merchant, category, note and amount`() {
        val r = row(amount = 123450, note = "airport")
        assertThat(HistoryFilter(query = "BOLT").matches(r)).isTrue()
        assertThat(HistoryFilter(query = "taxi").matches(r)).isTrue()
        assertThat(HistoryFilter(query = "airport").matches(r)).isTrue()
        assertThat(HistoryFilter(query = "1234.50").matches(r)).isTrue()
        assertThat(HistoryFilter(query = "1234,5").matches(r)).isTrue()
        assertThat(HistoryFilter(query = "zara").matches(r)).isFalse()
    }

    @Test fun `category filter includes its sub-categories`() {
        assertThat(HistoryFilter(categoryId = transport.id).matches(row())).isTrue()
        assertThat(HistoryFilter(categoryId = taxi.id).matches(row())).isTrue()
        assertThat(HistoryFilter(categoryId = 99).matches(row())).isFalse()
    }

    @Test fun `account filter finds both sides of a transfer`() {
        val transfer = row(kind = TransactionKind.TRANSFER, category = null, parent = null, toAccount = cash)
        assertThat(HistoryFilter(accountId = cash.id).matches(transfer)).isTrue()
        assertThat(HistoryFilter(accountId = card.id).matches(transfer)).isTrue()
        assertThat(HistoryFilter(accountId = cash.id).matches(row())).isFalse()
    }

    @Test fun `all filters must match`() {
        assertThat(HistoryFilter(personId = me.id, query = "bolt").matches(row())).isTrue()
        assertThat(HistoryFilter(personId = 2, query = "bolt").matches(row())).isFalse()
    }

    @Test fun `total is what was spent, leaving out income and transfers`() {
        val rows = listOf(row(770), row(1000, TransactionKind.INCOME), row(500, TransactionKind.TRANSFER, toAccount = cash))
        assertThat(rows.headlineTotal()).isEqualTo(Money(770))
    }

    @Test fun `total falls back to income when nothing was spent`() {
        assertThat(listOf(row(1000, TransactionKind.INCOME)).headlineTotal()).isEqualTo(Money(1000))
    }

    @Test fun `the eye leaves spending visible and hides the rest`() {
        assertThat(row(kind = TransactionKind.EXPENSE).isSensitive).isFalse()
        assertThat(row(kind = TransactionKind.INCOME).isSensitive).isTrue()
        assertThat(row(kind = TransactionKind.TRANSFER).isSensitive).isTrue()
        assertThat(row(kind = TransactionKind.ADJUSTMENT).isSensitive).isTrue()
    }

    @Test fun `a total counts as spending only when something was spent`() {
        assertThat(listOf(row(770), row(1000, TransactionKind.INCOME)).hasSpending()).isTrue()
        assertThat(listOf(row(1000, TransactionKind.INCOME)).hasSpending()).isFalse()
    }

    @Test fun `amounts carry their sign`() {
        assertThat(row(770).signedAmount()).isEqualTo("−₼7.70")
        assertThat(row(5000, TransactionKind.INCOME).signedAmount()).isEqualTo("+₼50.00")
        assertThat(row(500, TransactionKind.TRANSFER).signedAmount()).isEqualTo("₼5.00")
    }

    @Test fun `rows describe themselves`() {
        assertThat(row().title).isEqualTo(rawText("Bolt"))
        assertThat(row().meta).containsExactly(rawText("Transport"), rawText("Taxi"), rawText("Card")).inOrder()
        assertThat(row(kind = TransactionKind.TRANSFER, toAccount = cash).meta).containsExactly(rawText("Card → Cash"))
    }

    private val owed = Debt(1, "Sam", DebtDirection.I_OWE, Money(50_00), date = LocalDate.of(2026, 10, 1))
    private val lunch = owed.copy(id = 2, categoryId = taxi.id)

    private fun debtRow(debt: Debt, amount: Long, kind: TransactionKind = TransactionKind.DEBT, note: String = "") = row(amount, kind, category = null, parent = null, note = note)
        .let { it.copy(transaction = it.transaction.copy(debtId = debt.id), debt = debt, merchant = null) }

    @Test fun `debt entries say which way the money went, and neither is income or spending`() {
        val borrowed = debtRow(owed, 50_00)
        val paid = debtRow(owed, -15_00, note = "Rent")
        assertThat(borrowed.title).isEqualTo(DebtEntryRole.BORROWED_FROM.label("Sam"))
        assertThat(borrowed.signedAmount()).isEqualTo("+₼50.00")
        assertThat(paid.title).isEqualTo(DebtEntryRole.PAID_BACK_TO.label("Sam"))
        assertThat(paid.signedAmount()).isEqualTo("−₼15.00")
        assertThat(paid.meta).containsExactly(rawText("Card"), rawText("Rent")).inOrder()
        assertThat(borrowed.isSensitive).isTrue()
        assertThat(listOf(borrowed, paid).headlineTotal()).isEqualTo(Money.ZERO)
    }

    @Test fun `a debt paid back as an expense keeps its category and says who it went to`() {
        val paid = row(10_00, category = taxi, parent = transport).let { it.copy(transaction = it.transaction.copy(debtId = lunch.id), debt = lunch, merchant = null) }
        assertThat(paid.title).isEqualTo(rawText("Taxi"))
        assertThat(paid.meta).containsExactly(rawText("Transport"), rawText("Taxi"), DebtEntryRole.PAID_BACK_TO.label("Sam"), rawText("Card")).inOrder()
        assertThat(paid.isEditable).isTrue()
    }

    @Test fun `only payments can be taken back from the list, not what a debt began with`() {
        assertThat(debtRow(owed, -15_00).isRemovable).isTrue()
        assertThat(debtRow(owed, 50_00).isRemovable).isFalse()
        assertThat(debtRow(owed, 50_00).isEditable).isFalse()
    }

    @Test fun `deleting asks about the entry by name, amount and day`() {
        val today = LocalDate.of(2026, 10, 31)
        val removal = row().removal(hideAmounts = false, today = today)
        assertThat(removal.title).isEqualTo(R.string.history_delete_transaction_q)
        assertThat(removal.named).containsExactly(rawText("Bolt"), rawText("−₼7.70"), rawText("Today")).inOrder()
        assertThat(removal.action).isEqualTo(R.string.history_delete)
        assertThat(row().removal(hideAmounts = false, today = today.plusDays(5)).named).containsExactly(rawText("Bolt"), rawText("−₼7.70"), rawText("Sat 31 Oct")).inOrder()
    }

    @Test fun `the eye hides the amount in the question as it does on the row`() {
        val today = LocalDate.of(2026, 10, 31)
        assertThat(row().removal(hideAmounts = true, today = today).named).containsExactly(rawText("Bolt"), rawText("−₼7.70"), rawText("Today")).inOrder()
        assertThat(row(50_00, TransactionKind.INCOME).removal(hideAmounts = true, today = today).named).containsExactly(rawText("Bolt"), rawText("Today")).inOrder()
    }

    @Test fun `a debt payment is removed, and says the debt changes back`() {
        val removal = debtRow(owed, -15_00).removal(hideAmounts = false, today = LocalDate.of(2026, 10, 31))
        assertThat(removal.title).isEqualTo(R.string.history_remove_payment_q)
        assertThat(removal.named).containsExactly(DebtEntryRole.PAID_BACK_TO.label("Sam"), rawText("−₼15.00"), rawText("Today")).inOrder()
        assertThat(removal.consequence).isEqualTo(R.string.history_remove_payment_text)
        assertThat(removal.action).isEqualTo(R.string.history_remove)
    }

    @Test fun `search finds who a debt is with`() {
        assertThat(HistoryFilter(query = "sam").matches(debtRow(owed, 50_00))).isTrue()
    }

    @Test fun `a whole month from Reports reads as that month`() {
        val october = DateRange.month(YearMonth.of(2026, 10))
        val filter = initialFilter(null, transport.id, null, from = october.start.toEpochDay(), to = october.endInclusive.toEpochDay())
        assertThat(filter.month).isEqualTo(YearMonth.of(2026, 10))
        assertThat(filter.span).isNull()
        assertThat(filter.categoryId).isEqualTo(transport.id)
    }

    @Test fun `a week from Reports keeps its days, and names them`() {
        val week = DateRange(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1))
        val filter = initialFilter(null, transport.id, null, from = week.start.toEpochDay(), to = week.endInclusive.toEpochDay())
        assertThat(filter.month).isNull()
        assertThat(filter.range).isEqualTo(week)
        assertThat(filter.matches(row())).isTrue()
        val label = "${DateLabels.dayMonth(week.start)} – ${DateLabels.dayMonth(week.endInclusive)}".replace(' ', ' ').replace(" – ", " – ")
        assertThat(filter.periodLabel { it.toString() }).isEqualTo(label)
        assertThat(filter.copy(categoryId = null).emptyMessage(YearMonth.of(2026, 11))).isEqualTo(uiText(R.string.history_nothing_in, label))
    }

    @Test fun `a year from Reports is named by its number`() {
        val year = DateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31))
        assertThat(year.label()).isEqualTo("2026")
        assertThat(initialFilter(null, null, null, from = year.start.toEpochDay(), to = year.endInclusive.toEpochDay()).span).isEqualTo(year)
    }

    @Test fun `Clear goes back to this month with nothing narrowed, and keeps the search`() {
        val now = YearMonth.of(2026, 11)
        assertThat(HistoryFilter(month = now).canClear(now)).isFalse()
        val narrowed = HistoryFilter(month = YearMonth.of(2026, 9), span = DateRange(LocalDate.of(2026, 9, 7), LocalDate.of(2026, 9, 13)), query = "bolt", personId = me.id, categoryId = transport.id, accountId = card.id)
        assertThat(narrowed.canClear(now)).isTrue()
        assertThat(narrowed.cleared(now)).isEqualTo(HistoryFilter(month = now, query = "bolt"))
    }

    @Test fun `Clear on a list of only transfers keeps it to transfers, over all time`() {
        val transfers = initialFilter(null, null, null, kind = "TRANSFER")
        assertThat(transfers.canClear()).isFalse()
        assertThat(transfers.copy(accountId = card.id).cleared()).isEqualTo(transfers)
    }

    @Test fun `a category's ring splits it by sub-category, with its own entries as a part, in steady colours`() {
        val bus = Category(12, "Bus", CategoryType.EXPENSE, parentId = 10, icon = "directions_bus", color = 0xFF222222, sortOrder = 1)
        val all = listOf(transport, taxi, bus)
        val palette = listOf(0xFF111111, 0xFFAAAAAA, 0xFFBBBBBB)
        val ring = listOf(row(700), row(300), row(500, category = bus), row(200, category = transport, parent = null)).categoryRing(transport, all, palette, 0xFF000000)!!
        assertThat(ring.map { it.name }).containsExactly("Taxi", "Bus", "Transport").inOrder()
        assertThat(ring.map { it.amount }).containsExactly(Money(1_000), Money(500), Money(200)).inOrder()
        // Taxi kept Transport's colour, so it takes the palette's first that isn't Transport's; Bus has its own.
        assertThat(ring.map { it.color }).containsExactly(0xFFAAAAAA, 0xFF222222, 0xFF111111).inOrder()
        assertThat(ring.map { it.categoryId }).containsExactly(11L, 12L, 10L).inOrder()
        assertThat(splitsIntoSubCategories(transport, all)).isTrue()
    }

    @Test fun `with no category picked the ring is the categories at the top, and a list with no spending has none`() {
        val food = Category(20, "Food", CategoryType.EXPENSE, icon = "restaurant", color = 0xFF333333)
        val ring = listOf(row(700), row(200, category = food, parent = null), row(5_000, kind = TransactionKind.INCOME)).categoryRing(null, listOf(transport, taxi, food), listOf(0xFFAAAAAA), 0)!!
        assertThat(ring.map { it.name to it.color }).containsExactly("Transport" to 0xFF111111, "Food" to 0xFF333333).inOrder()
        assertThat(ring.map { it.percent }).containsExactly(78L, 22L).inOrder()
        assertThat(listOf(row(5_000, kind = TransactionKind.INCOME)).categoryRing(null, listOf(transport), listOf(0xFFAAAAAA), 0)).isNull()
    }

    @Test fun `the shop ring counts a shop's spellings as one and keeps entries with no shop apart`() {
        val bravo = Merchant(2, "Bravo")
        val ring = listOf(row(500, merchant = bravo), row(300, merchant = bravo.copy(id = 3, name = "BRAVO ")), row(400), row(100, merchant = null))
            .shopRing(listOf(0xFF8A94A3, 0xFFAAAAAA, 0xFFBBBBBB), 0xFF8A94A3)!!
        assertThat(ring.map { it.shop }).containsExactly("Bravo", "Bolt", null).inOrder()
        assertThat(ring.map { it.amount }).containsExactly(Money(800), Money(400), Money(100)).inOrder()
        // The rest's grey isn't a shop's colour, and no shop has a grey of its own.
        assertThat(ring.map { it.color }).containsExactly(0xFFAAAAAA, 0xFFBBBBBB, NO_SHOP_COLOR).inOrder()
        assertThat(ring.last().isRest).isFalse()
    }

    @Test fun `past five parts the rest go together`() {
        val shops = (1..7).map { row(100L * it, merchant = Merchant(it.toLong() + 10, "Shop $it")) }
        val ring = shops.shopRing(listOf(0xFFAAAAAA), 0xFF8A94A3)!!
        assertThat(ring).hasSize(6)
        assertThat(ring.last().isRest).isTrue()
        assertThat(ring.last().amount).isEqualTo(Money(300))
    }

    /** Tapping [slice] leaves spending that comes to its figure, and nothing else. */
    private fun List<TransactionDetails>.narrowedBy(slice: RingSlice, from: HistoryFilter = HistoryFilter()): List<TransactionDetails> {
        val left = filter(from.narrowedTo(slice)::matches)
        assertThat(left.map { it.transaction.amount }.sum()).isEqualTo(slice.amount)
        assertThat(left.map { it.transaction.kind }.distinct()).containsExactly(TransactionKind.EXPENSE)
        return left
    }

    @Test fun `every part of the shop ring narrows the list to what it adds up to, the rest and no shop too`() {
        val rows = (1..13).map { row(100L * it, merchant = Merchant(it.toLong() + 10, "Shop ${'a' + it}")) } +
            row(1_250, merchant = null) + row(50, merchant = null) + row(9_000, kind = TransactionKind.INCOME, merchant = null)
        val ring = rows.shopRing(listOf(0xFFAAAAAA), 0xFF8A94A3)!!
        ring.forEach { rows.narrowedBy(it) }
        // The rest splits into shops again, and the rest of that leaves out both rings' parts.
        val first = HistoryFilter().narrowedTo(ring.last())
        val second = rows.filter(first::matches).shopRing(listOf(0xFFAAAAAA), 0xFF8A94A3)!!
        assertThat(second.mapNotNull { it.shop }.intersect(ring.mapNotNull { it.shop }.toSet())).isEmpty()
        assertThat(second.last().isRest).isTrue()
        second.forEach { rows.narrowedBy(it, from = first) }
    }

    @Test fun `no shop too small for a part of its own is in the rest`() {
        val rows = (1..7).map { row(100L * it, merchant = Merchant(it.toLong() + 10, "Shop ${'a' + it}")) } + row(10, merchant = null)
        val rest = rows.shopRing(listOf(0xFFAAAAAA), 0xFF8A94A3)!!.last()
        assertThat(rows.narrowedBy(rest).count { it.merchant == null }).isEqualTo(1)
    }

    @Test fun `every part of the category ring narrows the list to what it adds up to, among sub-categories too`() {
        val tops = (1..8L).map { Category(100 + it, "Top $it", CategoryType.EXPENSE, icon = "star", color = 0) }
        val rows = tops.map { row(100 * it.id, category = it, parent = null) } + row(9_000, kind = TransactionKind.INCOME, category = null, parent = null)
        val ring = rows.categoryRing(null, tops, listOf(0xFFAAAAAA), 0xFF8A94A3)!!
        assertThat(ring.last().isRest).isTrue()
        ring.forEach { rows.narrowedBy(it) }

        val subs = (1..8L).map { Category(200 + it, "Sub $it", CategoryType.EXPENSE, parentId = transport.id, icon = "star", color = 0) }
        val filed = subs.map { row(100 * it.id, category = it) } + row(30_000, category = transport, parent = null)
        val inTransport = HistoryFilter(categoryId = transport.id)
        val split = filed.categoryRing(transport, subs + transport, listOf(0xFFAAAAAA), 0xFF8A94A3)!!
        assertThat(split.first().name).isEqualTo("Transport")
        split.drop(1).forEach { filed.narrowedBy(it, from = inTransport) }
        assertThat(inTransport.narrowedTo(split.last()).categoryId).isEqualTo(transport.id)
    }

    @Test fun `picking a category takes the rest off, and Clear takes off both`() {
        val now = YearMonth.now()
        val rest = HistoryFilter(categoryPart = OtherCategories(setOf(1, 2), subCategories = false), shopPart = ShopPart.None)
        assertThat(rest.canClear(now)).isTrue()
        assertThat(rest.cleared(now)).isEqualTo(HistoryFilter())
        assertThat(rest.withCategory(3).categoryPart).isNull()
        assertThat(rest.withCategory(null).shopPart).isEqualTo(ShopPart.None)
    }

    @Test fun `all time asked for as days is all time, not a span`() {
        val all = initialFilter(null, categoryId = 7, personId = null, from = DateRange.ALL_TIME.start.toEpochDay(), to = DateRange.ALL_TIME.endInclusive.toEpochDay())
        assertThat(all.month).isNull()
        assertThat(all.span).isNull()
        assertThat(all.range).isEqualTo(DateRange.ALL_TIME)
        assertThat(all.categoryId).isEqualTo(7)
    }
}

package com.eminallahverdi.balance.core.model

import java.time.LocalDate

/** One payment of a loan: which it is, when it's due and how much, and the entry that paid it once it's paid. */
data class LoanInstalment(
    val number: Int,
    val due: LocalDate,
    val amount: Money,
    /** The entry that paid it, to open. */
    val paidBy: TransactionDetails? = null,
    /** Paid before the loan was added here, so no entry shows it. */
    val paidBefore: Boolean = false,
) {
    val isPaid: Boolean get() = paidBy != null || paidBefore
}

/** A loan's payments for its own page: the next one, the ones to come after it, and the ones paid, newest first. */
data class LoanSchedule(val next: LoanInstalment?, val toCome: List<LoanInstalment>, val paid: List<LoanInstalment>)

/**
 * Every payment of [loan]: due on its day of the month, each the monthly amount and the last its own. The ones paid are
 * matched to [entries] that count towards it, as the loan itself counts them: by its name, or by its category while
 * it's alone there ([aloneInCategory]). The newest entries go to the latest payments, and payments made before any entry
 * here were paid before the loan was added.
 */
fun loanSchedule(loan: RecurringPayment, entries: List<TransactionDetails>, aloneInCategory: Boolean): LoanSchedule {
    val terms = loan.loan ?: return LoanSchedule(null, emptyList(), emptyList())
    val made = terms.paymentsMade
    fun due(number: Int): LocalDate {
        val month = loan.nextDate.plusMonths((number - (made + 1)).toLong())
        return month.withDayOfMonth(minOf(loan.anchorDay, month.lengthOfMonth()))
    }
    fun amount(number: Int): Money = if (number == terms.term) loan.lastLoanPayment else loan.amount

    val first = due(1).minusDays(PAID_EARLY_DAYS)
    val payments = entries
        .filter { it.transaction.kind == TransactionKind.EXPENSE && !it.transaction.date.isBefore(first) && !it.transaction.date.isAfter(loan.nextDate) }
        .filter { e -> e.merchant?.name?.trim().equals(loan.name.trim(), ignoreCase = true) || (aloneInCategory && e.transaction.categoryId == loan.categoryId) }
        .sortedWith(compareBy({ it.transaction.date }, { it.transaction.id }))
        .takeLast(made)
    val firstWithEntry = made - payments.size + 1
    val paid = (1..made).map { n ->
        val entry = payments.getOrNull(n - firstWithEntry)
        LoanInstalment(n, due(n), entry?.transaction?.amount ?: amount(n), paidBy = entry, paidBefore = entry == null)
    }.reversed()
    val upcoming = ((made + 1)..terms.term).map { n -> LoanInstalment(n, due(n), amount(n)) }
    return LoanSchedule(upcoming.firstOrNull(), upcoming.drop(1), paid)
}

/** How early a loan's first payment can come before its day, as a payment's own days start. */
private const val PAID_EARLY_DAYS = 10L

/**
 * Whether a payment picked as this loan's, dated [date], comes before the loan's next payment has its days, so it has to
 * move the loan on itself. One within those days moves it once the entry is in, like any other.
 */
fun RecurringPayment.isPaidEarlyBy(date: LocalDate): Boolean = loan != null && !isFinished && date.isBefore(firstLoggedDay)

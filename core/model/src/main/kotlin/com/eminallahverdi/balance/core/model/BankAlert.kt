package com.eminallahverdi.balance.core.model

import java.time.Instant
import java.time.temporal.ChronoUnit

/** A payment or incoming sum read from a bank's notification, before the user has decided about it. */
data class BankAlert(val amount: Money, val kind: TransactionKind, val merchant: String, val cardEnding: String = "", val undoes: Undoes? = null)

/** How a notification about a payment that was cancelled, declined or given back says so. */
enum class Undoes {
    /** In words, like ləğv edildi or declined. */
    IN_WORDS,

    /** Only by its sign: a card payment with a plus, which is one coming back. */
    BY_SIGN,
}

/** How long after a payment its cancellation is still matched with it, which is as long as a finished one is remembered. */
private const val DAYS_TO_UNDO = 30L

/** Money back this soon after a payment is that payment's, even when only the card or only the shop says so. */
private const val MINUTES_TO_UNDO_AT_ONCE = 10L

/**
 * A payment stamped this much after its cancellation is still the one cancelled: a bank can send both in one moment. No
 * longer than that, because a card refused and tried again a few seconds later is a real payment.
 */
const val SECONDS_OUT_OF_ORDER = 3L

/** [PendingEntry.cancels] of a cancellation whose payment hasn't been seen. */
const val CANCELS_UNKNOWN = 0L

/**
 * The payment a cancellation is about: the newest before it of the same amount, from the same card and shop as far as both
 * say. One that only its sign gives away has to name both, because money back of the same amount can also be a friend's,
 * unless it comes within minutes: then one of the two is enough. A payment cancelled already is never found again, and one
 * the user skipped only when there's no other.
 */
fun paymentUndoneBy(alert: BankAlert, postedAt: Instant, entries: List<PendingEntry>): PendingEntry? {
    val undoes = alert.undoes ?: return null
    val cancelled = entries.mapNotNull { it.cancels }.toSet()
    return entries.filter { entry ->
        entry.cancels == null && entry.id !in cancelled && entry.kind != TransactionKind.INCOME && entry.amount == alert.amount &&
            !entry.postedAt.isAfter(postedAt.plusSeconds(SECONDS_OUT_OF_ORDER)) && entry.postedAt.isAfter(postedAt.minus(DAYS_TO_UNDO, ChronoUnit.DAYS)) &&
            samePayment(entry, alert, undoes, atOnce = entry.postedAt.isAfter(postedAt.minus(MINUTES_TO_UNDO_AT_ONCE, ChronoUnit.MINUTES)))
    }.maxWithOrNull(compareBy({ it.status != PendingStatus.SKIPPED }, { it.postedAt }))
}

private fun samePayment(entry: PendingEntry, alert: BankAlert, undoes: Undoes, atOnce: Boolean): Boolean {
    // Null when either side doesn't say.
    val card = if (entry.cardEnding.isBlank() || alert.cardEnding.isBlank()) null else entry.cardEnding == alert.cardEnding
    // Where a cash machine stands isn't a shop, and its two notifications word it differently.
    val unnamed = entry.kind == TransactionKind.TRANSFER || entry.merchant.isBlank() || alert.merchant.isBlank()
    val shop = if (unnamed) null else entry.merchant.caseKey() == alert.merchant.caseKey() || sameShop(entry.merchant, alert.merchant)
    return when {
        card == false || shop == false -> false
        undoes == Undoes.IN_WORDS -> true
        atOnce -> card == true || shop == true
        else -> card == true && shop == true
    }
}

/**
 * The cancellation that came before the notification of its own payment, which can happen when a bank sends both at once.
 * Only one that hasn't found its payment yet.
 */
fun cancellationOf(payment: PendingEntry, entries: List<PendingEntry>): PendingEntry? {
    if (payment.cancels != null || payment.kind == TransactionKind.INCOME) return null
    return entries.filter { it.cancels == CANCELS_UNKNOWN && it.status != PendingStatus.ADDED }.sortedBy { it.postedAt }.firstOrNull { cancellation ->
        // One with words for it was left out at once; money back waits, because it may be something else.
        val undoes = if (cancellation.status == PendingStatus.SKIPPED) Undoes.IN_WORDS else Undoes.BY_SIGN
        val alert = BankAlert(cancellation.amount, cancellation.kind, cancellation.merchant, cancellation.cardEnding, undoes)
        paymentUndoneBy(alert, cancellation.postedAt, listOf(payment)) != null
    }
}

enum class PendingStatus { WAITING, ADDED, SKIPPED }

/** A ready-made entry waiting on the To confirm page. [merchant] is the bank's own text, like BRAVO SUPERMARKET. */
data class PendingEntry(
    val id: Long,
    val externalId: String,
    /** The bank app's name, for the card. */
    val source: String,
    val amount: Money,
    val kind: TransactionKind,
    val merchant: String,
    val postedAt: Instant,
    val status: PendingStatus = PendingStatus.WAITING,
    /** The notification's title, which can say what a payment was when the text doesn't. */
    val title: String = "",
    /** The card's last four digits, which say which account this was when an account has them saved. */
    val cardEnding: String = "",
    /** Who it's for, when the owner picked it on To confirm. It wins over the guess. */
    val personId: Long? = null,
    /** Set on a notification that says a payment was cancelled: the id of that payment, or [CANCELS_UNKNOWN]. */
    val cancels: Long? = null,
    /** Added as a debt, so there's no entry of its own to find by [externalId]. */
    val savedAsDebt: Boolean = false,
) {
    /** One thing to decide: what to do with an entry already added, now that the bank took its payment back. */
    val isCancellation: Boolean get() = cancels != null && cancels != CANCELS_UNKNOWN
}

/**
 * Reads a notification from any bank, or returns null when it isn't a payment: a login code, an offer, a balance on its own.
 *
 * Nothing here knows about a particular bank, because no two word these alike. This looks for what every one has: a sum in
 * manats, and words around it that mean money moved. A card payment in another currency is read from the manat figure banks
 * send with it, which includes their commission. Taking cash out is a transfer, not spending, and a plus sign means money
 * came in. Anything it can't read stays off the page, and the bank's own notification is untouched.
 */
fun parseBankNotification(title: String, text: String, appName: String = ""): BankAlert? =
    (readBankNotification(clean(title), clean(text), appName) as? BankReading.Read)?.alert

/** Why a notification from a bank app wasn't read, in plain words, or null when it was. */
fun whyNotRead(title: String, text: String, appName: String = ""): String? =
    (readBankNotification(clean(title), clean(text), appName) as? BankReading.NotRead)?.why

private sealed interface BankReading {
    data class Read(val alert: BankAlert) : BankReading
    data class NotRead(val why: String) : BankReading
}

/**
 * What's on screen, and only that: invisible marks go, every kind of space becomes a plain one, and a typeset minus a plain
 * one, so a no-break space between a sum and ₼ can't split them.
 */
private fun clean(text: String): String = text.replace(INVISIBLE, "").replace(LINE_BREAKS, "\n").replace(SPACES, " ").replace('−', '-')

private fun readBankNotification(title: String, text: String, appName: String): BankReading {
    val message = "$title\n$text"
    if (LOGIN_WORDS.containsMatchIn(message)) return BankReading.NotRead("It has a word for a login code or password, like OTP or şifrə.")
    val sum = AMOUNT.findAll(message).firstOrNull { !it.isSideFigure(message) } ?: return BankReading.NotRead("No sum in manats was found in it.")
    // A real movement names one of the user's cards beside a sum with a sign. A code or an offer doesn't, though a payment can mention either.
    val signed = message.substring(0, sum.range.first).trimEnd().lastOrNull()?.let { it in SIGNS } == true
    val movement = signed && CARD_ENDING.containsMatchIn(message)
    if (CODE_WORDS.containsMatchIn(message) && !movement) return BankReading.NotRead("It mentions a code, and has no signed sum beside a card.")
    if (OFFER_WORDS.containsMatchIn(message) && !movement) return BankReading.NotRead("It looks like an offer, and has no signed sum beside a card.")
    val amount = parseAmount(sum.groups["before"]?.value ?: sum.groups["after"]?.value.orEmpty()) ?: return BankReading.NotRead("Its sum couldn't be read.")
    if (amount.isZero) return BankReading.NotRead("Its sum is zero.")
    val saysUndone = UNDONE_WORDS.containsMatchIn(message)
    if (!saysUndone && !MONEY_MOVED_WORDS.containsMatchIn(message)) return BankReading.NotRead("Nothing in it says money moved.")
    val kind = when {
        INCOMING_WORDS.containsMatchIn(message) || message.substring(0, sum.range.first).trimEnd().endsWith('+') -> TransactionKind.INCOME
        CASH_WORDS.containsMatchIn(message) -> TransactionKind.TRANSFER
        else -> TransactionKind.EXPENSE
    }
    val titleMerchant = if (title.trim().equals(appName.trim(), ignoreCase = true)) "" else merchantIn(title, sum.value)
    val merchant = merchantIn(text, sum.value).ifBlank { titleMerchant }
    val undoes = when {
        saysUndone -> Undoes.IN_WORDS
        kind == TransactionKind.INCOME && PURCHASE_WORDS.containsMatchIn(message) && !INCOMING_WORDS.containsMatchIn(message) -> Undoes.BY_SIGN
        else -> null
    }
    return BankReading.Read(BankAlert(amount, kind, merchant, CARD_ENDING.find(message)?.groupValues?.get(1).orEmpty(), undoes))
}

/**
 * The text with what doesn't show on screen written out, like ⟨U+200E⟩, so a notification that looks right can be seen as it
 * really is. Letters, digits, punctuation, ₼ and emoji stay as they are.
 */
fun showHidden(text: String): String = buildString {
    var i = 0
    while (i < text.length) {
        val point = text.codePointAt(i)
        if (point == '\n'.code || point == ' '.code || point in 0x21..0x7E || Character.isLetterOrDigit(point) || Character.getType(point) in SHOWN_AS_IS) {
            appendCodePoint(point)
        } else {
            append("⟨U+%04X⟩".format(point))
        }
        i += Character.charCount(point)
    }
}

private val SHOWN_AS_IS = setOf(
    Character.CURRENCY_SYMBOL, Character.OTHER_SYMBOL, Character.OTHER_PUNCTUATION, Character.DASH_PUNCTUATION,
    Character.START_PUNCTUATION, Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
).map { it.toInt() }.toSet()

/** A balance, a commission or an exchange rate: a sum in manats, but not what was paid. */
private fun MatchResult.isSideFigure(message: String): Boolean {
    val before = message.substring((range.first - WORDS_BEFORE_A_SUM).coerceAtLeast(0), range.first)
    return SIDE_FIGURE_WORDS.containsMatchIn(before.split(',', ';', '\n').last()) || EXCHANGE_RATE.containsMatchIn(before)
}

internal fun parseAmount(text: String): Money? {
    val digits = text.replace(" ", "").replace(" ", "")
    val lastSeparator = digits.indexOfLast { it == '.' || it == ',' }
    val hasDecimals = lastSeparator >= 0 && digits.length - lastSeparator - 1 in 1..2
    val whole = (if (hasDecimals) digits.substring(0, lastSeparator) else digits).filter(Char::isDigit)
    val fraction = if (hasDecimals) digits.substring(lastSeparator + 1).padEnd(2, '0') else "00"
    return Money.parse("$whole.$fraction")
}

/** Whichever clause isn't the sum, the card, the balance or the date. "Merchant: X" wins when a bank spells it out. */
private fun merchantIn(text: String, sum: String): String {
    MERCHANT_LABEL.find(text)?.let { return it.groupValues[1].trim() }
    return text.split(CLAUSE_END)
        .map { clause -> clause.replace(sum, " ").replace(FOREIGN_SUM, " ").replace(PHONE_NUMBER, " ").replace(UNDONE_PHRASE, " ").replace(LEADING_WORDS, " ").replace(PUNCTUATION, " ").trim().trim('.', '-').trim() }
        .firstOrNull { clause -> clause.any(Char::isLetter) && !NOT_A_MERCHANT.containsMatchIn(clause) }
        ?.let(::withoutCardNoise)
        .orEmpty()
}

/**
 * ANTHROPIC* CLAUDE SUB is Claude and Spotify P48A9CB5BF is Spotify. What's before a star is who took the payment for the
 * shop, and a payment reference changes every time, so leaving it in would make every charge a new merchant.
 */
private fun withoutCardNoise(name: String): String {
    val shop = name.substringAfter('*', name).trim().ifEmpty { name }
    val words = shop.split(WHITESPACE).filterNot(::isPaymentReference).dropLastWhile { BILLING_WORD.matches(it) }
    return words.joinToString(" ").ifEmpty { name }
}

private fun isPaymentReference(word: String): Boolean =
    word.length >= SHORTEST_REFERENCE && word.count(Char::isDigit) >= DIGITS_IN_A_REFERENCE && word.any(Char::isLetter)

private const val WORDS_BEFORE_A_SUM = 20
private const val SHORTEST_REFERENCE = 8
private const val DIGITS_IN_A_REFERENCE = 3
private const val FOREIGN_CURRENCY = """USD|EUR|GBP|TRY|RUB|\$|€|£|₺|₽"""

// Word edges spelled out, because \b treats ö and ə as letters on Android but not on the JVM the tests run on.
private const val START = """(?<![\p{L}\d])"""
private const val END = """(?![\p{L}\d])"""

private fun words(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

/** Text-direction marks and the like, which banks put inside a sum. They don't show on screen, but they'd split -15.24₼ apart. */
private val INVISIBLE = Regex("""\p{Cf}""")

// Separators only count in proper thousands, so a card number beside a sum never joins it.
private const val NUMBER = """(?<![\d*.,])(?:\d{1,3}(?:[  ,.]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)"""

private val AMOUNT = words(
    """(?:(?:₼|${START}AZN$END|${START}manat$END)\s*(?<after>$NUMBER))|(?:(?<before>$NUMBER)\s*(?:₼|AZN$END|man$END|manat$END))""",
)
private val FOREIGN_SUM = words("""(?:\d[\d.,]*\s*(?:$FOREIGN_CURRENCY))|(?:(?:$FOREIGN_CURRENCY)\s*\d[\d.,]*)""")
private val EXCHANGE_RATE = words("""${START}1(?:[.,]0+)?\s*(?:$FOREIGN_CURRENCY)\s*=\s*$""")

/**
 * The number a top-up was for, as in Nar 77:1234567, which is a payment to Nar. Only a number written the way phone
 * numbers are counts: with a country code, a leading 0 or a gap after the operator's code. A bare run of digits is a
 * reference, and keeps its line out of shop names.
 */
private val PHONE_NUMBER = Regex("""(?<![\d*])(?:(?:\+?994|0)[\s-]*\(?\d{2}\)?[\s:-]*|\d{2}[\s:-]+)\d{3}[\s-]?\d{2}[\s-]?\d{2}(?!\d)""")
private val CLAUSE_END = Regex("""[,;\n|]|\.\s""")
private val PUNCTUATION = Regex("""[:()–—]""")
private val WHITESPACE = Regex("""\s+""")
private val CARD_ENDING = Regex("""\*+\s*(\d{4})(?!\d)""")
private val BILLING_WORD = words("""sub|subscription|membership""")

/** Every kind of space, like the no-break ones some banks put between a sum and its currency. */
private val SPACES = Regex("""\p{Zs}""")
private val LINE_BREAKS = Regex("""[\p{Zl}\p{Zp}]""")

/** Words only a login code or a password message has. */
private val LOGIN_WORDS = words("""$START(otp|şifrə|sifre|parol|password|пароль)$END""")

/** A code: a login one, or a card payment's own authorisation code, which still makes it a payment. */
private val CODE_WORDS = words("""$START(kod|kodu|kodunuz|code|код)$END""")
private val OFFER_WORDS = words("""(təklif|kampaniya|endirim|keşbek|kesbek|cashback|promo|$START(offer|bonus)|предлож|акци|скидк)""")
private val SIDE_FIGURE_WORDS = words(
    """(balans|balance|qalıq|qaliq|mövcud|movcud|баланс|остаток|доступно|limit|лимит|komissiya|commission|комисси|kurs|məzənnə|mezenne|курс|$START(fee|rate)$END|""" +
        """keşbek|kesbek|cashback|кешбэк|bonus|бонус|endirim|скидк)""",
)
private const val SIGNS = "-+−"

// Cash out of a card, wherever it was taken. The place in the notification isn't a shop.
private const val CASH_OUT = """n[aə][ğg]dl[aə][şs]d[ıi]r|bankomat|${START}atm$END|withdraw|снятие|наличн"""
private val CASH_WORDS = words(CASH_OUT)

/** A notification with a sum in it but none of these is a statement, not something that happened. */
private val MONEY_MOVED_WORDS = words(
    """(ödəniş|odenis|alış|alis|məxaric|mexaric|çıxarış|çıxarıl|çıxıl|cixaris|$CASH_OUT|köçürmə|kocurme|mədaxil|medaxil|daxil ol|daxilolma|ödənildi|tutul|silin|hesab|kart|""" +
        """payment|purchase|paid|transfer|received|credited|debited|deposit|spent|charged|card|account|""" +
        """оплата|покупка|списан|перевод|зачисл|пополнен|поступлен|карт|счет|счёт|\*+\s*\d{3,4})""",
)
private val INCOMING_WORDS = words("""(mədaxil|medaxil|daxil ol|daxilolma|received|credited|deposit|incoming|зачисл|пополнен|поступлен)""")

/** A payment that didn't go through, was cancelled, or was given back. Paying a loan back is qaytarma too, so that word alone isn't enough. */
private const val UNDONE = """l[əe][ğg]v|[iİ]mtina|r[əe]dd|u[ğg]ursuz|ba[şs] tutmad|[iİ]cra olunmad|geri qaytar|m[əe]bl[əe][ğg]\p{L}* qaytar|v[əe]sait\p{L}* qaytar|""" +
    """cancel|declin|reject|revers|refund|unsuccessful|failed|отмен|отклон|отказ|возврат|неуспешн"""
private val UNDONE_WORDS = words("""$START(?:$UNDONE)""")

/** The same with the words around it, so they don't stand in for a shop's name. */
private val UNDONE_PHRASE = words(
    """$START(?:(?:əməliyyat|ödəniş|transaction|payment|операция|платеж)\p{L}*\s+)?(?:was |has been |is )?(?:$UNDONE)\p{L}*(?:\s+(?:edil|olun|et|ol)\p{L}*)?""",
)

/** A card payment, rather than a transfer between people: with a plus, it's one coming back. */
private val PURCHASE_WORDS = words("""$START(ödəniş|odenis|alış|alis|payment|purchase|оплата|покупка)""")

/** What comes before a shop's name in a clause, and is no part of it. */
private val LEADING_WORDS = words(
    """$START(kartla |kartdan )?(ödəniş\p{L}*|odenis\p{L}*|alış|alis|məxaric|mexaric|mədaxil|medaxil|köçürmə\p{L}*|kocurme\p{L}*|payment|purchase|paid|spent|at|оплата|покупка)$END""",
)
private val NOT_A_MERCHANT = words(
    """(\*+\s*\d{2,4}|$START\d{4,}$END|\d{1,2}[./:]\d{2}|${START}(kart|card|карт|hesab|account|счет|счёт)|balans|balance|qalıq|баланс|остаток|$START(bank|банк|bildiriş|notification|əməliyyat|transaction|silindi|tutuldu)$END)""",
)
private val MERCHANT_LABEL = words("""$START(?:obyekt|ticarət nöqtəsi|ticarət obyekti|merchant|place|торговая точка|магазин)\s*:\s*([^,;\n|]+)""")

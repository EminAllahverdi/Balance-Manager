package com.eminallahverdi.balance.core.model

/**
 * Get to know Cibim: short tours of what the app does, in the order the card on Home offers them. [key] is what's saved
 * in UserPreferences, so a tour keeps its key if it's renamed or moved.
 */
enum class Tour(val key: String) {
    ACCOUNTS("accounts"),
    ADDING("adding"),
    BANK("bank"),
    DEBTS("debts"),
    REPORTS("reports"),
    PLANNED("planned"),
    QUICKER("quicker"),
    ;

    companion object {
        fun of(key: String): Tour? = entries.firstOrNull { it.key == key }
    }
}

/** How far someone is: the tours they've finished, and whether they hid the card on Home. Settings always offers them. */
data class TourProgress(val doneKeys: Set<String> = emptySet(), val hiddenFromHome: Boolean = false) {
    val done: Set<Tour> get() = doneKeys.mapNotNull(Tour::of).toSet()
    val doneCount: Int get() = done.size

    /** The first not yet finished, or null once every tour is. */
    val next: Tour? get() = Tour.entries.firstOrNull { it !in done }

    /** On Home until every tour is finished or the card is hidden, for anyone, however long they've had the app. */
    val showOnHome: Boolean get() = !hiddenFromHome && next != null
}

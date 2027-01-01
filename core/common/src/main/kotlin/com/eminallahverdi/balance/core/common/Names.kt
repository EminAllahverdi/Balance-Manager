package com.eminallahverdi.balance.core.common

/**
 * "Sam, Alex and Kamal": how several names read in a bill's counterparty, in the language showing. namesIn in core:model
 * takes them apart again, whichever language joined them.
 */
fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names.single()
    else -> names.dropLast(1).joinToString(", ") + (if (Language.isAzerbaijani) " və " else " and ") + names.last()
}

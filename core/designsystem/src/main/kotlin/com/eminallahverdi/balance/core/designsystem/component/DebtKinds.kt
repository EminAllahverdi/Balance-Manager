package com.eminallahverdi.balance.core.designsystem.component

/**
 * The colour each kind of loan or debt has, in Loans & debts' Add sheet and on the Debt tab in +, so a kind looks the same
 * wherever it's picked. The icons are BtIcons keys.
 */
object DebtKindStyle {
    const val BANK_LOAN_ICON = "account_balance"
    const val BANK_LOAN_COLOUR = 0xFFF5B544

    const val PAID_FOR_OTHERS_ICON = "groups"
    const val PAID_FOR_OTHERS_COLOUR = 0xFF2DD4BF

    const val PAID_FOR_ME_ICON = "volunteer_activism"
    const val PAID_FOR_ME_COLOUR = 0xFFFF7AB6

    const val BORROWED_ICON = "call_received"
    const val BORROWED_COLOUR = 0xFF4ADE9B

    const val LENT_ICON = "call_made"
    const val LENT_COLOUR = 0xFF5B9DFF

    /** Paying back, either way: the grey every debt had before kinds had colours. */
    const val PAID_BACK_ICON = "handshake"
    const val PAID_BACK_COLOUR = 0xFF8A94A3
}

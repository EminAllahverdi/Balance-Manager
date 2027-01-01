package com.eminallahverdi.balance.feature.tour

import com.eminallahverdi.balance.core.designsystem.component.TourSpots
import com.eminallahverdi.balance.core.model.Tour
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TourSpotsTest {
    @Test fun `debts go from the row on Accounts to paying back inside`() {
        assertThat(Tour.DEBTS.spots.map { it.key }).containsExactly(TourSpots.ACCOUNTS_LOANS, TourSpots.LOANS_ADD, TourSpots.LOANS_KINDS, TourSpots.LOANS_PERSON).inOrder()
        assertThat(Tour.DEBTS.place).isEqualTo(TourPlace.ACCOUNTS)
        assertThat(Tour.DEBTS.spots.drop(1).map { it.place }.toSet()).containsExactly(TourPlace.LOANS)
    }

    @Test fun `reports show both reports, each with its tab`() {
        val (spending, groceries, add) = Tour.REPORTS.spots
        assertThat(listOf(spending.key, groceries.key, add.key)).containsExactly(TourSpots.REPORTS_SPENDING, TourSpots.REPORTS_GROCERIES, TourSpots.REPORTS_ADD).inOrder()
        assertThat(listOf(spending.with, groceries.with)).containsExactly(TourSpots.REPORTS_TABS, TourSpots.REPORTS_TABS)
        assertThat(add.with).isNull()
    }

    @Test fun `only a made-up card has a tip of its own`() {
        val made = Tour.entries.flatMap { it.spots }.filter { it.exampleBody != it.body }
        assertThat(made.map { it.key }).containsExactly(TourSpots.LOANS_PERSON)
    }

    @Test fun `no place is lit twice in a tour, and a page inside a tab is never where one starts`() {
        Tour.entries.forEach { tour ->
            assertThat(tour.spots.map { it.key }).containsNoDuplicates()
            assertThat(tour.place).isNotEqualTo(TourPlace.LOANS)
        }
        assertThat(Tour.QUICKER.place).isNull()
    }
}

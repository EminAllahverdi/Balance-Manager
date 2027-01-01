package com.eminallahverdi.balance.core.model

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Test

class ReceiptsTest {
    /** Laid out as an e-kassa receipt is, with an invented shop, tax number and fiscal ID. */
    private val columns = """
        "YAŞIL BAZAR" MMC
        VÖEN: 1234567890
        Obyekt: Yaşıl Bazar Nərimanov
        Satış çeki № 4182
        Kassir: Leyla   Növbə: 12
        Tarix: 03.11.2026  Saat: 19:42:10
        Malın adı             Say    Qiymət   Cəmi
        Süd Ailə 3.2% 1L       2     1,95     3,90
        ƏDV 18%: 0.59
        Çörək ağ               1     0,60     0,60
        Pomidor kq          0.756    4,20     3,18
        Kartof                 2     0,85     1,70
        Toyuq filesi 1kq       1    11,40    11,40
        Fairy 450ml            1     3,95     3,95
        Cəmi:                                24,73
        ƏDV 18%:                              3,77
        Nağdsız:                             24,73
        Fiskal ID: 7MbR5E7xNh2Y
    """.trimIndent().lines()

    @Test fun `the total tax under e-kassa's total is never taken for it`() {
        val rows = listOf("Süd 1L 1.000 2.29 2.29", "Kartof KG 3.654 1.45 5.30", "Total 7.59", "*VAT 18% = 1.16 7.59", "*Total tax = 1.16", "Cashless: 7.59")
        assertThat(parseReceiptText(rows).total).isEqualTo(Money(759))
    }

    @Test fun `a bold total read apart from its word is still the total`() {
        val rows = listOf("Süd 1L 1.000 2.29 2.29", "Kartof KG 3.654 1.45 5.30", "Total", "7.59", "*VAT 18% = 1.16 7.59", "*Total tax = 1.16")
        assertThat(parseReceiptText(rows).total).isEqualTo(Money(759))
    }

    @Test fun `with the total's number lost, the amount paid stands in`() {
        val rows = listOf("7.59", "Süd 1L 1.000 2.29 2.29", "Kartof KG 3.654 1.45 5.30", "Total", "*VAT 18% = 1.16 7.59", "*Total tax = 1.16", "Payment type", "Cashless: 7.59", "Cash: 0.00")
        assertThat(parseReceiptText(rows).total).isEqualTo(Money(759))
    }

    @Test fun `the printed receipt's YEKUN MƏBLƏĞ beats its tax lines`() {
        val rows = listOf("Süd 1L 1.000 2.29 2.29", "YEKUN MƏBLƏĞ 7.59", "*ƏDV %18 =1.16 AZN 6.43", "Toplam vergi = 1.16", "Nağdsız 7.59")
        assertThat(parseReceiptText(rows).total).isEqualTo(Money(759))
    }

    @Test fun `a weighed item whose price per kilo was rounded still counts`() {
        val receipt = parseReceiptText(listOf("ALMA KG 1.444 1.68 2.44", "Total 2.44"))
        assertThat(receipt.items.map { it.total }).containsExactly(Money(244))
    }

    @Test fun `pieces are still held to a qəpik`() {
        assertThat(parseReceiptText(listOf("Su 2.000 0.60 1.25", "Total 1.25")).items).isEmpty()
    }

    @Test fun `every item is read with its quantity, price and total`() {
        val receipt = parseReceiptText(columns)
        assertThat(receipt.items.map { it.name }).containsExactly("Süd Ailə 3.2% 1L", "Çörək ağ", "Pomidor kq", "Kartof", "Toyuq filesi 1kq", "Fairy 450ml").inOrder()
        assertThat(receipt.items.first().quantityMilli).isEqualTo(2000)
        assertThat(receipt.items.first().price).isEqualTo(Money(1_95))
        assertThat(receipt.items[2].quantityMilli).isEqualTo(756)
        assertThat(receipt.items[2].total).isEqualTo(Money(3_18))
        assertThat(receipt.total).isEqualTo(Money(24_73))
        assertThat(receipt.isComplete).isTrue()
    }

    @Test fun `the shop, day and fiscal ID come from the header and footer`() {
        val receipt = parseReceiptText(columns)
        assertThat(receipt.store).isEqualTo("Yaşil Bazar")
        assertThat(receipt.date).isEqualTo(LocalDate.of(2026, 11, 3))
        assertThat(receipt.fiscalId).isEqualTo("7MbR5E7xNh2Y")
    }

    @Test fun `header lines that happen to multiply out aren't items`() {
        val receipt = parseReceiptText(listOf("Kassa: 2 Növbə: 15 Çek: 30", "Çörək 1 0.60 0.60", "Cəmi 0.60"))
        assertThat(receipt.items.map { it.name }).containsExactly("Çörək")
    }

    @Test fun `a name above its numbers, as some tills print them`() {
        val receipt = parseReceiptText(listOf("Qatıq Atena 2.5% 450q", "2 x 1.35 = 2.70", "Su Sirab 1.5L", "1 x 0.80 = 0.80", "YEKUN 3.50"))
        assertThat(receipt.items.map { it.name }).containsExactly("Qatıq Atena 2.5% 450q", "Su Sirab 1.5L").inOrder()
        assertThat(receipt.isComplete).isTrue()
    }

    /**
     * As text recognition read the picture e-kassa answered with for a real receipt, with invented items, shop and company:
     * the lone digits of quantities mostly missed, a total read as 1l.60, and the owning company split over two rows.
     */
    private val eKassa = """
        Object name: YASHIL BAZAR GANJLIK
        Object address: AZ1000 BAKI ŞƏHƏRİ
        Taxpayer name: "NUMUNƏ
        SUPERMARKET" MƏHDUD MƏSULİYYƏTLİ
        TIN: 1234567890
        Cashier: LEYLA A. Date: 03.11.2026
        Product Quantity Price Total
        QATIQ ATENA 450Q. pc) 1.35 1.35
        *VAT: 18%
        COREK AG (pc) 1 0.60 0.60
        *VAT: 18%
        SU BADAMLI 1.5L (pc) 1.00 3.00
        *VAT: 18%
        SAQQIZ NANE 13.6G. (pc) 0.80 1l.60
        *VAT: 18%
        Total 6.55
        *VAT 18% = 1.00 6.55
        Cashless: 6.55
        Fiscal ID: 7MbR5E7xNh2Y
    """.trimIndent().lines()

    @Test fun `a quantity text recognition missed is worked out from the price and total`() {
        val receipt = parseReceiptText(eKassa)
        assertThat(receipt.items.map { it.name }).containsExactly("QATIQ ATENA 450Q.", "COREK AG", "SU BADAMLI 1.5L", "SAQQIZ NANE 13.6G.").inOrder()
        assertThat(receipt.items.map { it.quantityMilli }).containsExactly(1000L, 1000L, 3000L, 2000L).inOrder()
        assertThat(receipt.items[2].price).isEqualTo(Money(1_00))
        assertThat(receipt.items[3].total).isEqualTo(Money(1_60))
        assertThat(receipt.isComplete).isTrue()
    }

    @Test fun `the shop is the one the receipt names, not the company that owns it`() {
        val receipt = parseReceiptText(eKassa)
        assertThat(receipt.store).isEqualTo("Yashil Bazar Ganjlik")
        assertThat(receipt.fiscalId).isEqualTo("7MbR5E7xNh2Y")
        assertThat(parseReceiptText(listOf("NUMUNƏ SUPERMARKET MMC", "Obyektin adı: YAŞIL BAZAR", "Çörək 1 0.60 0.60", "Cəmi 0.60")).store).isEqualTo("Yaşil Bazar")
    }

    @Test fun `a printed receipt's misreadings are read through`() {
        // As read off a photo of the paper: ədəd as ddəd or Jdəd, a 1 as I or L, and a price split at its point.
        val rows = listOf(
            "Məhsul adı Miqdar Qiymət Toplam",
            "QATIQ ATENA 450Q. ddəd .00 1.35 1.35",
            "8690000000001 ODV 18%",
            "KEFIR ATENA 1L, Odəd 2.00 I.45 2.90",
            "4760000000002 JDY 18%",
            "SU BADAMLI 1.5L, Jdəd 3.00 L. 00 3.00",
            "4760000000003 JDV 18%",
            "Yekun məbləğ 7.25",
        )
        val receipt = parseReceiptText(rows)
        assertThat(receipt.items.map { it.name }).containsExactly("QATIQ ATENA 450Q.", "KEFIR ATENA 1L", "SU BADAMLI 1.5L").inOrder()
        assertThat(receipt.items.map { it.quantityMilli }).containsExactly(1000L, 2000L, 3000L).inOrder()
        assertThat(receipt.isComplete).isTrue()
    }

    /**
     * e-kassa's columns are narrow: a number that doesn't fit leaves its last digit on the row below, and a long name carries
     * on there too. As text recognition read two real ones, with invented items.
     */
    private val cutColumns = listOf(
        "Product Quantity Price Total",
        "ALMA SIRESI NOVBAHAR 1.000 3.79 3.79", "*VAT: 18%",
        "NUGGETS TOYUQ 2.000 5.99 11.9", "*VAT: 18% 8",
        "PECENYE SUMQAYIT A 1.000 33.15 33.1", "G 5", "*VAT: 18%",
        "SOKOLAD BAKI 200G 1.000 12.99 12.9", "R 9", "*VAT: 18%",
        "KONFET SEHER 1.000 25.00 25.0", "*VAT: 18%",
        "KARTOF TOR 3 KG 2.990 1.98 5.95", "*Trade markup: 18%",
        "KEKS LALE 5ED 150QR (pc) 1 4.79 4.79", "SADE", "*VAT: 18%",
        "TENDIR COREK I (pc) 1 1.10 1.10", "RI ED", "*VAT-exempt",
        "DANA TIKE (kg) 2.108 27.9 59.0", "*VAT-exempt 0",
        "Total 157.75", "*VAT 18% = 20.00 98.75", "*Total tax = 20.00",
    )

    @Test fun `a number cut by its column takes its last digit from the row below`() {
        val receipt = parseReceiptText(cutColumns)
        assertThat(receipt.items.map { it.total.minor }).containsExactly(3_79L, 11_98L, 33_15L, 12_99L, 25_00L, 5_95L, 4_79L, 1_10L, 59_00L).inOrder()
        assertThat(receipt.items.map { it.quantityMilli }).containsExactly(1000L, 2000L, 1000L, 1000L, 1000L, 2990L, 1000L, 1000L, 2108L).inOrder()
        // One of its two digits was read, and the quantity gives the other.
        assertThat(receipt.items.last().price).isEqualTo(Money(27_99))
        assertThat(receipt.total).isEqualTo(Money(157_75))
        assertThat(receipt.isComplete).isTrue()
    }

    @Test fun `a name cut by its column is put back together`() {
        assertThat(parseReceiptText(cutColumns).items.map { it.name }).containsExactly(
            "ALMA SIRESI NOVBAHAR", "NUGGETS TOYUQ", "PECENYE SUMQAYIT AG", "SOKOLAD BAKI 200GR", "KONFET SEHER", "KARTOF TOR 3 KG",
            "KEKS LALE 5ED 150QR SADE", "TENDIR COREK IRI ED", "DANA TIKE (kg)",
        ).inOrder()
    }

    @Test fun `a cut digit that wasn't read is worked out from the quantity`() {
        val receipt = parseReceiptText(listOf("NUGGETS TOYUQ 2.000 5.99 11.9", "*VAT: 18%", "Total 11.98"))
        assertThat(receipt.items.single().total).isEqualTo(Money(11_98))
    }

    @Test fun `both of an item's numbers can be cut`() {
        val receipt = parseReceiptText(listOf("PENDIR HOLLAND (pc) 1 18.9 18.9", "*VAT: 18% 5 5", "ET QIYME (pc) 1 118. 118.", "*VAT-exempt 40 40", "Total 137.35"))
        assertThat(receipt.items.map { it.total }).containsExactly(Money(18_95), Money(118_40)).inOrder()
        assertThat(receipt.isComplete).isTrue()
    }

    @Test fun `a cut total never leaves its quantity and price to make an item`() {
        // 2.000 and 5.99 would be three at 2.00, off by a qəpik.
        val receipt = parseReceiptText(listOf("NUGGETS TOYUQ 2.000 5.99 1?.9", "Total 11.98"))
        assertThat(receipt.items).isEmpty()
    }

    @Test fun `a till that writes money with one decimal is left as it is`() {
        val receipt = parseReceiptText(listOf("Su 2 1.5 3.0", "Çörək 1 0.6 0.6", "Cəmi 3.6"))
        assertThat(receipt.items.map { it.total }).containsExactly(Money(3_00), Money(60)).inOrder()
    }

    @Test fun `a name under its numbers, as some tills print them`() {
        // As read off a photo of the paper, where the tax line's letters came out wrong, with invented items.
        val rows = listOf(
            "ET DUKANI", "2100000000011 2.000 əd 1,20 2,40", "QATIQ KENDIR", "* OOV-dan Azad",
            "2100000000028 1.000 əd 0,07 0,07", "MAGAZA PAKETI BOYUK", "OOV 18%",
            "Yekun məbləğ: 2,47", "ƏDV 18% 0,01 0,07", "Mağaza: Yaşıl Bazar",
        )
        val receipt = parseReceiptText(rows)
        assertThat(receipt.items.map { it.name }).containsExactly("QATIQ KENDIR", "MAGAZA PAKETI BOYUK").inOrder()
        assertThat(receipt.isComplete).isTrue()
        assertThat(receipt.store).isEqualTo("Yaşıl Bazar")
    }

    @Test fun `numbers in a header don't make an item when a count is worked out`() {
        val receipt = parseReceiptText(listOf("Çek nömrəsi: 104 1248 ECR: 75", "Növbə: 5 10","Çörək 1 0.60 0.60", "Cəmi 0.60"))
        assertThat(receipt.items.map { it.name }).containsExactly("Çörək")
    }

    @Test fun `columns read apart are put back into rows`() {
        val pieces = listOf(
            TextPiece(10, 100, 200, 120, "Süd 1L"), TextPiece(300, 102, 330, 121, "2"), TextPiece(400, 99, 450, 119, "1.95"), TextPiece(500, 101, 560, 120, "3.90"),
            TextPiece(10, 130, 200, 150, "Çörək"), TextPiece(400, 131, 450, 151, "0.60"), TextPiece(500, 130, 560, 150, "0.60"),
        )
        assertThat(rowsFrom(pieces)).containsExactly("Süd 1L 2 1.95 3.90", "Çörək 0.60 0.60").inOrder()
        assertThat(parseReceiptText(rowsFrom(pieces)).items).hasSize(2)
    }

    @Test fun `items fall into groups, and Kartof isn't a card payment`() {
        assertThat(groupOf("Süd Ailə 3.2% 1L")).isEqualTo(ItemGroup.DAIRY)
        assertThat(groupOf("Toyuq filesi")).isEqualTo(ItemGroup.MEAT_FISH)
        // As text recognition reads it off a receipt.
        assertThat(groupOf("Toyug filesi 1kg")).isEqualTo(ItemGroup.MEAT_FISH)
        assertThat(itemKey("Toyug filesi")).isEqualTo(itemKey("Toyuq filesi"))
        assertThat(groupOf("Kartof")).isEqualTo(ItemGroup.FRUIT_VEG)
        assertThat(groupOf("Çörək ağ")).isEqualTo(ItemGroup.BREAD)
        assertThat(groupOf("Fairy 450ml")).isEqualTo(ItemGroup.HOUSEHOLD)
        assertThat(groupOf("Paket")).isEqualTo(ItemGroup.HOUSEHOLD)
        assertThat(groupOf("Something new")).isEqualTo(ItemGroup.OTHER)
    }

    @Test fun `a product is the same whatever its size or spelling`() {
        assertThat(itemKey("Süd Ailə 3.2% 1L")).isEqualTo(itemKey("SUD AILE 3,2% 1 L"))
        assertThat(itemKey("Pomidor kq")).isEqualTo("pomidor")
    }

    @Test fun `the fiscal ID comes from the QR link or as typed`() {
        assertThat(fiscalIdFrom("https://monitoring.e-kassa.gov.az/#/index?doc=7MbR5E7xNh2Y")).isEqualTo("7MbR5E7xNh2Y")
        assertThat(fiscalIdFrom(" 7MbR5E7xNh2Y ")).isEqualTo("7MbR5E7xNh2Y")
        assertThat(fiscalIdFrom("hello")).isNull()
        // A second code on the same receipt, like a car park's, can look like an ID on its own.
        assertThat(fiscalIdInLink("7MbR5E7xNh2Y")).isNull()
        assertThat(fiscalIdInLink("https://monitoring.e-kassa.gov.az/#/index?doc=7MbR5E7xNh2Y")).isEqualTo("7MbR5E7xNh2Y")
    }

    private fun receipt(day: LocalDate, vararg items: ReceiptItem) = Receipt(0, "Yaşıl Bazar", day, items.map { it.total }.sum(), null, items.toList())
    private fun item(name: String, minor: Long) = ReceiptItem(name, 1000, Money(minor), Money(minor))

    @Test fun `a month is compared with the one before and the average months`() {
        val november = YearMonth.of(2026, 11)
        val spent = mapOf(
            november to Money(300_00),
            november.minusMonths(1) to Money(250_00),
            november.minusMonths(2) to Money(200_00),
            november.minusMonths(3) to Money(150_00),
        )
        val receipts = listOf(
            receipt(LocalDate.of(2026, 11, 3), item("Süd 1L", 4_00), item("Toyuq", 12_00), item("Süd 1L", 4_00)),
            receipt(LocalDate.of(2026, 10, 5), item("Süd 1L", 2_00)),
            receipt(LocalDate.of(2026, 9, 5), item("Süd 1L", 4_00)),
        )
        val report = groceryReport(november, spent, receipts)
        assertThat(report.spent).isEqualTo(Money(300_00))
        assertThat(report.lastMonth).isEqualTo(Money(250_00))
        assertThat(report.averages[3]).isEqualTo(Money(200_00))
        assertThat(report.averages[12]).isEqualTo(Money(200_00))
        assertThat(report.receipts).isEqualTo(1)
        assertThat(report.topItems.first().name).isEqualTo("Toyuq")
        val milk = report.topItems.first { it.key == "sud" }
        assertThat(milk.amount).isEqualTo(Money(8_00))
        assertThat(milk.times).isEqualTo(2)
        // Two months before had receipts: 2.00 and 4.00 make 3.00 a month.
        assertThat(milk.before).isEqualTo(Money(3_00))
        assertThat(report.groups.first().group).isEqualTo(ItemGroup.MEAT_FISH)
        assertThat(percentChange(Money(8_00), Money(4_00))).isEqualTo(100)
        assertThat(percentChange(Money(8_00), null)).isNull()
    }
}

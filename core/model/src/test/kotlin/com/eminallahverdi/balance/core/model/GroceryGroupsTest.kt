package com.eminallahverdi.balance.core.model

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** Which group a name on a receipt falls into, as shops here print them. */
class GroceryGroupsTest {
    private fun allIn(group: ItemGroup, vararg names: String) =
        names.forEach { assertWithMessage(it).that(groupOf(it)).isEqualTo(group) }

    @Test fun `ordinary shelf names find their group`() {
        allIn(ItemGroup.DAIRY, "Qaymaq", "Şor", "Süzmə", "Mozzarella", "Yumurta 10 əd", "Kərə yağı", "Молоко 1л", "Сыр")
        allIn(ItemGroup.MEAT_FISH, "Dana əti", "Mal əti", "Ət", "Hinduşka", "Salami", "Vetçina", "Tuna", "Somon", "Курица")
        allIn(ItemGroup.BREAD, "Çörək ağ", "Kruassan", "Simit", "Təndir çörəyi", "Хлеб")
        allIn(ItemGroup.FRUIT_VEG, "Göbələk", "Qarğıdalı", "Çiyələk", "Nar", "Ərik", "Şaftalı", "Gilas", "Kivi", "Kahı", "Kök", "Kartof", "Badımcan", "Лук")
        allIn(ItemGroup.STAPLES, "Ketçup", "Mayonez", "Sirkə", "Zeytun", "Bal", "Mürəbbə", "Spagetti", "Bulqur", "Maya", "Ədviyyat", "Un 2kq", "Bezelye", "Чай")
        allIn(ItemGroup.FROZEN, "Pizza", "Pelmeni", "Düşbərə", "Kartof fri", "Donmuş xəmir")
        allIn(ItemGroup.DRINKS, "Su 0.5L", "Qazsız su", "Kompot", "Enerji içkisi", "Ice tea", "Сок")
        allIn(ItemGroup.SWEETS, "Saqqız", "Çərəz", "Fındıq", "Qoz", "Badam", "Kraker", "Tum", "Halva", "Paxlava", "Печенье")
        allIn(ItemGroup.HOUSEHOLD, "Kibrit", "Zibil torbası", "Süngər", "Folqa", "Tualet kağızı", "Paltar sabunu", "Paket")
        allIn(ItemGroup.CARE, "Diş pastası", "Şampun", "Sabun", "Yaş salfet", "Шампунь")
        allIn(ItemGroup.OTHER, "Something new", "", "123")
    }

    @Test fun `a longer word beats one it starts with`() {
        allIn(ItemGroup.SWEETS, "Şokolad", "Şokolad südlü")
        allIn(ItemGroup.DRINKS, "Limonad 1L")
        allIn(ItemGroup.STAPLES, "Bezelye", "Mərcimək")
        allIn(ItemGroup.SWEETS, "MERCI FINDIQLI 250GR")
    }

    @Test fun `what a thing is beats what it's made of or tastes of`() {
        allIn(ItemGroup.DRINKS, "Alma şirəsi", "CAPPY UZUM SIRESI")
        allIn(ItemGroup.SWEETS, "Kartof çipsi", "Çips pendirli", "Dondurma çiyələk", "Keks limonlu")
        allIn(ItemGroup.DAIRY, "Yoqurt çiyələk", "Ayran nanəli")
        allIn(ItemGroup.STAPLES, "Toyuq ədviyyatı", "Qarğıdalı yağı", "Tomat pastası", "Üzüm sirkəsi", "Limon çayı")
        allIn(ItemGroup.CARE, "Şampun alma")
    }

    @Test fun `a brand says enough on its own, and a name cut short still reads`() {
        allIn(ItemGroup.SWEETS, "TWIX 50GR", "ETI SOK BITTER 60GR", "ETI SUT KAKAOLU 40GR", "DIROL NANE 14GR", "BISKREM KAKAO 100GR", "LAYS SMETAN 90QR (pc)")
        allIn(ItemGroup.DRINKS, "BADAMLI QAZLI 0.5LT")
        allIn(ItemGroup.HOUSEHOLD, "Fairy 450ml", "DOMESTOS LIMON 1L")
        allIn(ItemGroup.CARE, "NIVEA DEO 50ML")
        allIn(ItemGroup.DAIRY, "ATENA SMETAN 300", "SUTAS SUD 3% 1L")
    }

    @Test fun `a bag is household only when it isn't a bag of something`() {
        allIn(ItemGroup.HOUSEHOLD, "Alış-veriş paketi 40*60", "Paket böyük")
        allIn(ItemGroup.FRUIT_VEG, "Alma paket", "Kartof paket 2kq")
    }

    @Test fun `short words only match whole`() {
        // Un, su, nar, bal and ət each start other words that are something else.
        allIn(ItemGroup.MEAT_FISH, "Balıq")
        allIn(ItemGroup.CARE, "Balzam")
        allIn(ItemGroup.OTHER, "Nargile", "Universal", "Etiket")
    }
}

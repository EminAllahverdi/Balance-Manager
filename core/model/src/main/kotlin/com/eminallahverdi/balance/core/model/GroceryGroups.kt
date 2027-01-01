package com.eminallahverdi.balance.core.model

/** Where a grocery item belongs, for a report to say what the money went on. */
enum class ItemGroup(val label: String) {
    DAIRY("Dairy and eggs"),
    MEAT_FISH("Meat and fish"),
    BREAD("Bread and bakery"),
    FRUIT_VEG("Fruit and vegetables"),
    STAPLES("Staples"),
    FROZEN("Frozen and ready food"),
    DRINKS("Drinks"),
    SWEETS("Sweets and snacks"),
    HOUSEHOLD("Household"),
    CARE("Personal care"),
    OTHER("Other"),
}

/**
 * How much a word says about what a thing is. Juice is juice whatever it's made of, so "Alma şirəsi" is a drink and "Çips
 * pendirli" a snack: [KIND] outranks a [BRAND] that makes one sort of thing, which outranks what's [MADE_OF] it or only
 * tastes of it. [LAST_RESORT] words, like paket, count only when nothing else does.
 */
private enum class WordWeight { LAST_RESORT, MADE_OF, BRAND, KIND }

private class GroupWord(val group: ItemGroup, val weight: WordWeight, val text: String, val whole: Boolean, val first: Boolean)

/**
 * The words that give a group away, in Azerbaijani, Russian and English, with the Turkish and the brands shops here sell.
 * A word matches the start of a word on the receipt, so süd finds südlü and a name the till cut short still reads. One
 * with = has to match whole, like nar, which isn't nargile. One with ^ also has to come first, like the brand Eti, which
 * is the ending of mal əti anywhere else. Spelling is folded on both sides, as [readFold] does.
 */
private fun wordsFor(group: ItemGroup, kinds: String = "", brands: String = "", madeOf: String = "", lastResort: String = ""): List<GroupWord> =
    listOf(WordWeight.KIND to kinds, WordWeight.BRAND to brands, WordWeight.MADE_OF to madeOf, WordWeight.LAST_RESORT to lastResort).flatMap { (weight, list) ->
        list.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { word ->
            val first = word.startsWith('^')
            GroupWord(group, weight, readFold(word.trimStart('^', '=')), whole = first || word.startsWith('='), first = first)
        }
    }

private val GROUP_WORDS: Map<Char, List<GroupWord>> = listOf(
    wordsFor(
        ItemGroup.DAIRY,
        kinds = "qatıq, yoqurt, yogurt, yoğurt, kefir, ayran, kərə, kəsmik, tost pendir, tost peynir, йогурт, кефир, творог, ряженк, сливочн, yoghurt, butter",
        brands = "svalya, president, prezident, milla, atena, doyarushka, doyaruşka, danone, activia, aktivia, valio, hochland, xoxland, viola, almette, philadelphia, parmalat, sütaş, azersüd",
        madeOf = "süd, süt, pendir, peynir, motal, brınza, mozzarella, mozarella, suluquni, qauda, çeddar, parmezan, labne, süzmə, =şor, smetan, xama, qaymaq, slivki, yumurta, " +
            "молок, молоч, =сыр, сырн, сметан, сливк, яйц, =яйцо, брынз, milk, cheese, cream cheese, =egg, =eggs, gouda, cheddar",
        lastResort = "pınar, =cream",
    ),
    wordsFor(
        ItemGroup.MEAT_FISH,
        kinds = "=ət, mal əti, kolbas, sosis, sardel, qiymə, farş, kotlet, basdırma, sucuk, sucuq, paştet, колбас, сосиск, сардел, фарш, котлет, sausage, =mince",
        brands = "cennet halal, cənnət halal, oxot, охотнич, miratorq, мираторг, santa bremor",
        madeOf = "toyuq, tavuq, tavuk, cücə, =hindi, hinduşka, hinduşqa, dana, quzu, qoyun, dovşan, ördək, salami, vetçina, bekon, jambon, qanad, =bud, =budu, ciyər, steyk, kabab, " +
            "balıq, somon, losos, forel, skumbri, tunes, =tuna, kilkə, seld, sudak, nərə, krevet, karides, krab, kalamar, " +
            "мяс, говяд, баран, куриц, курин, =кур, индейк, ветчин, бекон, рыб, лосос, семг, форел, сельд, скумбри, тунец, кревет, chicken, beef, lamb, =ham, bacon, steak, fish, salmon, shrimp",
        lastResort = "=kürü, икра",
    ),
    wordsFor(
        ItemGroup.BREAD,
        kinds = "çörək, lavaş, lavash, bulka, bulki, buloçk, =baton, təndir, tendir, yuxa, simit, kruassan, kruasan, danish, baget, qoğal, =tost, suxari, pide, tortilla, " +
            "хлеб, =батон, лаваш, булк, булоч, круассан, сухари, багет, bread, =bun, =buns, croissant, bagel, toast, baguette",
        brands = "=days",
        madeOf = "xəmir, xamir, тесто, dough",
        lastResort = "azcake",
    ),
    wordsFor(
        ItemGroup.FRUIT_VEG,
        madeOf = "=alma, almalı, =alması, armud, banan, portağal, mandarin, naringi, limon, qreypfrut, üzüm, qarpız, yemiş, =nar, =narlı, ərik, şaftalı, gavalı, alça, gilas, albalı, vişnə, çiyələk, " +
            "moruq, qaragilə, böyürtkən, heyva, əncir, xurma, kivi, ananas, avokado, manqo, feyxoa, zoğal, meyvə, " +
            "pomidor, tomat, xiyar, kartof, soğan, sarımsaq, kələm, yerkökü, =kök, çuğundur, turp, göyərt, badımcan, bibər, göbələk, şampinyon, qarğıdalı, ispanaq, =kahı, reyhan, keşniş, cəfəri, şüyüd, " +
            "=nanə, =tərə, tərəvəz, balqabaq, qabaq, brokoli, kərəviz, zəncəfil, aysberq, rukkola, =salat, " +
            "яблок, груш, банан, апельсин, мандарин, лимон, виноград, арбуз, дыня, гранат, персик, абрикос, =слива, =сливы, вишн, черешн, клубник, малин, киви, ананас, хурма, фрукт, " +
            "помидор, томат, огур, картоф, =лук, чеснок, капуст, морков, свекл, перец, баклаж, гриб, шампин, зелень, укроп, петруш, кукуруз, шпинат, кабач, тыкв, овощ, =салат, " +
            "apple, =pear, =pears, banana, orange, lemon, grape, melon, watermelon, peach, apricot, plum, cherr, strawberr, raspberr, kiwi, pineapple, mango, avocado, fruit, " +
            "tomato, cucumber, potato, onion, garlic, cabbage, carrot, pepper, eggplant, mushroom, =corn, spinach, lettuce, pumpkin, vegetable, =salad",
    ),
    wordsFor(
        ItemGroup.STAPLES,
        kinds = "düyü, makaron, spaget, vermişel, əriştə, lapşa, =un, =unu, =yağ, =yağı, =çay, =çayı, qəhvə, kofe, mərcimək, mercimek, qreçka, qarabaşaq, bulqur, bulğur, yulaf, perlovka, manna, yarma, nişasta, =maya, " +
            "=mayası, ədviy, sirkə, ketçup, ketçap, ketcap, ketçub, mayonez, xardal, =sous, =sousu, =sosu, tomat past, pomidor past, mürəbbə, povidlo, şorba, =sup, bulyon, kornfleks, müsli, qranola, turşu, " +
            "=рис, макарон, спагет, вермишел, лапш, =мука, =масло, =чай, кофе, гречк, гречн, чечев, горох, овсян, хлопья, крупа, крахмал, дрожж, специ, приправ, уксус, кетчуп, майонез, горчиц, соус, варень, =джем, =суп, бульон, " +
            "=rice, pasta, spaghetti, noodle, flour, =oil, =tea, coffee, lentil, chickpea, =oats, oatmeal, cereal, cornflakes, granola, spice, vinegar, ketchup, mayonnaise, mustard, sauce, =jam, soup",
        brands = "nescafe, neskafe, jacobs, yakobs, lavazza, azerçay, azərçay, maryam, ahmad, lipton, makfa, barilla, mistral, uvelka, bonduelle, heinz, calve, maqqi, maggi, knorr, rollton, doşirak, tukaş",
        madeOf = "=şəkər, =şəkəri, =qənd, =duz, =duzu, noxud, lobya, bezelye, zeytun, =bal, =balı, istiot, zəfəran, sumax, darçın, kakao, vanil, tahin, " +
            "сахар, =соль, фасол, оливк, маслин, =мед, корица, sugar, =salt, =bean, =beans, honey, =olive, =olives, cocoa",
        lastResort = "=sos, konserv, консерв, паста",
    ),
    wordsFor(
        ItemGroup.FROZEN,
        kinds = "pelmen, düşbərə, xinqal, xinkal, varenik, pizza, naget, naqqet, qutab, kartof fri, =fri, börek, börək, çeburek, blinçik, lahmacun, dönər, şaurma, dolma, plov, sendviç, sandviç, donmuş, dondurulmuş, yarımfabrikat, " +
            "пельмен, вареник, пицц, наггетс, нагетс, блинчик, чебурек, хинкал, заморож, сэндвич, frozen, nugget, french fries, dumpling, sandwich",
        madeOf = "burger, hamburger, hot doq, hot dog",
    ),
    wordsFor(
        ItemGroup.DRINKS,
        kinds = "=su, =suyu, şirə, =sok, =soku, nektar, limonad, kompot, şərbət, =kola, =cola, koka kola, coca cola, ice tea, iced tea, soyuq çay, enerji, enerjet, =içki, =içkisi, pivə, şərab, =araq, =arağı, votka, viski, konyak, şampan, kvas, " +
            "=вода, =сок, нектар, лимонад, компот, пиво, =вино, водка, виски, коньяк, квас, минерал, энергет, напит, =кола, =water, juice, nectar, lemonade, =beer, =wine, vodka, whisk, =soda, drink",
        brands = "sirab, badamlı, =qax, slavyanka, borjomi, borcomi, istisu, erikli, aqua, bonaqua, evian, fanta, sprite, pepsi, mirinda, schweppes, şveps, red bull, redbull, =hell, fuse tea, fusetea, fuze tea, nestea, " +
            "cappy, jale, jalə, sandora, natakhtari, tarxun, =rich, dobriy, добрый",
        lastResort = "qazsız, qazlı, mineral",
    ),
    wordsFor(
        ItemGroup.SWEETS,
        kinds = "^eti, şokolad, çikolata, konfet, peçen, biskvit, biskuvi, vafli, qofret, gofret, tort, =kek, keks, =keki, dondurma, çips, kreker, kraker, popkorn, hot corn, =tum, =tumu, çərəz, batonçik, marmelad, zefir, halva, paxlava, " +
            "şəkərbura, lokum, saqqız, piroq, pirojna, pudinq, jele, qozinaq, suxarik, şirniyyat, " +
            "шоколад, конфет, печень, вафл, торт, пирож, морожен, чипс, крекер, кекс, зефир, мармелад, халва, жеват, жвачк, семеч, батончик, сухарик, " +
            "chocolate, candy, cookie, biscuit, cake, ice cream, chips, crisps, wafer, cracker, popcorn, =gum, marshmallow, muffin, brownie, =pie, dessert",
        brands = "snickers, =mars, twix, bounty, milky way, kitkat, kit kat, kinder, ferrero, rocher, raffaello, rafaello, =merci, storck, milka, alpen, ülker, tutku, biskrem, halley, oreo, barni, orion, roshen, spartak, nutella, " +
            "toblerone, lindt, ritter, haribo, skittles, mentos, chupa, orbit, dirol, eclipse, =lays, =lay, doritos, pringles, cheetos, çitos, ruffles, estrella, kirieşki, tic tac, nesquik, albeni, luppo, rulokat, =love is",
        madeOf = "fındıq, fıstıq, püstə, =qoz, =qozu, badam, keşyu, kişmiş, karamel, kokos, орех, фундук, миндал, арахис, фисташ, изюм, peanut, almond, hazelnut, walnut, pistachio, =nuts, raisin, caramel",
    ),
    wordsFor(
        ItemGroup.HOUSEHOLD,
        kinds = "kağız, salfet, yuyucu, yuma toz, paltar sabun, bulaşı, bulashi, ağardıcı, zibil, folqa, süngər, qubka, kibrit, =şam, batareya, lampa, əlcək, süpürgə, hava təravət, sellofan, perqament, " +
            "бумаг, салфет, моющ, отбелив, губк, фольг, спичк, батарейк, мусор, =paper, napkin, detergent, bleach, tissue, foil, sponge, garbage, battery",
        brands = "ariel, persil, =tide, fairy, domestos, =ace, =bref, =cif, =pril, lenor, vanish, calgon, somat, =losk, bingo, duracell, zewa, selpak, papia, =omo, glade",
        madeOf = "порош",
        lastResort = "paket, пакет, =bez, =bezi, torba, =toz, =bag, =bags",
    ),
    wordsFor(
        ItemGroup.CARE,
        kinds = "şampun, diş past, diş fırça, sabun, dezodorant, =deo, antiperspirant, yaş salfet, uşaq bezi, bebek bezi, biberon, prokladka, gigiyenik, pambıq, qulaq çöp, ülgüc, losyon, balzam, duş gel, əl krem, üz krem, saç boya, ətir, " +
            "шампун, зубн, мыло, дезодорант, подгузник, проклад, бритв, влажн, бальзам, shampoo, toothpaste, toothbrush, soap, deodorant, diaper, nappies, conditioner, shower gel, razor, lotion",
        brands = "pampers, huggies, molfix, =always, kotex, naturella, libresse, gillette, rexona, nivea, =dove, colgate, oral b, blend a med, blendamed, sensodyne, splat, lacalut, head shoulders, pantene, garnier, loreal, palmolive, " +
            "=duru, =fa, old spice, =axe, johnson, syoss, durex",
        lastResort = "krem, =gel, =geli, крем, гель",
    ),
).flatten().groupBy { it.text.first() }

private val NOT_LETTERS = Regex("""[^\p{L}]+""")

/**
 * Which group an item's name belongs to. The word that says the most decides, and of two that say as much the longer one,
 * then the earlier one: "Kartof çipsi" is a snack, "Alma şirəsi" a drink, "Limonad" isn't lemons, and a bag is household
 * only when it isn't a bag of something.
 */
fun groupOf(name: String): ItemGroup {
    val text = readFold(name).replace(NOT_LETTERS, " ").trim()
    var best: GroupWord? = null
    var at = 0
    while (at < text.length) {
        for (word in GROUP_WORDS[text[at]].orEmpty()) {
            if (word.first && at > 0 || !text.startsWith(word.text, at)) continue
            val end = at + word.text.length
            if (word.whole && end < text.length && text[end] != ' ') continue
            val found = best
            if (found == null || word.weight > found.weight || (word.weight == found.weight && word.text.length > found.text.length)) best = word
        }
        val space = text.indexOf(' ', at)
        at = if (space < 0) text.length else space + 1
    }
    return best?.group ?: ItemGroup.OTHER
}

package com.v2ray.ang.util

/**
 * Pure, offline country-flag detection from a server remark.
 * No GeoIP or network lookup: data-saver mode must never burn package data
 * just to decorate the server list.
 */
object CountryFlag {

    private val keywords: List<Pair<String, String>> = listOf(
        // Netherlands (the user's usual servers) first
        "netherlands" to "🇳🇱", "holland" to "🇳🇱", "amsterdam" to "🇳🇱",
        "rotterdam" to "🇳🇱", "هلند" to "🇳🇱", "آمستردام" to "🇳🇱",
        "germany" to "🇩🇪", "frankfurt" to "🇩🇪", "berlin" to "🇩🇪",
        "munich" to "🇩🇪", "nuremberg" to "🇩🇪", "falkenstein" to "🇩🇪",
        "آلمان" to "🇩🇪", "فرانکفورت" to "🇩🇪",
        "finland" to "🇫🇮", "helsinki" to "🇫🇮", "فنلاند" to "🇫🇮",
        "france" to "🇫🇷", "paris" to "🇫🇷", "فرانسه" to "🇫🇷", "پاریس" to "🇫🇷",
        "united kingdom" to "🇬🇧", "london" to "🇬🇧", "england" to "🇬🇧",
        "انگلستان" to "🇬🇧", "بریتانیا" to "🇬🇧", "لندن" to "🇬🇧",
        "united states" to "🇺🇸", "america" to "🇺🇸", "new york" to "🇺🇸",
        "los angeles" to "🇺🇸", "dallas" to "🇺🇸", "chicago" to "🇺🇸",
        "آمریکا" to "🇺🇸",
        "turkey" to "🇹🇷", "türkiye" to "🇹🇷", "istanbul" to "🇹🇷",
        "ترکیه" to "🇹🇷", "استانبول" to "🇹🇷",
        "emirates" to "🇦🇪", "dubai" to "🇦🇪", "امارات" to "🇦🇪", "دبی" to "🇦🇪",
        "singapore" to "🇸🇬", "سنگاپور" to "🇸🇬",
        "sweden" to "🇸🇪", "stockholm" to "🇸🇪", "سوئد" to "🇸🇪",
        "switzerland" to "🇨🇭", "zurich" to "🇨🇭", "سوئیس" to "🇨🇭",
        "austria" to "🇦🇹", "vienna" to "🇦🇹", "اتریش" to "🇦🇹",
        "poland" to "🇵🇱", "warsaw" to "🇵🇱", "لهستان" to "🇵🇱",
        "czech" to "🇨🇿", "prague" to "🇨🇿", "چک" to "🇨🇿",
        "romania" to "🇷🇴", "bucharest" to "🇷🇴", "رومانی" to "🇷🇴",
        "bulgaria" to "🇧🇬", "sofia" to "🇧🇬", "بلغارستان" to "🇧🇬",
        "spain" to "🇪🇸", "madrid" to "🇪🇸", "اسپانیا" to "🇪🇸",
        "italy" to "🇮🇹", "milan" to "🇮🇹", "ایتالیا" to "🇮🇹",
        "ireland" to "🇮🇪", "dublin" to "🇮🇪", "ایرلند" to "🇮🇪",
        "norway" to "🇳🇴", "oslo" to "🇳🇴", "نروژ" to "🇳🇴",
        "denmark" to "🇩🇰", "copenhagen" to "🇩🇰", "دانمارک" to "🇩🇰",
        "belgium" to "🇧🇪", "brussels" to "🇧🇪", "بلژیک" to "🇧🇪",
        "canada" to "🇨🇦", "toronto" to "🇨🇦", "کانادا" to "🇨🇦",
        "japan" to "🇯🇵", "tokyo" to "🇯🇵", "ژاپن" to "🇯🇵",
        "korea" to "🇰🇷", "seoul" to "🇰🇷", "کره" to "🇰🇷",
        "hong kong" to "🇭🇰", "هنگ کنگ" to "🇭🇰",
        "india" to "🇮🇳", "mumbai" to "🇮🇳", "هند" to "🇮🇳",
        "australia" to "🇦🇺", "sydney" to "🇦🇺", "استرالیا" to "🇦🇺",
        "russia" to "🇷🇺", "moscow" to "🇷🇺", "روسیه" to "🇷🇺",
        "ukraine" to "🇺🇦", "kyiv" to "🇺🇦", "اوکراین" to "🇺🇦",
        "lithuania" to "🇱🇹", "latvia" to "🇱🇻", "estonia" to "🇪🇪",
        "hungary" to "🇭🇺", "budapest" to "🇭🇺", "مجارستان" to "🇭🇺",
        "greece" to "🇬🇷", "athens" to "🇬🇷", "یونان" to "🇬🇷",
        "portugal" to "🇵🇹", "lisbon" to "🇵🇹", "پرتغال" to "🇵🇹",
        "qatar" to "🇶🇦", "doha" to "🇶🇦", "قطر" to "🇶🇦",
        "bahrain" to "🇧🇭", "بحرین" to "🇧🇭",
        "oman" to "🇴🇲", "muscat" to "🇴🇲", "عمان" to "🇴🇲",
        "armenia" to "🇦🇲", "yerevan" to "🇦🇲", "ارمنستان" to "🇦🇲",
        "georgia" to "🇬🇪", "tbilisi" to "🇬🇪", "گرجستان" to "🇬🇪",
        "azerbaijan" to "🇦🇿", "baku" to "🇦🇿", "آذربایجان" to "🇦🇿",
        "kazakhstan" to "🇰🇿", "قزاقستان" to "🇰🇿",
        "iran" to "🇮🇷", "tehran" to "🇮🇷", "ایران" to "🇮🇷", "تهران" to "🇮🇷"
    )

    // Standalone ISO codes, matched on word boundaries only.
    private val codes: Map<String, String> = mapOf(
        "nl" to "🇳🇱", "de" to "🇩🇪", "fi" to "🇫🇮", "fr" to "🇫🇷",
        "uk" to "🇬🇧", "gb" to "🇬🇧", "us" to "🇺🇸", "usa" to "🇺🇸",
        "tr" to "🇹🇷", "ae" to "🇦🇪", "sg" to "🇸🇬", "se" to "🇸🇪",
        "ch" to "🇨🇭", "at" to "🇦🇹", "pl" to "🇵🇱", "cz" to "🇨🇿",
        "ro" to "🇷🇴", "bg" to "🇧🇬", "es" to "🇪🇸", "it" to "🇮🇹",
        "ie" to "🇮🇪", "no" to "🇳🇴", "dk" to "🇩🇰", "be" to "🇧🇪",
        "ca" to "🇨🇦", "jp" to "🇯🇵", "kr" to "🇰🇷", "hk" to "🇭🇰",
        "in" to "🇮🇳", "au" to "🇦🇺", "ru" to "🇷🇺", "ua" to "🇺🇦",
        "lt" to "🇱🇹", "lv" to "🇱🇻", "ee" to "🇪🇪", "hu" to "🇭🇺",
        "gr" to "🇬🇷", "pt" to "🇵🇹", "qa" to "🇶🇦", "bh" to "🇧🇭",
        "om" to "🇴🇲", "am" to "🇦🇲", "ge" to "🇬🇪", "az" to "🇦🇿",
        "kz" to "🇰🇿", "ir" to "🇮🇷"
    )

    private val ambiguousCodes = setOf("in", "it", "us", "am", "no", "at", "be")

    fun flagForRemarks(remarks: String?): String {
        if (remarks.isNullOrBlank()) return "🌐"
        // Flag emoji already present: regional-indicator pair.
        val cps = remarks.codePoints().toArray()
        for (i in 0 until cps.size - 1) {
            if (cps[i] in 0x1F1E6..0x1F1FF && cps[i + 1] in 0x1F1E6..0x1F1FF) {
                return String(Character.toChars(cps[i])) + String(Character.toChars(cps[i + 1]))
            }
        }
        val lower = remarks.lowercase()
        for ((keyword, flag) in keywords) {
            // Latin keywords must match on word boundaries ("oman" inside
            // "woman" is not Oman); Persian keywords match as substrings.
            val matched = if (keyword[0].code < 128) {
                Regex("(?<![a-z])" + Regex.escape(keyword) + "(?![a-z])")
                    .containsMatchIn(lower)
            } else {
                lower.contains(keyword)
            }
            if (matched) return flag
        }
        // Codes that are also common English words (in, it, us, am, no, at,
        // be) only count when written uppercase, as in "US-West" or "IN 2";
        // lowercase prose must not turn into a country.
        for (token in remarks.split(Regex("[^A-Za-z]+"))) {
            if (token.isEmpty()) continue
            val code = token.lowercase()
            val flag = codes[code] ?: continue
            if (code in ambiguousCodes && token != token.uppercase()) continue
            return flag
        }
        return "🌐"
    }
}

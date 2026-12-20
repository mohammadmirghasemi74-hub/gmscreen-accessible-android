package com.gmscreen.accessible.voice

import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.util.I18n

object ChannelMatcher {

    private val PERSIAN_ARABIC_DIGITS = mapOf(
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9'
    )

    private val EN_NUM_WORDS = mapOf(
        "zero" to 0, "oh" to 0, "one" to 1, "first" to 1, "two" to 2, "second" to 2,
        "three" to 3, "third" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11,
        "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
        "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19,
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
        "hundred" to 100, "thousand" to 1000
    )

    private val AR_NUM_WORDS = mapOf(
        "صفر" to 0, "واحد" to 1, "اول" to 1, "الاول" to 1, "الأول" to 1,
        "اثنين" to 2, "اثنان" to 2, "ثاني" to 2, "الثاني" to 2,
        "ثلاثة" to 3, "ثلاث" to 3, "ثالث" to 3, "الثالث" to 3,
        "اربعة" to 4, "أربعة" to 4, "اربع" to 4, "خمسة" to 5, "خمس" to 5,
        "ستة" to 6, "ست" to 6, "سبعة" to 7, "سبع" to 7, "ثمانية" to 8, "ثماني" to 8,
        "تسعة" to 9, "تسع" to 9, "عشرة" to 10, "عشر" to 10,
        "عشرين" to 20, "عشرون" to 20, "ثلاثين" to 30, "ثلاثون" to 30,
        "اربعين" to 40, "خمسين" to 50, "ستين" to 60, "سبعين" to 70, "ثمانين" to 80, "تسعين" to 90,
        "مئة" to 100, "مية" to 100, "مائة" to 100, "مئتين" to 200, "الف" to 1000, "ألف" to 1000
    )

    private val FA_NUM_WORDS = mapOf(
        "صفر" to 0, "یک" to 1, "یکم" to 1, "یکمی" to 1, "اول" to 1, "اولین" to 1,
        "دو" to 2, "دومی" to 2, "دوم" to 2, "سه" to 3, "سوم" to 3, "سومی" to 3,
        "چهار" to 4, "چهارم" to 4, "چهارمی" to 4, "پنج" to 5, "پنجم" to 5, "پنجمی" to 5,
        "شش" to 6, "شیش" to 6, "ششم" to 6, "شیشم" to 6, "هفت" to 7, "هفتم" to 7,
        "هشت" to 8, "هشتم" to 8, "نه" to 9, "نهم" to 9, "ده" to 10, "دهم" to 10,
        "یازده" to 11, "یازدهم" to 11, "دوازده" to 12, "دوازدهم" to 12,
        "سیزده" to 13, "سیزدهم" to 13, "چهارده" to 14, "چهاردهم" to 14,
        "پانزده" to 15, "پونزده" to 15, "پانزدهم" to 15, "پونزدهم" to 15,
        "شانزده" to 16, "شونزده" to 16, "شانزدهم" to 16, "شونزدهم" to 16,
        "هفده" to 17, "هفدهم" to 17, "هیجده" to 18, "هجده" to 18, "هیجدهم" to 18, "هجدهم" to 18,
        "نوزده" to 19, "نوزدهم" to 19,
        "بیست" to 20, "بیستم" to 20, "سی" to 30, "چهل" to 40, "چهلم" to 40, "پنجاه" to 50, "شصت" to 60,
        "هفتاد" to 70, "هشتاد" to 80, "نود" to 90,
        "صد" to 100, "دویست" to 200, "سیصد" to 300, "چهارصد" to 400, "پانصد" to 500,
        "ششصد" to 600, "هفتصد" to 700, "هشتصد" to 800, "نهصد" to 900, "هزار" to 1000
    )

    private val GEM_SUBBRANDS = setOf(
        "drama", "series", "classic", "comedy", "bollywood", "action", "life",
        "junior", "kids", "fit", "food", "nature", "documentary", "doc", "arabia",
        "travel", "academy", "pixel", "film", "music", "sport", "sports", "fashion",
        "entertainment", "rubix", "river", "onyx", "mifa", "24b"
    )

    private val PERSIANA_SUBBRANDS = setOf(
        "cinema", "rap", "mix", "setmix", "comedy", "family", "junior", "nostalgia",
        "science", "documentary", "doc", "sports", "sport", "billboard", "korea",
        "series", "iranian", "folk", "medical", "fight", "china", "podcast", "reality",
        "teen", "voyage"
    )

    private val WORDS_MAP = listOf(
        "اچ دی" to "hd", "اچ‌دی" to "hd", "اچدی" to "hd", "hd" to "hd",
        "فول اچ دی" to "fhd hd", "fhd" to "fhd hd", "اس دی" to "sd", "sd" to "sd",
        "فورکی" to "4k", "4k" to "4k", "یو اچ دی" to "uhd 4k",
        "جم سریز" to "gem series", "جم سریس" to "gem series", "جم سریال" to "gem series",
        "جم دراما" to "gem drama", "جم بالیوود" to "gem bollywood", "جم جونیور" to "gem junior kids",
        "جم فود" to "gem food", "جم تراول" to "gem travel", "جم طبیعت" to "gem nature",
        "جم کمدی" to "gem comedy", "جم ورزش" to "gem sport sports", "جم فیلم" to "gem film",
        "جم اکشن" to "gem action", "جم کلاسیک" to "gem classic", "جم لایف" to "gem life",
        "جم روبیکس" to "gem rubix", "جم ریور" to "gem river", "جم اونیکس" to "gem onyx", "جم میفا" to "gem mifa",
        "جم" to "gem", "دراما" to "drama", "سریز" to "series", "کلاسیک" to "classic",
        "کمدی" to "comedy", "بالیوود" to "bollywood", "اکشن" to "action", "روبیکس" to "rubix",
        "ریور" to "river", "اونیکس" to "onyx", "میفا" to "mifa", "پلاس" to "plus",
        "پرشیانا ست میکس" to "persiana setmix", "پرشیانا ستمیکس" to "persiana setmix",
        "پرشیانا ست مکس" to "persiana setmix", "پرشیانا سه میکس" to "persiana setmix",
        "پرشیانا سمیکس" to "persiana setmix", "پرشین ست میکس" to "persiana setmix",
        "برشیانا ست میکس" to "persiana setmix", "فریشیانا ست میکس" to "persiana setmix",
        "پرشیانا سینما" to "persiana cinema", "پرشیانا رپ" to "persiana rap",
        "پرشیانا کمدی" to "persiana comedy", "پرشیانا فمیلی" to "persiana family",
        "پرشیانا جونیور" to "persiana junior kids", "پرشیانا نوستالژی" to "persiana nostalgia",
        "پرشیانا ساینس" to "persiana science", "پرشیانا کره" to "persiana korea",
        "پرشیانا ورزش" to "persiana sports", "پرشیانا" to "persiana", "فریشیانا" to "persiana",
        "ست میکس" to "setmix", "ست مکس" to "setmix", "ست میک" to "setmix", "ستمیکس" to "setmix",
        "سه میکس" to "setmix", "سمیکس" to "setmix", "سیت میکس" to "setmix",
        "شمشاد" to "shamshad", "پویا" to "pooya pouya",
        "ورزش" to "varzesh sport sports", "اسپورت" to "sport sports varzesh", "رادیو" to "radio",
        "امید دانا" to "omid dana", "امیددانا" to "omid dana", "امید دانه" to "omid dana",
        "اومید دانا" to "omid dana", "اومید دانه" to "omid dana",
        "عمید دانا" to "omid dana", "عمید دانه" to "omid dana",
        "دانا" to "dana", "دانه" to "dana", "امید" to "omid", "اومید" to "omid", "عمید" to "omid",
        "ایران اینترنشنال" to "iran international intl", "ایران اینتر نشنال" to "iran international intl",
        "ایران اینترناشونال" to "iran international intl", "ایران انترنشنال" to "iran international intl",
        "ایران انتر نشنال" to "iran international intl", "ایران" to "iran",
        "اینترنشنال" to "international intl", "اینتر نشنال" to "international intl",
        "اینترناشونال" to "international intl", "انتر نشنال" to "international intl",
        "انترناشونال" to "international intl", "انترناشنال" to "international intl",
        "موزیک" to "music", "خبر" to "khabar irinn news", "نسیم" to "nasim",
        "آی فیلم" to "ifilm", "ای فیلم" to "ifilm", "آیفیلم" to "ifilm",
        "منوتو" to "manoto", "من و تو" to "manoto", "منو تو" to "manoto",
        "بی بی سی" to "bbc", "تپش" to "tapesh", "رادیو جوان" to "radio javan", "پی ام سی" to "pmc",
        "الجزيرة" to "al jazeera", "العربية" to "al arabiya", "ام بي سي" to "mbc", "بي بي سي" to "bbc",
        "روسيا اليوم" to "rt arabic", "سكاي نيوز" to "sky news", "روتانا" to "rotana",
        "برشیانا" to "persiana", "ايران انترناشونال" to "iran international intl", "ايران" to "iran", "نشنال جئو" to "national geographic"
    ).sortedByDescending { it.first.length }

    private val AR_NUM_WORDS_NORM: Map<String, Int> by lazy {
        AR_NUM_WORDS.entries.associate { (k, v) -> normalizeText(k) to v }
    }
    private val FA_NUM_WORDS_NORM: Map<String, Int> by lazy {
        FA_NUM_WORDS.entries.associate { (k, v) -> normalizeText(k) to v }
    }

    private val REGEX_DIACRITICS = Regex("[\\u064B-\\u065F\\u0670\\u200c\\u200e\\u200f]")
    private val REGEX_WS = Regex("\\s+")
    private val REGEX_NON_LATIN = Regex("[^a-z]")
    private val REGEX_ARABIC_VOWELS = Regex("[اوي]")
    private val REGEX_NON_ALNUM_WS = Regex("[^a-zA-Z0-9\\s]")
    private val REGEX_DIGITS = Regex("\\b\\d+\\b")
    private val REGEX_NUM_1_5 = Regex("\\b(\\d{1,5})\\b")
    private val REGEX_PREFIX_EN = Regex("^(?:go\\s+to\\s+channel\\s+|go\\s+to\\s+|switch\\s+to\\s+channel\\s+|switch\\s+to\\s+|open\\s+channel\\s+|open\\s+|play\\s+channel\\s+|channel\\s+|chanell\\s+|ch\\s+)+")
    private val REGEX_PREFIX_AR = Regex("^(?:انتقل\\s+(?:الى|على)\\s+|حول\\s+(?:الى|على)\\s+|افتح\\s+(?:لی\\s+)?|شغل\\s+(?:لی\\s+)?|حط\\s+(?:على\\s+)?|روح\\s+(?:على|الى)\\s+|من\\s+فضلك\\s+|لو\\s+سمحت\\s+|(?:ال)?قنا[هت]\\s+|(?:ال)?محط[هت]\\s+)+")
    private val REGEX_PREFIX_FA = Regex("^(?:برو\\s*به\\s*|برو\\s*روی\\s*|برو\\s+|بزن\\s*روی\\s*|بزن\\s*به\\s*|بزن\\s+|بزار\\s*روی\\s*|بگذار\\s*روی\\s*|بذار\\s*روی\\s*|بزار\\s+|بذار\\s+|لطفا\\s+|کانال\\s+|شبکه\\s+|شماره\\s+)+")
    private val REGEX_SUFFIX_FA = Regex("\\s+(?:رو\\s*بیار|بیار|رو\\s*باز\\s*کن|باز\\s*کن|رو\\s*پخش\\s*کن|پخش\\s*کن|بزار|بذار)$")
    private val REGEX_EXPLICIT_NUM_PREFIX = Regex("^(?:go\\s+to\\s+channel|channel|chanell|ch|برو\\s+کانال|برو\\s+شبکه|برو\\s+به\\s+کانال|کانال|شبکه|شماره|رقم|قناه|القناه|قنات|القنات)\\b")

    private val WORDS_MAP_COMPILED: List<Pair<Regex, String>> by lazy {
        WORDS_MAP.map { (srcWord, engVal) ->
            val pat = Regex("(?:\\b|(?<=\\s)|(?<=^))" + Regex.escape(normalizeText(srcWord)) + "(?:\\b|(?=\\s)|(?=$))")
            pat to " $engVal "
        }
    }

    private data class CachedChannelMeta(
        val nClean: String,
        val nTokens: List<String>,
        val nPhon: List<String>,
        val nSkel: String,
        val chDigits: Set<String>,
        val chGemSubs: Set<String>,
        val chPersianaSubs: Set<String>,
        val chHasPlus: Boolean,
        val chHasHd: Boolean,
        val chHasSd: Boolean,
        val chHasIranian: Boolean,
        val hasDana: Boolean,
        val hasMellig: Boolean,
        val hasRadio: Boolean,
        val hasIrib: Boolean,
        val hasVarzeshOnly: Boolean,
        val hasIfilm: Boolean,
        val hasTwo: Boolean,
        val hasDari: Boolean,
        val hasIfilmOther: Boolean,
        val hasIntl: Boolean,
        val hasIran: Boolean,
        val nonGenericTokens: List<String>
    )

    private val channelMetaCache = java.util.concurrent.ConcurrentHashMap<String, CachedChannelMeta>()

    private fun getChannelMeta(sName: String): CachedChannelMeta {
        channelMetaCache[sName]?.let { return it }
        if (channelMetaCache.size > 8000) {
            channelMetaCache.clear()
        }
        val nClean = cleanChannelText(sName)
        val nTokens = nClean.split(" ").filter { it.isNotBlank() }
        val nPhon = nTokens.map { doubleMetaphone(it) }
        val nSkel = phoneticSkeleton(sName)
        val chDigits = REGEX_DIGITS.findAll(nClean).map { it.value }.toSet()
        val chGemSubs = nTokens.filter { it in GEM_SUBBRANDS }.toSet()
        val chPersianaSubs = nTokens.filter { it in PERSIANA_SUBBRANDS }.toSet()
        val chHasPlus = nTokens.contains("plus") || sName.contains("+")
        val chHasHd = nTokens.contains("hd") || sName.contains("HD", ignoreCase = true)
        val chHasSd = nTokens.contains("sd") || sName.contains("SD", ignoreCase = true)
        val chHasIranian = nTokens.contains("iranian")
        val nonGenericTokens = nTokens.filter { it !in listOf("hd", "sd", "tv", "fhd", "4k") }
        val meta = CachedChannelMeta(
            nClean = nClean,
            nTokens = nTokens,
            nPhon = nPhon,
            nSkel = nSkel,
            chDigits = chDigits,
            chGemSubs = chGemSubs,
            chPersianaSubs = chPersianaSubs,
            chHasPlus = chHasPlus,
            chHasHd = chHasHd,
            chHasSd = chHasSd,
            chHasIranian = chHasIranian,
            hasDana = nTokens.contains("dana"),
            hasMellig = nTokens.contains("mellig"),
            hasRadio = nTokens.contains("radio"),
            hasIrib = nTokens.contains("irib"),
            hasVarzeshOnly = nClean.startsWith("varzesh") && nTokens.size <= 2,
            hasIfilm = nTokens.contains("ifilm"),
            hasTwo = nTokens.contains("2"),
            hasDari = nTokens.contains("dari"),
            hasIfilmOther = nTokens.any { it == "2" || it == "dari" },
            hasIntl = nTokens.any { it == "intl" || it == "international" },
            hasIran = nTokens.contains("iran"),
            nonGenericTokens = nonGenericTokens
        )
        channelMetaCache[sName] = meta
        return meta
    }

    fun normalizeText(text: String): String {
        if (text.isBlank()) return ""
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(PERSIAN_ARABIC_DIGITS[ch] ?: ch)
        }
        return sb.toString()
            .replace('ي', 'ی')
            .replace('ى', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ؤ', 'و')
            .replace('ئ', 'ی')
            .replace(REGEX_DIACRITICS, " ")
            .replace(REGEX_WS, " ")
            .trim()
            .lowercase()
    }

    fun normalizePersian(text: String): String = normalizeText(text)

    /**
     * Pure-Kotlin Double Metaphone approximation for robust English/transliterated STT matching.
     */
    fun doubleMetaphone(word: String): String {
        val w = word.lowercase().replace(REGEX_NON_LATIN, "")
        if (w.isEmpty()) return ""
        if (w.length <= 2) return w
        val clean = w
            .replace("tion", "shn")
            .replace("sion", "shn")
            .replace("ph", "f")
            .replace("ck", "k")
            .replace("qu", "kw")
            .replace("sh", "x")
            .replace("ch", "x")
            .replace("th", "0")
            .replace("wh", "w")
            .replace("ks", "x")
        val sb = StringBuilder()
        var prev = '\u0000'
        for ((idx, ch) in clean.withIndex()) {
            if (idx > 0 && ch in charArrayOf('a', 'e', 'i', 'o', 'u', 'y', 'h')) continue
            val mapped = when (ch) {
                'v' -> 'f'
                'z' -> 's'
                'c', 'q' -> 'k'
                'j' -> 'g'
                else -> ch
            }
            if (mapped != prev) {
                sb.append(mapped)
                prev = mapped
            }
        }
        return sb.toString()
    }

    /**
     * Transliterate remaining Persian/Arabic characters to rough ASCII phonetic letters so
     * unseen spoken channel names (e.g. "أميد دانه" -> "amid danh") can still match English/Latin
     * satellite channel names via Double Metaphone / Levenshtein instead of being stripped away.
     */
    private fun transliterateRtlToLatin(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                'ا', 'ع', 'ء' -> sb.append('a')
                'ب' -> sb.append('b')
                'پ' -> sb.append('p')
                'ت', 'ط' -> sb.append('t')
                'ث', 'س', 'ص' -> sb.append('s')
                'ج', 'چ' -> sb.append('j')
                'ح', 'ه' -> sb.append('h')
                'خ' -> sb.append("kh")
                'د' -> sb.append('d')
                'ذ', 'ز', 'ض', 'ظ' -> sb.append('z')
                'ر' -> sb.append('r')
                'ژ' -> sb.append("zh")
                'ش' -> sb.append("sh")
                'غ', 'ق', 'گ' -> sb.append('g')
                'ف' -> sb.append('f')
                'ک' -> sb.append('k')
                'ل' -> sb.append('l')
                'م' -> sb.append('m')
                'ن' -> sb.append('n')
                'و' -> sb.append('o')
                'ی', 'ى' -> sb.append('i')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Arabic/Persian Consonant Skeleton normalization for spoken RTL queries & channel names.
     */
    fun phoneticSkeleton(text: String): String {
        val lat = transliterateRtlToLatin(normalizeText(text)).lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .replace("ph", "f")
            .replace("sh", "x")
            .replace("ch", "x")
            .replace('p', 'b')
            .replace('v', 'f')
            .replace('q', 'g')
            .replace('k', 'g')
            .replace('z', 's')
            .replace('t', 'd')
        return lat.replace(Regex("[aeiouhy]"), "")
    }

    fun cleanChannelText(text: String): String {
        if (text.isBlank()) return ""
        var t = normalizeText(text)
        for ((pat, engRepl) in WORDS_MAP_COMPILED) {
            t = t.replace(pat, engRepl)
        }
        t = transliterateRtlToLatin(t)
        t = t.replace(REGEX_NON_ALNUM_WS, " ")
        return t.replace(REGEX_WS, " ").trim().lowercase()
    }

    private fun levenshtein(s1: String, s2: String): Int {
        if (s1 == s2) return 0
        if (s1.isEmpty()) return s2.length
        if (s2.isEmpty()) return s1.length
        val d = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) d[i][0] = i
        for (j in 0..s2.length) d[0][j] = j
        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            }
        }
        return d[s1.length][s2.length]
    }

    /**
     * Strict per-language voice command matcher:
     * Only active language's custom actions & built-in rules run.
     */
    fun matchVoiceAction(query: String): String? {
        val customMatch = VoiceCustomizationManager.matchVoiceAction(query)
        if (customMatch != null) return customMatch

        val norm = normalizeText(query)
        if (norm.isBlank()) return null

        // Cross-language app language switch commands work in any current UI language
        if (norm.contains("زبان") && norm.contains("فارسی") || norm.contains("persian language") || norm.contains("switch to persian") || norm.contains("لغه فارس") || norm.contains("اللغه الفارس")) return "lang_fa"
        if (norm.contains("زبان") && norm.contains("انگلیسی") || norm.contains("english language") || norm.contains("switch to english") || norm.contains("لغه انجليز") || norm.contains("اللغه الانجليز")) return "lang_en"
        if (norm.contains("زبان") && norm.contains("عربی") || norm.contains("arabic language") || norm.contains("switch to arabic") || norm.contains("لغه عرب") || norm.contains("اللغه العرب")) return "lang_ar"

        return when (I18n.currentLang()) {
            I18n.LANG_EN -> matchVoiceActionEn(norm)
            I18n.LANG_AR -> matchVoiceActionAr(norm)
            else -> matchVoiceActionFa(norm)
        }
    }

    private fun matchVoiceActionEn(norm: String): String? {
        if (norm.contains("restart") || norm.contains("reboot")) return "restart_stb"
        if (norm.contains("power") || norm.contains("turn off") || norm.contains("turn on") || norm.contains("standby")) return "power"
        if (norm.contains("next channel") || norm.contains("channel up")) return "ch_next"
        if (norm.contains("previous channel") || norm.contains("prev channel") || norm.contains("channel down")) return "ch_prev"
        if (norm.contains("first channel") || norm.contains("jump to first")) return "jump_first_channel"
        if (norm.contains("last channel") || norm.contains("jump to last")) return "jump_last_channel"
        if (norm.contains("volume up") || norm.contains("louder") || norm.contains("turn up")) return "vol_up"
        if (norm.contains("volume down") || norm.contains("quieter") || norm.contains("turn down")) return "vol_down"
        if (norm.contains("unmute") || norm.contains("mute")) return "mute"
        if (norm.contains("stop recording") || norm.contains("stop video rec") || norm.contains("stop audio rec")) return "stop_phone_rec"
        if (norm.contains("stop usb")) return "stop_stb_rec"
        if (norm.contains("usb record") || norm.contains("record on usb") || norm.contains("record on receiver")) return "rec_stb"
        if (norm.contains("audio record") || norm.contains("record audio")) return "rec_phone_audio"
        if (norm.contains("video record") || norm.contains("record video") || norm.contains("start recording") || norm.contains("record vidio")) return "rec_phone_video"
        if (norm.contains("stop playback") || norm.contains("stop stream") || norm.contains("close player")) return "stop_stream"
        if (norm.contains("play audio") || norm.contains("audio stream")) return "audio_stream"
        if (norm.contains("live stream") || norm.contains("play live") || norm.contains("watch live")) return "stream"
        if (norm.contains("epg") || norm.contains("program guide")) return "epg"
        if (norm.contains("channel info") || norm == "info") return "info"
        if (norm.contains("main menu") || norm == "menu") return "menu"
        if (norm.contains("exit menu") || norm == "exit") return "rcu_exit"
        if (norm == "ok" || norm.contains("press ok")) return "ok"
        if (norm.contains("status")) return "status"
        if (norm.contains("tv mode") || norm.contains("switch to tv")) return "tv_mode"
        if (norm.contains("radio mode") || norm.contains("switch to radio")) return "radio_mode"
        if (norm.contains("open recordings") || norm.contains("recorded files")) return "open_rec"
        if (norm.contains("settings")) return "open_settings"
        return null
    }

    private fun arContainsAny(norm: String, vararg phrases: String): Boolean {
        return phrases.any { norm.contains(normalizeText(it)) }
    }

    private fun matchVoiceActionAr(norm: String): String? {
        if (arContainsAny(norm, "اعاده تشغيل", "إعادة تشغيل", "رسترت")) return "restart_stb"
        if (arContainsAny(norm, "اطفئ", "اطفاء", "شغل الرسيفر", "طاقه", "استعداد")) return "power"
        if (arContainsAny(norm, "القناه التاليه", "قناه تاليه")) return "ch_next"
        if (arContainsAny(norm, "القناه السابقه", "قناه سابقه")) return "ch_prev"
        if (arContainsAny(norm, "اول قناه", "القناه الاولى")) return "jump_first_channel"
        if (arContainsAny(norm, "اخر قناه", "القناه الاخيره")) return "jump_last_channel"
        if (arContainsAny(norm, "ارفع الصوت", "رفع الصوت", "زيد الصوت")) return "vol_up"
        if (arContainsAny(norm, "اخفض الصوت", "خفض الصوت", "نقص الصوت")) return "vol_down"
        if (arContainsAny(norm, "اكتم الصوت", "كتم الصوت")) return "mute"
        if (arContainsAny(norm, "ايقاف تسجيل الفلاشه", "اوقف تسجيل الرسيفر")) return "stop_stb_rec"
        if (arContainsAny(norm, "ايقاف التسجيل", "اوقف التسجيل", "انهي التسجيل")) return "stop_phone_rec"
        if (arContainsAny(norm, "على الفلاشه", "تسجيل الفلاشه")) return "rec_stb"
        if (arContainsAny(norm, "تسجيل صوت", "سجل صوت")) return "rec_phone_audio"
        if (arContainsAny(norm, "تسجيل فيديو", "سجل فيديو")) return "rec_phone_video"
        if (arContainsAny(norm, "ايقاف التشغيل", "اوقف البث")) return "stop_stream"
        if (arContainsAny(norm, "تشغيل صوتي", "بث صوتي", "اسمع القناه")) return "audio_stream"
        if (arContainsAny(norm, "بث مباشر", "تشغيل مباشر")) return "stream"
        if (arContainsAny(norm, "دليل البرامج", "جدول البرامج")) return "epg"
        if (arContainsAny(norm, "معلومات القناه")) return "info"
        if (arContainsAny(norm, "القائمه", "منيو")) return "menu"
        if (arContainsAny(norm, "خروج")) return "rcu_exit"
        if (arContainsAny(norm, "موافق", "تاكيد")) return "ok"
        if (arContainsAny(norm, "حاله الرسيفر", "تقرير الحاله")) return "status"
        if (arContainsAny(norm, "وضع التلفاز")) return "tv_mode"
        if (arContainsAny(norm, "وضع الراديو")) return "radio_mode"
        if (arContainsAny(norm, "الملفات المسجله", "التسجيلات")) return "open_rec"
        if (arContainsAny(norm, "الاعدادات")) return "open_settings"
        return null
    }

    private fun matchVoiceActionFa(norm: String): String? {
        if (norm.contains("ری استارت") || norm.contains("ریاستارت") || norm.contains("ریستارت") ||
            norm.contains("ریست رسیور") || norm.contains("ریبوت") || norm.contains("راه اندازی مجدد") ||
            norm.contains("راه اندازی دوباره") || norm.contains("روشن خاموش کن") || norm.contains("خاموش روشن کن")
        ) return "restart_stb"
        if (norm.contains("خاموش") || norm.contains("روشن") || norm.contains("پاور") || norm.contains("استندبای") || norm.contains("به خواب برو")) return "power"
        if (norm.contains("کانال بعد") || norm.contains("شبکه بعد") || norm.contains("کانال بعدی") || norm.contains("شبکه بعدی") || norm.contains("کانال جلو")) return "ch_next"
        if (norm.contains("کانال قبل") || norm.contains("شبکه قبل") || norm.contains("کانال قبلی") || norm.contains("شبکه قبلی") || norm.contains("کانال عقب")) return "ch_prev"
        if (norm.contains("صدا زیاد") || norm.contains("صدای بیشتر") || norm.contains("افزایش صدا") || norm.contains("بلندتر") || norm.contains("ببر بالا") || norm.contains("صدا رو زیاد")) return "vol_up"
        if (norm.contains("صدا کم") || norm.contains("صدای کمتر") || norm.contains("کاهش صدا") || norm.contains("آهسته تر") || norm.contains("اروم تر") || norm.contains("صدا رو کم")) return "vol_down"
        if (norm.contains("بی صدا") || norm.contains("بیصدا") || norm.contains("قطع صدا") || norm.contains("وصل صدا") || norm.contains("میوت") || norm.contains("سایلنت")) return "mute"
        if (norm.contains("منوتو") || norm.contains("منو تو") || norm.contains("من و تو")) return null
        if (Regex("(^|\\s)منو($|\\s)").containsMatchIn(norm) || norm.contains("منوی") || norm.contains("فهرست")) return "menu"
        if (norm.contains("خروج") || norm.contains("بستن پنجره") || norm.contains("برگشت") || norm.contains("برگرد") || norm.contains("کنسل")) return "rcu_exit"
        if (norm.contains("تایید") || norm.contains("اوکی") || norm.contains("قبول")) return "ok"
        if (norm.contains("ای پی جی") || norm.contains("جدول برنامه") || norm.contains("راهنمای برنامه")) return "epg"
        if (norm.contains("اینفو") || norm.contains("اطلاعات شبکه") || norm.contains("مشخصات برنامه") || norm.contains("اطلاعات کانال")) return "info"
        if (norm.contains("توقف ضبط گوشی") || norm.contains("قطع ضبط گوشی") || norm.contains("پایان ضبط گوشی")) return "stop_phone_rec"
        if (norm.contains("توقف ضبط") || norm.contains("قطع ضبط") || norm.contains("پایان ضبط")) return "stop_stb_rec"
        if (norm.contains("ضبط صوتی گوشی") || norm.contains("شروع ضبط صوتی") || norm.contains("ضبط صوتی کانال")) return "rec_phone_audio"
        if (norm.contains("ضبط تصویری گوشی") || norm.contains("شروع ضبط تصویری") || norm.contains("ضبط تصویری کانال")) return "rec_phone_video"
        if (norm.contains("ضبط گوشی") || norm.contains("شروع ضبط گوشی")) return "rec_phone"
        if (norm.contains("شروع ضبط") || norm.contains("ضبط کن") || norm.contains("رکورد") || norm.contains("ضبط روی فلش") || norm.contains("ضبط رسیور")) return "rec_stb"
        if (norm.contains("توقف پخش") || norm.contains("قطع پخش") || norm.contains("بستن پخش")) return "stop_stream"
        if (norm.contains("پخش صوتی") || norm.contains("پخش صدای کانال") || norm.contains("شنیدن صدای شبکه")) return "audio_stream"
        if (norm.contains("پخش زنده") || norm.contains("پخش تصویر") || norm.contains("استریم")) return "stream"
        if (norm.contains("فایل های ضبط شده") || norm.contains("آرشیو ضبط")) return "open_rec"
        if (norm.contains("جستجوی کانال") || norm.contains("یافتن کانال")) return "search_channels"
        return null
    }

    /**
     * Parses spoken numbers 0..9999+ in EN, AR, FA as well as literal digits ("2453").
     */
    fun parseChannelNumber(query: String): Int? {
        val norm = normalizeText(query)
        val digitMatch = REGEX_NUM_1_5.find(norm)
        if (digitMatch != null) {
            return digitMatch.groupValues[1].toIntOrNull()
        }
        val wordsMap = when (I18n.currentLang()) {
            I18n.LANG_EN -> EN_NUM_WORDS
            I18n.LANG_AR -> AR_NUM_WORDS_NORM
            else -> FA_NUM_WORDS_NORM
        }
        val tokens = norm.split(" ").filter { it.isNotBlank() && it !in listOf("and", "و") }
        var total = 0
        var current = 0
        var matchedAny = false
        for (tok in tokens) {
            val v = wordsMap[tok] ?: continue
            matchedAny = true
            when {
                v == 1000 -> {
                    current = if (current == 0) 1000 else current * 1000
                    total += current
                    current = 0
                }
                v == 100 -> {
                    current = if (current == 0) 100 else current * 100
                }
                v >= 200 -> current += v
                else -> current += v
            }
        }
        total += current
        return if (matchedAny) total else null
    }

    fun scoreChannelForQuery(query: String, channels: List<Channel>): Pair<Channel?, Int> {
        if (query.isBlank() || channels.isEmpty()) return Pair(null, -10000)

        val aliasMatch = VoiceCustomizationManager.matchChannelAlias(query, channels)
        if (aliasMatch != null) return Pair(aliasMatch, 99999)

        val rawNorm = normalizeText(query)
        val qClean = rawNorm
            .replace(REGEX_PREFIX_EN, "")
            .replace(REGEX_PREFIX_AR, "")
            .replace(REGEX_PREFIX_FA, "")
            .replace(REGEX_SUFFIX_FA, "")
            .trim()

        if (qClean.isBlank()) return Pair(null, -10000)

        // Only jump by channel number when query is purely numeric / number words or explicitly asks for channel number,
        // so brand names containing numbers ("MBC 2", "iFilm 2") still match by name.
        val isPureNumericQuery = qClean.replace(Regex("[0-9\\s]+"), "").isBlank() ||
            qClean.split(" ").filter { it.isNotBlank() && it !in listOf("and", "و", "شماره", "رقم") }
                .all { it in EN_NUM_WORDS || it in AR_NUM_WORDS_NORM || it in FA_NUM_WORDS_NORM }
        if (isPureNumericQuery || REGEX_EXPLICIT_NUM_PREFIX.containsMatchIn(rawNorm)) {
            val channelNum = parseChannelNumber(qClean)
            if (channelNum != null && channelNum > 0) {
                val wantRadio = rawNorm.contains("رادیو") || rawNorm.contains("radio") || rawNorm.contains("راديو")
                val matchesByNum = channels.filter { it.channelNumber == channelNum || it.realChannelNum == channelNum }
                val directCh = matchesByNum.sortedBy { ch ->
                    if (wantRadio) { if (ch.isRadio) 0 else 1 } else { if (ch.isRadio) 1 else 0 }
                }.firstOrNull() ?: channels.getOrNull(channelNum - 1)
                if (directCh != null) {
                    val nonNumWords = qClean.split(" ").filter {
                        it.isNotBlank() &&
                        it !in listOf("and", "و", "شماره", "رقم", "کانال", "شبکه", "channel") &&
                        it.toIntOrNull() == null &&
                        it !in EN_NUM_WORDS &&
                        it !in AR_NUM_WORDS_NORM &&
                        it !in FA_NUM_WORDS_NORM
                    }
                    if (isPureNumericQuery || nonNumWords.isEmpty()) {
                        return Pair(directCh, 50000)
                    }
                }
            }
        }

        val qTokenized = cleanChannelText(qClean)
        val qTokens = qTokenized.split(" ").filter { it.isNotBlank() }
        val qPhonetic = qTokens.map { doubleMetaphone(it) }.filter { it.length >= 2 }
        val qSkel = phoneticSkeleton(qClean)

        val hasPlus = qTokens.contains("plus") || qClean.contains("+")
        val hasHd = qTokens.contains("hd")
        val hasSd = qTokens.contains("sd")
        val hasIranian = qTokens.contains("iranian")
        val queryGemSubs = qTokens.filter { it in GEM_SUBBRANDS }.toSet()
        val queryPersianaSubs = qTokens.filter { it in PERSIANA_SUBBRANDS }.toSet()
        val hasGem = qTokens.contains("gem")
        val hasPersiana = qTokens.contains("persiana")
        val hasRadio = qTokens.contains("radio")
        val hasVarzesh = qTokens.any { it in listOf("varzesh", "sport", "sports") }
        val hasIfilm = qTokens.contains("ifilm")
        val hasTwo = qTokens.contains("2")
        val hasDari = qTokens.contains("dari")
        val hasDana = qTokens.contains("dana")
        val hasMellig = qTokens.contains("mellig")
        val hasIntl = qTokens.any { it in listOf("intl", "international") }
        val queryDigits = REGEX_DIGITS.findAll(qTokenized).map { it.value }.toSet()

        var bestScore = -10000
        var bestCh: Channel? = null

        for ((idx, ch) in channels.withIndex()) {
            val sName = ch.serviceName
            val meta = getChannelMeta(sName)
            val nClean = meta.nClean
            val nTokens = meta.nTokens
            if (nTokens.isEmpty() && qSkel.length < 3) continue

            var score = 0
            var matchedTokens = 0

            for (qt in qTokens) {
                if (nTokens.contains(qt)) {
                    score += 200
                    matchedTokens++
                } else if (nTokens.any { it.contains(qt) }) {
                    score += 80
                    matchedTokens++
                } else if (nTokens.any { qt.contains(it) }) {
                    score += 40
                    matchedTokens++
                }
            }

            if (matchedTokens == 0 && qPhonetic.isNotEmpty() && nTokens.isNotEmpty()) {
                var phHits = 0
                val nPhon = meta.nPhon
                for (qp in qPhonetic) {
                    if (nPhon.any { np -> np == qp || (qp.length >= 3 && np.length >= 3 && np.contains(qp)) }) {
                        score += 140
                        phHits++
                    }
                }
                if (phHits > 0) matchedTokens = phHits
            }

            if (matchedTokens == 0 && qSkel.length >= 3) {
                val nSkel = meta.nSkel
                if (nSkel.length >= 3 && (nSkel == qSkel || ((nSkel.contains(qSkel) || qSkel.contains(nSkel)) && minOf(nSkel.length, qSkel.length) >= (maxOf(nSkel.length, qSkel.length) * 0.60).toInt()))) {
                    score += 360
                    matchedTokens = 1
                }
            }

            if (matchedTokens == 0) {
                if (qTokenized.length >= 3 && nClean.length >= 3) {
                    val dist = levenshtein(qTokenized, nClean)
                    if (dist <= 2) {
                        score += 350
                        matchedTokens = 1
                    } else continue
                } else continue
            }

            if (matchedTokens >= qTokens.size) score += 300
            if (nClean == qTokenized) score += 5000
            if (sName.equals(qClean, ignoreCase = true)) score += 5000

            val chDigits = meta.chDigits
            if (queryDigits.isNotEmpty()) {
                if (chDigits.containsAll(queryDigits)) score += 3500
                else if (chDigits.isNotEmpty()) score -= 4000
                else score -= 3000
            } else if (chDigits.isNotEmpty()) {
                score -= 400
            }

            val chGemSubs = meta.chGemSubs
            if (queryGemSubs.isNotEmpty()) {
                if (queryGemSubs.intersect(chGemSubs).isNotEmpty()) score += 3500
                else if (nTokens.contains("gem")) score -= 4000
            } else if (hasGem) {
                if (chGemSubs.isNotEmpty()) score -= 3000
                else if (nTokens.contains("tv")) score += 2500
            }

            val chPersianaSubs = meta.chPersianaSubs
            if (queryPersianaSubs.isNotEmpty()) {
                if (queryPersianaSubs.intersect(chPersianaSubs).isNotEmpty()) score += 3500
                else if (nTokens.contains("persiana")) score -= 4000
            } else if (hasPersiana && chPersianaSubs.isNotEmpty()) {
                score -= 2000
            }

            val chHasPlus = meta.chHasPlus
            if (hasPlus) {
                if (chHasPlus) score += 2000 else score -= 1500
            } else if (chHasPlus) {
                score -= 300
            }

            if (hasDana) {
                if (meta.hasDana) score += 2000 else score -= 3000
            } else if (meta.hasDana) score -= 1000

            if (hasMellig) {
                if (meta.hasMellig) score += 2000 else score -= 3000
            }

            if (hasVarzesh) {
                if (hasRadio) {
                    if (meta.hasRadio) score += 3000 else score -= 3000
                } else {
                    if (meta.hasRadio) score -= 3000
                    if (meta.hasIrib || meta.hasVarzeshOnly) score += 1500
                }
            }

            if (hasIfilm) {
                if (!meta.hasIfilm) score -= 5000
                else if (hasTwo) { if (meta.hasTwo) score += 3000 else score -= 3000 }
                else if (hasDari) { if (meta.hasDari) score += 3000 else score -= 3000 }
                else if (meta.hasIfilmOther) score -= 2500
                else score += 2000
            }

            if (hasIntl) {
                if (meta.hasIntl) score += 3500 else score -= 4000
                if (meta.hasIran) score += 500
            }

            if (hasHd) { if (meta.chHasHd) score += 3500 else score -= 2500 }
            else if (hasSd) { if (meta.chHasSd) score += 3500 else score -= 2500 }

            if (hasIranian) { if (meta.chHasIranian) score += 3500 else score -= 3000 }
            else if (meta.chHasIranian) score -= 3000

            val unmatchedDistinctive = meta.nonGenericTokens.filter { nt ->
                !qTokens.contains(nt) && !qTokens.any { qt -> nt.contains(qt) || qt.contains(nt) }
            }
            if (unmatchedDistinctive.isNotEmpty()) {
                score -= unmatchedDistinctive.size * 350
            }

            score += maxOf(0, 10 - idx / 100)

            if (score > bestScore) {
                bestScore = score
                bestCh = ch
            }
        }
        return Pair(bestCh, bestScore)
    }

    fun findBestMatchAcrossCandidates(candidates: List<String>, channels: List<Channel>): Pair<Channel, String>? {
        if (candidates.isEmpty() || channels.isEmpty()) return null
        var globalBestScore = -10000
        var globalBestChannel: Channel? = null
        var winningCandidate = candidates.first()

        for (candidate in candidates) {
            val (ch, score) = scoreChannelForQuery(candidate, channels)
            if (ch != null && score > globalBestScore) {
                globalBestScore = score
                globalBestChannel = ch
                winningCandidate = candidate
            }
        }
        return if (globalBestChannel != null && globalBestScore > 100) {
            Pair(globalBestChannel, winningCandidate)
        } else {
            null
        }
    }

    fun sttBiasHints(): List<String> = listOf(
        "امید دانا", "ایران اینترنشنال", "من و تو", "بی بی سی",
        "پرشیانا", "رادیو جوان", "آی فیلم", "نسیم", "ورزش",
        "Omid Dana", "Iran International", "Manoto", "Radio Javan", "Persiana"
    )

    fun findBestChannel(query: String, channels: List<Channel>): Channel? {
        val (ch, score) = scoreChannelForQuery(query, channels)
        return if (score > 100) ch else null
    }
}

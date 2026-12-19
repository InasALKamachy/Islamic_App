package com.example.data.model

import java.util.Calendar

object SurahCatalog {

    val allSurahs: List<SurahMeta> = listOf(
        SurahMeta(1, "سُورَةُ ٱلْفَاتِحَةِ", "الفاتحة", 7, RevelationType.MECCAN, 1),
        SurahMeta(2, "سُورَةُ البَقَرَةِ", "البقرة", 286, RevelationType.MEDINAN, 1),
        SurahMeta(3, "سُورَةُ آلِ عِمْرَانَ", "آل عمران", 200, RevelationType.MEDINAN, 3),
        SurahMeta(4, "سُورَةُ النِّسَاءِ", "النساء", 176, RevelationType.MEDINAN, 4),
        SurahMeta(5, "سُورَةُ المَائـِدَةِ", "المائدة", 120, RevelationType.MEDINAN, 6),
        SurahMeta(6, "سُورَةُ الأَنۡعَامِ", "الأنعام", 165, RevelationType.MECCAN, 7),
        SurahMeta(7, "سُورَةُ الأَعۡرَافِ", "الأعراف", 206, RevelationType.MECCAN, 8),
        SurahMeta(8, "سُورَةُ الأَنفَالِ", "الأنفال", 75, RevelationType.MEDINAN, 9),
        SurahMeta(9, "سُورَةُ التَّوۡبَةِ", "التوبة", 129, RevelationType.MEDINAN, 10),
        SurahMeta(10, "سُورَةُ يُونُسَ", "يونس", 109, RevelationType.MECCAN, 11),
        SurahMeta(11, "سُورَةُ هُودٍ", "هود", 123, RevelationType.MECCAN, 11),
        SurahMeta(12, "سُورَةُ يُوسُفَ", "يوسف", 111, RevelationType.MECCAN, 12),
        SurahMeta(13, "سُورَةُ الرَّعۡدِ", "الرعد", 43, RevelationType.MEDINAN, 13),
        SurahMeta(14, "سُورَةُ إِبۡرَاهِيمَ", "إبراهيم", 52, RevelationType.MECCAN, 13),
        SurahMeta(15, "سُورَةُ الحِجۡرِ", "الحجر", 99, RevelationType.MECCAN, 14),
        SurahMeta(16, "سُورَةُ النَّحۡلِ", "النحل", 128, RevelationType.MECCAN, 14),
        SurahMeta(17, "سُورَةُ الإِسۡرَاءِ", "الإسراء", 111, RevelationType.MECCAN, 15),
        SurahMeta(18, "سُورَةُ الكَهۡفِ", "الكهف", 110, RevelationType.MECCAN, 15),
        SurahMeta(19, "سُورَةُ مَرۡيَمَ", "مريم", 98, RevelationType.MECCAN, 16),
        SurahMeta(20, "سُورَةُ طه", "طه", 135, RevelationType.MECCAN, 16),
        SurahMeta(21, "سُورَةُ الأَنبِيَاءِ", "الأنبياء", 112, RevelationType.MECCAN, 17),
        SurahMeta(22, "سُورَةُ الحَجِّ", "الحج", 78, RevelationType.MEDINAN, 17),
        SurahMeta(23, "سُورَةُ المُؤۡمِنُونَ", "المؤمنون", 118, RevelationType.MECCAN, 18),
        SurahMeta(24, "سُورَةُ النُّورِ", "النور", 64, RevelationType.MEDINAN, 18),
        SurahMeta(25, "سُورَةُ الفُرۡقَانِ", "الفرقان", 77, RevelationType.MECCAN, 18),
        SurahMeta(26, "سُورَةُ الشُّعَرَاءِ", "الشعراء", 227, RevelationType.MECCAN, 19),
        SurahMeta(27, "سُورَةُ النَّمۡلِ", "النمل", 93, RevelationType.MECCAN, 19),
        SurahMeta(28, "سُورَةُ القَصَصِ", "القصص", 88, RevelationType.MECCAN, 20),
        SurahMeta(29, "سُورَةُ العَنكَبُوتِ", "العنكبوت", 69, RevelationType.MECCAN, 20),
        SurahMeta(30, "سُورَةُ الرُّومِ", "الروم", 60, RevelationType.MECCAN, 21),
        SurahMeta(31, "سُورَةُ لُقۡمَانَ", "لقمان", 34, RevelationType.MECCAN, 21),
        SurahMeta(32, "سُورَةُ السَّجۡدَةِ", "السجدة", 30, RevelationType.MECCAN, 21),
        SurahMeta(33, "سُورَةُ الأَحۡزَابِ", "الأحزاب", 73, RevelationType.MEDINAN, 21),
        SurahMeta(34, "سُورَةُ سَبَإٍ", "سبأ", 54, RevelationType.MECCAN, 22),
        SurahMeta(35, "سُورَةُ فَاطِرٍ", "فاطر", 45, RevelationType.MECCAN, 22),
        SurahMeta(36, "سُورَةُ يسٓ", "يس", 83, RevelationType.MECCAN, 22),
        SurahMeta(37, "سُورَةُ الصَّافَّاتِ", "الصافات", 182, RevelationType.MECCAN, 23),
        SurahMeta(38, "سُورَةُ صٓ", "ص", 88, RevelationType.MECCAN, 23),
        SurahMeta(39, "سُورَةُ الزُّمَرِ", "الزمر", 75, RevelationType.MECCAN, 23),
        SurahMeta(40, "سُورَةُ غَافِرٍ", "غافر", 85, RevelationType.MECCAN, 24),
        SurahMeta(41, "سُورَةُ فُصِّلَتۡ", "فصلت", 54, RevelationType.MECCAN, 24),
        SurahMeta(42, "سُورَةُ الشُّورَىٰ", "الشورى", 53, RevelationType.MECCAN, 25),
        SurahMeta(43, "سُورَةُ الزُّخۡرُفِ", "الزخرف", 89, RevelationType.MECCAN, 25),
        SurahMeta(44, "سُورَةُ الدُّخَانِ", "الدخان", 59, RevelationType.MECCAN, 25),
        SurahMeta(45, "سُورَةُ الجَاثِيَةِ", "الجاثية", 37, RevelationType.MECCAN, 25),
        SurahMeta(46, "سُورَةُ الأَحۡقَافِ", "الأحقاف", 35, RevelationType.MECCAN, 26),
        SurahMeta(47, "سُورَةُ مُحَمَّدٍ", "محمد", 38, RevelationType.MEDINAN, 26),
        SurahMeta(48, "سُورَةُ الفَتۡحِ", "الفتح", 29, RevelationType.MEDINAN, 26),
        SurahMeta(49, "سُورَةُ الحُجُرَاتِ", "الحجرات", 18, RevelationType.MEDINAN, 26),
        SurahMeta(50, "سُورَةُ قٓ", "ق", 45, RevelationType.MECCAN, 26),
        SurahMeta(51, "سُورَةُ الذَّارِيَاتِ", "الذاريات", 60, RevelationType.MECCAN, 26),
        SurahMeta(52, "سُورَةُ الطُّورِ", "الطور", 49, RevelationType.MECCAN, 27),
        SurahMeta(53, "سُورَةُ النَّجۡمِ", "النجم", 62, RevelationType.MECCAN, 27),
        SurahMeta(54, "سُورَةُ القَمَرِ", "القمر", 55, RevelationType.MECCAN, 27),
        SurahMeta(55, "سُورَةُ الرَّحۡمَٰن", "الرحمن", 78, RevelationType.MEDINAN, 27),
        SurahMeta(56, "سُورَةُ الوَاقِعَةِ", "الواقعة", 96, RevelationType.MECCAN, 27),
        SurahMeta(57, "سُورَةُ الحَدِيدِ", "الحديد", 29, RevelationType.MEDINAN, 27),
        SurahMeta(58, "سُورَةُ المُجَادِلَةِ", "المجادلة", 22, RevelationType.MEDINAN, 28),
        SurahMeta(59, "سُورَةُ الحَشۡرِ", "الحشر", 24, RevelationType.MEDINAN, 28),
        SurahMeta(60, "سُورَةُ المُمۡتَحَنَةِ", "الممتحنة", 13, RevelationType.MEDINAN, 28),
        SurahMeta(61, "سُورَةُ الصَّفِّ", "الصف", 14, RevelationType.MEDINAN, 28),
        SurahMeta(62, "سُورَةُ الجُمُعَةِ", "الجمعة", 11, RevelationType.MEDINAN, 28),
        SurahMeta(63, "سُورَةُ المُنَافِقُونَ", "المنافقون", 11, RevelationType.MEDINAN, 28),
        SurahMeta(64, "سُورَةُ التَّغَابُنِ", "التغابن", 18, RevelationType.MEDINAN, 28),
        SurahMeta(65, "سُورَةُ الطَّلَاقِ", "الطلاق", 12, RevelationType.MEDINAN, 28),
        SurahMeta(66, "سُورَةُ التَّحۡرِيمِ", "التحريم", 12, RevelationType.MEDINAN, 28),
        SurahMeta(67, "سُورَةُ المُلۡكِ", "الملك", 30, RevelationType.MECCAN, 29),
        SurahMeta(68, "سُورَةُ القَلَمِ", "القلم", 52, RevelationType.MECCAN, 29),
        SurahMeta(69, "سُورَةُ الحَاقَّةِ", "الحاقة", 52, RevelationType.MECCAN, 29),
        SurahMeta(70, "سُورَةُ المَعَارِجِ", "المعارج", 44, RevelationType.MECCAN, 29),
        SurahMeta(71, "سُورَةُ نُوحٍ", "نوح", 28, RevelationType.MECCAN, 29),
        SurahMeta(72, "سُورَةُ الجِنِّ", "الجن", 28, RevelationType.MECCAN, 29),
        SurahMeta(73, "سُورَةُ المُزَّمِّلِ", "المزمل", 20, RevelationType.MECCAN, 29),
        SurahMeta(74, "سُورَةُ المُدَّثِّرِ", "المدثر", 56, RevelationType.MECCAN, 29),
        SurahMeta(75, "سُورَةُ القِيَامَةِ", "القيامة", 40, RevelationType.MECCAN, 29),
        SurahMeta(76, "سُورَةُ الإِنسَانِ", "الإنسان", 31, RevelationType.MEDINAN, 29),
        SurahMeta(77, "سُورَةُ المُرۡسَلَاتِ", "المرسلات", 50, RevelationType.MECCAN, 29),
        SurahMeta(78, "سُورَةُ النَّبَإِ", "النبأ", 40, RevelationType.MECCAN, 30),
        SurahMeta(79, "سُورَةُ النَّازِعَاتِ", "النازعات", 46, RevelationType.MECCAN, 30),
        SurahMeta(80, "سُورَةُ عَبَسَ", "عبس", 42, RevelationType.MECCAN, 30),
        SurahMeta(81, "سُورَةُ التَّكۡوِيرِ", "التكوير", 29, RevelationType.MECCAN, 30),
        SurahMeta(82, "سُورَةُ الانفِطَارِ", "الانفطار", 19, RevelationType.MECCAN, 30),
        SurahMeta(83, "سُورَةُ المُطَفِّفِينَ", "المطففين", 36, RevelationType.MECCAN, 30),
        SurahMeta(84, "سُورَةُ الانشِقَاقِ", "الانشقاق", 25, RevelationType.MECCAN, 30),
        SurahMeta(85, "سُورَةُ البُرُوجِ", "البروج", 22, RevelationType.MECCAN, 30),
        SurahMeta(86, "سُورَةُ الطَّارِقِ", "الطارق", 17, RevelationType.MECCAN, 30),
        SurahMeta(87, "سُورَةُ الأَعۡلَىٰ", "الأعلى", 19, RevelationType.MECCAN, 30),
        SurahMeta(88, "سُورَةُ الغَاشِيَةِ", "الغاشية", 26, RevelationType.MECCAN, 30),
        SurahMeta(89, "سُورَةُ الفَجۡرِ", "الفجر", 30, RevelationType.MECCAN, 30),
        SurahMeta(90, "سُورَةُ البَلَدِ", "البلد", 20, RevelationType.MECCAN, 30),
        SurahMeta(91, "سُورَةُ الشَّمۡسِ", "الشمس", 15, RevelationType.MECCAN, 30),
        SurahMeta(92, "سُورَةُ اللَّيۡلِ", "الليل", 21, RevelationType.MECCAN, 30),
        SurahMeta(93, "سُورَةُ الضُّحَىٰ", "الضحى", 11, RevelationType.MECCAN, 30),
        SurahMeta(94, "سُورَةُ الشَّرۡحِ", "الشرح", 8, RevelationType.MECCAN, 30),
        SurahMeta(95, "سُورَةُ التِّينِ", "التين", 8, RevelationType.MECCAN, 30),
        SurahMeta(96, "سُورَةُ العَلَقِ", "العلق", 19, RevelationType.MECCAN, 30),
        SurahMeta(97, "سُورَةُ القَدۡرِ", "القدر", 5, RevelationType.MECCAN, 30),
        SurahMeta(98, "سُورَةُ البَيِّنَةِ", "البينة", 8, RevelationType.MEDINAN, 30),
        SurahMeta(99, "سُورَةُ الزَّلۡزَلَةِ", "الزلزلة", 8, RevelationType.MEDINAN, 30),
        SurahMeta(100, "سُورَةُ العَادِيَاتِ", "العاديات", 11, RevelationType.MECCAN, 30),
        SurahMeta(101, "سُورَةُ القَارِعَةِ", "القارعة", 11, RevelationType.MECCAN, 30),
        SurahMeta(102, "سُورَةُ التَّكَاثُرِ", "التكاثر", 8, RevelationType.MECCAN, 30),
        SurahMeta(103, "سُورَةُ العَصۡرِ", "العصر", 3, RevelationType.MECCAN, 30),
        SurahMeta(104, "سُورَةُ الهُمَزَةِ", "الهمزة", 9, RevelationType.MECCAN, 30),
        SurahMeta(105, "سُورَةُ الفِيلِ", "الفيل", 5, RevelationType.MECCAN, 30),
        SurahMeta(106, "سُورَةُ قُرَيۡشٍ", "قريش", 4, RevelationType.MECCAN, 30),
        SurahMeta(107, "سُورَةُ المَاعُونِ", "الماعون", 7, RevelationType.MECCAN, 30),
        SurahMeta(108, "سُورَةُ الكَوۡثَرِ", "الكوثر", 3, RevelationType.MECCAN, 30),
        SurahMeta(109, "سُورَةُ الكَافِرُونَ", "الكافرون", 6, RevelationType.MECCAN, 30),
        SurahMeta(110, "سُورَةُ النَّصۡرِ", "النصر", 3, RevelationType.MEDINAN, 30),
        SurahMeta(111, "سُورَةُ المَسَدِ", "المسد", 5, RevelationType.MECCAN, 30),
        SurahMeta(112, "سُورَةُ الإِخۡلَاصِ", "الإخلاص", 4, RevelationType.MECCAN, 30),
        SurahMeta(113, "سُورَةُ الفَلَقِ", "الفلق", 5, RevelationType.MECCAN, 30),
        SurahMeta(114, "سُورَةُ النَّاسِ", "الناس", 6, RevelationType.MECCAN, 30)
    )

    val quickSurahs: List<SurahMeta> = listOf(18, 36, 55, 67, 1, 112).mapNotNull { num ->
        allSurahs.firstOrNull { it.number == num }
    }

    private val dailyAyat: List<DailyAyah> = listOf(
        DailyAyah(
            surahNumber = 13,
            ayahNumber = 28,
            surahName = "الرعد",
            textUthmani = "ٱلَّذِينَ ءَامَنُوا۟ وَتَطْمَئِنُّ قُلُوبُهُم بِذِكْرِ ٱللَّهِ ۗ أَلَا بِذِكْرِ ٱللَّهِ تَطْمَئِنُّ ٱلْقُلُوبُ"
        ),
        DailyAyah(
            surahNumber = 94,
            ayahNumber = 5,
            surahName = "الشرح",
            textUthmani = "فَإِنَّ مَعَ ٱلْعُسْرِ يُسْرًا"
        ),
        DailyAyah(
            surahNumber = 2,
            ayahNumber = 286,
            surahName = "البقرة",
            textUthmani = "لَا يُكَلِّفُ ٱللَّهُ نَفْسًا إِلَّا وُسْعَهَا"
        ),
        DailyAyah(
            surahNumber = 39,
            ayahNumber = 53,
            surahName = "الزمر",
            textUthmani = "قُلْ يَٰعِبَادِىَ ٱلَّذِينَ أَسْرَفُوا۟ عَلَىٰٓ أَنفُسِهِمْ لَا تَقْنَطُوا۟ مِن رَّحْمَةِ ٱللَّهِ ۚ إِنَّ ٱللَّهَ يَغْفِرُ ٱلذُّنُوبَ جَمِيعًا"
        ),
        DailyAyah(
            surahNumber = 2,
            ayahNumber = 152,
            surahName = "البقرة",
            textUthmani = "فَٱذْكُرُونِىٓ أَذْكُرْكُمْ وَٱشْكُرُوا۟ لِى وَلَا تَكْفُرُونِ"
        ),
        DailyAyah(
            surahNumber = 65,
            ayahNumber = 3,
            surahName = "الطلاق",
            textUthmani = "وَمَن يَتَوَكَّلْ عَلَى ٱللَّهِ فَهُوَ حَسْبُهُۥٓ ۚ إِنَّ ٱللَّهَ بَٰلِغُ أَمْرِهِۦ"
        ),
        DailyAyah(
            surahNumber = 40,
            ayahNumber = 60,
            surahName = "غافر",
            textUthmani = "وَقَالَ رَبُّكُمُ ٱدْعُونِىٓ أَسْتَجِبْ لَكُمْ"
        ),
        DailyAyah(
            surahNumber = 24,
            ayahNumber = 35,
            surahName = "النور",
            textUthmani = "ٱللَّهُ نُورُ ٱلسَّمَٰوَٰتِ وَٱلْأَرْضِ"
        ),
        DailyAyah(
            surahNumber = 3,
            ayahNumber = 159,
            surahName = "آل عمران",
            textUthmani = "فَإِذَا عَزَمْتَ فَتَوَكَّلْ عَلَى ٱللَّهِ ۚ إِنَّ ٱللَّهَ يُحِبُّ ٱلْمُتَوَكِّلِينَ"
        ),
        DailyAyah(
            surahNumber = 14,
            ayahNumber = 7,
            surahName = "إبراهيم",
            textUthmani = "لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ"
        ),
        DailyAyah(
            surahNumber = 17,
            ayahNumber = 9,
            surahName = "الإسراء",
            textUthmani = "إِنَّ هَٰذَا ٱلْقُرْءَانَ يَهْدِى لِلَّتِى هِىَ أَقْوَمُ"
        ),
        DailyAyah(
            surahNumber = 29,
            ayahNumber = 69,
            surahName = "العنكبوت",
            textUthmani = "وَٱلَّذِينَ جَٰهَدُوا۟ فِينَا لَنَهْدِيَنَّهُمْ سُبُلَنَا ۚ وَإِنَّ ٱللَّهَ لَمَعَ ٱلْمُحْسِنِينَ"
        )
    )

    fun getByNumber(number: Int): SurahMeta? =
        allSurahs.firstOrNull { it.number == number }

    fun getDailyAyah(): DailyAyah {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        return dailyAyat[dayOfYear % dailyAyat.size]
    }

    /**
     * Strips Arabic diacritics and normalizes equivalent letters for tolerant search
     * (and reused later in Phase 3 recitation checking).
     */
    fun normalizeArabic(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u064B'..'\u065F',
                '\u0670', // superscript alef
                '\u06D6', '\u06D7', '\u06D8', '\u06D9', '\u06DA', '\u06DB', '\u06DC',
                '\u06DF', '\u06E0', '\u06E1', '\u06E2', '\u06E3', '\u06E4',
                '\u06E7', '\u06E8', '\u06EA', '\u06EB', '\u06EC', '\u06ED',
                '\u0640' // tatweel
                -> Unit
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    fun toArabicDigits(number: Int): String {
        val eastern = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return number.toString().map { ch ->
            if (ch in '0'..'9') eastern[ch - '0'] else ch
        }.joinToString("")
    }

    /**
     * Strip leading Basmallah returned by api.alquran.cloud inside Ayah 1
     * for all surahs except Al-Fatihah (1) and At-Tawbah (9), since the reader
     * displays an ornamental Basmallah header above Ayah 1.
     */
    fun stripLeadingBismillahIfNeeded(surahNumber: Int, ayahNumber: Int, text: String): String {
        if (surahNumber == 1 || surahNumber == 9 || ayahNumber != 1) return text
        val candidates = listOf(
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ ",
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
            "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ ",
            "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
        )
        val trimmed = text.trimStart('\uFEFF', ' ')
        for (prefix in candidates) {
            if (trimmed.startsWith(prefix)) {
                return trimmed.removePrefix(prefix).trim()
            }
        }
        return trimmed
    }
}

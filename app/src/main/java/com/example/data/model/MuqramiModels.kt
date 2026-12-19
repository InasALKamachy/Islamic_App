package com.example.data.model

import android.net.Uri

enum class MuqramiContentType(val arabicLabel: String) {
    SERIES("سلسلة مرئية"),
    SHORT_CLIPS("مقاطع وتأملات"),
    BOOK("كتب ومؤلفات"),
    WRITTEN("دروس مكتوبة"),
    AUDIO("صوتيات")
}

data class MuqramiChannel(
    val id: String,
    val title: String,
    val handle: String,
    val description: String,
    val url: String,
    val playlistsUrl: String
)

data class MuqramiSeriesItem(
    val id: String,
    val title: String,
    val description: String,
    val category: MuqramiContentType,
    val youtubeQuery: String,
    val targetUrl: String? = null
)

data class MuqramiBookItem(
    val id: String,
    val title: String,
    val description: String,
    val category: MuqramiContentType,
    val url: String
)

data class MuqramiOfficialLink(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val badge: String
)

data class MuqramiBioFact(
    val title: String,
    val value: String
)

object MuqramiCatalog {
    const val OFFICIAL_WEBSITE = "https://sheikh-almuqarmi.com/"
    const val CHANNEL_MAIN_URL = "https://www.youtube.com/@al_Maqrami"
    const val CHANNEL_HEARTS_URL = "https://www.youtube.com/@al_maqramiii"
    const val TELEGRAM_URL = "https://t.me/almaqrmii"

    fun youtubeSearchUrl(query: String): String {
        val encoded = Uri.encode(query.trim())
        return "https://www.youtube.com/results?search_query=$encoded"
    }

    val channels: List<MuqramiChannel> = listOf(
        MuqramiChannel(
            id = "ch_main",
            title = "الشيخ (المهندس) | محمد المقرمي",
            handle = "@al_Maqrami",
            description = "القناة الرسمية الأولى، تضم مئات المحاضرات والدروس الإيمانية والتربوية الكاملة.",
            url = CHANNEL_MAIN_URL,
            playlistsUrl = "$CHANNEL_MAIN_URL/playlists"
        ),
        MuqramiChannel(
            id = "ch_hearts",
            title = "هندسة قلوب | محمد المقرمي",
            handle = "@al_maqramiii",
            description = "مقاطع مختارة وتأملات قصيرة مؤثرة من دروس الشيخ وتوجيهاته في تزكية القلوب.",
            url = CHANNEL_HEARTS_URL,
            playlistsUrl = "$CHANNEL_HEARTS_URL/playlists"
        )
    )

    val seriesList: List<MuqramiSeriesItem> = listOf(
        MuqramiSeriesItem(
            id = "ser_engineering_hearts",
            title = "هندسة القلوب",
            description = "تأملات ودروس مؤثرة في إصلاح القلب وتزكية النفس والأحوال الإيمانية الخفية.",
            category = MuqramiContentType.SERIES,
            youtubeQuery = "الشيخ محمد المقرمي هندسة قلوب"
        ),
        MuqramiSeriesItem(
            id = "ser_road_servitude",
            title = "الطريق إلى العبودية",
            description = "سلسلة تأسيسية في معرفة الله وتحقيق معاني العبودية والتسليم الصادق له سبحانه.",
            category = MuqramiContentType.SERIES,
            youtubeQuery = "الشيخ محمد المقرمي الطريق إلى العبودية"
        ),
        MuqramiSeriesItem(
            id = "ser_quran_tadabbur",
            title = "رحلة تدبر القرآن الكريم",
            description = "وقفات وتأملات قرآنية عميقة تربط آيات الله بواقع الإنسان وقلبه وحياته اليومية.",
            category = MuqramiContentType.SERIES,
            youtubeQuery = "الشيخ محمد المقرمي تدبر القرآن"
        ),
        MuqramiSeriesItem(
            id = "ser_road_to_allah",
            title = "الطريق إلى الله",
            description = "توجيهات عملية في اليقين والتوكل والتحرر من القلق والخوف من الرزق والمستقبل.",
            category = MuqramiContentType.SERIES,
            youtubeQuery = "الشيخ محمد المقرمي الطريق إلى الله"
        ),
        MuqramiSeriesItem(
            id = "ser_mind_awareness",
            title = "هندسة العقل والوعي",
            description = "محاضرات فكرية وتربوية بأسلوب تحليلي يجمع بين الرؤية الهندسية والعمق الإيماني.",
            category = MuqramiContentType.SERIES,
            youtubeQuery = "الشيخ محمد المقرمي هندسة العقل"
        ),
        MuqramiSeriesItem(
            id = "ser_short_reflections",
            title = "مقتطفات وتأملات قصيرة",
            description = "مقاطع مركزة ومؤثرة مناسبة للمتابعة اليومية ومراجعة المعاني الإيمانية بسرعة.",
            category = MuqramiContentType.SHORT_CLIPS,
            youtubeQuery = "محمد المقرمي مقاطع قصيرة مؤثرة",
            targetUrl = "$CHANNEL_HEARTS_URL/shorts"
        )
    )

    val booksAndCollections: List<MuqramiBookItem> = listOf(
        MuqramiBookItem(
            id = "book_archive",
            title = "قسم كتب الشيخ",
            description = "تصفح كتب ومؤلفات الشيخ محمد المقرمي رحمه الله المتاحة عبر الموقع الرسمي.",
            category = MuqramiContentType.BOOK,
            url = OFFICIAL_WEBSITE
        ),
        MuqramiBookItem(
            id = "book_road_to_allah",
            title = "سلسلة «الطريق إلى الله»",
            description = "مقالات وتفريغات إيمانية مستخلصة من دروس الشيخ حول معرفة الله واليقين به.",
            category = MuqramiContentType.BOOK,
            url = OFFICIAL_WEBSITE
        ),
        MuqramiBookItem(
            id = "book_road_servitude",
            title = "سلسلة «الطريق إلى العبودية»",
            description = "قراءات تربوية مكتوبة تتناول مقامات العبودية وأثرها في طمأنينة القلب.",
            category = MuqramiContentType.BOOK,
            url = OFFICIAL_WEBSITE
        ),
        MuqramiBookItem(
            id = "written_sorted_lessons",
            title = "دروس الشيخ المرتبة والمكتوبة",
            description = "أرشيف مرتب حسب الموضوع مع تفريغ نصي للمحاضرات ليسهل الرجوع إليها والمطالعة.",
            category = MuqramiContentType.WRITTEN,
            url = OFFICIAL_WEBSITE
        ),
        MuqramiBookItem(
            id = "written_quran_journey",
            title = "رحلة الشيخ نحو تدبر القرآن",
            description = "وقفات ومواد مرتبة حول منهج الشيخ في التدبر والخلوات القرآنية والتأمل.",
            category = MuqramiContentType.WRITTEN,
            url = OFFICIAL_WEBSITE
        ),
        MuqramiBookItem(
            id = "audio_excerpts",
            title = "مقتطفات صوتية ومحاضرات مترجمة",
            description = "مختارات صوتية ومواد دعوية مترجمة منشورة في الأرشيف الرسمي للشيخ.",
            category = MuqramiContentType.AUDIO,
            url = OFFICIAL_WEBSITE
        )
    )

    val officialLinks: List<MuqramiOfficialLink> = listOf(
        MuqramiOfficialLink(
            id = "lnk_website",
            title = "الموقع الرسمي للشيخ محمد المقرمي",
            subtitle = "sheikh-almuqarmi.com — الكتب، الدروس المكتوبة والأرشيف",
            url = OFFICIAL_WEBSITE,
            badge = "الموقع الرسمي"
        ),
        MuqramiOfficialLink(
            id = "lnk_yt_main",
            title = "قناة يوتيوب الرسمية الأولى",
            subtitle = "youtube.com/@al_Maqrami — المحاضرات والدروس الكاملة",
            url = CHANNEL_MAIN_URL,
            badge = "يوتيوب"
        ),
        MuqramiOfficialLink(
            id = "lnk_yt_hearts",
            title = "قناة هندسة قلوب (يوتيوب)",
            subtitle = "youtube.com/@al_maqramiii — المقاطع والتأملات القصيرة",
            url = CHANNEL_HEARTS_URL,
            badge = "يوتيوب"
        ),
        MuqramiOfficialLink(
            id = "lnk_telegram",
            title = "قناة تلجرام الرسمية",
            subtitle = "t.me/almaqrmii — الدروس والمقاطع اليومية",
            url = TELEGRAM_URL,
            badge = "تلجرام"
        )
    )

    val bioFacts: List<MuqramiBioFact> = listOf(
        MuqramiBioFact(
            title = "الاسم الكامل",
            value = "الشيخ المهندس محمد بن عبد الله المقرمي رحمه الله."
        ),
        MuqramiBioFact(
            title = "الميلاد والنشأة",
            value = "وُلد في عزلة المقارمة بمديرية الشمايتين في محافظة تعز اليمنية عام ١٩٥٧ م."
        ),
        MuqramiBioFact(
            title = "التعليم والتخصص",
            value = "درس الهندسة الكهربائية بجامعة الملك فهد للبترول والمعادن، كما درس هندسة الطيران المدني."
        ),
        MuqramiBioFact(
            title = "الأسلوب والدعوة",
            value = "جمع بين دقة التفكير الهندسي وعمق التدبر القرآني وتزكية القلوب، واشتهر بسلاسل مثل «هندسة قلوب»."
        ),
        MuqramiBioFact(
            title = "الألقاب",
            value = "لُقب بـ «موقِظ القلوب» و«شعراوي اليمن» لقربه من الناس وأثره التربوي الواسع."
        ),
        MuqramiBioFact(
            title = "الوفاة",
            value = "توفي رحمه الله فجر الأربعاء ٢٦ نوفمبر ٢٠٢٥ م في مكة المكرمة أثناء استعداده لصلاة الفجر بعد أداء العمرة، ودُفن في جدة."
        )
    )
}

package com.studylog.app.domain

data class StudyQuote(
    val text: String,
    val translation: String? = null,
    val author: String
)

/**
 * Curated collection of refined, less-cliché Chinese classical poetry/prose
 * and literary English quotes (with graceful Chinese translations) for calm focus.
 */
object StudyQuotes {

    val all: List<StudyQuote> = listOf(
        // === 中文雅致诗词与名句 ===
        StudyQuote(
            text = "闲坐小窗读周易，\n不知春去几多时。",
            author = "叶采《暮春即事》"
        ),
        StudyQuote(
            text = "白发无情侵老境，\n青灯有味似儿时。",
            author = "陆游《秋夜读书每以二鼓尽为节》"
        ),
        StudyQuote(
            text = "微雨从东来，好风与之俱。\n泛览周王传，流观山海图。",
            author = "陶渊明《读山海经·其一》"
        ),
        StudyQuote(
            text = "雨中山果落，\n灯下草虫鸣。",
            author = "王维《秋夜独坐》"
        ),
        StudyQuote(
            text = "竹影扫阶尘不动，\n月穿潭底水无痕。",
            author = "洪应明《菜根谭》"
        ),
        StudyQuote(
            text = "细数落花因坐久，\n缓寻芳草得归迟。",
            author = "王安石《北山》"
        ),
        StudyQuote(
            text = "山中何事？\n松花酿酒，春水煎茶。",
            author = "张可久《人月圆·山中书事》"
        ),
        StudyQuote(
            text = "旧书不厌百回读，\n熟读深思子自知。",
            author = "苏轼《送安惇秀才失解西归》"
        ),
        StudyQuote(
            text = "夜深知雪重，\n时闻折竹声。",
            author = "白居易《夜雪》"
        ),
        StudyQuote(
            text = "寒夜客来茶当酒，\n竹炉汤沸火初红。",
            author = "杜耒《寒夜》"
        ),
        StudyQuote(
            text = "静而后能安，安而后能虑，\n虑而后能得。",
            author = "《礼记·大学》"
        ),
        StudyQuote(
            text = "知不足者好学，\n耻下问者自满。",
            author = "林逋《省心录》"
        ),
        StudyQuote(
            text = "万籁此都寂，\n但余钟磬音。",
            author = "常建《题破山寺后禅院》"
        ),
        StudyQuote(
            text = "半亩方塘一鉴开，\n天光云影共徘徊。",
            author = "朱熹《观书有感》"
        ),
        StudyQuote(
            text = "松风吹解带，\n山月照弹琴。",
            author = "王维《酬张少府》"
        ),
        StudyQuote(
            text = "人闲桂花落，\n夜静春山空。",
            author = "王维《鸟鸣涧》"
        ),

        // === 英文小众文学与哲思名言（附中文译文） ===
        StudyQuote(
            text = "Attention is the rarest and purest form of generosity.",
            translation = "专注，是最稀有也最纯粹的慷慨。",
            author = "Simone Weil · 西蒙娜·薇依"
        ),
        StudyQuote(
            text = "How we spend our days is, of course, how we spend our lives.",
            translation = "我们如何度过每一天，便如何度过这一生。",
            author = "Annie Dillard · 安妮·迪拉德"
        ),
        StudyQuote(
            text = "To pay attention, this is our endless and proper work.",
            translation = "保持专注，便是我们永无止境而又恰如其分的功课。",
            author = "Mary Oliver · 玛丽·奥利弗"
        ),
        StudyQuote(
            text = "Adopt the pace of nature: her secret is patience.",
            translation = "顺应自然的步调，她的秘密在于耐心。",
            author = "Ralph Waldo Emerson · 爱默生"
        ),
        StudyQuote(
            text = "Live the questions now. Perhaps you will then gradually live into the answer.",
            translation = "且先带着问题生活，终有一天，你会在不知不觉中步入答案。",
            author = "Rainer Maria Rilke · 里尔克"
        ),
        StudyQuote(
            text = "I have always imagined that Paradise will be a kind of library.",
            translation = "我心里一直暗暗设想，天堂应该是图书馆的模样。",
            author = "Jorge Luis Borges · 博尔赫斯"
        ),
        StudyQuote(
            text = "Silence is not the absence of something, but the presence of everything.",
            translation = "寂静并非空无一物，而是万物同在。",
            author = "Gordon Hempton · 戈登·汉普顿"
        ),
        StudyQuote(
            text = "Nothing in life is to be feared, it is only to be understood.",
            translation = "生活中没有什么可怕的东西，只有需要去理解的东西。",
            author = "Marie Curie · 居里夫人"
        ),
        StudyQuote(
            text = "The mind is not a vessel to be filled, but a fire to be kindled.",
            translation = "头脑不是一个等待填满的容器，而是一把需要点燃的火炬。",
            author = "Plutarch · 普鲁塔克"
        ),
        StudyQuote(
            text = "In the midst of winter, I found there was, within me, an invincible summer.",
            translation = "在隆冬，我终于知道，我身上有一个不可战胜的夏天。",
            author = "Albert Camus · 加缪"
        ),
        StudyQuote(
            text = "Little by little, one travels far.",
            translation = "行而不辍，履践致远。",
            author = "J.R.R. Tolkien · 托尔金"
        ),
        StudyQuote(
            text = "One must still have chaos in oneself to give birth to a dancing star.",
            translation = "心中仍须保有混沌，方能孕育出一颗起舞的星辰。",
            author = "Friedrich Nietzsche · 尼采"
        )
    )
}

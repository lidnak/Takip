package com.example.data

import kotlin.math.min

enum class ReadingPresetKind {
    CEVSEN,
    QURAN_JUZ,
    QURAN_HIZB
}

data class PersonalReadingPreset(
    val id: String,
    val kind: ReadingPresetKind,
    val title: String,
    val subtitle: String,
    val defaultAmount: Int,
    val itemName: String
)

data class GroupReadingPreset(
    val id: String,
    val kind: ReadingPresetKind,
    val title: String,
    val unitName: String,
    val subtitle: String,
    val itemName: String,
    val totalParts: Int,
    val participantCount: Int,
    val dailyQuota: Int,
    val isFlexibleMode: Boolean = false,
    val targetDays: Int = 1,
    val defaultPosition: Int = 1
)

data class QuranJuzMetadata(
    val juzNumber: Int,
    val startPage: Int,
    val endPage: Int,
    val startSurah: String,
    val endSurah: String
)

data class ReadingGuideSlice(
    val kind: ReadingPresetKind,
    val title: String,
    val assignmentHeadline: String,
    val detailSubtitle: String,
    val startPart: Int,
    val endPart: Int,
    val totalParts: Int,
    val babNumbers: List<Int> = emptyList(),
    val includesClosingDua: Boolean = false,
    val mushafPageRange: String? = null,
    val surahSummary: String? = null,
    val hizbBreakdown: List<String> = emptyList()
)

/**
 * Authentic ready-made reading templates & Mushaf / Cevşen-ül Kebir layout catalog:
 * - Cevşen-ül Kebir: 100 Bâb (1000 Esma ve dua)
 * - Kur'an-ı Kerim: 30 Cüz, standart 604 sayfalık Medine/Diyanet Mushaf düzeni (her cüz 4 hizb)
 */
object ReadingPresetCatalog {

    val personalPresets: List<PersonalReadingPreset> = emptyList()

    val groupPresets: List<GroupReadingPreset> = listOf(
        GroupReadingPreset(
            id = "preset_group_cevsen",
            kind = ReadingPresetKind.CEVSEN,
            title = "Cevşen",
            unitName = "Bâb",
            subtitle = "100 bâb · 10 kişi",
            itemName = "Cevşen",
            totalParts = 100,
            participantCount = 10,
            dailyQuota = 10,
            isFlexibleMode = false,
            targetDays = 1
        ),
        GroupReadingPreset(
            id = "preset_group_quran_juz",
            kind = ReadingPresetKind.QURAN_JUZ,
            title = "Kur'an",
            unitName = "Cüz",
            subtitle = "30 cüz · 30 kişi",
            itemName = "Kur'an",
            totalParts = 30,
            participantCount = 30,
            dailyQuota = 1,
            isFlexibleMode = false,
            targetDays = 1
        )
    )

    /**
     * Standard 30-Juz Mushaf page mapping (604-page Medine / Diyanet Mushaf layout:
     * Juz 1..29 = 20 pages each [1..580], Juz 30 = pages 581..604).
     */
    val quranJuzList: List<QuranJuzMetadata> = listOf(
        QuranJuzMetadata(1, 1, 20, "Fâtiha 1", "Bakara 141"),
        QuranJuzMetadata(2, 21, 40, "Bakara 142", "Bakara 252"),
        QuranJuzMetadata(3, 41, 60, "Bakara 253", "Âl-i İmrân 92"),
        QuranJuzMetadata(4, 61, 80, "Âl-i İmrân 93", "Nisâ 23"),
        QuranJuzMetadata(5, 81, 100, "Nisâ 24", "Nisâ 147"),
        QuranJuzMetadata(6, 101, 120, "Nisâ 148", "Mâide 81"),
        QuranJuzMetadata(7, 121, 140, "Mâide 82", "En'âm 110"),
        QuranJuzMetadata(8, 141, 160, "En'âm 111", "A'râf 87"),
        QuranJuzMetadata(9, 161, 180, "A'râf 88", "Enfâl 40"),
        QuranJuzMetadata(10, 181, 200, "Enfâl 41", "Tevbe 92"),
        QuranJuzMetadata(11, 201, 220, "Tevbe 93", "Hûd 5"),
        QuranJuzMetadata(12, 221, 240, "Hûd 6", "Yûsuf 52"),
        QuranJuzMetadata(13, 241, 260, "Yûsuf 53", "İbrâhîm 52"),
        QuranJuzMetadata(14, 261, 280, "Hicr 1", "Nahl 128"),
        QuranJuzMetadata(15, 281, 300, "İsrâ 1", "Kehf 74"),
        QuranJuzMetadata(16, 301, 320, "Kehf 75", "Tâhâ 135"),
        QuranJuzMetadata(17, 321, 340, "Enbiyâ 1", "Hac 78"),
        QuranJuzMetadata(18, 341, 360, "Mü'minûn 1", "Furkân 20"),
        QuranJuzMetadata(19, 361, 380, "Furkân 21", "Neml 55"),
        QuranJuzMetadata(20, 381, 400, "Neml 56", "Ankebût 45"),
        QuranJuzMetadata(21, 401, 420, "Ankebût 46", "Ahzâb 30"),
        QuranJuzMetadata(22, 421, 440, "Ahzâb 31", "Yâsîn 27"),
        QuranJuzMetadata(23, 441, 460, "Yâsîn 28", "Zümer 31"),
        QuranJuzMetadata(24, 461, 480, "Zümer 32", "Fussilet 46"),
        QuranJuzMetadata(25, 481, 500, "Fussilet 47", "Câsiye 37"),
        QuranJuzMetadata(26, 501, 520, "Ahkâf 1", "Zâriyât 30"),
        QuranJuzMetadata(27, 521, 540, "Zâriyât 31", "Hadîd 29"),
        QuranJuzMetadata(28, 541, 560, "Mücâdele 1", "Tahrîm 12"),
        QuranJuzMetadata(29, 561, 580, "Mülk 1", "Mürselât 50"),
        QuranJuzMetadata(30, 581, 604, "Nebe' 1", "Nâs 6")
    )

    fun detectKind(itemName: String, totalParts: Int? = null): ReadingPresetKind? {
        val norm = itemName.lowercase()
            .replace('ş', 's')
            .replace('ç', 'c')
            .replace('ü', 'u')
            .replace('ö', 'o')
            .replace('ı', 'i')
            .replace('ğ', 'g')
            .replace('\'', ' ')
        return when {
            "cevsen" in norm || "bab" in norm -> ReadingPresetKind.CEVSEN
            "hizb" in norm || "hizip" in norm || ("kuran" in norm && totalParts == 120) -> ReadingPresetKind.QURAN_HIZB
            "cuz" in norm || "kuran" in norm || "hatim" in norm -> ReadingPresetKind.QURAN_JUZ
            else -> null
        }
    }

    /**
     * Parses the start/end integer from a formatted range like "6-10", "1.", or "96-100, 1-5".
     */
    fun parsePrimaryRange(rangeText: String, fallbackQuota: Int = 1): Pair<Int, Int> {
        val firstSegment = rangeText.substringBefore(',').trim()
        val numbers = Regex("\\d+").findAll(firstSegment).map { it.value.toInt() }.toList()
        return when {
            numbers.size >= 2 -> numbers[0] to numbers[1]
            numbers.size == 1 -> numbers[0] to numbers[0]
            else -> 1 to fallbackQuota.coerceAtLeast(1)
        }
    }

    /**
     * Expands a possibly multi-segment range string (e.g. "96-100, 1-5", "11-20", "100.")
     * into the exact ordered list of part numbers bounded by [1..maxPart].
     */
    fun parseAllParts(rangeText: String, maxPart: Int, fallbackQuota: Int = 1): List<Int> {
        val result = mutableListOf<Int>()
        val segments = rangeText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        segments.forEach { seg ->
            val nums = Regex("\\d+").findAll(seg).map { it.value.toInt() }.toList()
            when {
                nums.size >= 2 -> {
                    val s = nums[0].coerceIn(1, maxPart)
                    val e = nums[1].coerceIn(s, maxPart)
                    for (n in s..e) result.add(n)
                }
                nums.size == 1 -> {
                    result.add(nums[0].coerceIn(1, maxPart))
                }
            }
        }
        if (result.isEmpty()) {
            val end = fallbackQuota.coerceIn(1, maxPart)
            for (n in 1..end) result.add(n)
        }
        return result.distinct()
    }

    /**
     * Formats an enriched human-readable subtitle for Kur'an / Cevşen assignments
     * (e.g., "2. Cüz · 1. Hizb (s. 21–25)" or "1. Cüz (s. 1–20)" or "6–10. Bâb · Cevşen").
     */
    fun enrichedAssignmentSubtitle(
        itemName: String,
        rangeText: String,
        totalParts: Int? = null
    ): String? {
        val kind = detectKind(itemName, totalParts) ?: return null
        val (start, end) = parsePrimaryRange(rangeText)
        return when (kind) {
            ReadingPresetKind.CEVSEN -> {
                val safeStart = start.coerceIn(1, 100)
                val safeEnd = end.coerceIn(safeStart, 100)
                if (safeStart == safeEnd) {
                    "$safeStart. Bâb · Cevşen-ül Kebir"
                } else {
                    "$safeStart–$safeEnd. Bâb · Cevşen-ül Kebir"
                }
            }
            ReadingPresetKind.QURAN_JUZ -> {
                val sJuz = start.coerceIn(1, 30)
                val eJuz = end.coerceIn(sJuz, 30)
                val startMeta = quranJuzList[sJuz - 1]
                val endMeta = quranJuzList[eJuz - 1]
                if (sJuz == eJuz) {
                    "$sJuz. Cüz · Sayfa ${startMeta.startPage}–${startMeta.endPage}"
                } else {
                    "$sJuz–$eJuz. Cüz · Sayfa ${startMeta.startPage}–${endMeta.endPage}"
                }
            }
            ReadingPresetKind.QURAN_HIZB -> {
                val sHizb = start.coerceIn(1, 120)
                val eHizb = end.coerceIn(sHizb, 120)
                val sJuz = ((sHizb - 1) / 4) + 1
                val sQuarter = ((sHizb - 1) % 4) + 1
                val startPage = hizbStartPage(sHizb)
                val endPage = hizbEndPage(eHizb)
                if (sHizb == eHizb) {
                    "$sJuz. Cüz · $sQuarter. Hizb (s. $startPage–$endPage)"
                } else {
                    "$sHizb–$eHizb. Hizb · Sayfa $startPage–$endPage"
                }
            }
        }
    }

    fun hizbStartPage(hizbIndex1Based: Int): Int {
        val h = hizbIndex1Based.coerceIn(1, 120)
        return (h - 1) * 5 + 1
    }

    fun hizbEndPage(hizbIndex1Based: Int): Int {
        val h = hizbIndex1Based.coerceIn(1, 120)
        return if (h == 120) 604 else min(h * 5, 604)
    }

    fun buildGuideForGroup(
        group: GroupTracker,
        date: SimpleDate,
        userId: String,
        slotPositionOverride: Int? = null
    ): ReadingGuideSlice? {
        val kind = detectKind(
            "${group.displayTitle()} ${group.displayUnitName()} ${group.itemName}",
            group.totalParts.toInt()
        ) ?: return null
        val rangeText = if (slotPositionOverride != null) {
            group.targetTextForSlot(date, slotPositionOverride)
        } else {
            group.targetTextForDate(date, userId)
        }
        val (start, end) = parsePrimaryRange(rangeText, group.dailyQuota.toInt())
        val maxPart = when (kind) {
            ReadingPresetKind.CEVSEN -> 100
            ReadingPresetKind.QURAN_JUZ -> 30
            ReadingPresetKind.QURAN_HIZB -> 120
        }
        val allParts = parseAllParts(rangeText, maxPart, group.dailyQuota.toInt())
        return buildGuideSlice(kind, start, end, allParts, rangeText)
    }

    fun buildGuideForPersonal(
        tracker: PersonalTracker,
        completedCountSoFar: Int
    ): ReadingGuideSlice? {
        val kind = detectKind(tracker.itemName) ?: return null
        val quota = tracker.targetAmount.toInt().coerceAtLeast(1)
        val total = when (kind) {
            ReadingPresetKind.CEVSEN -> 100
            ReadingPresetKind.QURAN_JUZ -> 30
            ReadingPresetKind.QURAN_HIZB -> 120
        }
        val offset = ((completedCountSoFar.coerceAtLeast(0) * quota) % total)
        val start = offset + 1
        val end = min(start + quota - 1, total)
        return buildGuideSlice(kind, start, end, (start..end).toList(), null)
    }

    private fun buildGuideSlice(
        kind: ReadingPresetKind,
        rawStart: Int,
        rawEnd: Int,
        explicitParts: List<Int> = emptyList(),
        rawRangeLabel: String? = null
    ): ReadingGuideSlice {
        return when (kind) {
            ReadingPresetKind.CEVSEN -> {
                val s = rawStart.coerceIn(1, 100)
                val e = rawEnd.coerceIn(s, 100)
                val parts = explicitParts.ifEmpty { (s..e).toList() }
                val label = if (!rawRangeLabel.isNullOrBlank() && ',' in rawRangeLabel) {
                    "$rawRangeLabel. Bâb"
                } else if (s == e) {
                    "$s. Bâb"
                } else {
                    "$s–$e. Bâb"
                }
                val hasClosingDua = 100 in parts
                ReadingGuideSlice(
                    kind = kind,
                    title = "Cevşen-ül Kebir",
                    assignmentHeadline = label,
                    detailSubtitle = if (hasClosingDua) {
                        "${parts.size} Bâb + Hatime (Kapanış) Duası"
                    } else {
                        "${parts.size} Bâb · Her bâb 10 Esma-i Hüsna ve dua"
                    },
                    startPart = parts.firstOrNull() ?: s,
                    endPart = parts.lastOrNull() ?: e,
                    totalParts = 100,
                    babNumbers = parts,
                    includesClosingDua = hasClosingDua
                )
            }
            ReadingPresetKind.QURAN_JUZ -> {
                val s = rawStart.coerceIn(1, 30)
                val e = rawEnd.coerceIn(s, 30)
                val startMeta = quranJuzList[s - 1]
                val endMeta = quranJuzList[e - 1]
                val hizbs = buildList {
                    for (juz in s..e) {
                        for (q in 1..4) {
                            val globalHizb = (juz - 1) * 4 + q
                            val sp = hizbStartPage(globalHizb)
                            val ep = hizbEndPage(globalHizb)
                            add("$juz. Cüz · $q. Hizb (Sayfa $sp–$ep)")
                        }
                    }
                }
                ReadingGuideSlice(
                    kind = kind,
                    title = "Kur'an-ı Kerim",
                    assignmentHeadline = if (s == e) "$s. Cüz" else "$s–$e. Cüz",
                    detailSubtitle = "30 Cüz · Her cüz 4 hizb (20 sayfa)",
                    startPart = s,
                    endPart = e,
                    totalParts = 30,
                    mushafPageRange = "Sayfa ${startMeta.startPage} – ${endMeta.endPage}",
                    surahSummary = "${startMeta.startSurah} → ${endMeta.endSurah}",
                    hizbBreakdown = hizbs
                )
            }
            ReadingPresetKind.QURAN_HIZB -> {
                val s = rawStart.coerceIn(1, 120)
                val e = rawEnd.coerceIn(s, 120)
                val startJuz = ((s - 1) / 4) + 1
                val endJuz = ((e - 1) / 4) + 1
                val startQuarter = ((s - 1) % 4) + 1
                val startMeta = quranJuzList[startJuz - 1]
                val endMeta = quranJuzList[endJuz - 1]
                val sp = hizbStartPage(s)
                val ep = hizbEndPage(e)
                val hizbs = buildList {
                    for (h in s..e) {
                        val j = ((h - 1) / 4) + 1
                        val q = ((h - 1) % 4) + 1
                        add("$j. Cüz · $q. Hizb (Sayfa ${hizbStartPage(h)}–${hizbEndPage(h)})")
                    }
                }
                ReadingGuideSlice(
                    kind = kind,
                    title = "Kur'an-ı Kerim",
                    assignmentHeadline = if (s == e) "$startJuz. Cüz · $startQuarter. Hizb" else "$s–$e. Hizb",
                    detailSubtitle = "120 Hizb · Her hizb 5 sayfa",
                    startPart = s,
                    endPart = e,
                    totalParts = 120,
                    mushafPageRange = "Sayfa $sp – $ep",
                    surahSummary = "${startMeta.startSurah} → ${endMeta.endSurah}",
                    hizbBreakdown = hizbs
                )
            }
        }
    }

    const val CEVSEN_OPENING_BASMALA = "Bismillâhirrahmânirrahîm"
    const val CEVSEN_REFRAIN_ARABIC = "سُبْحَانَكَ يَا لَا إِلٰهَ إِلَّا أَنْتَ الْأَمَانُ الْأَمَانُ خَلِّصْنَا مِنَ النَّارِ"
    const val CEVSEN_REFRAIN_TR = "Sübhâneke yâ lâ ilâhe illâ ente'l-emânü'l-emânü hallisnâ mine'n-nâr"
}

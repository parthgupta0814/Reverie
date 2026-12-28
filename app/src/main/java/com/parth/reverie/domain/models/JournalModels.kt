package com.parth.reverie.domain.models

import java.time.LocalDate
import java.time.YearMonth

enum class JournalEmotion(
    val id: String,
    val label: String,
) {
    GRATEFUL("grateful", "Grateful"),
    CALM("calm", "Calm"),
    EXCITED("excited", "Excited"),
    HOPEFUL("hopeful", "Hopeful"),
    PEACEFUL("peaceful", "Peaceful"),
    REFLECTIVE("reflective", "Reflective"),
    ;

    companion object {
        fun fromId(id: String?): JournalEmotion? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

enum class JournalSortOrder(val id: String, val label: String) {
    NEWEST("NEWEST", "Newest"),
    OLDEST("OLDEST", "Oldest"),
}

data class AngelNumberInterpretation(
    val number: String,
    val traditionalTheme: String,
    val reflectionPrompt: String,
)

/**
 * Quick-select angel numbers and traditional cultural/spiritual reflections.
 * Always presented as cultural or personal beliefs rather than guaranteed predictions.
 */
object AngelNumberCatalog {
    val QUICK_SELECT_NUMBERS: List<String> = listOf(
        "1111",
        "222",
        "333",
        "444",
        "555",
        "777",
        "888",
    )

    val BELIEF_DISCLAIMER =
        "Traditional interpretations reflect cultural or personal beliefs for self-reflection, not guaranteed predictions."

    private val interpretations: Map<String, AngelNumberInterpretation> = mapOf(
        "1111" to AngelNumberInterpretation(
            number = "1111",
            traditionalTheme = "Often associated in modern spirituality with fresh beginnings, alignment, and mindful intention.",
            reflectionPrompt = "What new chapter or intention feels ready for your quiet attention?",
        ),
        "222" to AngelNumberInterpretation(
            number = "222",
            traditionalTheme = "Traditionally linked with balance, patience, and trust in steady progress.",
            reflectionPrompt = "Where in your day could patience or steadiness support you most?",
        ),
        "333" to AngelNumberInterpretation(
            number = "333",
            traditionalTheme = "Commonly viewed as a cultural motif of creativity, expression, and encouragement.",
            reflectionPrompt = "Is there an idea or feeling you've been wanting to express more openly?",
        ),
        "444" to AngelNumberInterpretation(
            number = "444",
            traditionalTheme = "Often interpreted as a symbol of grounding, structure, and inner stability.",
            reflectionPrompt = "What simple routine helps you feel anchored right now?",
        ),
        "555" to AngelNumberInterpretation(
            number = "555",
            traditionalTheme = "Frequently associated with transition, curiosity, and adapting to change.",
            reflectionPrompt = "What shift is unfolding, and how can you meet it with calm curiosity?",
        ),
        "777" to AngelNumberInterpretation(
            number = "777",
            traditionalTheme = "Traditionally regarded in many traditions as a reminder of introspection, learning, and quiet gratitude.",
            reflectionPrompt = "What lesson or quiet insight stood out to you recently?",
        ),
        "888" to AngelNumberInterpretation(
            number = "888",
            traditionalTheme = "Often linked with continuity, reciprocity, and appreciating steady effort.",
            reflectionPrompt = "Where have you seen consistent care or effort begin to show results?",
        ),
    )

    fun interpretationFor(number: String?): AngelNumberInterpretation? {
        val cleaned = normalizeNumber(number) ?: return null
        return interpretations[cleaned]
    }

    fun normalizeNumber(raw: String?): String? {
        val digits = raw?.filter { it.isDigit() }?.take(10).orEmpty()
        return digits.ifEmpty { null }
    }
}

object JournalTagCodec {
    fun encode(tags: Collection<String>): String =
        tags.mapNotNull { JournalEmotion.fromId(it)?.id }
            .distinct()
            .joinToString(",")

    fun decode(csv: String?): List<String> =
        csv.orEmpty()
            .split(",")
            .mapNotNull { JournalEmotion.fromId(it)?.id }
            .distinct()
}

data class JournalFilter(
    val query: String = "",
    val categoryId: String? = null,
    val emotionId: String? = null,
    val dateIso: String? = null,
    val sortOrder: JournalSortOrder = JournalSortOrder.NEWEST,
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() || categoryId != null || emotionId != null || !dateIso.isNullOrBlank()
}

data class JournalCalendarCell(
    val date: LocalDate?,
    val entryCount: Int = 0,
    val isToday: Boolean = false,
    val isSelected: Boolean = false,
)

data class JournalWeekBucket(
    val weekIndex: Int,
    val label: String,
    val startDay: Int,
    val endDay: Int,
    val count: Int,
)

data class JournalMonthlyInsights(
    val month: YearMonth,
    val totalEntries: Int,
    val mostFrequentAngelNumber: Pair<String, Int>?,
    val mostCommonEmotion: Pair<JournalEmotion, Int>?,
    val categoryCounts: Map<JournalCategory, Int>,
    val emotionCounts: Map<JournalEmotion, Int>,
    val mostActiveDay: Pair<LocalDate, Int>?,
    val weeklyCounts: List<JournalWeekBucket>,
    val dailyCounts: Map<LocalDate, Int>,
)

/**
 * Pure calendar grid builder backed by java.time.YearMonth for exact month lengths and leap years.
 * Weeks start on Monday (matching ISO-8601 conventions and handling 28/29/30/31-day months).
 */
object JournalCalendarCalculator {
    val WEEKDAY_LABELS: List<String> = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    fun buildMonthCells(
        month: YearMonth,
        dailyCounts: Map<LocalDate, Int>,
        today: LocalDate,
        selectedDate: LocalDate?,
    ): List<JournalCalendarCell> {
        val firstDay = month.atDay(1)
        val leadingEmpty = firstDay.dayOfWeek.value - 1 // Monday=1 -> 0, Sunday=7 -> 6
        val daysInMonth = month.lengthOfMonth()

        val cells = ArrayList<JournalCalendarCell>(42)
        repeat(leadingEmpty) {
            cells.add(JournalCalendarCell(date = null))
        }
        for (day in 1..daysInMonth) {
            val date = month.atDay(day)
            cells.add(
                JournalCalendarCell(
                    date = date,
                    entryCount = dailyCounts[date] ?: 0,
                    isToday = date == today,
                    isSelected = date == selectedDate,
                ),
            )
        }
        val remainder = cells.size % 7
        if (remainder != 0) {
            repeat(7 - remainder) {
                cells.add(JournalCalendarCell(date = null))
            }
        }
        return cells
    }
}

/**
 * Computes strictly factual monthly summaries from real published (non-draft) Room entries.
 * Never fabricates data or implies causal relationships.
 */
object JournalAnalyticsCalculator {
    fun computeMonthlyInsights(
        month: YearMonth,
        entries: List<JournalEntry>,
    ): JournalMonthlyInsights {
        val publishedInMonth = entries.filter { entry ->
            !entry.isDraft && entry.parsedDate()?.let { YearMonth.from(it) == month } == true
        }

        val dailyCounts = linkedMapOf<LocalDate, Int>()
        val categoryCounts = JournalCategory.entries.associateWith { 0 }.toMutableMap()
        val emotionCounts = JournalEmotion.entries.associateWith { 0 }.toMutableMap()
        val angelNumberCounts = linkedMapOf<String, Int>()

        publishedInMonth.forEach { entry ->
            entry.parsedDate()?.let { date ->
                dailyCounts[date] = (dailyCounts[date] ?: 0) + 1
            }
            val category = JournalCategory.fromId(entry.category)
            categoryCounts[category] = (categoryCounts[category] ?: 0) + 1

            entry.resolvedEmotions().forEach { emotion ->
                emotionCounts[emotion] = (emotionCounts[emotion] ?: 0) + 1
            }

            val normalizedNumber = AngelNumberCatalog.normalizeNumber(entry.angelNumber)
            if (normalizedNumber != null) {
                angelNumberCounts[normalizedNumber] = (angelNumberCounts[normalizedNumber] ?: 0) + 1
            }
        }

        val mostFrequentAngelNumber = angelNumberCounts.entries
            .maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            ?.let { it.key to it.value }

        val mostCommonEmotion = emotionCounts.entries
            .filter { it.value > 0 }
            .maxWithOrNull(compareBy<Map.Entry<JournalEmotion, Int>> { it.value }.thenBy { -it.key.ordinal })
            ?.let { it.key to it.value }

        val mostActiveDay = dailyCounts.entries
            .maxWithOrNull(compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
            ?.let { it.key to it.value }

        val daysInMonth = month.lengthOfMonth()
        val weeklyBuckets = mutableListOf<JournalWeekBucket>()
        var startDay = 1
        var weekIdx = 1
        while (startDay <= daysInMonth) {
            val endDay = (startDay + 6).coerceAtMost(daysInMonth)
            val count = (startDay..endDay).sumOf { d -> dailyCounts[month.atDay(d)] ?: 0 }
            weeklyBuckets.add(
                JournalWeekBucket(
                    weekIndex = weekIdx,
                    label = "W$weekIdx",
                    startDay = startDay,
                    endDay = endDay,
                    count = count,
                ),
            )
            startDay = endDay + 1
            weekIdx++
        }

        return JournalMonthlyInsights(
            month = month,
            totalEntries = publishedInMonth.size,
            mostFrequentAngelNumber = mostFrequentAngelNumber,
            mostCommonEmotion = mostCommonEmotion,
            categoryCounts = categoryCounts,
            emotionCounts = emotionCounts.filterValues { it > 0 },
            mostActiveDay = mostActiveDay,
            weeklyCounts = weeklyBuckets,
            dailyCounts = dailyCounts,
        )
    }
}

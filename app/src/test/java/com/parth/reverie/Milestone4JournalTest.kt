package com.parth.reverie

import androidx.lifecycle.SavedStateHandle
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.domain.models.AngelNumberCatalog
import com.parth.reverie.domain.models.JournalAnalyticsCalculator
import com.parth.reverie.domain.models.JournalCalendarCalculator
import com.parth.reverie.domain.models.JournalCategory
import com.parth.reverie.domain.models.JournalEmotion
import com.parth.reverie.domain.models.JournalEntry
import com.parth.reverie.domain.models.JournalSortOrder
import com.parth.reverie.domain.models.JournalTagCodec
import com.parth.reverie.domain.repositories.JournalRepository
import com.parth.reverie.features.journal.editor.JournalEditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class Milestone4JournalTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun angelNumberCatalogHasQuickSelectNumbersAndBeliefDisclaimer() {
        assertEquals(
            listOf("1111", "222", "333", "444", "555", "777", "888"),
            AngelNumberCatalog.QUICK_SELECT_NUMBERS,
        )
        AngelNumberCatalog.QUICK_SELECT_NUMBERS.forEach { num ->
            val info = AngelNumberCatalog.interpretationFor(num)
            assertNotNull("Expected optional reflection for $num", info)
            assertEquals(num, info?.number)
        }
        assertNull(AngelNumberCatalog.interpretationFor("1212"))
        assertEquals("1212", AngelNumberCatalog.normalizeNumber(" 12-12 "))
        assertNull(AngelNumberCatalog.normalizeNumber("abc"))
        assertTrue(AngelNumberCatalog.BELIEF_DISCLAIMER.contains("not guaranteed predictions", ignoreCase = true))
    }

    @Test
    fun emotionTagCodecHandlesMultipleTagsDeduplicationAndRemoval() {
        val encoded = JournalTagCodec.encode(listOf("grateful", "CALM", "grateful", "unknown", "reflective"))
        assertEquals("grateful,calm,reflective", encoded)

        val decoded = JournalTagCodec.decode(encoded)
        assertEquals(listOf("grateful", "calm", "reflective"), decoded)
        assertEquals(emptyList<String>(), JournalTagCodec.decode(""))
        assertEquals(6, JournalEmotion.entries.size)
    }

    @Test
    fun legacyCategoryIdsMapCleanlyToMilestone4Categories() {
        assertEquals(JournalCategory.MEANINGFUL_MOMENTS, JournalCategory.fromId("gratitude"))
        assertEquals(JournalCategory.ANGEL_NUMBERS, JournalCategory.fromId("manifestation"))
        assertEquals(JournalCategory.COINCIDENCES, JournalCategory.fromId("free_write"))
        assertEquals(JournalCategory.DAILY_REFLECTIONS, JournalCategory.fromId("reflection"))
        assertEquals(4, JournalCategory.entries.size)
    }

    @Test
    fun calendarCalculatorHandlesLeapYearsAndMonthBoundaries() {
        // Leap year February 2024 has 29 days and starts on Thursday (3 leading empty Mon-Wed)
        val feb2024 = YearMonth.of(2024, 2)
        val counts = mapOf(LocalDate.of(2024, 2, 29) to 2)
        val cells2024 = JournalCalendarCalculator.buildMonthCells(
            month = feb2024,
            dailyCounts = counts,
            today = LocalDate.of(2024, 2, 29),
            selectedDate = LocalDate.of(2024, 2, 29),
        )
        assertEquals(0, cells2024.size % 7)
        val realDays2024 = cells2024.mapNotNull { it.date }
        assertEquals(29, realDays2024.size)
        assertEquals(LocalDate.of(2024, 2, 1), realDays2024.first())
        assertEquals(LocalDate.of(2024, 2, 29), realDays2024.last())
        val leapCell = cells2024.first { it.date == LocalDate.of(2024, 2, 29) }
        assertEquals(2, leapCell.entryCount)
        assertTrue(leapCell.isToday)
        assertTrue(leapCell.isSelected)

        // Non-leap year February 2026 has 28 days
        val feb2026 = YearMonth.of(2026, 2)
        val cells2026 = JournalCalendarCalculator.buildMonthCells(
            month = feb2026,
            dailyCounts = emptyMap(),
            today = LocalDate.of(2026, 2, 1),
            selectedDate = null,
        )
        assertEquals(28, cells2026.mapNotNull { it.date }.size)
        assertEquals(0, cells2026.size % 7)
    }

    @Test
    fun monthlyInsightsComputeRealRecordsAndExcludeDraftsAndOtherMonths() {
        val month = YearMonth.of(2026, 12)
        val entries = listOf(
            JournalEntry(
                id = 1L,
                category = JournalCategory.ANGEL_NUMBERS.id,
                angelNumber = "1111",
                body = "Morning clock",
                entryDateIso = "2026-12-03",
                emotionTags = listOf("hopeful", "calm"),
            ),
            JournalEntry(
                id = 2L,
                category = JournalCategory.ANGEL_NUMBERS.id,
                angelNumber = "1111",
                body = "Receipt total",
                entryDateIso = "2026-12-03",
                emotionTags = listOf("calm"),
            ),
            JournalEntry(
                id = 3L,
                category = JournalCategory.COINCIDENCES.id,
                title = "Unexpected call",
                body = "Friend reached out",
                entryDateIso = "2026-12-10",
                emotionTags = listOf("grateful", "calm"),
            ),
            JournalEntry(
                id = 4L,
                category = JournalCategory.DAILY_REFLECTIONS.id,
                wentWellPrompt = "Good walk",
                entryDateIso = "2026-12-15",
                emotionTags = listOf("peaceful"),
                isDraft = true, // Must be excluded!
            ),
            JournalEntry(
                id = 5L,
                category = JournalCategory.MEANINGFUL_MOMENTS.id,
                title = "Old month entry",
                entryDateIso = "2026-11-30",
                emotionTags = listOf("excited"),
            ),
        )

        val insights = JournalAnalyticsCalculator.computeMonthlyInsights(month, entries)
        assertEquals(3, insights.totalEntries)
        assertEquals("1111" to 2, insights.mostFrequentAngelNumber)
        assertEquals(JournalEmotion.CALM to 3, insights.mostCommonEmotion)
        assertEquals(LocalDate.of(2026, 12, 3) to 2, insights.mostActiveDay)
        assertEquals(2, insights.categoryCounts[JournalCategory.ANGEL_NUMBERS])
        assertEquals(1, insights.categoryCounts[JournalCategory.COINCIDENCES])
        assertEquals(0, insights.categoryCounts[JournalCategory.DAILY_REFLECTIONS])
        assertEquals(31, insights.weeklyCounts.last().endDay)
        assertEquals(3, insights.weeklyCounts.sumOf { it.count })

        val empty = JournalAnalyticsCalculator.computeMonthlyInsights(YearMonth.of(2025, 1), entries)
        assertEquals(0, empty.totalEntries)
        assertNull(empty.mostFrequentAngelNumber)
        assertNull(empty.mostCommonEmotion)
        assertNull(empty.mostActiveDay)
    }

    @Test
    fun journalSubRoutesHideBottomBarWhileTabShowsIt() {
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.JOURNAL))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.JOURNAL_EDITOR))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.JOURNAL_SEARCH))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.JOURNAL_CALENDAR))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.JOURNAL_INSIGHTS))
    }

    @Test
    fun editorAutoSavesDraftResumesReflectionPublishesAndDeletes() = runTest {
        val repo = FakeJournalRepo()
        val time = FakeJournalTimeProvider(LocalDate.of(2026, 12, 27), LocalTime.of(20, 15))

        // Start a fresh Daily Reflection, type, verify auto-save persists draft
        val vm = JournalEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf("category" to JournalCategory.DAILY_REFLECTIONS.id)),
            journalRepository = repo,
            timeProvider = time,
        )
        runCurrent()
        vm.onWentWellChanged("Stayed calm during a busy day.")
        vm.toggleEmotion("calm")
        vm.toggleEmotion("grateful")
        vm.toggleEmotion("calm") // remove calm -> only grateful remains
        advanceTimeBy(700L)
        runCurrent()

        val draftId = vm.uiState.value.entryId
        assertTrue(draftId > 0L)
        assertEquals("Draft saved", vm.uiState.value.draftStatusLabel)
        assertEquals(setOf("grateful"), vm.uiState.value.selectedEmotionIds)
        assertTrue(repo.entries.value.first().isDraft)

        // Re-opening Daily Reflections resumes today's draft automatically
        val resumed = JournalEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf("category" to JournalCategory.DAILY_REFLECTIONS.id)),
            journalRepository = repo,
            timeProvider = time,
        )
        runCurrent()
        assertEquals(draftId, resumed.uiState.value.entryId)
        assertEquals("Stayed calm during a busy day.", resumed.uiState.value.wentWellPrompt)

        // Save publishes entry (isDraft = false)
        resumed.onTomorrowFocusChanged("Deep focus on reading")
        resumed.saveEntry()
        runCurrent()
        assertTrue(resumed.uiState.value.isSaved)
        val saved = repo.getEntryById(draftId)
        assertNotNull(saved)
        assertFalse(saved!!.isDraft)
        assertEquals("Deep focus on reading", saved.tomorrowFocusPrompt)

        // Delete removes entry
        resumed.deleteEntry()
        runCurrent()
        assertTrue(resumed.uiState.value.isDeleted)
        assertNull(repo.getEntryById(draftId))
    }

    @Test
    fun angelNumberEntryRequiresValidNumberBeforeSaving() = runTest {
        val repo = FakeJournalRepo()
        val time = FakeJournalTimeProvider(LocalDate.of(2026, 12, 27), LocalTime.of(11, 11))
        val vm = JournalEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf("category" to JournalCategory.ANGEL_NUMBERS.id)),
            journalRepository = repo,
            timeProvider = time,
        )
        runCurrent()
        vm.onBodyChanged("Saw repeating digits")
        vm.saveEntry()
        runCurrent()
        assertFalse(vm.uiState.value.isSaved)
        assertNotNull(vm.uiState.value.validationMessage)

        vm.selectQuickAngelNumber("777")
        vm.saveEntry()
        runCurrent()
        assertTrue(vm.uiState.value.isSaved)
        assertEquals("777", repo.entries.value.first().angelNumber)
    }
}

private class FakeJournalTimeProvider(
    private val date: LocalDate,
    private val time: LocalTime,
) : TimeProvider {
    override fun nowEpochMs(): Long = 1_766_836_800_000L
    override fun today(): LocalDate = date
    override fun currentTime(): LocalTime = time
}

private class FakeJournalRepo : JournalRepository {
    val entries = MutableStateFlow<List<JournalEntry>>(emptyList())
    private var nextId = 1L

    override fun observeEntries(): Flow<List<JournalEntry>> = entries.map { list -> list.filter { !it.isDraft } }
    override fun observeDrafts(): Flow<List<JournalEntry>> = entries.map { list -> list.filter { it.isDraft } }
    override fun observeEntriesByCategory(category: String): Flow<List<JournalEntry>> =
        entries.map { list -> list.filter { !it.isDraft && it.category == category } }
    override fun observeEntriesByDate(dateIso: String): Flow<List<JournalEntry>> =
        entries.map { list -> list.filter { !it.isDraft && it.entryDateIso == dateIso } }
    override fun observeEntriesInRange(startDateIso: String, endDateIso: String): Flow<List<JournalEntry>> =
        entries.map { list -> list.filter { !it.isDraft && it.entryDateIso in startDateIso..endDateIso } }
    override fun searchEntries(
        query: String,
        categoryId: String?,
        emotionId: String?,
        dateIso: String?,
        sortOrder: JournalSortOrder,
    ): Flow<List<JournalEntry>> = observeEntries()

    override suspend fun getEntryById(id: Long): JournalEntry? = entries.value.firstOrNull { it.id == id }

    override suspend fun findDraftForCategoryAndDate(category: String, dateIso: String): JournalEntry? =
        entries.value.firstOrNull { it.isDraft && it.category == category && it.entryDateIso == dateIso }

    override suspend fun upsertEntry(entry: JournalEntry): Long {
        val assignedId = if (entry.id > 0L) entry.id else nextId++
        val saved = entry.copy(id = assignedId)
        entries.value = entries.value.filterNot { it.id == assignedId } + saved
        return assignedId
    }

    override suspend fun deleteEntryById(id: Long) {
        entries.value = entries.value.filterNot { it.id == id }
    }
}

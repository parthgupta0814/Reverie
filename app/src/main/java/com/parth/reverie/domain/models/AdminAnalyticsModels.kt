package com.parth.reverie.domain.models

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Authorization constants and pure helpers for Reverie Admin Analytics.
 *
 * NOTE: Client checks only control UI visibility. All actual data access is enforced
 * server-side by Cloud Firestore Security Rules using verified JWT claims.
 */
object AdminConstants {
    const val ADMIN_EMAIL: String = "parthgupta0814@gmail.com"
    const val COLLECTION_ADMIN_USER_DIRECTORY: String = "admin_user_directory"
    const val COLLECTION_USER_ACTIVITY: String = "user_activity"
    const val SUBCOLLECTION_DAYS: String = "days"

    fun isVerifiedAdmin(
        email: String?,
        emailVerified: Boolean,
        hasAdminCustomClaim: Boolean,
    ): Boolean {
        if (hasAdminCustomClaim) return true
        return emailVerified && email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true
    }

    fun normalizeEmail(email: String?): String = email?.trim()?.lowercase().orEmpty()
}

data class AdminUserSummary(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val createdAtEpochMs: Long,
    val lastActiveEpochMs: Long,
    val lastActiveDateIso: String,
    val totalActiveDays: Int,
)

data class UserActivityDayRecord(
    val uid: String,
    val dateIso: String,
    val sessionCount: Int = 1,
    val firstSeenEpochMs: Long = 0L,
    val lastSeenEpochMs: Long = 0L,
    val lastEventType: String = EVENT_APP_FOREGROUND,
    val timezoneId: String = "",
) {
    companion object {
        const val EVENT_LOGIN = "LOGIN"
        const val EVENT_APP_FOREGROUND = "APP_FOREGROUND"
    }
}

data class DailyTrendPoint(
    val dateIso: String,
    val label: String,
    val value: Int,
)

data class AdminDashboardMetrics(
    val totalRegisteredUsers: Int = 0,
    val dau: Int = 0,
    val wau: Int = 0,
    val mau: Int = 0,
    val reportingDateIso: String = "",
    val reportingRangeLabel: String = "",
    val timezoneLabel: String = "",
    val dailyActiveTrend: List<DailyTrendPoint> = emptyList(),
    val weeklyActiveTrend: List<DailyTrendPoint> = emptyList(),
    val monthlyActiveTrend: List<DailyTrendPoint> = emptyList(),
    val registrationTrend: List<DailyTrendPoint> = emptyList(),
    val recentUsers: List<AdminUserSummary> = emptyList(),
)

data class IndividualActivitySummary(
    val totalActiveDays: Int = 0,
    val activeDaysLast7: Int = 0,
    val activeDaysLast30: Int = 0,
    val firstActiveDateIso: String? = null,
    val lastActiveDateIso: String? = null,
    val activeDatesMap: Map<String, UserActivityDayRecord> = emptyMap(),
)

data class ActivityCalendarCell(
    val dateIso: String,
    val dayOfMonth: Int,
    val isCurrentMonth: Boolean,
    val isActive: Boolean,
    val sessionCount: Int,
    val isToday: Boolean,
)

/**
 * Pure analytics aggregation engine computing distinct-UID DAU/WAU/MAU,
 * trends, new registrations, and individual user heatmaps strictly from real records.
 * Zero mock, placeholder, or random data.
 */
object AdminAnalyticsCalculator {
    private val SHORT_LABEL = DateTimeFormatter.ofPattern("MMM d")

    fun computeDashboardMetrics(
        users: List<AdminUserSummary>,
        activityDays: List<UserActivityDayRecord>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        trendWindowDays: Int = 14,
    ): AdminDashboardMetrics {
        val safeWindow = trendWindowDays.coerceIn(7, 30)
        val todayIso = today.toString()
        val wauStart = today.minusDays(6)
        val mauStart = today.minusDays(29)

        // Group distinct UIDs by dateIso
        val uidsByDate = HashMap<String, MutableSet<String>>()
        activityDays.forEach { rec ->
            if (rec.uid.isNotBlank() && rec.dateIso.isNotBlank()) {
                uidsByDate.getOrPut(rec.dateIso) { mutableSetOf() }.add(rec.uid)
            }
        }

        val dauUids = uidsByDate[todayIso].orEmpty()
        val wauUids = mutableSetOf<String>()
        val mauUids = mutableSetOf<String>()

        uidsByDate.forEach { (dateStr, uids) ->
            val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return@forEach
            if (!date.isBefore(wauStart) && !date.isAfter(today)) {
                wauUids.addAll(uids)
            }
            if (!date.isBefore(mauStart) && !date.isAfter(today)) {
                mauUids.addAll(uids)
            }
        }

        val dailyTrend = mutableListOf<DailyTrendPoint>()
        val weeklyTrend = mutableListOf<DailyTrendPoint>()
        val monthlyTrend = mutableListOf<DailyTrendPoint>()
        val registrationTrend = mutableListOf<DailyTrendPoint>()

        // Index registrations by local date
        val regCountByDate = users.mapNotNull { user ->
            if (user.createdAtEpochMs <= 0L) {
                null
            } else {
                java.time.Instant.ofEpochMilli(user.createdAtEpochMs).atZone(zoneId).toLocalDate().toString()
            }
        }.groupingBy { it }.eachCount()

        for (offset in (safeWindow - 1) downTo 0) {
            val d = today.minusDays(offset.toLong())
            val dIso = d.toString()
            val label = d.format(SHORT_LABEL)

            dailyTrend += DailyTrendPoint(
                dateIso = dIso,
                label = label,
                value = uidsByDate[dIso]?.size ?: 0,
            )

            // Distinct UIDs active in the 7-day rolling window ending on d
            val wSet = mutableSetOf<String>()
            for (k in 0..6) {
                uidsByDate[d.minusDays(k.toLong()).toString()]?.let { wSet.addAll(it) }
            }
            weeklyTrend += DailyTrendPoint(
                dateIso = dIso,
                label = label,
                value = wSet.size,
            )

            // Distinct UIDs active in the 30-day rolling window ending on d
            val mSet = mutableSetOf<String>()
            for (k in 0..29) {
                uidsByDate[d.minusDays(k.toLong()).toString()]?.let { mSet.addAll(it) }
            }
            monthlyTrend += DailyTrendPoint(
                dateIso = dIso,
                label = label,
                value = mSet.size,
            )

            registrationTrend += DailyTrendPoint(
                dateIso = dIso,
                label = label,
                value = regCountByDate[dIso] ?: 0,
            )
        }

        val rangeLabel = "${mauStart.format(SHORT_LABEL)} – ${today.format(SHORT_LABEL)}, ${today.year}"
        val sortedRecent = users.sortedByDescending { it.lastActiveEpochMs }.take(20)

        return AdminDashboardMetrics(
            totalRegisteredUsers = users.size,
            dau = dauUids.size,
            wau = wauUids.size,
            mau = mauUids.size,
            reportingDateIso = todayIso,
            reportingRangeLabel = rangeLabel,
            timezoneLabel = zoneId.id,
            dailyActiveTrend = dailyTrend,
            weeklyActiveTrend = weeklyTrend,
            monthlyActiveTrend = monthlyTrend,
            registrationTrend = registrationTrend,
            recentUsers = sortedRecent,
        )
    }

    fun computeIndividualSummary(
        records: List<UserActivityDayRecord>,
        today: LocalDate = LocalDate.now(),
    ): IndividualActivitySummary {
        val byDate = records
            .filter { it.dateIso.isNotBlank() }
            .associateBy { it.dateIso }
        val sortedDates = byDate.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()
        val wauStart = today.minusDays(6)
        val mauStart = today.minusDays(29)

        val last7 = sortedDates.count { !it.isBefore(wauStart) && !it.isAfter(today) }
        val last30 = sortedDates.count { !it.isBefore(mauStart) && !it.isAfter(today) }

        return IndividualActivitySummary(
            totalActiveDays = sortedDates.size,
            activeDaysLast7 = last7,
            activeDaysLast30 = last30,
            firstActiveDateIso = sortedDates.firstOrNull()?.toString(),
            lastActiveDateIso = sortedDates.lastOrNull()?.toString(),
            activeDatesMap = byDate,
        )
    }

    fun buildMonthCalendar(
        month: YearMonth,
        activeDatesMap: Map<String, UserActivityDayRecord>,
        today: LocalDate = LocalDate.now(),
    ): List<ActivityCalendarCell> {
        val firstOfMonth = month.atDay(1)
        // Monday-based grid (1 = Mon .. 7 = Sun -> leading blanks = dayOfWeek.value - 1)
        val leadingDays = firstOfMonth.dayOfWeek.value - 1
        val daysInMonth = month.lengthOfMonth()
        val cells = ArrayList<ActivityCalendarCell>(leadingDays + daysInMonth)

        val prevMonth = month.minusMonths(1)
        val prevLength = prevMonth.lengthOfMonth()
        for (i in leadingDays downTo 1) {
            val d = prevMonth.atDay(prevLength - i + 1)
            val iso = d.toString()
            cells += ActivityCalendarCell(
                dateIso = iso,
                dayOfMonth = d.dayOfMonth,
                isCurrentMonth = false,
                isActive = iso in activeDatesMap,
                sessionCount = activeDatesMap[iso]?.sessionCount ?: 0,
                isToday = d == today,
            )
        }

        for (day in 1..daysInMonth) {
            val d = month.atDay(day)
            val iso = d.toString()
            cells += ActivityCalendarCell(
                dateIso = iso,
                dayOfMonth = day,
                isCurrentMonth = true,
                isActive = iso in activeDatesMap,
                sessionCount = activeDatesMap[iso]?.sessionCount ?: 0,
                isToday = d == today,
            )
        }

        val trailing = (7 - (cells.size % 7)) % 7
        val nextMonth = month.plusMonths(1)
        for (day in 1..trailing) {
            val d = nextMonth.atDay(day)
            val iso = d.toString()
            cells += ActivityCalendarCell(
                dateIso = iso,
                dayOfMonth = day,
                isCurrentMonth = false,
                isActive = iso in activeDatesMap,
                sessionCount = activeDatesMap[iso]?.sessionCount ?: 0,
                isToday = d == today,
            )
        }

        return cells
    }
}

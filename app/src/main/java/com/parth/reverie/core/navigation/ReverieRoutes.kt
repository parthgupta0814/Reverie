package com.parth.reverie.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Spa
import com.parth.reverie.core.designsystem.components.BottomNavDestination

/**
 * Route contract for Reverie navigation graph.
 * Designed to support nested flows and hiding the bottom bar on immersive future screens.
 */
object ReverieRoutes {
    const val ONBOARDING_GRAPH = "onboarding_graph"
    const val ONBOARDING = "onboarding"

    const val MAIN_GRAPH = "main_graph"
    const val RITUALS = "rituals"
    const val MIND_MOVIE = "mind_movie"
    const val JOURNAL = "journal"
    const val TIME_CAPSULE = "time_capsule"

    const val SETTINGS = "settings"
    const val MANAGE_ACCOUNT = "manage_account"
    const val AUTH = "auth"
    const val NOTIFICATION_PERMISSION = "notification_permission"

    // Admin analytics routes (server-authorized, bottom bar hidden)
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val ADMIN_USER_DETAIL = "admin_user_detail/{uid}"

    fun adminUserDetailRoute(uid: String): String =
        "admin_user_detail/${android.net.Uri.encode(uid)}"

    // Milestone 2 Rituals sub-routes (bottom bar hidden)
    const val RITUAL_FOCUS = "ritual_focus/{ritualId}/{sessionIndex}"
    const val RITUAL_BUILDER = "ritual_builder?ritualId={ritualId}"
    const val RITUAL_HISTORY = "ritual_history/{ritualId}"
    const val AFFIRMATIONS = "affirmations"
    const val BREATHING_TIMER = "breathing_timer"
    const val AUDIO_PLAYER = "audio_player"
    const val RITUAL_REMINDERS = "ritual_reminders"

    fun ritualFocusRoute(ritualId: Long, sessionIndex: Int): String =
        "ritual_focus/$ritualId/$sessionIndex"

    fun ritualBuilderRoute(ritualId: Long? = null): String =
        if (ritualId != null && ritualId > 0L) "ritual_builder?ritualId=$ritualId" else "ritual_builder?ritualId=-1"

    fun ritualHistoryRoute(ritualId: Long): String =
        "ritual_history/$ritualId"

    // Milestone 3 Mind Movie sub-routes (bottom bar hidden)
    const val MIND_MOVIE_BOARD = "mind_movie_board/{boardId}"
    const val MIND_MOVIE_SLIDE = "mind_movie_slide/{boardId}/{slideId}"
    const val MIND_MOVIE_PLAY = "mind_movie_play/{boardId}?startIndex={startIndex}&orientation={orientation}"

    fun mindMovieBoardRoute(boardId: Long): String = "mind_movie_board/$boardId"

    fun mindMovieSlideRoute(boardId: Long, slideId: Long): String = "mind_movie_slide/$boardId/$slideId"

    fun mindMoviePlayRoute(
        boardId: Long,
        startIndex: Int = 0,
        orientation: String = "LANDSCAPE",
    ): String = "mind_movie_play/$boardId?startIndex=$startIndex&orientation=$orientation"

    // Milestone 4 Journal sub-routes (bottom bar hidden)
    const val JOURNAL_EDITOR =
        "journal_editor?entryId={entryId}&category={category}&dateIso={dateIso}&angelNumber={angelNumber}"
    const val JOURNAL_SEARCH = "journal_search?category={category}&dateIso={dateIso}"
    const val JOURNAL_CALENDAR = "journal_calendar"
    const val JOURNAL_INSIGHTS = "journal_insights"

    fun journalEditorRoute(
        entryId: Long = -1L,
        category: String = "",
        dateIso: String = "",
        angelNumber: String = "",
    ): String =
        "journal_editor?entryId=$entryId&category=$category&dateIso=$dateIso&angelNumber=$angelNumber"

    fun journalSearchRoute(
        category: String = "",
        dateIso: String = "",
    ): String = "journal_search?category=$category&dateIso=$dateIso"

    // Milestone 5 Time Capsule sub-routes (bottom bar hidden)
    const val TIME_CAPSULE_EDITOR = "time_capsule_editor?capsuleId={capsuleId}"
    const val TIME_CAPSULE_DETAIL = "time_capsule_detail/{capsuleId}?justSealed={justSealed}"

    fun timeCapsuleEditorRoute(capsuleId: Long = -1L): String =
        "time_capsule_editor?capsuleId=$capsuleId"

    fun timeCapsuleDetailRoute(capsuleId: Long, justSealed: Boolean = false): String =
        "time_capsule_detail/$capsuleId?justSealed=$justSealed"

    // Routes where the persistent bottom navigation bar must remain visible.
    val TOP_LEVEL_TAB_ROUTES: Set<String> = setOf(
        RITUALS,
        MIND_MOVIE,
        JOURNAL,
        TIME_CAPSULE,
    )

    fun shouldShowBottomBar(currentRoute: String?): Boolean =
        currentRoute in TOP_LEVEL_TAB_ROUTES
}

enum class BottomNavTab(
    val route: String,
    val label: String,
    val contentDescription: String,
) {
    RITUALS(
        route = ReverieRoutes.RITUALS,
        label = "Rituals",
        contentDescription = "Rituals tab",
    ),
    MIND_MOVIE(
        route = ReverieRoutes.MIND_MOVIE,
        label = "Mind Movie",
        contentDescription = "Mind Movie vision boards tab",
    ),
    JOURNAL(
        route = ReverieRoutes.JOURNAL,
        label = "Journal",
        contentDescription = "Journal tab",
    ),
    TIME_CAPSULE(
        route = ReverieRoutes.TIME_CAPSULE,
        label = "Time Capsule",
        contentDescription = "Time Capsule tab",
    ),
    ;

    fun toDestination(): BottomNavDestination = when (this) {
        RITUALS -> BottomNavDestination(
            id = route,
            label = label,
            icon = Icons.Outlined.Spa,
            selectedIcon = Icons.Filled.Spa,
            contentDescription = contentDescription,
        )
        MIND_MOVIE -> BottomNavDestination(
            id = route,
            label = label,
            icon = Icons.Outlined.AutoAwesome,
            selectedIcon = Icons.Filled.AutoAwesome,
            contentDescription = contentDescription,
        )
        JOURNAL -> BottomNavDestination(
            id = route,
            label = label,
            icon = Icons.Outlined.Book,
            selectedIcon = Icons.Filled.Book,
            contentDescription = contentDescription,
        )
        TIME_CAPSULE -> BottomNavDestination(
            id = route,
            label = label,
            icon = Icons.Outlined.HourglassTop,
            selectedIcon = Icons.Filled.HourglassTop,
            contentDescription = contentDescription,
        )
    }

    companion object {
        val destinations: List<BottomNavDestination> by lazy { entries.map { it.toDestination() } }
    }
}

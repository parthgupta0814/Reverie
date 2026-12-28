package com.parth.reverie.core.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.parth.reverie.core.designsystem.components.BottomNavigationBar
import com.parth.reverie.features.admin.AdminDashboardRoute
import com.parth.reverie.features.admin.AdminUserDetailRoute
import com.parth.reverie.features.auth.AuthRoute
import com.parth.reverie.features.journal.JournalRoute
import com.parth.reverie.features.journal.calendar.JournalCalendarRoute
import com.parth.reverie.features.journal.editor.JournalEditorRoute
import com.parth.reverie.features.journal.insights.JournalInsightsRoute
import com.parth.reverie.features.journal.search.JournalSearchRoute
import com.parth.reverie.features.mindmovie.MindMovieRoute
import com.parth.reverie.features.mindmovie.board.BoardDetailRoute
import com.parth.reverie.features.mindmovie.editor.SlideEditorRoute
import com.parth.reverie.features.mindmovie.player.MindMoviePlayerRoute
import com.parth.reverie.features.onboarding.NotificationPermissionRoute
import com.parth.reverie.features.onboarding.OnboardingRoute
import com.parth.reverie.features.rituals.RitualsRoute
import com.parth.reverie.features.rituals.affirmations.AffirmationsRoute
import com.parth.reverie.features.rituals.audio.FrequencyAudioRoute
import com.parth.reverie.features.rituals.breathing.BreathingTimerRoute
import com.parth.reverie.features.rituals.builder.RitualBuilderRoute
import com.parth.reverie.features.rituals.focus.RitualFocusRoute
import com.parth.reverie.features.rituals.history.RitualHistoryRoute
import com.parth.reverie.features.rituals.reminders.RitualRemindersRoute
import com.parth.reverie.features.settings.ManageAccountRoute
import com.parth.reverie.features.settings.SettingsRoute
import com.parth.reverie.features.timecapsule.TimeCapsuleRoute
import com.parth.reverie.features.timecapsule.detail.CapsuleDetailRoute
import com.parth.reverie.features.timecapsule.editor.CapsuleEditorRoute

@Composable
fun ReverieApp(
    isAuthenticated: Boolean,
    onboardingCompleted: Boolean,
    notificationPermissionPrompted: Boolean = true,
    isRestoringAccountData: Boolean = false,
    onNotificationPermissionResult: (Boolean) -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    // Hard authentication gate: unauthenticated users can NEVER access or back-navigate into app screens
    if (!isAuthenticated) {
        AuthRoute()
        return
    }

    // Restore cloud profile, rituals, streaks, journal, and capsules BEFORE showing Onboarding or empty states
    if (isRestoringAccountData) {
        com.parth.reverie.core.designsystem.components.LoadingState(
            message = "Restoring your Reverie space...",
        )
        return
    }

    if (!onboardingCompleted) {
        OnboardingRoute(onFinished = {})
        return
    }

    val needsNotificationPrompt = !notificationPermissionPrompted &&
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
    if (needsNotificationPrompt) {
        NotificationPermissionRoute(
            onFinished = onNotificationPermissionResult,
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = ReverieRoutes.shouldShowBottomBar(currentRoute)

    Scaffold(
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                BottomNavigationBar(
                    items = BottomNavTab.destinations,
                    selectedId = currentRoute ?: ReverieRoutes.RITUALS,
                    onItemSelected = { destination ->
                        navController.navigate(destination.id) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    bottom = if (showBottomBar) {
                        innerPadding.calculateBottomPadding()
                    } else {
                        0.dp
                    },
                ),
        ) {
            NavHost(
                navController = navController,
                startDestination = ReverieRoutes.MAIN_GRAPH,
            ) {
                navigation(
                    startDestination = ReverieRoutes.ONBOARDING,
                    route = ReverieRoutes.ONBOARDING_GRAPH,
                ) {
                    composable(ReverieRoutes.ONBOARDING) {
                        OnboardingRoute(
                            onFinished = {
                                navController.navigate(ReverieRoutes.MAIN_GRAPH) {
                                    popUpTo(ReverieRoutes.ONBOARDING_GRAPH) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                }

                navigation(
                    startDestination = ReverieRoutes.RITUALS,
                    route = ReverieRoutes.MAIN_GRAPH,
                ) {
                    composable(ReverieRoutes.RITUALS) {
                        RitualsRoute(
                            onOpenSettings = { navController.navigate(ReverieRoutes.SETTINGS) },
                            onOpenManageAccount = { navController.navigate(ReverieRoutes.MANAGE_ACCOUNT) },
                            onOpenFocusSession = { ritualId, sessionIndex ->
                                navController.navigate(ReverieRoutes.ritualFocusRoute(ritualId, sessionIndex))
                            },
                            onOpenRitualBuilder = { ritualId ->
                                navController.navigate(ReverieRoutes.ritualBuilderRoute(ritualId))
                            },
                            onOpenRitualHistory = { ritualId ->
                                navController.navigate(ReverieRoutes.ritualHistoryRoute(ritualId))
                            },
                            onOpenAffirmations = { navController.navigate(ReverieRoutes.AFFIRMATIONS) },
                            onOpenBreathingTimer = { navController.navigate(ReverieRoutes.BREATHING_TIMER) },
                            onOpenAudioPlayer = { navController.navigate(ReverieRoutes.AUDIO_PLAYER) },
                        )
                    }
                    composable(ReverieRoutes.MIND_MOVIE) {
                        MindMovieRoute(
                            onOpenBoard = { boardId ->
                                navController.navigate(ReverieRoutes.mindMovieBoardRoute(boardId))
                            },
                            onPlayBoard = { boardId ->
                                navController.navigate(
                                    ReverieRoutes.mindMoviePlayRoute(boardId = boardId),
                                )
                            },
                        )
                    }
                    composable(ReverieRoutes.JOURNAL) {
                        JournalRoute(
                            onNewEntry = { categoryId, angelNumber ->
                                navController.navigate(
                                    ReverieRoutes.journalEditorRoute(
                                        category = categoryId,
                                        angelNumber = angelNumber,
                                    ),
                                )
                            },
                            onEditEntry = { entryId ->
                                navController.navigate(ReverieRoutes.journalEditorRoute(entryId = entryId))
                            },
                            onOpenSearch = { categoryId ->
                                navController.navigate(ReverieRoutes.journalSearchRoute(category = categoryId))
                            },
                            onOpenCalendar = { navController.navigate(ReverieRoutes.JOURNAL_CALENDAR) },
                            onOpenInsights = { navController.navigate(ReverieRoutes.JOURNAL_INSIGHTS) },
                        )
                    }
                    composable(ReverieRoutes.TIME_CAPSULE) {
                        TimeCapsuleRoute(
                            onCreateCapsule = {
                                navController.navigate(ReverieRoutes.timeCapsuleEditorRoute())
                            },
                            onEditDraft = { capsuleId ->
                                navController.navigate(ReverieRoutes.timeCapsuleEditorRoute(capsuleId))
                            },
                            onOpenDetail = { capsuleId ->
                                navController.navigate(ReverieRoutes.timeCapsuleDetailRoute(capsuleId))
                            },
                        )
                    }
                    composable(ReverieRoutes.SETTINGS) {
                        SettingsRoute(
                            onBack = { navController.popBackStack() },
                            onOpenManageAccount = { navController.navigate(ReverieRoutes.MANAGE_ACCOUNT) },
                            onOpenRitualReminders = { navController.navigate(ReverieRoutes.RITUAL_REMINDERS) },
                            onOpenAdminDashboard = { navController.navigate(ReverieRoutes.ADMIN_DASHBOARD) },
                        )
                    }
                    composable(ReverieRoutes.MANAGE_ACCOUNT) {
                        ManageAccountRoute(
                            onBack = { navController.popBackStack() },
                        )
                    }

                    // Admin analytics destinations (server-authorized, bottom bar hidden)
                    composable(ReverieRoutes.ADMIN_DASHBOARD) {
                        AdminDashboardRoute(
                            onBack = { navController.popBackStack() },
                            onOpenUserDetail = { uid ->
                                navController.navigate(ReverieRoutes.adminUserDetailRoute(uid))
                            },
                        )
                    }
                    composable(
                        route = ReverieRoutes.ADMIN_USER_DETAIL,
                        arguments = listOf(navArgument("uid") { type = NavType.StringType }),
                    ) {
                        AdminUserDetailRoute(onBack = { navController.popBackStack() })
                    }

                    // Milestone 2 Rituals full-screen destinations (bottom bar hidden)
                    composable(
                        route = ReverieRoutes.RITUAL_FOCUS,
                        arguments = listOf(
                            navArgument("ritualId") { type = NavType.LongType },
                            navArgument("sessionIndex") { type = NavType.IntType },
                        ),
                    ) {
                        RitualFocusRoute(onExit = { navController.popBackStack() })
                    }
                    composable(
                        route = ReverieRoutes.RITUAL_BUILDER,
                        arguments = listOf(
                            navArgument("ritualId") {
                                type = NavType.LongType
                                defaultValue = -1L
                            },
                        ),
                    ) {
                        RitualBuilderRoute(onBack = { navController.popBackStack() })
                    }
                    composable(
                        route = ReverieRoutes.RITUAL_HISTORY,
                        arguments = listOf(
                            navArgument("ritualId") { type = NavType.LongType },
                        ),
                    ) {
                        RitualHistoryRoute(
                            onBack = { navController.popBackStack() },
                            onCreateRitual = { navController.navigate(ReverieRoutes.ritualBuilderRoute(null)) },
                            onEditRitual = { id -> navController.navigate(ReverieRoutes.ritualBuilderRoute(id)) },
                        )
                    }
                    composable(ReverieRoutes.AFFIRMATIONS) {
                        AffirmationsRoute(onBack = { navController.popBackStack() })
                    }
                    composable(ReverieRoutes.BREATHING_TIMER) {
                        BreathingTimerRoute(onBack = { navController.popBackStack() })
                    }
                    composable(ReverieRoutes.AUDIO_PLAYER) {
                        FrequencyAudioRoute(onBack = { navController.popBackStack() })
                    }
                    composable(ReverieRoutes.RITUAL_REMINDERS) {
                        RitualRemindersRoute(
                            onBack = { navController.popBackStack() },
                            onEditRitual = { id -> navController.navigate(ReverieRoutes.ritualBuilderRoute(id)) },
                        )
                    }

                    // Milestone 3 Mind Movie full-screen destinations (bottom bar hidden)
                    composable(
                        route = ReverieRoutes.MIND_MOVIE_BOARD,
                        arguments = listOf(navArgument("boardId") { type = NavType.LongType }),
                    ) {
                        BoardDetailRoute(
                            onBack = { navController.popBackStack() },
                            onOpenSlideEditor = { boardId, slideId ->
                                navController.navigate(ReverieRoutes.mindMovieSlideRoute(boardId, slideId))
                            },
                            onPlayBoard = { boardId ->
                                navController.navigate(
                                    ReverieRoutes.mindMoviePlayRoute(boardId = boardId),
                                )
                            },
                        )
                    }
                    composable(
                        route = ReverieRoutes.MIND_MOVIE_SLIDE,
                        arguments = listOf(
                            navArgument("boardId") { type = NavType.LongType },
                            navArgument("slideId") { type = NavType.LongType },
                        ),
                    ) {
                        SlideEditorRoute(
                            onBack = { navController.popBackStack() },
                            onPreviewFullscreen = { boardId, startIndex ->
                                navController.navigate(
                                    ReverieRoutes.mindMoviePlayRoute(
                                        boardId = boardId,
                                        startIndex = startIndex,
                                    ),
                                )
                            },
                        )
                    }
                    composable(
                        route = ReverieRoutes.MIND_MOVIE_PLAY,
                        arguments = listOf(
                            navArgument("boardId") { type = NavType.LongType },
                            navArgument("startIndex") {
                                type = NavType.IntType
                                defaultValue = 0
                            },
                            navArgument("orientation") {
                                type = NavType.StringType
                                defaultValue = "LANDSCAPE"
                            },
                        ),
                    ) {
                        MindMoviePlayerRoute(onExit = { navController.popBackStack() })
                    }

                    // Milestone 4 Journal full-screen destinations (bottom bar hidden)
                    composable(
                        route = ReverieRoutes.JOURNAL_EDITOR,
                        arguments = listOf(
                            navArgument("entryId") {
                                type = NavType.LongType
                                defaultValue = -1L
                            },
                            navArgument("category") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("dateIso") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("angelNumber") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                        ),
                    ) {
                        JournalEditorRoute(onBack = { navController.popBackStack() })
                    }
                    composable(
                        route = ReverieRoutes.JOURNAL_SEARCH,
                        arguments = listOf(
                            navArgument("category") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("dateIso") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                        ),
                    ) {
                        JournalSearchRoute(
                            onBack = { navController.popBackStack() },
                            onEditEntry = { entryId ->
                                navController.navigate(ReverieRoutes.journalEditorRoute(entryId = entryId))
                            },
                        )
                    }
                    composable(ReverieRoutes.JOURNAL_CALENDAR) {
                        JournalCalendarRoute(
                            onBack = { navController.popBackStack() },
                            onEditEntry = { entryId ->
                                navController.navigate(ReverieRoutes.journalEditorRoute(entryId = entryId))
                            },
                            onNewEntryForDate = { dateIso ->
                                navController.navigate(ReverieRoutes.journalEditorRoute(dateIso = dateIso))
                            },
                        )
                    }
                    composable(ReverieRoutes.JOURNAL_INSIGHTS) {
                        JournalInsightsRoute(
                            onBack = { navController.popBackStack() },
                            onWriteEntry = {
                                navController.navigate(ReverieRoutes.journalEditorRoute())
                            },
                        )
                    }

                    // Milestone 5 Time Capsule full-screen destinations (bottom bar hidden)
                    composable(
                        route = ReverieRoutes.TIME_CAPSULE_EDITOR,
                        arguments = listOf(
                            navArgument("capsuleId") {
                                type = NavType.LongType
                                defaultValue = -1L
                            },
                        ),
                    ) {
                        CapsuleEditorRoute(
                            onBack = { navController.popBackStack() },
                            onSealed = { capsuleId ->
                                navController.navigate(
                                    ReverieRoutes.timeCapsuleDetailRoute(capsuleId, justSealed = true),
                                ) {
                                    popUpTo(ReverieRoutes.TIME_CAPSULE) { inclusive = false }
                                }
                            },
                            onRedirectLocked = { capsuleId ->
                                navController.navigate(
                                    ReverieRoutes.timeCapsuleDetailRoute(capsuleId, justSealed = false),
                                ) {
                                    popUpTo(ReverieRoutes.TIME_CAPSULE) { inclusive = false }
                                }
                            },
                        )
                    }
                    composable(
                        route = ReverieRoutes.TIME_CAPSULE_DETAIL,
                        arguments = listOf(
                            navArgument("capsuleId") { type = NavType.LongType },
                            navArgument("justSealed") {
                                type = NavType.BoolType
                                defaultValue = false
                            },
                        ),
                    ) {
                        CapsuleDetailRoute(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}

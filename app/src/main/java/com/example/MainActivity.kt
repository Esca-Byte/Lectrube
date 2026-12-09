package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.extractor.YouTubeDeepLinkTarget
import com.example.data.extractor.YouTubeExtractorService
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.domain.StudyReminderScheduler
import com.example.playback.PlaybackSessionManager
import com.example.ui.components.FluxFloatingBottomBar
import com.example.ui.components.FluxNavTab
import com.example.ui.components.FluxTopAppBar
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.ChannelDetailScreen
import com.example.ui.screens.ChannelsScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TimetableScreen
import com.example.ui.theme.FocusDeckTheme
import com.example.viewmodel.ChannelDetailViewModel
import com.example.viewmodel.ChannelsViewModel
import com.example.viewmodel.FeedViewModel
import com.example.viewmodel.NotesViewModel
import com.example.viewmodel.OnboardingViewModel
import com.example.viewmodel.PlayerViewModel
import com.example.viewmodel.ProgressViewModel
import com.example.viewmodel.SearchViewModel
import com.example.viewmodel.SettingsViewModel
import com.example.viewmodel.TimetableViewModel
import kotlinx.serialization.Serializable

@Serializable data object MainTabsRoute
@Serializable data class OnboardingRoute(val isReconfigure: Boolean = true)
@Serializable data object SearchRoute
@Serializable data object SettingsRoute
@Serializable data class ChannelDetailRoute(
    val channelUrl: String,
    val name: String,
    val avatarUrl: String = "",
    val topicTag: String = "General"
)
@Serializable data class PlayerRoute(val videoId: String, val seekSeconds: Long = 0L)

private enum class TopTab {
    HOME,
    CHANNELS,
    PLAN,
    NOTES,
    LIBRARY
}

class MainActivity : ComponentActivity() {
    private var isInPipMode by mutableStateOf(false)
    private var pendingDeepLink by mutableStateOf<YouTubeDeepLinkTarget?>(null)

    private fun parseIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val nudgeVideoId = intent.getStringExtra(StudyReminderScheduler.EXTRA_NUDGE_VIDEO_ID)
        if (!nudgeVideoId.isNullOrBlank()) {
            val nudgeSeek = intent.getLongExtra(StudyReminderScheduler.EXTRA_NUDGE_SEEK_SECONDS, 0L)
            pendingDeepLink = YouTubeDeepLinkTarget.Video(nudgeVideoId, nudgeSeek)
            return
        }
        val raw = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }
        YouTubeExtractorService.parseYouTubeDeepLink(raw)?.let {
            pendingDeepLink = it
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun enterPipNow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        parseIncomingIntent(intent)
        val appContainer = (application as FocusDeckApplication).container

        setContent {
            val prefs by appContainer.preferencesStore.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = null)

            FocusDeckTheme(themeMode = prefs?.themeMode ?: ThemeMode.SYSTEM) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val loadedPrefs = prefs
                    when {
                        loadedPrefs == null -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp)
                            }
                        }
                        !loadedPrefs.onboardingCompleted -> {
                            val onboardingVm: OnboardingViewModel = viewModel(
                                key = "initial_onboarding",
                                factory = OnboardingViewModel.Factory(
                                    studyRepository = appContainer.studyRepository,
                                    youTubeRepository = appContainer.youTubeRepository,
                                    isReconfigure = false
                                )
                            )
                            OnboardingScreen(
                                viewModel = onboardingVm,
                                onCompleted = {},
                                onBack = null
                            )
                        }
                        else -> {
                            FocusDeckRoot(
                                appContainer = appContainer,
                                userPrefs = loadedPrefs,
                                isInPipMode = isInPipMode,
                                onEnterPip = { enterPipNow() },
                                pendingDeepLink = pendingDeepLink,
                                onDeepLinkConsumed = { pendingDeepLink = null }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusDeckRoot(
    appContainer: AppContainer,
    userPrefs: UserPreferences,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit,
    pendingDeepLink: YouTubeDeepLinkTarget?,
    onDeepLinkConsumed: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Hoist all 5 primary tab ViewModels once at root so switching tabs is instantaneous with zero re-creation
    val feedVm: FeedViewModel = viewModel(
        factory = FeedViewModel.Factory(
            youTubeRepository = appContainer.youTubeRepository,
            studyRepository = appContainer.studyRepository
        )
    )
    val channelsVm: ChannelsViewModel = viewModel(
        factory = ChannelsViewModel.Factory(
            youTubeRepository = appContainer.youTubeRepository
        )
    )
    val timetableVm: TimetableViewModel = viewModel(
        factory = TimetableViewModel.Factory(appContainer.studyRepository)
    )
    val notesVm: NotesViewModel = viewModel(
        factory = NotesViewModel.Factory(appContainer.studyRepository)
    )
    val progressVm: ProgressViewModel = viewModel(
        factory = ProgressViewModel.Factory(
            studyRepository = appContainer.studyRepository,
            youTubeRepository = appContainer.youTubeRepository
        )
    )

    var selectedTab by rememberSaveable { mutableStateOf(TopTab.HOME) }
    var visitedTabs by remember { mutableStateOf(setOf(TopTab.HOME)) }

    fun selectTopTab(tab: TopTab) {
        if (tab !in visitedTabs) {
            visitedTabs = visitedTabs + tab
        }
        selectedTab = tab
    }

    LaunchedEffect(pendingDeepLink) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        when (target) {
            is YouTubeDeepLinkTarget.Video ->
                navController.navigate(PlayerRoute(target.videoId, target.seekSeconds))
            is YouTubeDeepLinkTarget.Channel ->
                navController.navigate(ChannelDetailRoute(target.channelUrl, target.nameHint))
            is YouTubeDeepLinkTarget.Playlist ->
                navController.navigate(SearchRoute)
        }
        onDeepLinkConsumed()
    }

    val tabs = listOf(
        FluxNavTab(
            route = TopTab.HOME,
            label = stringResource(R.string.nav_feed),
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home,
            testTag = "nav_tab_feed"
        ),
        FluxNavTab(
            route = TopTab.CHANNELS,
            label = stringResource(R.string.nav_channels),
            selectedIcon = Icons.Filled.Subscriptions,
            unselectedIcon = Icons.Outlined.Subscriptions,
            testTag = "nav_tab_channels"
        ),
        FluxNavTab(
            route = TopTab.PLAN,
            label = stringResource(R.string.nav_timetable),
            selectedIcon = Icons.Filled.CalendarMonth,
            unselectedIcon = Icons.Outlined.CalendarMonth,
            testTag = "nav_tab_timetable"
        ),
        FluxNavTab(
            route = TopTab.NOTES,
            label = stringResource(R.string.nav_notes),
            selectedIcon = Icons.Filled.EditNote,
            unselectedIcon = Icons.Outlined.EditNote,
            testTag = "nav_tab_notes"
        ),
        FluxNavTab(
            route = TopTab.LIBRARY,
            label = stringResource(R.string.nav_progress),
            selectedIcon = Icons.Filled.VideoLibrary,
            unselectedIcon = Icons.Outlined.VideoLibrary,
            testTag = "nav_tab_progress"
        )
    )

    val isMainTabsRoute = currentDestination == null || currentDestination.hasRoute<MainTabsRoute>()
    val showChrome = !isInPipMode && isMainTabsRoute
    val isPlayerScreen = currentDestination?.hasRoute<PlayerRoute>() == true
    val isOnboardingScreen = currentDestination?.hasRoute<OnboardingRoute>() == true

    // Pressing system Back on Channels/Plan/Notes/Library returns to Home smoothly
    BackHandler(enabled = isMainTabsRoute && selectedTab != TopTab.HOME) {
        selectedTab = TopTab.HOME
    }

    val topBarTitle = when (selectedTab) {
        TopTab.HOME -> "Lectrube"
        TopTab.CHANNELS -> "Channels"
        TopTab.PLAN -> "Study Plan"
        TopTab.NOTES -> "Notes"
        TopTab.LIBRARY -> "Library & Progress"
    }

    val topBarSubtitle = if (selectedTab == TopTab.HOME) {
        val topics = userPrefs.selectedTracks.take(2).joinToString(" · ")
        if (topics.isNotBlank()) "$topics · Zero Shorts" else "Account-Free Study Feed"
    } else null

    val profileInitial = userPrefs.selectedTracks.firstOrNull()?.firstOrNull()?.toString() ?: "F"

    fun openChannelDetail(channelUrl: String, name: String, avatarUrl: String, topicTag: String) {
        navController.navigate(
            ChannelDetailRoute(
                channelUrl = channelUrl,
                name = name,
                avatarUrl = avatarUrl,
                topicTag = topicTag
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showChrome && useNavRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    tabs.forEach { tab ->
                        val selected = selectedTab == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { selectTopTab(tab.route) },
                            modifier = Modifier.testTag(tab.testTag),
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (showChrome) {
                        FluxTopAppBar(
                            title = topBarTitle,
                            subtitle = topBarSubtitle,
                            profileInitial = profileInitial,
                            onOpenSearch = { navController.navigate(SearchRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) }
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = MainTabsRoute,
                            enterTransition = { fadeIn(animationSpec = tween(140)) },
                            exitTransition = { fadeOut(animationSpec = tween(110)) },
                            popEnterTransition = { fadeIn(animationSpec = tween(130)) },
                            popExitTransition = { fadeOut(animationSpec = tween(120)) }
                        ) {
                            composable<MainTabsRoute> {
                                KeepAliveTabsHost(
                                    selectedTab = selectedTab,
                                    visitedTabs = visitedTabs,
                                    feedVm = feedVm,
                                    channelsVm = channelsVm,
                                    timetableVm = timetableVm,
                                    notesVm = notesVm,
                                    progressVm = progressVm,
                                    onOpenVideo = { videoId, seekSeconds ->
                                        navController.navigate(
                                            PlayerRoute(videoId = videoId, seekSeconds = seekSeconds)
                                        )
                                    },
                                    onOpenSearch = { navController.navigate(SearchRoute) },
                                    onOpenChannel = { channelUrl, name, avatarUrl, topicTag ->
                                        openChannelDetail(channelUrl, name, avatarUrl, topicTag)
                                    }
                                )
                            }

                            composable<OnboardingRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<OnboardingRoute>()
                                val onboardingVm: OnboardingViewModel = viewModel(
                                    factory = OnboardingViewModel.Factory(
                                        studyRepository = appContainer.studyRepository,
                                        youTubeRepository = appContainer.youTubeRepository,
                                        isReconfigure = route.isReconfigure
                                    )
                                )
                                OnboardingScreen(
                                    viewModel = onboardingVm,
                                    onCompleted = { navController.popBackStack() },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<SearchRoute> {
                                val searchVm: SearchViewModel = viewModel(
                                    factory = SearchViewModel.Factory(
                                        youTubeRepository = appContainer.youTubeRepository,
                                        studyRepository = appContainer.studyRepository
                                    )
                                )
                                SearchScreen(
                                    viewModel = searchVm,
                                    onBack = { navController.popBackStack() },
                                    onOpenVideo = { videoId ->
                                        navController.navigate(
                                            PlayerRoute(videoId = videoId, seekSeconds = 0L)
                                        )
                                    },
                                    onOpenChannel = { channelUrl, name, avatarUrl, topicTag ->
                                        openChannelDetail(channelUrl, name, avatarUrl, topicTag)
                                    }
                                )
                            }

                            composable<SettingsRoute> {
                                val settingsVm: SettingsViewModel = viewModel(
                                    factory = SettingsViewModel.Factory(
                                        studyRepository = appContainer.studyRepository,
                                        youTubeRepository = appContainer.youTubeRepository,
                                        backupManager = appContainer.backupManager
                                    )
                                )
                                SettingsScreen(
                                    viewModel = settingsVm,
                                    onBack = { navController.popBackStack() },
                                    onCustomizeProfile = {
                                        navController.navigate(OnboardingRoute(isReconfigure = true))
                                    }
                                )
                            }

                            composable<ChannelDetailRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<ChannelDetailRoute>()
                                val channelVm: ChannelDetailViewModel = viewModel(
                                    factory = ChannelDetailViewModel.Factory(
                                        channelUrl = route.channelUrl,
                                        initialName = route.name,
                                        initialAvatarUrl = route.avatarUrl,
                                        initialTopicTag = route.topicTag,
                                        youTubeRepository = appContainer.youTubeRepository
                                    )
                                )
                                ChannelDetailScreen(
                                    viewModel = channelVm,
                                    onBack = { navController.popBackStack() },
                                    onOpenVideo = { videoId, seekSeconds ->
                                        navController.navigate(
                                            PlayerRoute(videoId = videoId, seekSeconds = seekSeconds)
                                        )
                                    }
                                )
                            }

                            composable<PlayerRoute>(
                                enterTransition = {
                                    slideInVertically(animationSpec = tween(210)) { it / 4 } +
                                        fadeIn(animationSpec = tween(160))
                                },
                                exitTransition = {
                                    fadeOut(animationSpec = tween(120))
                                },
                                popEnterTransition = {
                                    fadeIn(animationSpec = tween(150))
                                },
                                popExitTransition = {
                                    slideOutVertically(animationSpec = tween(190)) { it / 4 } +
                                        fadeOut(animationSpec = tween(140))
                                }
                            ) { backStackEntry ->
                                val route = backStackEntry.toRoute<PlayerRoute>()
                                val playerVm: PlayerViewModel = viewModel(
                                    factory = PlayerViewModel.Factory(
                                        videoId = route.videoId,
                                        initialSeekSeconds = route.seekSeconds,
                                        youTubeRepository = appContainer.youTubeRepository,
                                        studyRepository = appContainer.studyRepository,
                                        playbackSessionManager = appContainer.playbackSessionManager
                                    )
                                )
                                PlayerScreen(
                                    viewModel = playerVm,
                                    isInPipMode = isInPipMode,
                                    onEnterPip = onEnterPip,
                                    onBack = { navController.popBackStack() },
                                    onOpenChannel = { channelUrl, name, avatarUrl, topicTag ->
                                        openChannelDetail(channelUrl, name, avatarUrl, topicTag)
                                    },
                                    onOpenNextVideo = { nextVideoId, seekSeconds ->
                                        navController.navigate(
                                            PlayerRoute(videoId = nextVideoId, seekSeconds = seekSeconds)
                                        ) {
                                            popUpTo<PlayerRoute> { inclusive = true }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Floating Bottom Dock: Isolated Mini-Player + Zero-Lag Floating Pill Nav Bar
                if (!isInPipMode) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        if (!isPlayerScreen && !isOnboardingScreen) {
                            IsolatedMiniPlayerHost(
                                playbackSessionManager = appContainer.playbackSessionManager,
                                onExpand = { videoId ->
                                    navController.navigate(PlayerRoute(videoId = videoId, seekSeconds = 0L))
                                },
                                modifier = if (!showChrome || useNavRail) {
                                    Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                } else {
                                    Modifier
                                }
                            )
                        }

                        if (showChrome && !useNavRail) {
                            FluxFloatingBottomBar(
                                tabs = tabs,
                                isSelected = { tab -> selectedTab == tab.route },
                                onSelect = { tab -> selectTopTab(tab.route) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Keeps visited tab screens warm in memory (preserving scroll positions & LazyColumn layouts)
 * and only places/draws the active tab—delivering instant zero-lag nav bar switching.
 */
@Composable
private fun KeepAliveTabsHost(
    selectedTab: TopTab,
    visitedTabs: Set<TopTab>,
    feedVm: FeedViewModel,
    channelsVm: ChannelsViewModel,
    timetableVm: TimetableViewModel,
    notesVm: NotesViewModel,
    progressVm: ProgressViewModel,
    onOpenVideo: (videoId: String, seekSeconds: Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenChannel: (channelUrl: String, name: String, avatarUrl: String, topicTag: String) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        TopTab.entries.forEach { tab ->
            if (tab in visitedTabs) {
                val isActive = tab == selectedTab
                Layout(
                    content = {
                        when (tab) {
                            TopTab.HOME -> FeedScreen(
                                viewModel = feedVm,
                                onOpenVideo = onOpenVideo,
                                onOpenSearch = onOpenSearch,
                                onOpenChannel = onOpenChannel
                            )
                            TopTab.CHANNELS -> ChannelsScreen(
                                viewModel = channelsVm,
                                onOpenVideo = onOpenVideo,
                                onOpenChannel = onOpenChannel,
                                onOpenSearch = onOpenSearch
                            )
                            TopTab.PLAN -> TimetableScreen(
                                timetableViewModel = timetableVm
                            )
                            TopTab.NOTES -> NotesScreen(
                                viewModel = notesVm,
                                onJumpToVideoTimestamp = onOpenVideo
                            )
                            TopTab.LIBRARY -> ProgressScreen(
                                viewModel = progressVm,
                                onOpenVideo = onOpenVideo
                            )
                        }
                    }
                ) { measurables, constraints ->
                    if (!isActive) {
                        // Skip placing & hit-testing inactive tabs while keeping their composition & scroll state warm
                        layout(constraints.maxWidth, constraints.maxHeight) {}
                    } else {
                        val placeables = measurables.map { it.measure(constraints) }
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeables.forEach { it.placeRelative(0, 0) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IsolatedMiniPlayerHost(
    playbackSessionManager: PlaybackSessionManager,
    onExpand: (videoId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSession by playbackSessionManager.sessionState.collectAsStateWithLifecycle()
    MiniPlayerBar(
        session = activeSession,
        progressFlow = playbackSessionManager.progressState,
        visible = activeSession.hasActiveVideo,
        onExpand = {
            if (activeSession.videoId.isNotBlank()) {
                onExpand(activeSession.videoId)
            }
        },
        onTogglePlayPause = { playbackSessionManager.togglePlayPause() },
        onClose = { playbackSessionManager.closeSession() },
        modifier = modifier
    )
}

package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PlaybackBackend
import com.example.data.local.ThemeMode
import com.example.data.local.VideoFitMode
import com.example.ui.components.StudioPill
import com.example.ui.components.StudioSectionLabel
import com.example.ui.components.WrapChipRow
import com.example.ui.components.YouTubeSignInDialog
import com.example.viewmodel.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onCustomizeProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showYouTubeSignInDialog by remember { mutableStateOf(false) }
    var proxySectionExpanded by rememberSaveable { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.buildBackupJson()
                if (json == null) {
                    viewModel.reportBackupResult("Backup export unavailable.")
                    return@launch
                }
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                viewModel.reportBackupResult(
                    if (ok) "Workspace backup saved successfully." else "Could not write backup file."
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    viewModel.reportBackupResult("Selected file is empty or unreadable.")
                } else {
                    viewModel.importBackup(raw)
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets.statusBars,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Lectrube · Account-Free Study Engine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // 1. Study Profile Card
            item {
                SettingsSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .testTag("customize_study_profile_button")
                            .clickable(onClick = onCustomizeProfile)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Study Profile & Tracks",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${state.preferences.skillLevel} · ${state.preferences.learningGoal} · ${state.preferences.preferredLanguage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Customize Study Profile",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. Appearance (Light, Dark, OLED Black)
            item {
                SettingsSectionCard {
                    StudioSectionLabel("Appearance")
                    Text(
                        text = "Switch seamlessly between crisp Light, Dark, and True OLED Black",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                        ThemeMode.entries.forEach { mode ->
                            StudioPill(
                                label = mode.label,
                                selected = state.preferences.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                modifier = Modifier.testTag("theme_mode_${mode.name}")
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingsToggleRow(
                            title = "Material You Dynamic Color",
                            subtitle = "Adapt app accents from your device wallpaper (Android 12+)",
                            checked = state.preferences.dynamicColor,
                            onCheckedChange = { viewModel.setDynamicColor(it) },
                            testTag = "settings_dynamic_color_switch"
                        )
                    }
                }
            }

            // 3. Minimized Advanced Streaming Engine & Proxy Backends (Collapsed by default)
            item {
                val onlineCount = remember(state.proxyHealth) {
                    state.proxyHealth.values.count { it.isHealthy }
                }
                SettingsSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .testTag("settings_proxy_accordion_header")
                            .clickable { proxySectionExpanded = !proxySectionExpanded }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Advanced · Streaming Engine",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = buildString {
                                    append(state.preferences.preferredBackend.label)
                                    if (onlineCount > 0) append(" · $onlineCount online")
                                    if (state.isBenchmarking) append(" · Checking...")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (proxySectionExpanded) {
                                Icons.Filled.KeyboardArrowUp
                            } else {
                                Icons.Filled.KeyboardArrowDown
                            },
                            contentDescription = if (proxySectionExpanded) "Collapse streaming engine settings" else "Expand streaming engine settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = proxySectionExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Playback Backend",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                                    PlaybackBackend.entries.forEach { backend ->
                                        StudioPill(
                                            label = backend.label,
                                            selected = state.preferences.preferredBackend == backend,
                                            onClick = { viewModel.setPlaybackBackend(backend) },
                                            modifier = Modifier.testTag("settings_backend_${backend.name}")
                                        )
                                    }
                                }
                            }

                            SettingsToggleRow(
                                title = "Auto-Check Fastest Server on Startup",
                                subtitle = "Pings public Piped & Invidious servers on launch and picks the quickest route",
                                checked = state.preferences.autoCheckInstancesOnStartup,
                                onCheckedChange = { viewModel.setAutoCheckInstancesOnStartup(it) },
                                testTag = "settings_autocheck_switch"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.benchmarkStatusMessage ?: "Public Proxy Servers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .testTag("settings_run_speed_check")
                                        .clickable(enabled = !state.isBenchmarking) {
                                            viewModel.runProxyBenchmark()
                                        },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (state.isBenchmarking) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Bolt,
                                                contentDescription = "Run speed check",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Text(
                                            text = if (state.isBenchmarking) "Checking..." else "Speed Check",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Piped Instance",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                                    state.pipedInstances.take(6).forEach { url ->
                                        val health = state.proxyHealth[url]
                                        val host = remember(url) {
                                            Uri.parse(url).host?.removePrefix("api.") ?: url
                                        }
                                        val label = when {
                                            health == null -> host
                                            health.isHealthy -> "$host · ${health.latencyMs}ms"
                                            else -> "$host · slow"
                                        }
                                        StudioPill(
                                            label = label,
                                            selected = state.preferences.pipedInstanceUrl == url,
                                            onClick = { viewModel.setPipedInstanceUrl(url) }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Invidious Instance",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                                    state.invidiousInstances.take(6).forEach { url ->
                                        val health = state.proxyHealth[url]
                                        val host = remember(url) {
                                            Uri.parse(url).host ?: url
                                        }
                                        val label = when {
                                            health == null -> host
                                            health.isHealthy -> "$host · ${health.latencyMs}ms"
                                            else -> "$host · slow"
                                        }
                                        StudioPill(
                                            label = label,
                                            selected = state.preferences.invidiousInstanceUrl == url,
                                            onClick = { viewModel.setInvidiousInstanceUrl(url) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Playback & Player Settings
            item {
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        StudioSectionLabel("Playback & Player")
                        Text(
                            text = "Speed, video quality, and closed captions adjust directly on the video player",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Default Video Fit Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                            VideoFitMode.entries.forEach { mode ->
                                StudioPill(
                                    label = mode.label,
                                    selected = state.preferences.videoFitMode == mode,
                                    onClick = { viewModel.setVideoFitMode(mode) },
                                    modifier = Modifier.testTag("settings_fit_${mode.name}")
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Double-Tap Skip Interval",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                            listOf(5, 10, 15, 30).forEach { seconds ->
                                StudioPill(
                                    label = "${seconds}s",
                                    selected = state.preferences.doubleTapSkipSeconds == seconds,
                                    onClick = { viewModel.setDoubleTapSkipSeconds(seconds) },
                                    modifier = Modifier.testTag("settings_skip_${seconds}")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    SettingsToggleRow(
                        title = "SponsorBlock Auto-Skip",
                        subtitle = "Skip sponsors, intros, outros & self-promos automatically",
                        checked = state.preferences.sponsorBlockEnabled,
                        onCheckedChange = { viewModel.setSponsorBlockEnabled(it) },
                        testTag = "settings_sponsorblock_switch"
                    )

                    SettingsToggleRow(
                        title = "Skip Silence in Lectures",
                        subtitle = "Fast-forward through dead air and silent pauses automatically",
                        checked = state.preferences.skipSilenceEnabled,
                        onCheckedChange = { viewModel.setSkipSilence(it) },
                        testTag = "settings_skip_silence_switch"
                    )

                    SettingsToggleRow(
                        title = "Volume Boost (+8 dB)",
                        subtitle = "Amplify low-volume lecture audio using LoudnessEnhancer",
                        checked = state.preferences.volumeBoostEnabled,
                        onCheckedChange = { viewModel.setVolumeBoost(it) },
                        testTag = "settings_volume_boost_switch"
                    )

                    SettingsToggleRow(
                        title = "Show Comments Tab in Player",
                        subtitle = "Load viewer Q&A and errata tab inside the player (disable for strict focus)",
                        checked = state.preferences.showCommentsInPlayer,
                        onCheckedChange = { viewModel.setShowComments(it) },
                        testTag = "settings_show_comments_switch"
                    )

                    SettingsToggleRow(
                        title = "Save Search History",
                        subtitle = "Keep recent lecture search queries locally on device",
                        checked = state.preferences.saveSearchHistory,
                        onCheckedChange = { viewModel.setSaveSearchHistory(it) },
                        testTag = "settings_save_search_history_switch"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    SettingsToggleRow(
                        title = "Daily \"Continue Watching\" Smart Nudge",
                        subtitle = "Reminds you once a day to resume your unfinished lecture at your exact timestamp",
                        checked = state.preferences.dailyContinueWatchingNudgeEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setDailyContinueWatchingNudge(enabled, state.preferences.dailyNudgeHour)
                        },
                        testTag = "settings_daily_nudge_switch"
                    )

                    if (state.preferences.dailyContinueWatchingNudgeEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Nudge Time",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StudioPill(
                                    label = "Send Test Nudge",
                                    selected = false,
                                    onClick = { viewModel.sendContinueWatchingNudgePreview() },
                                    modifier = Modifier.testTag("settings_test_nudge_button")
                                )
                            }
                            WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                                listOf(9 to "9 AM", 18 to "6 PM", 20 to "8 PM", 21 to "9 PM").forEach { (hour, label) ->
                                    StudioPill(
                                        label = label,
                                        selected = state.preferences.dailyNudgeHour == hour,
                                        onClick = {
                                            viewModel.setDailyContinueWatchingNudge(true, hour)
                                        },
                                        modifier = Modifier.testTag("settings_nudge_hour_$hour")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4b. Backup & Data Portability (NewPipe / FluxTube JSON Compatible)
            item {
                SettingsSectionCard {
                    StudioSectionLabel("Backup & Data Portability")
                    Text(
                        text = "Export your channels, playlists, watch history, notes, and timetable—or import a NewPipe / FluxTube subscriptions JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!state.backupMessage.isNullOrBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = state.backupMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                    WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                        StudioPill(
                            label = "Export Workspace JSON",
                            selected = false,
                            leadingIcon = Icons.Filled.Download,
                            onClick = { exportBackupLauncher.launch("lectrube-backup.json") },
                            modifier = Modifier.testTag("settings_export_backup")
                        )
                        StudioPill(
                            label = "Import JSON / NewPipe",
                            selected = false,
                            leadingIcon = Icons.Filled.UploadFile,
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            modifier = Modifier.testTag("settings_import_backup")
                        )
                        if (state.preferences.searchHistory.isNotEmpty()) {
                            StudioPill(
                                label = "Clear Search History",
                                selected = false,
                                leadingIcon = Icons.Filled.DeleteOutline,
                                onClick = { viewModel.clearSearchHistory() },
                                modifier = Modifier.testTag("settings_clear_search_history")
                            )
                        }
                    }
                }
            }

            // 5. Optional Account Section
            item {
                SettingsSectionCard {
                    StudioSectionLabel("Account (Optional)")
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_optional_google_signin")
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { showYouTubeSignInDialog = true },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Login,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Google / YouTube Session",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Optional · Lectures stream without sign-in. Sign in only if your network asks to verify.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 6. Developer Section
            item {
                SettingsSectionCard {
                    StudioSectionLabel("Developer")
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_developer_github")
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                val githubUri = Uri.parse("https://github.com/Esca-Byte")
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, githubUri))
                                }
                            },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Code,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Esca-Byte",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "github.com/Esca-Byte · Open GitHub Profile",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open Esca-Byte GitHub",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showYouTubeSignInDialog) {
        YouTubeSignInDialog(
            onDismiss = { showYouTubeSignInDialog = false },
            onSignedInAndReload = { showYouTubeSignInDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

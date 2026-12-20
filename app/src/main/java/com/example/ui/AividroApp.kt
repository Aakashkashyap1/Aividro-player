package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.MediaItemEntity
import com.example.data.SupportedLanguages
import com.example.ui.components.AddStreamDialog
import com.example.ui.screens.AiHubScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MultiViewScreen
import com.example.ui.screens.StreamsScreen
import com.example.ui.screens.VideoPlayerScreen

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_MULTI = "multi"
private const val ROUTE_STREAMS = "streams"
private const val ROUTE_AI_HUB = "ai_hub"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val APP_TABS = listOf(
    NavTab(ROUTE_LIBRARY, R.string.nav_library, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
    NavTab(ROUTE_MULTI, R.string.nav_multi, Icons.Filled.GridView, Icons.Outlined.GridView),
    NavTab(ROUTE_STREAMS, R.string.nav_streams, Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    NavTab(ROUTE_AI_HUB, R.string.nav_ai_hub, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
)

@Composable
fun AividroApp(viewModel: AividroViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LIBRARY

    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val filteredMedia by viewModel.filteredMedia.collectAsStateWithLifecycle()
    val liveStreams by viewModel.liveStreams.collectAsStateWithLifecycle()
    val translationHistory by viewModel.translationHistory.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val activeMedia by viewModel.activeMedia.collectAsStateWithLifecycle()
    val multiViewSlots by viewModel.multiViewSlots.collectAsStateWithLifecycle()
    val multiViewLayout by viewModel.multiViewLayout.collectAsStateWithLifecycle()
    val pinnedSubtitle by viewModel.pinnedOverlaySubtitle.collectAsStateWithLifecycle()
    val pinnedLang by viewModel.pinnedOverlayLanguage.collectAsStateWithLifecycle()
    val subtitleCues by viewModel.subtitleCues.collectAsStateWithLifecycle()
    val dialogueState by viewModel.dialogueState.collectAsStateWithLifecycle()
    val frameState by viewModel.frameState.collectAsStateWithLifecycle()
    val subtitleState by viewModel.subtitleState.collectAsStateWithLifecycle()
    val askAiState by viewModel.askAiState.collectAsStateWithLifecycle()

    var showAddStreamDialog by remember { mutableStateOf(false) }
    var editingStream by remember { mutableStateOf<MediaItemEntity?>(null) }

    // Zero-permission SAF document picker supporting MP4, MKV, AVI, VOB, MPG, TS, FLV, WebM, etc.
    val localVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.openLocalUri(context, uri, autoOpenPlayer = true)
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(ROUTE_LIBRARY) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val defaultLang = SupportedLanguages.byCode(preferences.defaultTargetLanguageCode)

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            APP_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            APP_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_LIBRARY,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(ROUTE_LIBRARY) {
                            LibraryScreen(
                                items = filteredMedia,
                                selectedFilter = selectedFilter,
                                defaultTargetLangName = defaultLang.name,
                                onFilterSelected = viewModel::setFilter,
                                onOpenLocalFile = { localVideoPicker.launch(arrayOf("video/*", "*/*")) },
                                onAddStreamClick = {
                                    editingStream = null
                                    showAddStreamDialog = true
                                },
                                onOpenMultiView = { navigateToTab(ROUTE_MULTI) },
                                onPlayMedia = viewModel::openPlayer,
                                onDeleteMedia = viewModel::deleteMedia
                            )
                        }
                        composable(ROUTE_MULTI) {
                            MultiViewScreen(
                                allMedia = allMedia,
                                slots = multiViewSlots,
                                layoutCount = multiViewLayout,
                                preferRtspTcp = preferences.preferRtspTcp,
                                onLayoutChange = viewModel::setMultiViewLayout,
                                onAssignSlot = viewModel::assignMultiViewSlot,
                                onToggleMute = viewModel::toggleSlotMute,
                                onOpenFullscreen = viewModel::openPlayer
                            )
                        }
                        composable(ROUTE_STREAMS) {
                            StreamsScreen(
                                streams = liveStreams,
                                onAddClick = {
                                    editingStream = null
                                    showAddStreamDialog = true
                                },
                                onEditStream = { stream ->
                                    editingStream = stream
                                    showAddStreamDialog = true
                                },
                                onDeleteStream = viewModel::deleteMedia,
                                onToggleTcp = viewModel::toggleMediaTcp,
                                onPlayStream = viewModel::openPlayer
                            )
                        }
                        composable(ROUTE_AI_HUB) {
                            AiHubScreen(
                                history = translationHistory,
                                preferences = preferences,
                                onSelectTargetLanguage = viewModel::setTargetLanguage,
                                onSubtitleFontSizeChange = viewModel::setSubtitleFontSize,
                                onSubtitleOpacityChange = viewModel::setSubtitleBgOpacity,
                                onPreferTcpChange = viewModel::setPreferRtspTcp,
                                onAutoShowSubsChange = viewModel::setAutoShowTranslatedSubs,
                                onDeleteHistoryEntry = viewModel::deleteTranslation,
                                onClearAllHistory = viewModel::clearAllTranslations
                            )
                        }
                    }
                }
            }
        }

        // Full-screen Video Player overlay
        activeMedia?.let { media ->
            VideoPlayerScreen(
                media = media,
                preferences = preferences,
                pinnedSubtitle = pinnedSubtitle,
                pinnedSubtitleLanguage = pinnedLang,
                subtitleCues = subtitleCues,
                dialogueState = dialogueState,
                frameState = frameState,
                subtitleState = subtitleState,
                askAiState = askAiState,
                onBack = viewModel::closePlayer,
                onSaveProgress = viewModel::savePlaybackProgress,
                onToggleRtspTcp = viewModel::toggleActiveStreamTcp,
                onSelectTargetLanguage = viewModel::setTargetLanguage,
                onTranslateDialogue = { text ->
                    viewModel.translateDialogue(text, preferences.defaultTargetLanguageCode)
                },
                onTranslateFrame = { bitmap ->
                    viewModel.translateFrame(bitmap, preferences.defaultTargetLanguageCode)
                },
                onPickSubtitleFile = { uri ->
                    viewModel.loadAndTranslateSubtitleFile(context, uri, preferences.defaultTargetLanguageCode)
                },
                onAskAboutVideo = { q, bitmap ->
                    viewModel.askAboutVideo(q, preferences.defaultTargetLanguageCode, bitmap)
                },
                onPinSubtitle = viewModel::pinSubtitleOverlay,
                onClearPinnedSubtitle = viewModel::clearPinnedSubtitle
            )
        }
    }

    if (showAddStreamDialog) {
        AddStreamDialog(
            existing = editingStream,
            onDismiss = {
                showAddStreamDialog = false
                editingStream = null
            },
            onSave = { title, url, format, isLive, forceTcp, user, pass, notes ->
                viewModel.addOrUpdateStream(
                    existing = editingStream,
                    title = title,
                    url = url,
                    format = format,
                    isLive = isLive,
                    forceTcp = forceTcp,
                    username = user,
                    password = pass,
                    notes = notes
                )
                showAddStreamDialog = false
                editingStream = null
            }
        )
    }
}

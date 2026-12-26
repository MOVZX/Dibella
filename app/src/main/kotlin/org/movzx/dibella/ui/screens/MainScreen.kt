package org.movzx.dibella.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.ImageLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.movzx.dibella.MainActivity
import org.movzx.dibella.R
import org.movzx.dibella.AppSheetType
import org.movzx.dibella.model.CivitaiImage
import org.movzx.dibella.model.GenerationInfo
import org.movzx.dibella.ui.components.*
import org.movzx.dibella.viewmodel.*

@Composable
fun UiMessageEffect(uiMessage: kotlinx.coroutines.flow.Flow<Int>) {
    val context = LocalContext.current

    LaunchedEffect(uiMessage) {
        uiMessage.collect { resId ->
            android.widget.Toast.makeText(context, resId, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InteractiveTopBar(
    isSelectionMode: Boolean,
    isShowingDuplicates: Boolean,
    selectedIdsSize: Int,
    duplicateGroupsSize: Int,
    gridColumns: Int,
    selectionActionIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onShowBatchConfirmDialog: () -> Unit,
    onClearDuplicatesMode: () -> Unit,
    onRemoveDuplicates: () -> Unit,
    onOpenDisplaySheet: () -> Unit,
    onUpdateGridColumns: (Int) -> Unit,
    onShowFilters: (() -> Unit)?,
    onShowSettings: () -> Unit,
) {
    if (isSelectionMode) {
        SelectionTopBar(
            selectedCount = selectedIdsSize,
            onClose = onClearSelection,
            onSelectAll = onSelectAll,
            onAction = onShowBatchConfirmDialog,
            actionIcon = selectionActionIcon,
        )
    } else if (isShowingDuplicates) {
        SelectionTopBar(
            selectedCount = duplicateGroupsSize,
            onClose = onClearDuplicatesMode,
            onSelectAll = {},
            onAction = onRemoveDuplicates,
            actionIcon = Icons.Default.DeleteSweep,
            title = stringResource(R.string.found_duplicates),
        )
    } else {
        MainTopBar(
            gridColumns = gridColumns,
            onShowDisplayOptions = onOpenDisplaySheet,
            onUpdateGridColumns = onUpdateGridColumns,
            onShowFilters = onShowFilters,
            onShowSettings = onShowSettings,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(imageLoader: ImageLoader, shortcutRoute: State<String?> = mutableStateOf(null)) {
    val context = LocalContext.current
    val activity = context as MainActivity
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val currentShortcutRoute by shortcutRoute
    val videoPlayerManager = remember { VideoPlayerManager(context) }
    val feedViewModel: FeedViewModel = hiltViewModel(activity)
    val favoritesViewModel: FavoritesViewModel = hiltViewModel(activity)
    val galleryViewModel: GalleryViewModel = hiltViewModel(activity)
    val settingsViewModel: SettingsViewModel = hiltViewModel(activity)
    val searchViewModel: SearchViewModel = hiltViewModel(activity)
    val imageInfoViewModel: ImageInfoViewModel = hiltViewModel(activity)
    val generationInfo by imageInfoViewModel.info.collectAsState()
    val isInfoLoading by imageInfoViewModel.isLoading.collectAsState()
    val settingsState by settingsViewModel.uiState.collectAsState()
    var openSheet by remember { mutableStateOf<AppSheetType?>(null) }
    val sheetState = rememberModalBottomSheetState()
    val closeSheet: () -> Unit = {
        scope
            .launch { sheetState.hide() }
            .invokeOnCompletion { if (!sheetState.isVisible) openSheet = null }
    }
    val feedGridState = rememberLazyStaggeredGridState()
    val favoritesGridState = rememberLazyStaggeredGridState()
    val galleryGridState = rememberLazyStaggeredGridState()
    val searchGridState = rememberLazyStaggeredGridState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(currentShortcutRoute) {
        currentShortcutRoute?.let { route ->
            if (currentRoute == null)
                snapshotFlow { navController.currentBackStackEntry }.first { it != null }

            if (route != currentRoute) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }

                    launchSingleTop = true
                    restoreState = true
                }
            }

            activity.clearShortcutRoute()
        }
    }

    var favoritesRestored by remember { mutableStateOf(false) }
    var galleryRestored by remember { mutableStateOf(false) }
    var selectedImageIndex by remember { mutableStateOf<Int?>(null) }
    var fullScreenImages by remember { mutableStateOf<List<CivitaiImage>>(emptyList()) }
    var fullScreenViewMode by remember { mutableStateOf("feed") }
    var backPressedTime by remember { mutableLongStateOf(0L) }
    val exitConfirmMsg = stringResource(R.string.msg_exit_confirm)
    val backupFilename = stringResource(R.string.backup_filename)
    val mimeJson = stringResource(R.string.mime_json)

    LaunchedEffect(settingsViewModel.exitEvent) {
        settingsViewModel.exitEvent.collect {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)

            intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(intent)
            (context as? Activity)?.finishAffinity()
        }
    }

    val dirPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )

                settingsViewModel.updateDownloadPath(it.toString())
            }
        }

    DisposableEffect(Unit) { onDispose { videoPlayerManager.releaseAll() } }

    val favDirPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )

                settingsViewModel.updateFavoritesPath(it.toString())
            }
        }

    val exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            uri?.let { settingsViewModel.exportData(it) }
        }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { settingsViewModel.importData(it) }
        }

    UiMessageEffect(settingsViewModel.uiMessage)
    UiMessageEffect(feedViewModel.uiMessage)
    UiMessageEffect(favoritesViewModel.uiMessage)
    UiMessageEffect(galleryViewModel.uiMessage)

    val galleryDeleteConsent by galleryViewModel.deleteConsent.collectAsState()

    val deleteConsentLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult(),
        ) { result ->
            galleryViewModel.onDeleteConsentResult(result.resultCode == android.app.Activity.RESULT_OK)
        }

    LaunchedEffect(galleryDeleteConsent) {
        val sender = galleryDeleteConsent ?: return@LaunchedEffect

        deleteConsentLauncher.launch(
            androidx.activity.result.IntentSenderRequest.Builder(sender).build(),
        )
    }
    UiMessageEffect(searchViewModel.uiMessage)

    LaunchedEffect(currentRoute) {
        feedViewModel.setActiveRoute(currentRoute)
        galleryViewModel.setActiveRoute(currentRoute)
        favoritesViewModel.setActiveRoute(currentRoute)
    }

    CompositionLocalProvider(
        LocalVideoPlayerManager provides videoPlayerManager,
        LocalDibellaApiKey provides settingsState.apiKey,
    ) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(
                        if (settingsState.amoledMode)
                            androidx.compose.ui.graphics.SolidColor(
                                androidx.compose.ui.graphics.Color.Black
                            )
                        else
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        colorResource(R.color.background_center),
                                        colorResource(R.color.background),
                                    )
                            )
                    )
        ) {
                            if (!settingsState.amoledMode) {
                                val glowTransition =
                                    rememberInfiniteTransition(label = "ambientGlow")

                                val glowOffset by
                                    glowTransition.animateFloat(
                                        initialValue = 0f,
                                        targetValue = 1f,
                                        animationSpec =
                                            infiniteRepeatable(
                                                animation = tween(8000, easing = LinearEasing),
                                                repeatMode = RepeatMode.Restart,
                                            ),
                                        label = "glowOffset",
                                    )

                                val glowAlpha by
                                    glowTransition.animateFloat(
                                        initialValue = 0.03f,
                                        targetValue = 0.08f,
                                        animationSpec =
                                            infiniteRepeatable(
                                                animation = tween(8000, easing = LinearEasing),
                                                repeatMode = RepeatMode.Reverse,
                                            ),
                                        label = "glowAlpha",
                                    )

                                val glowX by
                                    glowTransition.animateFloat(
                                        initialValue = 0.3f,
                                        targetValue = 0.7f,
                                        animationSpec =
                                            infiniteRepeatable(
                                                animation = tween(8000, easing = LinearEasing),
                                                repeatMode = RepeatMode.Reverse,
                                            ),
                                        label = "glowX",
                                    )

                                val glowY by
                                    glowTransition.animateFloat(
                                        initialValue = 0.3f,
                                        targetValue = 0.7f,
                                        animationSpec =
                                            infiniteRepeatable(
                                                animation = tween(8000, easing = LinearEasing),
                                                repeatMode = RepeatMode.Reverse,
                                            ),
                                        label = "glowY",
                                    )

                                val glowColors =
                                    listOf(
                                        colorResource(R.color.primary).copy(alpha = glowAlpha),
                                        colorResource(R.color.secondary)
                                            .copy(alpha = glowAlpha * 0.5f),
                                        androidx.compose.ui.graphics.Color.Transparent,
                                    )

                                androidx.compose.foundation.Canvas(
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    val size = size.minDimension
                                    val x = glowX * size
                                    val y = glowY * size

                                    drawCircle(
                                        brush = Brush.radialGradient(colors = glowColors),
                                        radius = size * 0.4f,
                                        center = androidx.compose.ui.geometry.Offset(x, y),
                                    )
                                }
                            }

                            val startDestination = settingsState.lastRoute ?: return@Box

                            AppNavigation(
                                navController = navController,
                                startDestination = startDestination,
                                imageLoader = imageLoader,
                                feedVideoAutoplay = settingsState.feedVideoAutoplay,
                                amoledMode = settingsState.amoledMode,
                                favoritesPath = settingsState.effectiveFavoritesPath,
                                feedGridState = feedGridState,
                                favoritesGridState = favoritesGridState,
                                galleryGridState = galleryGridState,
                                searchGridState = searchGridState,
                                searchViewModel = searchViewModel,
                                favoritesViewModel = favoritesViewModel,
                                galleryViewModel = galleryViewModel,
                                favoritesRestored = favoritesRestored,
                                onFavoritesRestored = { favoritesRestored = it },
                                galleryRestored = galleryRestored,
                                onGalleryRestored = { galleryRestored = it },
                                onOpenSheet = { openSheet = it },
                                onImageClick = { images, index, mode ->
                                    fullScreenImages = images
                                    selectedImageIndex = index
                                    fullScreenViewMode = mode
                                },
                                onUpdateLastRoute = { settingsViewModel.updateLastRoute(it) },
                                onUpdateGridColumns = { searchViewModel.updateGridColumns(it) },
                                selectedImageIndex = selectedImageIndex,
                            )

                            if (openSheet != null) {
                                val sheetType = openSheet!!
                                val sheetContainerColor =
                                    if (settingsState.amoledMode)
                                        androidx.compose.ui.graphics.Color.Black
                                    else MaterialTheme.colorScheme.surface

                                ModalBottomSheet(
                                    onDismissRequest = { openSheet = null },
                                    sheetState = sheetState,
                                    containerColor = sheetContainerColor,
                                    properties = ModalBottomSheetProperties(false, true),
                                ) {
                                    CompositionLocalProvider(
                                        LocalSheetState provides sheetState,
                                        LocalSheetColor provides sheetContainerColor,
                                    ) {
                                        BackHandler { closeSheet() }

                                        when (sheetType) {
                                        AppSheetType.DISPLAY -> {
                                            when (currentRoute) {
                                                "feed" -> {
                                                    val feedUiState by
                                                        feedViewModel.uiState.collectAsState()

                                                    DisplaySheet(
                                                        currentRoute = currentRoute,
                                                        pageLimit = feedUiState.pageLimit,
                                                        gridColumns = feedUiState.gridColumns,
                                                        type = "all",
                                                        onDismiss = closeSheet,
                                                        onUpdatePageLimit = {
                                                            feedViewModel.updatePageLimit(it)
                                                        },
                                                        onUpdateGridColumns = {
                                                            feedViewModel.updateGridColumns(it)
                                                        },
                                                        onUpdateType = {},
                                                    )
                                                }
                                                "favorites" -> {
                                                    val favoritesUiState by
                                                        favoritesViewModel.uiState.collectAsState()

                                                    DisplaySheet(
                                                        currentRoute = currentRoute,
                                                        pageLimit = 200,
                                                        gridColumns =
                                                            favoritesUiState.gridColumns,
                                                        type = favoritesUiState.type,
                                                        hasItems =
                                                            favoritesUiState.images.isNotEmpty(),
                                                        onDismiss = closeSheet,
                                                        onUpdatePageLimit = {},
                                                        onUpdateGridColumns = {
                                                            favoritesViewModel.updateGridColumns(it)
                                                        },
                                                        onUpdateType = {
                                                            favoritesViewModel.updateType(it)
                                                        },
                                                        onScanDuplicates = {
                                                            scope.launch {
                                                                favoritesViewModel.findDuplicates()
                                                                closeSheet()
                                                            }
                                                        },
                                                    )
                                                }
                                                "gallery" -> {
                                                    val galleryUiState by
                                                        galleryViewModel.uiState.collectAsState()

                                                    DisplaySheet(
                                                        currentRoute = currentRoute,
                                                        pageLimit = 200,
                                                        gridColumns = galleryUiState.gridColumns,
                                                        type = galleryUiState.type,
                                                        hasItems =
                                                            galleryUiState.images.isNotEmpty(),
                                                        onDismiss = closeSheet,
                                                        onUpdatePageLimit = {},
                                                        onUpdateGridColumns = {
                                                            galleryViewModel.updateGridColumns(it)
                                                        },
                                                        onUpdateType = {
                                                            galleryViewModel.updateType(it)
                                                        },
                                                        onScanDuplicates = {
                                                            scope.launch {
                                                                galleryViewModel.findDuplicates()
                                                                closeSheet()
                                                            }
                                                        },
                                                    )
                                                }
                                                "search" -> {
                                                    val feedUiState by
                                                        feedViewModel.uiState.collectAsState()
                                                    val searchUiState by
                                                        searchViewModel.uiState.collectAsState()

                                                    DisplaySheet(
                                                        currentRoute = currentRoute,
                                                        pageLimit = feedUiState.pageLimit,
                                                        gridColumns = searchUiState.gridColumns,
                                                        type = "image",
                                                        onDismiss = closeSheet,
                                                        onUpdatePageLimit = {
                                                            feedViewModel.updatePageLimit(it)
                                                        },
                                                        onUpdateGridColumns = {
                                                            searchViewModel.updateGridColumns(it)
                                                        },
                                                        onUpdateType = {},
                                                    )
                                                }
                                            }
                                        }
                                        AppSheetType.FILTERS -> {
                                            val feedUiState by
                                                feedViewModel.uiState.collectAsState()

                                            FilterSheet(
                                                nsfw = feedUiState.nsfw,
                                                sort = feedUiState.sort,
                                                period = feedUiState.period,
                                                type = feedUiState.type,
                                                tagIds = feedUiState.tagIds,
                                                baseModel = feedUiState.baseModel,
                                                onDismiss = closeSheet,
                                                onFilterChange = { n, s, p, t, tg, bm ->
                                                    feedViewModel.updateFilters(n, s, p, t, tg, bm)
                                                },
                                                onResetFilters = { feedViewModel.resetFilters() },
                                            )
                                        }
                                        AppSheetType.SEARCH_FILTERS -> {
                                            val searchUiState by
                                                searchViewModel.uiState.collectAsState()

                                            SearchFilterSheet(
                                                type = searchUiState.type,
                                                sort = searchUiState.sort,
                                                baseModel = searchUiState.baseModel,
                                                onDismiss = closeSheet,
                                                onFilterChange = { type, sort, baseModel ->
                                                    searchViewModel.updateSearchFilters(
                                                        type,
                                                        sort,
                                                        baseModel,
                                                    )
                                                },
                                                onResetFilters = {
                                                    searchViewModel.updateSearchFilters(
                                                        "image",
                                                        "Relevancy",
                                                        null,
                                                    )
                                                },
                                            )
                                        }
                                        AppSheetType.SETTINGS -> {
                                            SettingsSheet(
                                                cacheSize = settingsState.cacheSize,
                                                apiKey = settingsState.apiKey,
                                                backendBaseUrl = settingsState.backendBaseUrl,
                                                downloadPath = settingsState.downloadPath,
                                                favoritesPath = settingsState.favoritesPath,
                                                debugEnabled = settingsState.debugEnabled,
                                                hidePlayerControls =
                                                    settingsState.hidePlayerControls,
                                                alwaysEnableHD = settingsState.alwaysEnableHD,
                                                alwaysMuteVideo = settingsState.alwaysMuteVideo,
                                                feedVideoAutoplay =
                                                    settingsState.feedVideoAutoplay,
                                                onDismiss = closeSheet,
                                                onClearCache = {
                                                    settingsViewModel.clearImageCache()
                                                },
                                                onSaveApiKey = {
                                                    settingsViewModel.updateApiKey(it)
                                                },
                                                onSaveBackendBaseUrl = {
                                                    settingsViewModel.updateBackendBaseUrl(it)
                                                },
                                                onUpdateDownloadPath = {
                                                    settingsViewModel.updateDownloadPath(it)
                                                },
                                                onUpdateFavoritesPath = {
                                                    settingsViewModel.updateFavoritesPath(it)
                                                },
                                                onPickDirectory = {
                                                    dirPickerLauncher.launch(null)
                                                },
                                                onPickFavoritesDirectory = {
                                                    favDirPickerLauncher.launch(null)
                                                },
                                                onExport = {
                                                    exportLauncher.launch(backupFilename)
                                                },
                                                onImport = {
                                                    importLauncher.launch(arrayOf(mimeJson))
                                                },
                                                onToggleDebug = {
                                                    settingsViewModel.updateDebugEnabled(it)
                                                },
                                                onHidePlayerControls = {
                                                    settingsViewModel.updateHidePlayerControls(it)
                                                },
                                                onAlwaysEnableHD = {
                                                    settingsViewModel.updateAlwaysEnableHD(it)
                                                },
                                                onAlwaysMuteVideo = {
                                                    settingsViewModel.updateAlwaysMuteVideo(it)
                                                },
                                                onFeedVideoAutoplay = {
                                                    settingsViewModel.updateFeedVideoAutoplay(it)
                                                },
                                                amoledMode = settingsState.amoledMode,
                                                onToggleAmoled = {
                                                    settingsViewModel.updateAmoledMode(it)
                                                },
                                                cacheLimitGb = settingsState.cacheLimitGb,
                                                onUpdateCacheLimit = {
                                                    settingsViewModel.updateCacheLimit(it)
                                                },
                                                memoryLimitMb = settingsState.memoryLimitMb,
                                                onUpdateMemoryLimit = {
                                                    settingsViewModel.updateMemoryLimit(it)
                                                },
                                                lockPinSet = settingsState.lockPinSet,
                                                lockFingerprint = settingsState.lockFingerprint,
                                                onSetLockPin = {
                                                    settingsViewModel.setLockPin(it)
                                                },
                                                onSetLockFingerprint = {
                                                    settingsViewModel.setLockFingerprint(it)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                            AppBackHandler(
                                enabled = true,
                                isSelectionMode = false,
                                clearSelection = {},
                                isSheetOpen = openSheet != null,
                                onCloseSheet = closeSheet,
                                backPressedTime = backPressedTime,
                                onUpdateBackPressedTime = { backPressedTime = it },
                                exitConfirmMsg = exitConfirmMsg,
                            )

                            AnimatedVisibility(
                                visible = selectedImageIndex != null,
                                enter =
                                    fadeIn(animationSpec = tween(250)) +
                                        scaleIn(
                                            initialScale = 0.3f,
                                            animationSpec =
                                                spring(dampingRatio = 0.5f, stiffness = 200f),
                                        ),
                                exit =
                                    fadeOut(animationSpec = tween(200)) +
                                        scaleOut(
                                            targetScale = 0.5f,
                                            animationSpec =
                                                spring(dampingRatio = 0.7f, stiffness = 300f),
                                        ),
                            ) {
                                val targetIndex = selectedImageIndex ?: 0
                                val feedUiState by feedViewModel.uiState.collectAsState()
                                val favoritesUiState by favoritesViewModel.uiState.collectAsState()
                                val galleryUiState by galleryViewModel.uiState.collectAsState()

                                val activeViewModel: org.movzx.dibella.viewmodel.BaseViewModel =
                                    when (fullScreenViewMode) {
                                        "feed" -> feedViewModel
                                        "favorites" -> favoritesViewModel
                                        else -> galleryViewModel
                                    }

                                val currentDownloadProgresses =
                                    when (fullScreenViewMode) {
                                        "feed" -> feedUiState.downloadProgresses
                                        "favorites" -> favoritesUiState.downloadProgresses
                                        "gallery" -> galleryUiState.downloadProgresses
                                        else -> emptyMap()
                                    }

                                FullScreenImage(
                                    images = fullScreenImages,
                                    initialIndex = targetIndex,
                                    imageLoader = imageLoader,
                                    favoriteIds = favoritesUiState.favoriteIds,
                                    downloadedIds = galleryUiState.downloadedIds,
                                    downloadProgresses = currentDownloadProgresses,
                                    viewMode = fullScreenViewMode,
                                    favoritesPath = settingsState.effectiveFavoritesPath,
                                    hidePlayerControls = settingsState.hidePlayerControls,
                                    alwaysEnableHD = settingsState.alwaysEnableHD,
                                    alwaysMuteVideo = settingsState.alwaysMuteVideo,
                                    autoplayEnabled = settingsState.feedVideoAutoplay,
                                    generationInfo = generationInfo,
                                    isInfoLoading = isInfoLoading,
                                    onRequestInfo = { image -> imageInfoViewModel.load(image) },
                                    onGetFavoriteFlow = { favoritesViewModel.getFavoriteFlow(it) },
                                    onEnsureFavoriteResources = { img, force, onProgress ->
                                        activeViewModel.ensureFavoriteResources(
                                            img,
                                            force,
                                            onProgress,
                                        )
                                    },
                                    onToggleFavorite = { activeViewModel.toggleFavorite(it) },
                                    onEnsureFavoriteResourcesThrottled = { img, force, onProgress ->
                                        activeViewModel.ensureFavoriteResourcesThrottled(
                                            img,
                                            force,
                                            onProgress,
                                        )
                                    },
                                    onDownloadImage = { activeViewModel.downloadImage(it) },
                                    onDeleteLocalFile = { galleryViewModel.deleteLocalFile(it) },
                                    onDismiss = { selectedImageIndex = null },
                                    onIndexChange = { selectedImageIndex = it },
                                )
                            }
                        }
    }
}

@Composable
fun AppNavigation(
    navController: NavHostController,
    startDestination: String,
    imageLoader: ImageLoader,
    feedVideoAutoplay: Boolean,
    amoledMode: Boolean,
    favoritesPath: String?,
    feedGridState: LazyStaggeredGridState,
    favoritesGridState: LazyStaggeredGridState,
    galleryGridState: LazyStaggeredGridState,
    searchGridState: LazyStaggeredGridState,
    searchViewModel: SearchViewModel,
    favoritesViewModel: FavoritesViewModel,
    galleryViewModel: GalleryViewModel,
    favoritesRestored: Boolean,
    onFavoritesRestored: (Boolean) -> Unit,
    galleryRestored: Boolean,
    onGalleryRestored: (Boolean) -> Unit,
    onOpenSheet: (AppSheetType) -> Unit,
    onImageClick: (List<CivitaiImage>, Int, String) -> Unit,
    onUpdateLastRoute: (String) -> Unit,
    onUpdateGridColumns: (Int) -> Unit,
    selectedImageIndex: Int?,
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(currentRoute) { currentRoute?.let { onUpdateLastRoute(it) } }

    val onNavigate: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }

                launchSingleTop = true
                restoreState = true
            }
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable("feed") {
            FeedScreen(
                imageLoader = imageLoader,
                gridState = feedGridState,
                feedVideoAutoplay = feedVideoAutoplay,
                amoledMode = amoledMode,
                favoritesPath = favoritesPath,
                onOpenSheet = onOpenSheet,
                onImageClick = onImageClick,
                currentRoute = currentRoute,
                onNavigate = onNavigate,
                selectedImageIndex = selectedImageIndex,
            )
        }

        composable("search") {
            val favoritesUiState by favoritesViewModel.uiState.collectAsState()

            SearchScreen(
                imageLoader = imageLoader,
                gridState = searchGridState,
                amoledMode = amoledMode,
                favoritesPath = favoritesPath,
                onOpenSheet = onOpenSheet,
                onImageClick = onImageClick,
                currentRoute = currentRoute,
                onNavigate = onNavigate,
                selectedImageIndex = selectedImageIndex,
                favoriteIds = favoritesUiState.favoriteIds,
                onToggleFavorite = { image -> favoritesViewModel.toggleFavorite(image) },
                onGetFavoriteFlow = { id -> favoritesViewModel.getFavoriteFlow(id) },
                onEnsureFavoriteResources = { img, force, progress ->
                    favoritesViewModel.ensureFavoriteResources(img, force, progress)
                },
                onEnsureFavoriteResourcesThrottled = { img, force, progress ->
                    favoritesViewModel.ensureFavoriteResourcesThrottled(img, force, progress)
                },
                onUpdateGridColumns = onUpdateGridColumns,
            )
        }

        composable("favorites") {
            FavoritesScreen(
                imageLoader = imageLoader,
                gridState = favoritesGridState,
                feedVideoAutoplay = feedVideoAutoplay,
                amoledMode = amoledMode,
                favoritesPath = favoritesPath,
                onOpenSheet = onOpenSheet,
                onImageClick = onImageClick,
                currentRoute = currentRoute,
                onNavigate = onNavigate,
                favoritesRestored = favoritesRestored,
                onFavoritesRestored = onFavoritesRestored,
                selectedImageIndex = selectedImageIndex,
            )
        }

        composable("gallery") {
            GalleryScreen(
                imageLoader = imageLoader,
                gridState = galleryGridState,
                feedVideoAutoplay = feedVideoAutoplay,
                amoledMode = amoledMode,
                onOpenSheet = onOpenSheet,
                onImageClick = onImageClick,
                currentRoute = currentRoute,
                onNavigate = onNavigate,
                galleryRestored = galleryRestored,
                onGalleryRestored = onGalleryRestored,
                selectedImageIndex = selectedImageIndex,
            )
        }

        composable("bookmarks") {
            BookmarkScreen(
                currentRoute = currentRoute,
                amoledMode = amoledMode,
                onNavigate = onNavigate,
                onOpenSheet = onOpenSheet,
                galleryRestored = galleryRestored,
                onGalleryRestored = onGalleryRestored,
            )
        }
    }
}

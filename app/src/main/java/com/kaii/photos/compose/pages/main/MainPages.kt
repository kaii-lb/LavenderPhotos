package com.kaii.photos.compose.pages.main

import android.content.Intent
import android.view.Window
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberFloatingToolbarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.kaii.photos.R
import com.kaii.photos.compose.FolderIsEmpty
import com.kaii.photos.compose.MediaPickerConfirmButton
import com.kaii.photos.compose.app_bars.getAppBarContentTransition
import com.kaii.photos.compose.app_bars.main_bars.MainAppBottomBar
import com.kaii.photos.compose.app_bars.main_bars.MainAppTopBar
import com.kaii.photos.compose.side_effects.FileOperationProgressEffect
import com.kaii.photos.compose.side_effects.SharePhotoEffect
import com.kaii.photos.compose.widgets.rememberDeviceOrientation
import com.kaii.photos.compose.widgets.tags.AnimatedMediaTagManager
import com.kaii.photos.datastore.DefaultTabs
import com.kaii.photos.datastore.state.AlbumGridState
import com.kaii.photos.domain.files.FileOperationAction
import com.kaii.photos.helpers.AnimationConstants
import com.kaii.photos.models.MainGridViewModel
import com.kaii.photos.models.SearchViewModel
import com.kaii.photos.models.tag_page.TagViewModel
import com.kaii.photos.models.tag_page.TagViewModelFactory
import com.kaii.photos.permissions.files.rememberDynamicActivityResultLauncher
import com.kaii.photos.presentation.selection.SelectionManagerEventEffect
import com.kaii.photos.repositories.SearchMode
import com.kaii.photos.screens.isMultiSelect
import com.kaii.photos.setupNextScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainPages(
    viewModel: MainGridViewModel,
    searchViewModel: SearchViewModel,
    deviceAlbums: () -> List<AlbumGridState.Album>,
    window: Window,
    incomingIntent: Intent?,
    refreshAlbums: suspend () -> Unit
) {
    val defaultTab by viewModel.defaultTab.collectAsStateWithLifecycle()
    val originalTabList by viewModel.tabList.collectAsStateWithLifecycle()

    val tabList by remember {
        derivedStateOf {
            if (incomingIntent != null) {
                originalTabList.fastFilter { it != DefaultTabs.TabTypes.secure }
            } else originalTabList
        }
    }

    val immichInfo by viewModel.immichInfo.collectAsStateWithLifecycle()
    val exitImmediately by viewModel.exitImmediately.collectAsStateWithLifecycle()
    val mainPhotosPaths by viewModel.mainPhotosAlbums.collectAsStateWithLifecycle()
    val confirmToDelete by viewModel.confirmToDelete.collectAsStateWithLifecycle()
    val doNotTrash by viewModel.doNotTrash.collectAsStateWithLifecycle()

    val pagerState = rememberPagerState(
        initialPage = tabList.indices.first
    ) { tabList.size }

    // TODO: find a better way to do this
    var alreadySetStartupTab by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tabList) {
        if (alreadySetStartupTab) return@LaunchedEffect

        if (defaultTab in tabList) {
            pagerState.scrollToPage(tabList.indexOf(defaultTab))
            alreadySetStartupTab = true
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val windowWidth = LocalWindowInfo.current.containerSize.width.toFloat()

    BackHandler(
        enabled = !exitImmediately && pagerState.settledPage != tabList.indexOf(defaultTab)
    ) {
        coroutineScope.launch {
            pagerState.animateScrollBy(
                value = windowWidth * -(pagerState.currentPage - tabList.indexOf(defaultTab)) - pagerState.currentPageOffsetFraction * windowWidth,
                animationSpec = AnimationConstants.defaultSpring()
            )
        }
    }

    val floatingBarState = rememberFloatingToolbarState()
    val scrollBehaviour = FloatingToolbarDefaults.exitAlwaysScrollBehavior(
        exitDirection = FloatingToolbarExitDirection.Bottom,
        state = floatingBarState
    )

    val isSelecting by viewModel.selectionManager.enabled.collectAsStateWithLifecycle(initialValue = false)
    var showTagDialog by remember { mutableStateOf(false) }

    val tagViewModel = viewModel<TagViewModel>(
        factory = TagViewModelFactory(
            context = LocalContext.current
        )
    )
    val tags by tagViewModel.tags.collectAsStateWithLifecycle()
    val selectedTags by tagViewModel.appliedTags.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel.selectionManager) {
        viewModel.selectionManager.selection.collectLatest { selectedItems ->
            tagViewModel.setMediaIds(
                ids = selectedItems.fastMap { it.id }
            )
        }
    }

    SelectionManagerEventEffect(viewModel.selectionManager.eventFlow)

    var delayOver by remember { mutableStateOf(false) }
    LaunchedEffect(isSelecting) {
        if (!isSelecting) {
            showTagDialog = false
        } else if (floatingBarState.offset != 0f) {
            delayOver = false
            delay(AnimationConstants.DURATION.milliseconds)
            floatingBarState.offset = 0f
            delayOver = true
        }
    }

    val dynamicActivityResultLauncher = rememberDynamicActivityResultLauncher()
    SharePhotoEffect(
        shareFlow = viewModel.fileShareIntent,
        dynamicActivityResultLauncher = dynamicActivityResultLauncher,
        reShare = { files ->
            viewModel.runAction(
                FileOperationAction.Share(
                    files = files
                )
            )
        }
    )

    FileOperationProgressEffect(
        operationFlow = viewModel.fileOperationProgress,
        dynamicActivityResultLauncher = dynamicActivityResultLauncher,
        runAction = viewModel::runAction
    )

    Scaffold(
        topBar = {
            val groups by viewModel.groups.collectAsStateWithLifecycle()
            val showAppName by viewModel.showAppName.collectAsStateWithLifecycle()

            MainAppTopBar(
                showAppName = { showAppName },
                alternate = { isSelecting },
                selectionManager = viewModel.selectionManager,
                immichInfo = { immichInfo },
                showAddAlbumButton = {
                    tabList.isNotEmpty() && tabList[pagerState.settledPage] == DefaultTabs.TabTypes.albums
                },
                showTagDialog = { showTagDialog },
                isFromMediaPicker = incomingIntent != null,
                groups = { groups },
                setShowTagDialog = {
                    showTagDialog = true
                },
                addAlbum = viewModel::addAlbum,
                addGroup = viewModel::addGroup
            )
        },
        bottomBar = {
            LaunchedEffect(Unit) {
                floatingBarState.offset = 0f
                delay(AnimationConstants.DURATION.milliseconds)
                delayOver = true
            }

            AnimatedVisibility(
                visible = tabList.isNotEmpty() && incomingIntent == null && delayOver,
                enter = fadeIn() + slideInVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) { it },
                exit = fadeOut() + slideOutVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) { it }
            ) {
                MainAppBottomBar(
                    pagerState = pagerState,
                    selectionManager = viewModel.selectionManager,
                    tabs = tabList,
                    scrollBehaviour = scrollBehaviour,
                    confirmToDelete = { confirmToDelete },
                    doNotTrash = { doNotTrash },
                    runAction = viewModel::runAction
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(
                object : NestedScrollConnection {
                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                        if (isSelecting) Offset.Zero
                        else scrollBehaviour.onPostScroll(
                            consumed,
                            available,
                            source
                        )

                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                        if (isSelecting) Offset.Zero
                        else scrollBehaviour.onPreScroll(
                            available,
                            source
                        )

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                        if (isSelecting) Velocity.Zero
                        else scrollBehaviour.onPostFling(
                            consumed,
                            available
                        )

                    override suspend fun onPreFling(available: Velocity): Velocity =
                        if (isSelecting) Velocity.Zero
                        else scrollBehaviour.onPreFling(available)
                }
            )
            // handle keyboard/controller inputs
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                when (event.key) {
                    Key.ButtonL2, Key.Q -> {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(
                                page = (pagerState.currentPage - 1).coerceAtLeast(0),
                                animationSpec = AnimationConstants.defaultSpring()
                            )
                        }
                        true
                    }

                    Key.ButtonR2, Key.E -> {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(
                                page = (pagerState.currentPage + 1).coerceAtMost(pagerState.pageCount - 1),
                                animationSpec = AnimationConstants.defaultSpring()
                            )
                        }

                        true
                    }

                    else -> false
                }
            }
    ) { padding ->
        AnimatedMediaTagManager(
            showTagDialog = showTagDialog,
            padding = padding,
            tags = { tags },
            selectedTags = { selectedTags },
            onTagAdd = tagViewModel::insertTag,
            onTagClick = tagViewModel::toggleTag,
            onTagDelete = tagViewModel::deleteTag,
            onClose = {
                showTagDialog = false
            }
        )

        val isLandscape by rememberDeviceOrientation()


        val safeDrawingPadding = if (isLandscape) {
            val safeDrawing = WindowInsets.safeDrawing.asPaddingValues()
            val layoutDirection = LocalLayoutDirection.current

            val left = safeDrawing.calculateStartPadding(layoutDirection)
            val right = safeDrawing.calculateEndPadding(layoutDirection)

            Pair(left, right)
        } else {
            Pair(0.dp, 0.dp)
        }

        var lastPage by rememberSaveable { mutableIntStateOf(0) }
        LaunchedEffect(pagerState) {
            coroutineScope.launch {
                snapshotFlow { pagerState.currentPage }.collectLatest {
                    setupNextScreen(window = window)
                    viewModel.selectionManager.clear()

                    if (lastPage != tabList.indexOf(DefaultTabs.TabTypes.search)) {
                        searchViewModel.clear()
                    }

                    if (it == tabList.indexOf(DefaultTabs.TabTypes.albums)) {
                        refreshAlbums()
                    }

                    lastPage = it
                }
            }
        }

        LifecycleStartEffect(Unit) {
            var canRefresh = true

            coroutineScope.launch {
                while (canRefresh) {
                    refreshAlbums()
                    delay(5000.milliseconds)
                }
            }

            onStopOrDispose {
                canRefresh = false
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // TODO: find a cleaner way
            val searchMode by searchViewModel.searchMode.collectAsStateWithLifecycle()
            val searchTags by searchViewModel.selectedTags.collectAsStateWithLifecycle()

            LaunchedEffect(pagerState.currentPage, tabList, mainPhotosPaths, searchMode, searchTags) {
                if (tabList.isEmpty() || pagerState.currentPage !in tabList.indices) return@LaunchedEffect

                val tab = tabList[pagerState.currentPage]

                when {
                    tab.isCustom -> {
                        viewModel.changeAlbum(
                            paths = tab.toAlbum().paths
                        )
                    }

                    tab == DefaultTabs.TabTypes.photos -> {
                        viewModel.changeAlbum(
                            paths = mainPhotosPaths
                        )
                    }

                    tab == DefaultTabs.TabTypes.search -> {
                        if (searchMode == SearchMode.Tag) {
                            viewModel.changeAlbumSearchWithTags(tagIds = searchTags.map { it.id })
                        } else {
                            viewModel.changeAlbumSearchWithoutTags()
                        }
                    }

                    else -> {}
                }
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isSelecting,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .padding(
                        start = safeDrawingPadding.first,
                        top = padding.calculateTopPadding(),
                        end = safeDrawingPadding.second,
                        bottom = 0.dp
                    )
            ) { index ->
                val tab = tabList[index]

                when {
                    tab.isCustom -> {
                        val columnSize by viewModel.columnSize.collectAsStateWithLifecycle()
                        val openVideosExternally by viewModel.openVideosExternally.collectAsStateWithLifecycle()
                        val cacheThumbnails by viewModel.cacheThumbnails.collectAsStateWithLifecycle()
                        val thumbnailSize by viewModel.thumbnailSize.collectAsStateWithLifecycle()
                        val useRoundedCorners by viewModel.useRoundedCorners.collectAsStateWithLifecycle()
                        val vibrateOnClick by viewModel.vibrateOnClick.collectAsStateWithLifecycle()

                        val items = viewModel.gridMediaFlow.collectAsLazyPagingItems()
                        MainGridView(
                            items = items,
                            album = { tab.toAlbum() },
                            selectionManager = viewModel.selectionManager,
                            isMediaPicker = incomingIntent != null,
                            isMultiSelectMode = incomingIntent.isMultiSelect,
                            columnSize = { columnSize },
                            openVideosExternally = { openVideosExternally },
                            cacheThumbnails = { cacheThumbnails },
                            thumbnailSize = { thumbnailSize },
                            useRoundedCorners = { useRoundedCorners },
                            vibrateOnClick = { vibrateOnClick }
                        )
                    }

                    tab == DefaultTabs.TabTypes.photos -> {
                        val columnSize by viewModel.columnSize.collectAsStateWithLifecycle()
                        val openVideosExternally by viewModel.openVideosExternally.collectAsStateWithLifecycle()
                        val cacheThumbnails by viewModel.cacheThumbnails.collectAsStateWithLifecycle()
                        val thumbnailSize by viewModel.thumbnailSize.collectAsStateWithLifecycle()
                        val useRoundedCorners by viewModel.useRoundedCorners.collectAsStateWithLifecycle()
                        val vibrateOnClick by viewModel.vibrateOnClick.collectAsStateWithLifecycle()

                        val items = viewModel.gridMediaFlow.collectAsLazyPagingItems()
                        MainGridView(
                            items = items,
                            album = { tab.copy(albumPaths = mainPhotosPaths).toAlbum() },
                            selectionManager = viewModel.selectionManager,
                            isMediaPicker = incomingIntent != null,
                            isMultiSelectMode = incomingIntent.isMultiSelect,
                            columnSize = { columnSize },
                            openVideosExternally = { openVideosExternally },
                            cacheThumbnails = { cacheThumbnails },
                            thumbnailSize = { thumbnailSize },
                            useRoundedCorners = { useRoundedCorners },
                            vibrateOnClick = { vibrateOnClick }
                        )
                    }

                    tab == DefaultTabs.TabTypes.secure -> {
                        SecureFolderEntryPage()
                    }

                    tab == DefaultTabs.TabTypes.albums -> {
                        val columnSize by viewModel.albumColumnSize.collectAsStateWithLifecycle()
                        val sortMode by viewModel.albumSortMode.collectAsStateWithLifecycle()
                        val migrateFav by viewModel.migrateFav.collectAsStateWithLifecycle()
                        val autoDetect by viewModel.autoDetect.collectAsStateWithLifecycle()

                        AlbumsGridView(
                            deviceAlbums = deviceAlbums,
                            sortMode = { sortMode },
                            tabList = { tabList },
                            columnSize = columnSize,
                            immichInfo = { immichInfo },
                            migrateFav = { migrateFav },
                            autoDetect = { autoDetect },
                            isMediaPicker = incomingIntent != null,
                            setAlbumSortMode = viewModel::setAlbumSortMode,
                            setAlbumOrder = viewModel::setAlbumOrder,
                            addAlbumToGroup = viewModel::addAlbumToGroup,
                            toggleAlbumPin = viewModel::toggleAlbumPin,
                            deleteAlbum = viewModel::deleteAlbum
                        )
                    }

                    tab == DefaultTabs.TabTypes.search -> {
                        SearchPage(
                            viewModel = searchViewModel,
                            selectionManager = viewModel.selectionManager,
                            isMediaPicker = incomingIntent != null,
                            isMultiSelectMode = incomingIntent.isMultiSelect
                        )
                    }

                    else -> {
                        FolderIsEmpty(
                            emptyText = stringResource(id = R.string.explanation_nothing_here),
                            emptyIconResId = R.drawable.broken_image,
                            backgroundColor = Color.Transparent
                        )
                    }
                }
            }

            if (incomingIntent != null) {
                val isSelecting by viewModel.selectionManager.enabled.collectAsStateWithLifecycle(initialValue = false)

                AnimatedContent(
                    targetState = isSelecting,
                    transitionSpec = {
                        getAppBarContentTransition(isSelecting)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                ) { state ->
                    if (!state) {
                        AnimatedVisibility(
                            visible = tabList.isNotEmpty(),
                            enter = fadeIn() + slideInVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) { it },
                            exit = fadeOut() + slideOutVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) { it }
                        ) {
                            MainAppBottomBar(
                                pagerState = pagerState,
                                tabs = tabList,
                                scrollBehaviour = scrollBehaviour,
                                selectionManager = viewModel.selectionManager,
                                confirmToDelete = { confirmToDelete },
                                doNotTrash = { doNotTrash },
                                runAction = viewModel::runAction
                            )
                        }
                    } else {
                        MediaPickerConfirmButton(
                            incomingIntent = incomingIntent,
                            selectionManager = viewModel.selectionManager
                        )
                    }
                }
            }
        }
    }
}
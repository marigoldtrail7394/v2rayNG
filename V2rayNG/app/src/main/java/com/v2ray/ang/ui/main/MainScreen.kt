package com.v2ray.ang.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.handler.MeasurementStore
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.V7Logic
import com.v2ray.ang.handler.V7Store
import com.v2ray.ang.ui.compose.QRCodeDialog
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val groups = uiState.groups
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    val displayText = mainViewModel.formatStatus(uiState.status)
    val selectedGuid = uiState.selectedGuid
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val confirmRemove = uiState.confirmRemove
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var subScreen by rememberSaveable { mutableStateOf<String?>(null) }
    var inspectorGuid by rememberSaveable { mutableStateOf<String?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showRemoveConfirm by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }

    var shareTarget by remember { mutableStateOf<Triple<String, ProfileItem, Boolean>?>(null) }
    val removeServer: (String, String) -> Unit = { guid, profileName ->
        if (confirmRemove) {
            showRemoveConfirm = ServerDeleteTarget(guid, profileName)
        } else {
            onAction(MainAction.RemoveServer(guid))
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { groups.size.coerceAtLeast(1) }
    )

    val lazyListStates = remember { mutableStateMapOf<String, LazyListState>() }
    val lazyGridStates = remember { mutableStateMapOf<String, LazyGridState>() }

    LaunchedEffect(groups) {
        val validGroupIds = groups.map { it.id }.toSet()
        lazyListStates.keys.retainAll(validGroupIds)
        lazyGridStates.keys.retainAll(validGroupIds)
    }

    LaunchedEffect(groups, uiState.selectedGroupId) {
        if (groups.isEmpty()) return@LaunchedEffect
        val selectedIndex = groups.indexOfFirst { it.id == uiState.selectedGroupId }
            .takeIf { it >= 0 } ?: 0
        if (!pagerState.isScrollInProgress && pagerState.settledPage != selectedIndex) {
            pagerState.scrollToPage(selectedIndex)
        }
    }

    val latestGroups by rememberUpdatedState(groups)

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val currentGroups = latestGroups
                if (page in currentGroups.indices) {
                    onAction(MainAction.SelectGroup(currentGroups[page].id))
                }
            }
    }

    // v7: record real connection sessions + recently used server.
    var sessionStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var sessionGuid by rememberSaveable { mutableStateOf<String?>(null) }
    var sessionName by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(isRunning) {
        if (isRunning) {
            sessionStart = uiState.connectedSinceMillis ?: System.currentTimeMillis()
            sessionGuid = selectedGuid
            sessionName = uiState.selectedServerName
            selectedGuid?.let { V7Store.recordRecent(it) }
        } else {
            val start = sessionStart
            val guid = sessionGuid
            if (start != null && guid != null) {
                val (down, up) = MmkvManager.decodeSessionTraffic()
                V7Store.addSession(
                    V7Logic.SessionRecord(
                        startMillis = start,
                        endMillis = System.currentTimeMillis(),
                        serverGuid = guid,
                        serverName = sessionName,
                        downloadBytes = down,
                        uploadBytes = up,
                        interruptions = 0,
                    )
                )
            }
            sessionStart = null
            sessionGuid = null
        }
    }

    LaunchedEffect(uiState.bestServerReadyGuid) {
        val guid = uiState.bestServerReadyGuid ?: return@LaunchedEffect
        onAction(MainAction.BestServerHandled)
        onAction(MainAction.SelectServer(guid))
        if (!isRunning) onAction(MainAction.ToggleService)
    }

    MainDialogs(
        showDelAllConfirm = showDelAllConfirm,
        onDismissDelAll = { showDelAllConfirm = false },
        onConfirmDelAll = { showDelAllConfirm = false; onAction(MainAction.RemoveAllServers) },
        showDelDuplicateConfirm = showDelDuplicateConfirm,
        onDismissDelDuplicate = { showDelDuplicateConfirm = false },
        onConfirmDelDuplicate = { showDelDuplicateConfirm = false; onAction(MainAction.RemoveDuplicateServers) },
        showDelInvalidConfirm = showDelInvalidConfirm,
        onDismissDelInvalid = { showDelInvalidConfirm = false },
        onConfirmDelInvalid = { showDelInvalidConfirm = false; onAction(MainAction.RemoveInvalidServers) },
        showRemoveConfirm = showRemoveConfirm,
        onDismissRemove = { showRemoveConfirm = null },
        onConfirmRemove = { guid -> showRemoveConfirm = null; onAction(MainAction.RemoveServer(guid)) }
    )

    if (shareTarget != null) {
        val (guid, profile, more) = shareTarget!!
        ShareMethodDialog(
            guid = guid,
            profile = profile,
            more = more,
            onDismiss = { shareTarget = null },
            onAction = onAction,
            onRemove = removeServer,
        )
    }
    if (shareQRCodeBitmap != null) {
        QRCodeDialog(bitmap = shareQRCodeBitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            MainDrawerContent(
                drawerState = drawerState,
                onNavigate = { route ->
                    scope.launch { drawerState.close() }
                    onNavigate(route)
                }
            )
        }
    ) {
        // One petrol gradient behind the top bar and content, so the bar
        // blends into the hero instead of sitting on a solid black band.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF0B332C),
                            0.35f to Color(0xFF07211C),
                            0.72f to Color(0xFF04120F),
                            1f to Color(0xFF030A08)
                        )
                    )
                )
        ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
            topBar = {
                MainTopBar(
                    isLoading = isLoading,
                    showSearch = showSearch,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { query: String ->
                        searchQuery = query
                        onAction(MainAction.Search(query))
                    },
                    onSearchClose = {
                        searchQuery = ""
                        onAction(MainAction.Search(""))
                        showSearch = false
                    },
                    onSearchToggle = { show: Boolean ->
                        showSearch = show
                        if (show) selectedTab = MainTab.Servers
                    },
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onAction = onAction,
                    onMoreMenuAction = { action ->
                        when (action) {
                            MainMoreMenuAction.RestartService -> onAction(MainAction.RestartService)
                            MainMoreMenuAction.DeleteAll -> showDelAllConfirm = true
                            MainMoreMenuAction.DeleteDuplicate -> showDelDuplicateConfirm = true
                            MainMoreMenuAction.DeleteInvalid -> showDelInvalidConfirm = true
                            MainMoreMenuAction.ExportAll -> onAction(MainAction.ExportAll)
                            MainMoreMenuAction.LocateSelected -> {
                                selectedTab = MainTab.Servers
                                onAction(MainAction.LocateSelectedServer)
                            }
                            MainMoreMenuAction.SortByTestResults -> onAction(MainAction.SortByTestResults)
                            MainMoreMenuAction.TestAll -> onAction(MainAction.TestAllServers)
                            MainMoreMenuAction.TestAllRealPing -> onAction(MainAction.TestRealAllServers)
                            MainMoreMenuAction.UpdateSubscriptions -> onAction(MainAction.UpdateSubscriptions)
                        }
                    }
                )
            },
            bottomBar = {
                MainBottomBar(
                    selectedTab = selectedTab,
                    onHomeClick = { subScreen = null; selectedTab = MainTab.Home },
                    onServersClick = { subScreen = null; selectedTab = MainTab.Servers },
                    onLabClick = { subScreen = null; selectedTab = MainTab.Lab },
                    onHistoryClick = { subScreen = null; selectedTab = MainTab.History },
                    onSettingsClick = { onNavigate(MainDestination.Settings) }
                )
            },
            floatingActionButton = {},
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
              if (subScreen != null) {
                val backToTools = { subScreen = "tools" }
                when (subScreen) {
                    "tools" -> ToolsHubScreen(
                        onBack = { subScreen = null; selectedTab = MainTab.Home },
                        onOpen = { route ->
                            if (route == "inspector") {
                                inspectorGuid = selectedGuid
                            }
                            subScreen = route
                        },
                    )
                    "compare" -> CompareScreen(
                        uiState = uiState,
                        onBack = backToTools,
                        onSelectServer = { guid ->
                            onAction(MainAction.SelectServer(guid))
                            subScreen = null
                            selectedTab = MainTab.Servers
                        },
                    )
                    "inspector" -> {
                        val guid = inspectorGuid ?: selectedGuid
                        if (guid != null) {
                            InspectorScreen(uiState = uiState, guid = guid, onBack = backToTools)
                        } else {
                            ToolsHubScreen(
                                onBack = { subScreen = null },
                                onOpen = { subScreen = it },
                            )
                        }
                    }
                    "profiles" -> ProfilesScreen(
                        uiState = uiState,
                        onBack = backToTools,
                        onApplyProfile = { profile ->
                            V7Store.setActiveProfileId(profile.id)
                            MeasurementStore.setRankingProfile(profile.strategy)
                            MmkvManager.encodeSettings(
                                com.v2ray.ang.AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION,
                                profile.autoTest,
                            )
                            if (profile.dataSaver != uiState.dataSaverEnabled) {
                                onAction(MainAction.SetDataSaver(profile.dataSaver))
                            }
                            profile.pinnedGuid?.let { pinned ->
                                if (!isRunning) onAction(MainAction.SelectServer(pinned))
                            }
                        },
                    )
                    "subscriptions" -> SubscriptionsScreen(
                        uiState = uiState,
                        onBack = backToTools,
                        onRefreshAll = { onAction(MainAction.UpdateSubscriptions) },
                    )
                    "diagnostics" -> DiagnosticsScreen(uiState = uiState, onBack = backToTools)
                    "notifications" -> NotificationsScreen(onBack = backToTools)
                    "customize" -> CustomizeScreen(onBack = backToTools)
                    "automation" -> AutomationScreen(onBack = backToTools)
                    "duplicates" -> DuplicatesScreen(
                        uiState = uiState,
                        onBack = backToTools,
                        onDeleteServers = { guids ->
                            guids.forEach { onAction(MainAction.RemoveServer(it)) }
                        },
                    )
                    "security" -> SecurityScreen(uiState = uiState, onBack = backToTools)
                    else -> ToolsHubScreen(
                        onBack = { subScreen = null },
                        onOpen = { subScreen = it },
                    )
                }
              } else if (selectedTab == MainTab.Lab) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    NetworkLabScreen(uiState = uiState, onBack = { selectedTab = MainTab.Home })
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                    ) {
                        LabExtrasCard(uiState = uiState)
                        Spacer(modifier = Modifier.padding(bottom = 16.dp))
                    }
                }
              } else if (selectedTab == MainTab.History) {
                HistoryScreen(uiState = uiState, onBack = { selectedTab = MainTab.Home })
              } else if (selectedTab == MainTab.Security) {
                SecurityScreen(uiState = uiState, onBack = { selectedTab = MainTab.Home })
              } else if (selectedTab == MainTab.Home) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    MainHero(
                        uiState = uiState,
                        displayText = displayText,
                        onAction = onAction,
                        onOpenLab = { selectedTab = MainTab.Lab },
                        onOpenSecurity = { selectedTab = MainTab.Security }
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                    ) {
                        if (V7Store.cardVisible("diagnostics")) {
                            HomeToolsRow(
                                onTools = { subScreen = "tools" },
                                onDiagnostics = { subScreen = "diagnostics" },
                            )
                        }
                        if (V7Store.cardVisible("history")) {
                            RecentServersCard(
                                onSelectServer = { guid ->
                                    onAction(MainAction.SelectServer(guid))
                                }
                            )
                        }
                        if (V7Store.cardVisible("subscription")) {
                            SubscriptionOverviewCard(
                                onOpen = { subScreen = "subscriptions" }
                            )
                        }
                        if (V7Store.cardVisible("profiles")) {
                            ActiveProfileCard(
                                onOpen = { subScreen = "profiles" }
                            )
                        }
                    }
                }
              } else {
                if (groups.isNotEmpty()) {
                    if (groups.size > 1) {
                        GroupTabBar(
                            groups = groups,
                            selectedTabIndex = pagerState.currentPage.coerceIn(0, groups.lastIndex),
                            mainViewModel = mainViewModel,
                            onTabClick = { targetIndex ->
                                scope.launch {
                                    pagerState.navigateToPageOptimized(
                                        targetPage = targetIndex,
                                        animateAdjacentPage = true
                                    )
                                }
                            }
                        )
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.weight(1f),
                        userScrollEnabled = true,
                        beyondViewportPageCount = 1,
                        key = { page -> groups.getOrNull(page)?.id ?: "group-page-$page" }
                    ) { page ->
                        val group = groups.getOrNull(page) ?: return@HorizontalPager

                        GroupPagerPage(
                            groupId = group.id,
                            mainViewModel = mainViewModel,
                            selectedGuid = selectedGuid,
                            locateTarget = uiState.locateTarget,
                            doubleColumnDisplay = doubleColumnDisplay,
                            searchQuery = searchQuery,
                            lazyListStates = lazyListStates,
                            lazyGridStates = lazyGridStates,
                            onSelectServer = { guid -> onAction(MainAction.SelectServer(guid)) },
                            onEditServer = { guid, profile -> onAction(MainAction.EditServer(guid, profile)) },
                            onShareServer = { guid, profile ->
                                shareTarget = Triple(guid, profile, false)
                            },
                            onMoreServer = { guid, profile ->
                                shareTarget = Triple(guid, profile, true)
                            },
                            onRemoveServer = removeServer,
                            usageInfo = group.usageInfo,
                            groupTitle = group.remarks,
                            onOpenLink = { url -> onAction(MainAction.OpenSubscriptionLink(url)) },
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 8.dp,
                                end = 16.dp,
                                bottom = 32.dp
                            )
                        )
                    }
                }
              }
            }
        }
        }
    }
}

/** v7 home shortcuts: tools hub + diagnostics, glass pills. */
@androidx.compose.runtime.Composable
private fun HomeToolsRow(onTools: () -> Unit, onDiagnostics: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
    ) {
        HomeShortcutCard(
            title = androidx.compose.ui.res.stringResource(com.v2ray.ang.R.string.x_tools),
            subtitle = androidx.compose.ui.res.stringResource(com.v2ray.ang.R.string.x_tools_sub),
            modifier = Modifier.weight(1f),
            onClick = onTools,
        )
        HomeShortcutCard(
            title = androidx.compose.ui.res.stringResource(com.v2ray.ang.R.string.x_diagnostics),
            subtitle = androidx.compose.ui.res.stringResource(com.v2ray.ang.R.string.x_diagnostics_sub),
            modifier = Modifier.weight(1f),
            onClick = onDiagnostics,
        )
    }
}

@androidx.compose.runtime.Composable
private fun HomeShortcutCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    androidx.compose.material3.Surface(
        modifier = modifier.then(
            Modifier.background(androidx.compose.ui.graphics.Color.Transparent)
        ).let { it },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
        ),
        onClick = onClick,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
            androidx.compose.material3.Text(
                title,
                style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
            )
            androidx.compose.material3.Text(
                subtitle,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun ActiveProfileCard(onOpen: () -> Unit) {
    val active = remember { V7Store.profiles().firstOrNull { it.id == V7Store.activeProfileId() } }
    HomeShortcutCard(
        title = "پروفایل هوشمند: " + (active?.name ?: "انتخاب نشده"),
        subtitle = "برای تغییر پروفایل بزن",
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
    )
}

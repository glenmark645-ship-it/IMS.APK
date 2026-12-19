package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AccountEntity
import com.example.ui.components.AccountAvatar
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.BluetoothSyncScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.MaterialsScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.CobaltDark
import com.example.ui.theme.CobaltDeep
import com.example.ui.theme.CobaltPrimary
import com.example.util.BtConnectionState
import com.example.util.BtStatusUi
import com.example.util.QrHelper

private data class NavDestination(
    val tab: InventoryTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val destinations = listOf(
    NavDestination(
        tab = InventoryTab.SCAN,
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Rounded.QrCodeScanner,
        unselectedIcon = Icons.Outlined.QrCodeScanner,
        testTag = "nav_scan",
    ),
    NavDestination(
        tab = InventoryTab.MATERIALS,
        labelRes = R.string.nav_materials,
        selectedIcon = Icons.Rounded.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_materials",
    ),
    NavDestination(
        tab = InventoryTab.LOGS,
        labelRes = R.string.nav_logs,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_logs",
    ),
    NavDestination(
        tab = InventoryTab.ACCOUNTS,
        labelRes = R.string.nav_accounts,
        selectedIcon = Icons.Rounded.Group,
        unselectedIcon = Icons.Outlined.Group,
        testTag = "nav_accounts",
    ),
    NavDestination(
        tab = InventoryTab.SYNC,
        labelRes = R.string.nav_sync,
        selectedIcon = Icons.Rounded.Bluetooth,
        unselectedIcon = Icons.Outlined.Bluetooth,
        testTag = "nav_sync",
    ),
)

@Composable
fun InventoryApp(
    viewModel: InventoryViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short,
                    )
                }
                is UiEvent.ShowExportDone -> {
                    val res = event.result
                    val snackRes = snackbarHostState.showSnackbar(
                        message = res.message,
                        actionLabel = if (res.success && res.fileUri != null) "Share" else null,
                        duration = SnackbarDuration.Long,
                    )
                    if (snackRes == SnackbarResult.ActionPerformed && res.fileUri != null) {
                        QrHelper.shareFile(
                            context = context,
                            uri = res.fileUri,
                            mimeType = res.mimeType,
                            title = "Share file",
                        )
                    }
                }
            }
        }
    }

    if (!state.isLoaded) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val currentUser = state.currentUser

    if (currentUser == null) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            LoginScreen(
                accounts = state.accounts,
                onLogin = viewModel::login,
                modifier = Modifier.padding(innerPadding),
            )
        }
        return
    }

    // Back handler returns secondary tabs to Scan tab before exiting app
    BackHandler(enabled = state.activeTab != InventoryTab.SCAN) {
        viewModel.selectTab(InventoryTab.SCAN)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                InventoryTopHeader(
                    currentUser = currentUser,
                    btStatus = state.btStatus,
                    onQuickSyncClick = { viewModel.selectTab(InventoryTab.SYNC) },
                    onLogoutClick = viewModel::logout,
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                    ) {
                        destinations.forEach { dest ->
                            val selected = state.activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        destinations.forEach { dest ->
                            val selected = state.activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Crossfade(
                        targetState = state.activeTab,
                        label = "inventory_tab_transition",
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                    ) { tab ->
                        when (tab) {
                            InventoryTab.SCAN -> ScanScreen(
                                currentUser = currentUser,
                                materials = state.materials,
                                selectedMaterialId = state.selectedMaterialId,
                                scannerStatus = state.scannerStatus,
                                isCameraOpen = state.isCameraOpen,
                                onToggleCamera = viewModel::toggleCamera,
                                onCodeScanned = viewModel::onCodeScanned,
                                onLookupCode = viewModel::lookupMaterialCode,
                                onSelectMaterial = viewModel::selectMaterial,
                                onStockIn = viewModel::stockIn,
                                onStockOut = viewModel::stockOut,
                            )
                            InventoryTab.MATERIALS -> MaterialsScreen(
                                currentUser = currentUser,
                                materials = state.materials,
                                onAddMaterial = viewModel::addMaterial,
                                onUpdateMaterial = viewModel::updateMaterial,
                                onDeleteMaterial = viewModel::deleteMaterial,
                                onExportPdf = { viewModel.exportMaterialsPdf(context) },
                                onSaveQrPng = { code -> viewModel.saveQrPng(context, code) },
                            )
                            InventoryTab.LOGS -> LogsScreen(
                                logs = state.logs,
                                onExportPdf = { viewModel.exportLogsPdf(context) },
                            )
                            InventoryTab.ACCOUNTS -> AccountsScreen(
                                currentUser = currentUser,
                                accounts = state.accounts,
                                onUpdateMyPhoto = { uri -> viewModel.updateMyAccountPhoto(context, uri) },
                                onSaveAccount = viewModel::saveAccountCredentials,
                                onResetAccount = viewModel::resetSingleAccount,
                                onResetAllAccounts = viewModel::resetAllAccounts,
                            )
                            InventoryTab.SYNC -> BluetoothSyncScreen(
                                btStatus = state.btStatus,
                                selectedDeviceAddress = state.selectedBtDeviceAddress,
                                requiredPermissions = viewModel.bluetoothSync.requiredPermissions(),
                                hasConnectPermission = viewModel.bluetoothSync.hasConnectPermission(),
                                onRefreshDevices = viewModel::refreshBtDevices,
                                onSelectDevice = viewModel::selectBtDevice,
                                onToggleHostMode = viewModel::toggleBtHostMode,
                                onSyncNow = viewModel::syncWithSelectedBtDevice,
                                onExportBackupUri = { uri -> viewModel.exportBackupToUri(context, uri) },
                                onImportBackupUri = { uri -> viewModel.importBackupFromUri(context, uri) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryTopHeader(
    currentUser: AccountEntity,
    btStatus: BtStatusUi,
    onQuickSyncClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(CobaltDeep, CobaltDark, CobaltPrimary),
                ),
            )
            .drawBehind {
                val step = 30.dp.toPx()
                val lineColor = Color.White.copy(alpha = 0.055f)
                var x = 0f
                while (x < size.width) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
            }
            .statusBarsPadding()
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                AccountAvatar(
                    account = currentUser,
                    size = 38.dp,
                    borderWidth = 2.dp,
                )
                Column {
                    Text(
                        text = currentUser.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (currentUser.isAdmin) {
                            stringResource(R.string.role_admin_desc)
                        } else {
                            stringResource(R.string.role_staff_desc)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val badgeLabel = when (btStatus.state) {
                    BtConnectionState.HOSTING -> stringResource(R.string.bt_badge_host)
                    BtConnectionState.SYNCING -> stringResource(R.string.bt_badge_syncing)
                    else -> stringResource(R.string.bt_badge_offline)
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (btStatus.isHostActive) Color(0xFF16A34A) else Color.White.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
                IconButton(
                    onClick = onQuickSyncClick,
                    modifier = Modifier.testTag("top_sync_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = stringResource(R.string.action_sync),
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }
                IconButton(
                    onClick = onLogoutClick,
                    modifier = Modifier.testTag("logout_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = stringResource(R.string.action_logout),
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}

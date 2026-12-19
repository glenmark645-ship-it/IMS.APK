package com.example.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalStockColors
import com.example.util.BtConnectionState
import com.example.util.BtStatusUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluetoothSyncScreen(
    btStatus: BtStatusUi,
    selectedDeviceAddress: String,
    requiredPermissions: Array<String>,
    hasConnectPermission: Boolean,
    onRefreshDevices: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onToggleHostMode: () -> Unit,
    onSyncNow: () -> Unit,
    onExportBackupUri: (Uri) -> Unit,
    onImportBackupUri: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stockColors = LocalStockColors.current
    var dropdownExpanded by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        onRefreshDevices()
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onExportBackupUri(uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportBackupUri(uri)
    }

    val selectedDevice = btStatus.pairedDevices.find { it.address == selectedDeviceAddress }
        ?: btStatus.pairedDevices.firstOrNull()

    val statusBg = when (btStatus.state) {
        BtConnectionState.HOSTING, BtConnectionState.SUCCESS -> stockColors.stockInContainer
        BtConnectionState.ERROR -> stockColors.stockOutContainer
        BtConnectionState.SYNCING -> MaterialTheme.colorScheme.primaryContainer
        BtConnectionState.UNAVAILABLE -> stockColors.warningContainer
        BtConnectionState.IDLE -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val statusFg = when (btStatus.state) {
        BtConnectionState.HOSTING, BtConnectionState.SUCCESS -> stockColors.onStockInContainer
        BtConnectionState.ERROR -> stockColors.onStockOutContainer
        BtConnectionState.SYNCING -> MaterialTheme.colorScheme.onPrimaryContainer
        BtConnectionState.UNAVAILABLE -> stockColors.onWarningContainer
        BtConnectionState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Card 1: Bluetooth Wireless Sync
        SectionCard {
            SectionHeader(
                title = stringResource(R.string.sync_title),
                icon = Icons.Rounded.Bluetooth,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.sync_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = statusBg,
                border = BorderStroke(1.dp, statusFg.copy(alpha = 0.2f)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = when (btStatus.state) {
                            BtConnectionState.HOSTING -> Icons.Rounded.BluetoothSearching
                            BtConnectionState.SUCCESS -> Icons.Rounded.BluetoothConnected
                            else -> Icons.Rounded.Bluetooth
                        },
                        contentDescription = null,
                        tint = statusFg,
                    )
                    Column {
                        Text(
                            text = "Bluetooth Status",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusFg,
                        )
                        Text(
                            text = btStatus.message,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusFg,
                        )
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasConnectPermission && requiredPermissions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { btPermissionLauncher.launch(requiredPermissions) },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_bt_permission_button"),
                ) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ibigay ang Bluetooth Permission")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasConnectPermission) {
                        btPermissionLauncher.launch(requiredPermissions)
                    } else {
                        onToggleHostMode()
                    }
                },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (btStatus.isHostActive) stockColors.stockOut else stockColors.stockIn,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("toggle_bt_host_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BluetoothSearching,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (btStatus.isHostActive) {
                        stringResource(R.string.sync_stop_host)
                    } else {
                        stringResource(R.string.sync_start_host)
                    },
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = {
                        if (btStatus.pairedDevices.isNotEmpty()) dropdownExpanded = !dropdownExpanded
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = selectedDevice?.let { "${it.name} (${it.address})" }
                            ?: "-- Piliin ang Admin Phone --",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.sync_select_device)) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                    ) {
                        btStatus.pairedDevices.forEach { device ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(device.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(device.address, style = CodeTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                onClick = {
                                    onSelectDevice(device.address)
                                    dropdownExpanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onRefreshDevices,
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("refresh_bt_devices_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "I-refresh ang paired Bluetooth devices",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasConnectPermission) {
                        btPermissionLauncher.launch(requiredPermissions)
                    } else {
                        onSyncNow()
                    }
                },
                enabled = btStatus.state != BtConnectionState.SYNCING,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sync_bt_now_button"),
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sync_now_button), fontWeight = FontWeight.Bold)
            }
        }

        // Card 2: Offline JSON File Backup & Restore
        SectionCard {
            SectionHeader(
                title = stringResource(R.string.sync_backup_title),
                icon = Icons.Rounded.FolderZip,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Alternatibong offline transfer: i-export o i-import ang kumpletong JSON file (kasama ang materials, logs, accounts, at photos).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        exportJsonLauncher.launch("MaterialInventory_Backup_${System.currentTimeMillis()}.json")
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_backup_button"),
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sync_export_json))
                }
                Button(
                    onClick = {
                        importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_backup_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sync_import_json))
                }
            }
        }

        // Quick pairing instructions
        SectionCard {
            Text(
                text = "Paano mag-sync sa Bluetooth:",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "1. I-pair muna ang Admin Phone at Staff Phone sa Android Bluetooth settings.\n" +
                    "2. Sa Admin Phone, pindutin ang Start Admin Host Mode.\n" +
                    "3. Sa Staff Phone, piliin ang Admin Phone sa dropdown at pindutin ang Sync Ngayon.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

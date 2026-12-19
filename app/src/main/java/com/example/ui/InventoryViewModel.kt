package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountEntity
import com.example.data.InventoryDatabase
import com.example.data.InventoryLogEntity
import com.example.data.InventoryRepository
import com.example.data.MaterialEntity
import com.example.data.SyncPayloadCodec
import com.example.data.TransactionResult
import com.example.data.TransactionType
import com.example.util.BluetoothSyncManager
import com.example.util.BtStatusUi
import com.example.util.ExportResult
import com.example.util.ImageHelper
import com.example.util.PdfReportHelper
import com.example.util.QrHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class InventoryTab {
    SCAN,
    MATERIALS,
    LOGS,
    ACCOUNTS,
    SYNC,
}

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
    data class ShowExportDone(val result: ExportResult) : UiEvent
}

data class InventoryUiState(
    val isLoaded: Boolean = false,
    val currentUser: AccountEntity? = null,
    val activeTab: InventoryTab = InventoryTab.SCAN,
    val accounts: List<AccountEntity> = emptyList(),
    val materials: List<MaterialEntity> = emptyList(),
    val logs: List<InventoryLogEntity> = emptyList(),
    val selectedMaterialId: String? = null,
    val scannerStatus: String = "Itapat ang camera sa QR Code o Barcode ng material…",
    val isCameraOpen: Boolean = false,
    val btStatus: BtStatusUi = BtStatusUi(),
    val selectedBtDeviceAddress: String = "",
)

class InventoryViewModel(application: Application) : AndroidViewModel(application) {
    private val db = InventoryDatabase.getInstance(application)
    private val repository = InventoryRepository(db.inventoryDao())

    private val _currentUserId = MutableStateFlow<String?>(null)
    private val _activeTab = MutableStateFlow(InventoryTab.SCAN)
    private val _selectedMaterialId = MutableStateFlow<String?>(null)
    private val _scannerStatus = MutableStateFlow("Itapat ang camera sa QR Code o Barcode ng material…")
    private val _isCameraOpen = MutableStateFlow(false)
    private val _selectedBtDeviceAddress = MutableStateFlow("")
    private val _isLoaded = MutableStateFlow(false)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val bluetoothSync = BluetoothSyncManager(
        context = application,
        scope = viewModelScope,
        onPayloadReceived = { jsonStr ->
            handleIncomingSyncJson(jsonStr, source = "Bluetooth")
        },
    )

    val uiState: StateFlow<InventoryUiState> = combine(
        _isLoaded,
        _currentUserId,
        _activeTab,
        repository.accountsFlow,
        repository.materialsFlow,
        repository.logsFlow,
        _selectedMaterialId,
        _scannerStatus,
        _isCameraOpen,
        bluetoothSync.status,
        _selectedBtDeviceAddress,
    ) { values ->
        val loaded = values[0] as Boolean
        val userId = values[1] as String?
        val tab = values[2] as InventoryTab
        @Suppress("UNCHECKED_CAST")
        val accounts = values[3] as List<AccountEntity>
        @Suppress("UNCHECKED_CAST")
        val materials = values[4] as List<MaterialEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[5] as List<InventoryLogEntity>
        val selectedId = values[6] as String?
        val scanStatus = values[7] as String
        val camOpen = values[8] as Boolean
        val btStatus = values[9] as BtStatusUi
        val btAddr = values[10] as String

        val resolvedSelectedId = when {
            selectedId != null && materials.any { it.id == selectedId } -> selectedId
            else -> materials.firstOrNull()?.id
        }
        val activeUser = userId?.let { id -> accounts.find { it.id == id } }

        InventoryUiState(
            isLoaded = loaded,
            currentUser = activeUser,
            activeTab = tab,
            accounts = accounts,
            materials = materials,
            logs = logs,
            selectedMaterialId = resolvedSelectedId,
            scannerStatus = scanStatus,
            isCameraOpen = camOpen,
            btStatus = btStatus,
            selectedBtDeviceAddress = btAddr.ifBlank { btStatus.pairedDevices.firstOrNull()?.address.orEmpty() },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InventoryUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _isLoaded.value = true
        }
    }

    fun selectTab(tab: InventoryTab) {
        _activeTab.value = tab
        if (tab != InventoryTab.SCAN) {
            _isCameraOpen.value = false
        }
        if (tab == InventoryTab.SYNC) {
            bluetoothSync.refreshState()
        }
    }

    fun login(accountId: String, password: String): Boolean {
        val acc = uiState.value.accounts.find { it.id == accountId } ?: return false
        return if (acc.password == password) {
            _currentUserId.value = acc.id
            _activeTab.value = InventoryTab.SCAN
            _scannerStatus.value = "Itapat ang camera sa QR Code o Barcode ng material…"
            true
        } else {
            _events.tryEmit(UiEvent.ShowMessage("Maling password! Pakisubukan muli.", isError = true))
            false
        }
    }

    fun logout() {
        _isCameraOpen.value = false
        _currentUserId.value = null
        _activeTab.value = InventoryTab.SCAN
    }

    fun selectMaterial(materialId: String) {
        _selectedMaterialId.value = materialId
    }

    fun toggleCamera(open: Boolean) {
        _isCameraOpen.value = open
        if (open) {
            _scannerStatus.value = "Naghahanap ng QR Code o Barcode…"
        }
    }

    fun onCodeScanned(rawCode: String) {
        val code = rawCode.trim()
        val found = uiState.value.materials.find {
            it.code.equals(code, ignoreCase = true) || it.id == code
        }
        if (found != null) {
            _selectedMaterialId.value = found.id
            _scannerStatus.value = "Na-scan: ${found.code} — ${found.name}"
            _isCameraOpen.value = false
            _events.tryEmit(UiEvent.ShowMessage("Napili: ${found.code} (${found.name})"))
        } else {
            _scannerStatus.value = "Hindi nakita ang code: $code"
        }
    }

    fun lookupMaterialCode(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return
        onCodeScanned(code)
    }

    fun recordTransaction(type: String, quantityText: String) {
        val user = uiState.value.currentUser ?: return
        val matId = uiState.value.selectedMaterialId
        if (matId == null) {
            _events.tryEmit(UiEvent.ShowMessage("Pumili muna ng material.", isError = true))
            return
        }
        val qty = quantityText.trim().toIntOrNull() ?: 0
        if (qty <= 0) {
            _events.tryEmit(UiEvent.ShowMessage("Ilagay ang tamang bilang (1 o higit pa).", isError = true))
            return
        }
        viewModelScope.launch {
            when (val result = repository.recordStockTransaction(matId, type, qty, user)) {
                is TransactionResult.Success -> _events.emit(UiEvent.ShowMessage(result.message))
                is TransactionResult.Error -> _events.emit(UiEvent.ShowMessage(result.message, isError = true))
            }
        }
    }

    fun stockIn(quantityText: String) = recordTransaction(TransactionType.IN, quantityText)
    fun stockOut(quantityText: String) = recordTransaction(TransactionType.OUT, quantityText)

    fun addMaterial(
        code: String,
        name: String,
        unit: String,
        initialStockText: String,
        photoBase64: String,
        onSuccess: () -> Unit,
    ) {
        if (uiState.value.currentUser?.isAdmin != true) return
        val stock = initialStockText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
        viewModelScope.launch {
            when (val result = repository.addMaterial(code, name, unit, stock, photoBase64)) {
                is TransactionResult.Success -> {
                    _events.emit(UiEvent.ShowMessage(result.message))
                    onSuccess()
                }
                is TransactionResult.Error -> _events.emit(UiEvent.ShowMessage(result.message, isError = true))
            }
        }
    }

    fun updateMaterial(
        id: String,
        code: String,
        name: String,
        unit: String,
        stockText: String,
        photoBase64: String,
        onSuccess: () -> Unit,
    ) {
        if (uiState.value.currentUser?.isAdmin != true) return
        val stock = stockText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
        viewModelScope.launch {
            when (val result = repository.updateMaterial(id, code, name, unit, stock, photoBase64)) {
                is TransactionResult.Success -> {
                    _events.emit(UiEvent.ShowMessage(result.message))
                    onSuccess()
                }
                is TransactionResult.Error -> _events.emit(UiEvent.ShowMessage(result.message, isError = true))
            }
        }
    }

    fun deleteMaterial(id: String, onSuccess: () -> Unit) {
        if (uiState.value.currentUser?.isAdmin != true) return
        viewModelScope.launch {
            repository.deleteMaterial(id)
            _events.emit(UiEvent.ShowMessage("Nabura na ang material."))
            onSuccess()
        }
    }

    fun updateMyAccountPhoto(context: Context, uri: Uri) {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            val base64 = ImageHelper.compressUriToBase64(context, uri, maxDimension = 180, quality = 72)
            if (base64.isBlank()) {
                _events.emit(UiEvent.ShowMessage("Hindi mabasa ang napiling photo.", isError = true))
                return@launch
            }
            repository.updateAccountPhoto(user.id, base64)
            _events.emit(UiEvent.ShowMessage("Na-update na ang iyong account photo!"))
        }
    }

    fun saveAccountCredentials(accountId: String, newName: String, newPassword: String) {
        if (uiState.value.currentUser?.isAdmin != true) return
        viewModelScope.launch {
            val res = repository.updateAccountCredentials(accountId, newName, newPassword)
            res.fold(
                onSuccess = { _events.emit(UiEvent.ShowMessage("Na-save na ang pagbabago sa ${it.defaultName}!")) },
                onFailure = { _events.emit(UiEvent.ShowMessage(it.message ?: "Error sa pag-save.", isError = true)) },
            )
        }
    }

    fun resetSingleAccount(accountId: String) {
        if (uiState.value.currentUser?.isAdmin != true) return
        viewModelScope.launch {
            val updated = repository.resetSingleAccount(accountId)
            if (updated != null) {
                _events.emit(UiEvent.ShowMessage("Na-reset na sa default ang ${updated.defaultName}."))
            }
        }
    }

    fun resetAllAccounts() {
        if (uiState.value.currentUser?.isAdmin != true) return
        viewModelScope.launch {
            repository.resetAllAccounts()
            _events.emit(UiEvent.ShowMessage("Na-reset na ang lahat ng accounts!"))
        }
    }

    fun exportMaterialsPdf(context: Context) {
        viewModelScope.launch {
            val result = PdfReportHelper.exportMaterialsPdf(context, uiState.value.materials)
            _events.emit(UiEvent.ShowExportDone(result))
        }
    }

    fun exportLogsPdf(context: Context) {
        viewModelScope.launch {
            val result = PdfReportHelper.exportLogsPdf(context, uiState.value.logs)
            _events.emit(UiEvent.ShowExportDone(result))
        }
    }

    fun saveQrPng(context: Context, code: String) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                QrHelper.generateQrBitmap(code, sizePx = 640)
            }
            if (bitmap == null) {
                _events.emit(UiEvent.ShowMessage("Hindi magawa ang QR image.", isError = true))
                return@launch
            }
            val result = QrHelper.saveQrPng(context, code, bitmap)
            _events.emit(UiEvent.ShowExportDone(result))
        }
    }

    // --- Bluetooth & Offline Backup ---
    fun selectBtDevice(address: String) {
        _selectedBtDeviceAddress.value = address
    }

    fun refreshBtDevices() {
        bluetoothSync.refreshState()
    }

    fun toggleBtHostMode() {
        if (bluetoothSync.status.value.isHostActive) {
            bluetoothSync.stopHostMode()
        } else {
            bluetoothSync.startHostMode {
                SyncPayloadCodec.encode(repository.exportPayload())
            }
        }
    }

    fun syncWithSelectedBtDevice() {
        viewModelScope.launch {
            val addr = uiState.value.selectedBtDeviceAddress
            val payloadJson = SyncPayloadCodec.encode(repository.exportPayload())
            bluetoothSync.syncWithDevice(addr, payloadJson)
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = SyncPayloadCodec.encode(repository.exportPayload())
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                _events.emit(UiEvent.ShowMessage("Matagumpay na na-save ang JSON backup!"))
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Hindi ma-save ang backup: ${e.localizedMessage ?: "Error"}", isError = true))
            }
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (json.isNullOrBlank()) {
                    _events.emit(UiEvent.ShowMessage("Walang laman ang napiling file.", isError = true))
                    return@launch
                }
                handleIncomingSyncJson(json, source = "JSON Backup")
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Hindi mabasa ang backup file.", isError = true))
            }
        }
    }

    private suspend fun handleIncomingSyncJson(jsonStr: String, source: String) {
        SyncPayloadCodec.decode(jsonStr).fold(
            onSuccess = { payload ->
                repository.importPayload(payload)
                _events.emit(
                    UiEvent.ShowMessage("Matagumpay ang $source sync! (${payload.materials.size} items, ${payload.logs.size} logs)"),
                )
            },
            onFailure = {
                _events.emit(UiEvent.ShowMessage("May error sa natanggap na $source data.", isError = true))
            },
        )
    }

    override fun onCleared() {
        super.onCleared()
        bluetoothSync.release()
    }
}

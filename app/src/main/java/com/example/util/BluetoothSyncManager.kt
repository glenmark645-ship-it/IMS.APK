package com.example.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.UUID

data class PairedBtDevice(
    val name: String,
    val address: String,
)

enum class BtConnectionState {
    IDLE,
    HOSTING,
    SYNCING,
    SUCCESS,
    ERROR,
    UNAVAILABLE,
}

data class BtStatusUi(
    val state: BtConnectionState = BtConnectionState.IDLE,
    val message: String = "Handa para sa offline Bluetooth sync",
    val isHostActive: Boolean = false,
    val isBluetoothSupported: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val pairedDevices: List<PairedBtDevice> = emptyList(),
)

class BluetoothSyncManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onPayloadReceived: suspend (String) -> Unit,
) {
    private val appUuid: UUID = UUID.fromString("8f8c4f10-5c3b-4c4e-9d1a-6a8f1b2c3d4e")
    private val serviceName = "MaterialInventoryProSync"

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _status = MutableStateFlow(BtStatusUi())
    val status: StateFlow<BtStatusUi> = _status.asStateFlow()

    private var serverSocket: BluetoothServerSocket? = null
    private var hostJob: Job? = null
    private var clientJob: Job? = null

    init {
        refreshState()
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                android.Manifest.permission.BLUETOOTH_CONNECT,
                android.Manifest.permission.BLUETOOTH_SCAN,
            )
        } else {
            emptyArray()
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshState() {
        val btAdapter = adapter
        if (btAdapter == null) {
            _status.value = BtStatusUi(
                state = BtConnectionState.UNAVAILABLE,
                message = "Walang Bluetooth hardware sa device na ito. Gamitin ang JSON Backup sa ibaba.",
                isBluetoothSupported = false,
                isBluetoothEnabled = false,
            )
            return
        }
        val enabled = try {
            btAdapter.isEnabled
        } catch (_: SecurityException) {
            false
        }
        val devices = if (enabled && hasConnectPermission()) {
            try {
                btAdapter.bondedDevices
                    ?.map { d -> PairedBtDevice(d.name ?: "Paired Device", d.address) }
                    ?.sortedBy { it.name }
                    ?: emptyList()
            } catch (_: SecurityException) {
                emptyList()
            }
        } else {
            emptyList()
        }

        val current = _status.value
        val msg = when {
            !enabled -> "Naka-off ang Bluetooth. I-on ito sa device settings bago mag-sync."
            !hasConnectPermission() -> "Kinakailangan ang Bluetooth permission para makita ang paired devices."
            current.isHostActive -> "Admin Host Mode Active — Naghihintay ng Staff Sync…"
            devices.isEmpty() -> "Walang naka-pair na device. I-pair muna ang Admin phone sa Bluetooth settings."
            else -> "${devices.size} paired device ang handa para sa sync."
        }
        _status.value = current.copy(
            isBluetoothSupported = true,
            isBluetoothEnabled = enabled,
            pairedDevices = devices,
            message = if (current.state == BtConnectionState.SUCCESS || current.state == BtConnectionState.SYNCING) {
                current.message
            } else {
                msg
            },
            state = when {
                !enabled -> BtConnectionState.IDLE
                current.isHostActive -> BtConnectionState.HOSTING
                current.state == BtConnectionState.UNAVAILABLE -> BtConnectionState.IDLE
                else -> current.state
            },
        )
    }

    @SuppressLint("MissingPermission")
    fun startHostMode(providePayloadJson: suspend () -> String) {
        val btAdapter = adapter
        if (btAdapter == null) {
            _status.value = _status.value.copy(
                state = BtConnectionState.UNAVAILABLE,
                message = "Walang Bluetooth hardware sa device na ito.",
            )
            return
        }
        if (!hasConnectPermission()) {
            _status.value = _status.value.copy(
                state = BtConnectionState.ERROR,
                message = "Ibigay muna ang Bluetooth permission.",
            )
            return
        }
        if (!btAdapter.isEnabled) {
            _status.value = _status.value.copy(
                state = BtConnectionState.ERROR,
                message = "I-on muna ang Bluetooth ng device.",
            )
            return
        }

        stopHostMode()
        hostJob = scope.launch(Dispatchers.IO) {
            try {
                val server = btAdapter.listenUsingRfcommWithServiceRecord(serviceName, appUuid)
                serverSocket = server
                _status.value = _status.value.copy(
                    state = BtConnectionState.HOSTING,
                    isHostActive = true,
                    message = "Admin Host Mode Active — Naghihintay ng Staff Sync…",
                )
                while (serverSocket != null) {
                    val socket = server.accept() ?: break
                    handleIncomingClient(socket, providePayloadJson)
                }
            } catch (e: IOException) {
                if (_status.value.isHostActive) {
                    _status.value = _status.value.copy(
                        state = BtConnectionState.IDLE,
                        isHostActive = false,
                        message = "Na-stop ang Admin Host Mode.",
                    )
                }
            } catch (e: SecurityException) {
                _status.value = _status.value.copy(
                    state = BtConnectionState.ERROR,
                    isHostActive = false,
                    message = "Kulangan ng Bluetooth permission.",
                )
            }
        }
    }

    fun stopHostMode() {
        hostJob?.cancel()
        hostJob = null
        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        serverSocket = null
        _status.value = _status.value.copy(
            isHostActive = false,
            state = if (_status.value.state == BtConnectionState.HOSTING) BtConnectionState.IDLE else _status.value.state,
            message = "Naka-stop ang Admin Host Mode.",
        )
    }

    @SuppressLint("MissingPermission")
    fun syncWithDevice(address: String, payloadJson: String) {
        val btAdapter = adapter
        if (btAdapter == null || !hasConnectPermission() || !btAdapter.isEnabled) {
            _status.value = _status.value.copy(
                state = BtConnectionState.ERROR,
                message = "Siguraduhing naka-on at may Bluetooth permission ang device.",
            )
            return
        }
        if (address.isBlank()) {
            _status.value = _status.value.copy(
                state = BtConnectionState.ERROR,
                message = "Pumili muna ng Admin Phone sa listahan.",
            )
            return
        }

        clientJob?.cancel()
        clientJob = scope.launch(Dispatchers.IO) {
            var socket: BluetoothSocket? = null
            try {
                _status.value = _status.value.copy(
                    state = BtConnectionState.SYNCING,
                    message = "Kumokonekta at nagpapadala ng data sa Admin Phone…",
                )
                val device: BluetoothDevice = btAdapter.getRemoteDevice(address)
                socket = device.createRfcommSocketToServiceRecord(appUuid)
                try {
                    btAdapter.cancelDiscovery()
                } catch (_: SecurityException) {
                }
                socket.connect()

                val out = DataOutputStream(socket.outputStream)
                val bytes = payloadJson.toByteArray(Charsets.UTF_8)
                out.writeInt(bytes.size)
                out.write(bytes)
                out.flush()

                // Receive authoritative response snapshot from Admin host
                val input = DataInputStream(socket.inputStream)
                val ackSize = input.readInt()
                if (ackSize in 1..20_000_000) {
                    val ackBytes = ByteArray(ackSize)
                    input.readFully(ackBytes)
                    val ackJson = String(ackBytes, Charsets.UTF_8)
                    onPayloadReceived(ackJson)
                }

                _status.value = _status.value.copy(
                    state = BtConnectionState.SUCCESS,
                    message = "Matagumpay ang Bluetooth sync sa Admin Phone!",
                )
            } catch (e: IOException) {
                _status.value = _status.value.copy(
                    state = BtConnectionState.ERROR,
                    message = "Hindi makakonekta. Siguraduhing naka-Start Admin Host Mode ang Admin Phone.",
                )
            } catch (e: SecurityException) {
                _status.value = _status.value.copy(
                    state = BtConnectionState.ERROR,
                    message = "Kinakailangan ang Bluetooth permission.",
                )
            } finally {
                try {
                    socket?.close()
                } catch (_: IOException) {
                }
            }
        }
    }

    private suspend fun handleIncomingClient(
        socket: BluetoothSocket,
        providePayloadJson: suspend () -> String,
    ) {
        try {
            val input = DataInputStream(socket.inputStream)
            val size = input.readInt()
            if (size in 1..20_000_000) {
                val buffer = ByteArray(size)
                input.readFully(buffer)
                val receivedJson = String(buffer, Charsets.UTF_8)
                onPayloadReceived(receivedJson)
            }

            // Reply with latest canonical state after import
            val latestJson = providePayloadJson()
            val out = DataOutputStream(socket.outputStream)
            val replyBytes = latestJson.toByteArray(Charsets.UTF_8)
            out.writeInt(replyBytes.size)
            out.write(replyBytes)
            out.flush()

            _status.value = _status.value.copy(
                state = BtConnectionState.SUCCESS,
                isHostActive = true,
                message = "Matagumpay na natanggap ang Bluetooth sync mula sa Staff!",
            )
        } catch (_: IOException) {
            _status.value = _status.value.copy(
                state = BtConnectionState.HOSTING,
                isHostActive = true,
                message = "Naputol ang koneksyon. Naghihintay muli ng Staff Sync…",
            )
        } finally {
            try {
                socket.close()
            } catch (_: IOException) {
            }
        }
    }

    fun release() {
        clientJob?.cancel()
        stopHostMode()
    }
}

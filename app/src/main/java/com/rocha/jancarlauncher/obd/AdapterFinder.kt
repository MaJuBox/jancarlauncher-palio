package com.rocha.jancarlauncher.obd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Busca e pareamento de adaptadores Bluetooth para a tela OBD Cliente. Só procura e pareia (o socket do OBD é do
 * [ObdClient]). Quem usa chama [release] ao sair da tela. A busca para sozinha em [SEARCH_MS]. Não testável na JVM:
 * validado no carro.
 */
@SuppressLint("MissingPermission")
class AdapterFinder(context: Context) {
    data class State(
        val searching: Boolean = false,
        val found: List<Found> = emptyList(),
        /** Endereço que está pareando agora. */
        val pairing: String? = null,
        val message: String? = null,
    )

    private val app = context.applicationContext
    @Suppress("DEPRECATION")
    private val bt: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val handler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    private var registered = false

    private val stop = Runnable { stopSearch() }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                BluetoothDevice.ACTION_FOUND -> device(i)?.let { add(Found(name(it), it.address, it.bondState == BluetoothDevice.BOND_BONDED)) }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> _state.value = _state.value.copy(searching = false)
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val d = device(i) ?: return
                    when (i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)) {
                        BluetoothDevice.BOND_BONDED -> {
                            add(Found(name(d), d.address, true))
                            _state.value = _state.value.copy(pairing = null, message = null)
                        }
                        BluetoothDevice.BOND_NONE ->
                            if (_state.value.pairing == d.address) _state.value = _state.value.copy(pairing = null, message = "Pareamento recusado")
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun device(i: Intent): BluetoothDevice? =
        i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

    private fun name(d: BluetoothDevice): String? = try { d.name } catch (_: SecurityException) { null }

    private fun add(f: Found) {
        val others = _state.value.found.filterNot { it.address == f.address }
        _state.value = _state.value.copy(found = AdapterChoice.order(others + f, null))
    }

    private fun register() {
        if (registered) return
        app.registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            },
        )
        registered = true
    }

    /** Aparelhos já pareados com a central. */
    fun bonded(): List<Found> = try {
        bt?.bondedDevices.orEmpty().map { Found(name(it), it.address, true) }.let { AdapterChoice.order(it, null) }
    } catch (_: SecurityException) { emptyList() }

    fun startSearch() {
        val adapter = bt
        when {
            adapter == null || !adapter.isEnabled -> { _state.value = _state.value.copy(message = "Bluetooth desligado"); return }
            app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED -> {
                _state.value = _state.value.copy(message = "Sem permissão de localização: veja docs/INSTALL.md §5.1")
                return
            }
        }
        register()
        runCatching { adapter.cancelDiscovery() }
        _state.value = State(searching = true)
        if (!adapter.startDiscovery()) {
            _state.value = State(message = "Não foi possível iniciar a busca")
            return
        }
        handler.removeCallbacks(stop)
        handler.postDelayed(stop, SEARCH_MS)
    }

    fun stopSearch() {
        handler.removeCallbacks(stop)
        runCatching { bt?.cancelDiscovery() }
        _state.value = _state.value.copy(searching = false)
    }

    fun pair(address: String) {
        val adapter = bt ?: return
        register()
        runCatching { adapter.cancelDiscovery() }
        val d = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return
        if (d.bondState == BluetoothDevice.BOND_BONDED) return
        _state.value = _state.value.copy(searching = false, pairing = address, message = null)
        if (!d.createBond()) {
            Log.w(TAG, "createBond recusado para $address")
            _state.value = _state.value.copy(pairing = null, message = "Pareamento recusado")
        }
    }

    fun release() {
        stopSearch()
        if (registered) runCatching { app.unregisterReceiver(receiver) }
        registered = false
    }

    private companion object {
        const val TAG = "AdapterFinder"
        const val SEARCH_MS = 12_000L
    }
}

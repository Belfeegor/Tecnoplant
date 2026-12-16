package cl.inacap.tecnoplant

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.UUID

/** Cliente Bluetooth clásico (SPP) para el módulo HC-05. */
class BtClient {
    private var socket: BluetoothSocket? = null
    private var reader: BufferedReader? = null
    private var out: OutputStream? = null

    val conectado: Boolean get() = socket?.isConnected == true

    @SuppressLint("MissingPermission") // el permiso se solicita en tiempo de ejecución antes de llamar
    suspend fun conectar(device: BluetoothDevice): String? = withContext(Dispatchers.IO) {
        try {
            cerrar()
            val s = device.createRfcommSocketToServiceRecord(SPP_UUID)
            s.connect()
            socket = s
            reader = BufferedReader(InputStreamReader(s.inputStream))
            out = s.outputStream
            null
        } catch (e: Exception) {
            cerrar()
            "No se pudo conectar: ${e.message}"
        }
    }

    /** Bloquea hasta recibir una línea completa. Devuelve null si se cae la conexión. */
    suspend fun leerLinea(): String? = withContext(Dispatchers.IO) {
        try { reader?.readLine() } catch (e: Exception) { null }
    }

    suspend fun enviar(texto: String): Boolean = withContext(Dispatchers.IO) {
        try {
            out?.write((texto + "\n").toByteArray())
            out?.flush()
            true
        } catch (e: Exception) { false }
    }

    fun cerrar() {
        try { socket?.close() } catch (_: Exception) {}
        socket = null; reader = null; out = null
    }

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}

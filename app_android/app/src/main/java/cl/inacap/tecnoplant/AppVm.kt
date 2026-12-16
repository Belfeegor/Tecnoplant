package cl.inacap.tecnoplant

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AppVm(app: Application) : AndroidViewModel(app) {

    private val db = Db(app)
    private val bt = BtClient()
    private val adapter: BluetoothAdapter? =
        (app.getSystemService(BluetoothManager::class.java))?.adapter

    // ---- estado observable por la UI ----
    var usuario by mutableStateOf<String?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    var humedadRaw by mutableStateOf<Int?>(null); private set
    var luzRaw by mutableStateOf<Int?>(null); private set
    var estado by mutableStateOf("Sin datos"); private set
    var alerta by mutableStateOf(false); private set
    var conectado by mutableStateOf(false); private set
    var info by mutableStateOf<String?>(null); private set
    val historial = mutableStateListOf<Lectura>()
    val dispositivos = mutableStateListOf<BluetoothDevice>()

    private var lectorJob: Job? = null
    private var ultimoGuardado = 0L

    // Calibración (valores analógicos 0–1023). AJUSTAR con tus mediciones reales (Tabla 5 del informe).
    private val rawSeco = 900   // sensor al aire
    private val rawMojado = 350 // sensor en agua

    val humedadPct: Int? get() = humedadRaw?.let {
        ((rawSeco - it) * 100 / (rawSeco - rawMojado)).coerceIn(0, 100)
    }
    val luzPct: Int? get() = luzRaw?.let { (it * 100 / 1023).coerceIn(0, 100) }

    // ---------------- Autenticación ----------------
    fun iniciarSesion(u: String, c: String) {
        error = null
        if (db.login(u, c)) {
            usuario = u.trim().lowercase()
            cargarHistorial()
        } else error = "Usuario o contraseña incorrectos"
    }

    fun registrar(u: String, c: String) {
        error = null
        val r = db.registrar(u, c)
        if (r == null) iniciarSesion(u, c) else error = r
    }

    fun cerrarSesion() {
        desconectar()
        usuario = null; humedadRaw = null; luzRaw = null; estado = "Sin datos"; alerta = false
        historial.clear()
    }

    // ---------------- Bluetooth ----------------
    val bluetoothDisponible: Boolean get() = adapter != null
    val bluetoothActivo: Boolean get() = adapter?.isEnabled == true

    @SuppressLint("MissingPermission") // se llama solo tras obtener BLUETOOTH_CONNECT
    fun cargarEmparejados() {
        dispositivos.clear()
        adapter?.bondedDevices?.let { dispositivos.addAll(it) }
    }

    @SuppressLint("MissingPermission")
    fun conectar(d: BluetoothDevice) {
        info = "Conectando…"
        viewModelScope.launch {
            val err = bt.conectar(d)
            if (err != null) { info = err; conectado = false; return@launch }
            conectado = true
            info = "Conectado a ${d.name ?: d.address}"
            lectorJob = launch {
                while (isActive) {
                    val linea = bt.leerLinea() ?: break
                    procesarLinea(linea)
                }
                conectado = false
                info = "Conexión perdida"
            }
        }
    }

    fun desconectar() {
        lectorJob?.cancel(); bt.cerrar(); conectado = false
    }

    // ---------------- Protocolo de mensajes (Tabla 11 del informe) ----------------
    private val rxDatos = Regex("^H:(\\d{1,4}),L:(\\d{1,4})$")

    private fun procesarLinea(linea: String) {
        val l = linea.trim()
        val m = rxDatos.matchEntire(l)
        when {
            m != null -> {
                val h = m.groupValues[1].toInt(); val lz = m.groupValues[2].toInt()
                if (h !in 0..1023 || lz !in 0..1023) return // validar rango
                humedadRaw = h; luzRaw = lz
                guardarSiCorresponde(h, lz)
            }
            l == "OK:RIEGO" -> { estado = "Regando"; alerta = false }
            l == "OK:ESPERA" -> { estado = "Suelo con humedad adecuada"; alerta = false }
            l == "ALERTA" -> { estado = "ALERTA: revisar depósito o bomba"; alerta = true }
            // cualquier otra cosa se ignora (mensaje inválido)
        }
    }

    private fun guardarSiCorresponde(h: Int, lz: Int) {
        val u = usuario ?: return
        val ahora = System.currentTimeMillis()
        if (ahora - ultimoGuardado < 5_000) return // una lectura cada 5 s como máximo
        ultimoGuardado = ahora
        db.guardarLectura(u, h, lz)
        cargarHistorial()
    }

    fun cargarHistorial() {
        val u = usuario ?: return
        historial.clear(); historial.addAll(db.ultimasLecturas(u))
    }

    fun borrarHistorial() {
        usuario?.let { db.borrarLecturas(it); cargarHistorial() }
    }

    // ---------------- Comandos hacia el Arduino ----------------
    fun regarAhora() = comando("CMD:RIEGO")
    fun detenerRiego() = comando("CMD:STOP")

    private fun comando(c: String) {
        if (!conectado) { info = "Primero conecta un dispositivo"; return }
        viewModelScope.launch { if (!bt.enviar(c)) info = "Error al enviar el comando" }
    }

    override fun onCleared() { desconectar() }
}

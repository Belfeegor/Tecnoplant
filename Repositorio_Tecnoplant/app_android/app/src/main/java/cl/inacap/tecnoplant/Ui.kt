package cl.inacap.tecnoplant

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Verde = Color(0xFF2E7D32)
private val Rojo = Color(0xFFC62828)

// ===================== LOGIN / REGISTRO =====================
@Composable
fun LoginScreen(vm: AppVm) {
    var u by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🌱 TECNOPLANT", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Verde)
        Text("Riego inteligente", color = Color.Gray)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = u, onValueChange = { u = it }, label = { Text("Usuario") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = c, onValueChange = { c = it }, label = { Text("Contraseña") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        vm.error?.let { Text(it, color = Rojo, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(20.dp))
        Button(onClick = { vm.iniciarSesion(u, c) }, modifier = Modifier.fillMaxWidth()) { Text("Iniciar sesión") }
        OutlinedButton(onClick = { vm.registrar(u, c) }, modifier = Modifier.fillMaxWidth()) { Text("Crear cuenta") }
    }
}

// ===================== PANEL PRINCIPAL =====================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: AppVm, pedirPermisoBt: (() -> Unit) -> Unit) {
    var mostrarDispositivos by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hola, ${vm.usuario}") },
                actions = { TextButton(onClick = { vm.cerrarSesion() }) { Text("Salir") } }
            )
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---- Estado general ----
            item {
                val color = if (vm.alerta) Rojo else Verde
                Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f))) {
                    Column(Modifier.padding(16.dp).fillMaxWidth()) {
                        Text("Estado del sistema", color = Color.Gray)
                        Text(vm.estado, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
                        vm.info?.let { Text(it, fontSize = 13.sp, color = Color.Gray) }
                    }
                }
            }
            // ---- Sensores ----
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SensorCard("Humedad del suelo", vm.humedadPct, vm.humedadRaw, Modifier.weight(1f))
                    SensorCard("Luz", vm.luzPct, vm.luzRaw, Modifier.weight(1f))
                }
            }
            // ---- Conexión ----
            item {
                Card { Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Conexión Bluetooth", fontWeight = FontWeight.Bold)
                    if (vm.conectado) {
                        OutlinedButton(onClick = { vm.desconectar() }, modifier = Modifier.fillMaxWidth()) { Text("Desconectar") }
                    } else {
                        Button(
                            onClick = {
                                pedirPermisoBt {
                                    vm.cargarEmparejados(); mostrarDispositivos = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Buscar dispositivos emparejados") }
                    }
                } }
            }
            // ---- Control del actuador ----
            item {
                Card { Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Control de la bomba", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { vm.regarAhora() }, modifier = Modifier.weight(1f)) { Text("💧 Regar ahora") }
                        OutlinedButton(onClick = { vm.detenerRiego() }, modifier = Modifier.weight(1f)) { Text("Detener") }
                    }
                } }
            }
            // ---- Historial ----
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Historial (SQLite)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    TextButton(onClick = { vm.borrarHistorial() }) { Text("Borrar") }
                }
                if (vm.historial.isEmpty()) Text("Aún no hay lecturas guardadas.", color = Color.Gray)
            }
            items(vm.historial) { l ->
                val hora = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()).format(Date(l.ts))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(hora, fontSize = 13.sp)
                    Text("H:${l.humedad}  L:${l.luz}", fontSize = 13.sp)
                }
                HorizontalDivider()
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (mostrarDispositivos) {
        AlertDialog(
            onDismissRequest = { mostrarDispositivos = false },
            confirmButton = { TextButton(onClick = { mostrarDispositivos = false }) { Text("Cerrar") } },
            title = { Text("Dispositivos emparejados") },
            text = {
                if (vm.dispositivos.isEmpty()) {
                    Text("No hay dispositivos emparejados. Empareja el dispositivo en Ajustes > Bluetooth y vuelve a intentar.")
                } else {
                    Column {
                        vm.dispositivos.forEach { d ->
                            @SuppressLint("MissingPermission")
                            val nombre = d.name ?: d.address
                            TextButton(onClick = { mostrarDispositivos = false; vm.conectar(d) }) { Text("$nombre\n${d.address}") }
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun SensorCard(titulo: String, pct: Int?, raw: Int?, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(titulo, color = Color.Gray, fontSize = 13.sp)
            Text(if (pct != null) "$pct %" else "--", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(progress = { (pct ?: 0) / 100f }, modifier = Modifier.fillMaxWidth())
            Text("raw: ${raw ?: "--"}", fontSize = 11.sp, color = Color.Gray)
        }
    }
}

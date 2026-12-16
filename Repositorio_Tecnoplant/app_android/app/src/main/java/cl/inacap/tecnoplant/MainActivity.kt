package cl.inacap.tecnoplant

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    private val vm: AppVm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF2E7D32))) {
                Surface {
                    var accionPendiente by remember { mutableStateOf<(() -> Unit)?>(null) }

                    val launcher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { ok ->
                        if (ok) accionPendiente?.invoke()
                        accionPendiente = null
                    }

                    val pedirPermisoBt: (() -> Unit) -> Unit = { accion ->
                        if (!vm.bluetoothDisponible) {
                            // dispositivo sin Bluetooth: no se puede continuar
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            accionPendiente = accion
                            launcher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        } else {
                            accion()
                        }
                    }

                    if (vm.usuario == null) LoginScreen(vm) else MainScreen(vm, pedirPermisoBt)
                }
            }
        }
    }
}

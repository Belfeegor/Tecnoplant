# TECNOPLANT – Documentación técnica
Aplicaciones Móviles para IoT (TI3V42) – Sumativa Unidades 2 y 3

## 1. Definición del proyecto (Paso 1)

### 1.1 Problemática
Las sequías y el uso ineficiente del agua de riego afectan a huertos y plantas domésticas. TECNOPLANT riega solo cuando la tierra lo necesita y permite monitorear y controlar el sistema desde el celular.

### 1.2 Dispositivos y objetivo de la comunicación
| Dispositivo | Rol |
|---|---|
| ESP32 (con sensores y actuadores) | Lee sensores, controla la bomba y envía datos |
| Celular Android (app TECNOPLANT) | Muestra lecturas, guarda historial y envía órdenes de riego |

Objetivo: enviar datos de sensores al celular y recibir órdenes de control, de forma bidireccional y segura.

### 1.3 Funcionalidades de la app
1. Registro e inicio de sesión con usuario y contraseña.
2. Conexión Bluetooth con el ESP32.
3. Visualización de humedad de suelo, luz y estado del sistema (riego, espera, alerta).
4. Control manual de la bomba (Regar ahora / Detener).
5. Historial de lecturas por usuario.

### 1.4 Herramientas de desarrollo y justificación
| Herramienta | Uso | Justificación |
|---|---|---|
| Android Studio + Kotlin | Desarrollo de la app | Entorno y lenguaje oficiales de Android; exigidos por la guía |
| Jetpack Compose + Material 3 | Interfaz | UI declarativa estándar de Android moderno |
| API Bluetooth de Android (RFCOMM/SPP) | Conexión con el ESP32 | Incluida en el SDK; sin librerías de terceros |
| SQLite (SQLiteOpenHelper) | Usuarios y lecturas | Ver tabla 1.5 |
| Arduino IDE (C++) | Programación del ESP32 | Soporte oficial del ESP32 y gran documentación |
| Librería DHT (Adafruit) | Sensor de temperatura y humedad ambiente | Librería estándar para DHT11/DHT22 |

### 1.5 Almacenamiento de datos (SQLite vs Firebase vs MySQL/API)
| Criterio | SQLite (elegida) | Firebase | API + MySQL |
|---|---|---|---|
| Requiere internet | No | Sí | Sí |
| Infraestructura extra | No | Cuenta en la nube | Servidor y backend |
| Facilidad de implementación | Alta | Media | Baja |
| Escalabilidad | Baja (local) | Alta | Alta |
| Pertinencia | Alta: el sistema opera junto a la planta, a veces sin red | Media | Media |

**Decisión:** SQLite, porque el prototipo funciona sin conexión a internet y no depende de servicios externos. Limitación asumida: los datos quedan solo en el celular. La proyección natural es sincronizar con Firebase en la unidad siguiente.

## 2. Diseño de la solución (Paso 2)

### 2.1 Método de comunicación inalámbrica
| Criterio | Bluetooth clásico (elegido) | Wi-Fi | MQTT |
|---|---|---|---|
| Alcance | ~10 m | Mayor, depende del router | Depende de red y broker |
| Consumo de energía | Bajo | Mayor | Mayor (requiere Wi-Fi) |
| Infraestructura | Ninguna (punto a punto) | Router/red | Red + broker |
| Estabilidad en uso doméstico cercano | Alta | Alta | Depende del broker |
| Complejidad | Baja | Media | Alta |

**Decisión:** Bluetooth clásico (SPP) integrado en el ESP32. La planta y el celular están cerca, no se necesita router y la configuración es simple. Limitación: no funciona con iOS.

### 2.2 Sistema de autenticación
Se eligió **SQLite local** (autenticación sin conexión).
- Seguridad: contraseña con PBKDF2-HMAC-SHA256, 120.000 iteraciones y sal aleatoria; nunca se guarda en texto plano.
- Facilidad: no requiere backend ni internet.
- Limitación: no hay recuperación de contraseña ni sincronización entre celulares.

### 2.3 Interfaz de usuario (pantallas y navegación)
| Pantalla | Contenido | Interacción |
|---|---|---|
| Login / registro | Usuario, contraseña, botones "Iniciar sesión" y "Crear cuenta" | Valida y entra al panel |
| Panel principal | Estado del sistema, humedad y luz (con barra de progreso), tarjeta de conexión, control de bomba | Conectar Bluetooth, Regar ahora, Detener |
| Selector de dispositivos | Lista de dispositivos Bluetooth emparejados | Elegir "TECNOPLANT" |
| Historial | Últimas 20 lecturas con fecha y hora | Borrar historial |

Navegación: Login → Panel principal (con diálogo de dispositivos) → Salir (vuelve a Login).
*(Agregar capturas reales en `docs/capturas/`.)*

### 2.4 Arquitectura y protocolo
```
Sensores ─┐
          ├─ ESP32 ── Bluetooth SPP ── App Android (ViewModel) ── SQLite
Actuadores┘
```
Mensajes de texto, una línea terminada en salto de línea:

| Sentido | Mensaje | Significado |
|---|---|---|
| ESP32 → app | `H:<0-1023>,L:<0-1023>` | Humedad de suelo y luz |
| ESP32 → app | `A:<humedad aire>,T:<temperatura>` | Datos del DHT |
| ESP32 → app | `OK:RIEGO` / `OK:ESPERA` / `ALERTA` | Estado del sistema |
| app → ESP32 | `CMD:RIEGO` / `CMD:STOP` | Órdenes a la bomba |

## 3. Seguridad (referencia ISO/IEC 27400 e IEC 62443)
El prototipo toma estas normas como guía de buenas prácticas; **no está certificado**.

| Práctica | Implementación |
|---|---|
| Protección de credenciales | Hash PBKDF2 con sal; comparación en tiempo constante |
| Control de acceso | Cada usuario ve solo sus lecturas; login obligatorio |
| Mínimo privilegio | Solo permiso `BLUETOOTH_CONNECT`, solicitado en tiempo de ejecución |
| Configuración segura de la app | `allowBackup=false`, `usesCleartextTraffic=false` |
| Validación de entradas | La app y el ESP32 validan formato y rango de cada mensaje |
| Emparejamiento | PIN propio en el ESP32 (no el de fábrica) |
| Estado seguro (OT) | Riego limitado a 5 s, reposo entre riegos, alerta tras 3 intentos sin mejora, bomba apagada si el sensor falla |
| Separación de energía | Bomba con fuente propia, relé aislado, GND común y diodo de protección |

**Limitaciones reconocidas:**
- HTTPS/TLS no aplica: no hay comunicación por internet. El enlace es Bluetooth clásico, con cifrado limitado en módulos de bajo costo.
- La base SQLite no está cifrada (solo las contraseñas van con hash).
- Los mensajes no llevan firma; una mejora futura es agregar un código de verificación.

## 4. Despliegue en dos dispositivos Android
La app se instala en dos celulares usando el **modo desarrollador**:
1. En cada celular: Ajustes > Acerca del teléfono > tocar 7 veces "Número de compilación".
2. Ajustes > Opciones de desarrollador > activar **Depuración USB**.
3. Conectar el celular al computador y aceptar la autorización.
4. En Android Studio: elegir el dispositivo y presionar **Run ▶** (o instalar `apk/TecnoPlant-debug.apk`).
5. Repetir con el segundo celular.

Nota técnica: el ESP32 acepta **una conexión Bluetooth a la vez**, por lo que los dos celulares pueden tener la app instalada y funcionando, pero se conectan al ESP32 de uno en uno.

## 5. Plan de pruebas (completar con tus resultados y capturas)
| N.º | Prueba | Procedimiento | Resultado esperado | Resultado obtenido | Evidencia |
|---|---|---|---|---|---|
| 1 | Registro de usuario | Crear cuenta con usuario y contraseña de 6+ caracteres | Entra al panel | | |
| 2 | Registro inválido | Contraseña de 3 caracteres | Muestra error | | |
| 3 | Login correcto | Cerrar sesión e ingresar | Entra al panel | | |
| 4 | Login incorrecto | Contraseña equivocada | "Usuario o contraseña incorrectos" | | |
| 5 | Emparejamiento | Emparejar con TECNOPLANT (PIN propio) | Queda emparejado | | |
| 6 | Conexión | Elegir TECNOPLANT en la app | "Conectado a TECNOPLANT" | | |
| 7 | Lectura de sensores | Observar el panel | Valores se actualizan cada 2 s | | |
| 8 | Control de bomba | Tocar "Regar ahora" | Relé hace clic, bomba y LED rojo se activan | | |
| 9 | Detener | Tocar "Detener" | Bomba se apaga | | |
| 10 | Límite de tiempo | Regar sin detener | Se apaga sola a los 5 s | | |
| 11 | Historial | Revisar la lista | Aparecen lecturas con hora | | |
| 12 | Pérdida de conexión | Apagar el ESP32 | App muestra "Conexión perdida" | | |
| 13 | Segundo celular | Instalar y conectar en el otro celular | Funciona igual | | |

## 6. Guion de demostración (Paso 4)
1. **Autenticación:** crear cuenta, cerrar sesión e iniciar sesión. Explicar el hash con sal.
2. **Conexión:** mostrar el emparejamiento con PIN y la conexión desde la app.
3. **Datos:** mostrar lecturas en vivo y el historial guardado en SQLite.
4. **Control:** regar desde la app y mostrar relé, bomba y LED.
5. **Seguridad:** explicar la tabla de la sección 3, incluidas las limitaciones.
6. **Segundo celular:** mostrar la app instalada y funcionando en ambos.

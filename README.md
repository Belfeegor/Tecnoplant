# TECNOPLANT
Sistema de riego inteligente: app Android (Kotlin) + ESP32 con sensores y bomba, conectados por Bluetooth.
Sumativa U2/U3 – Aplicaciones Móviles para IoT (TI3V42) – INACAP.

## Estructura
| Carpeta | Contenido |
|---|---|
| `app_android/` | Proyecto de Android Studio (Kotlin + Jetpack Compose) |
| `codigo_arduino/tecnoplant_esp32/` | Sketch del ESP32 (abrir `tecnoplant_esp32.ino` en Arduino IDE) |
| `apk/` | App compilada (`TecnoPlant-debug.apk`) |
| `docs/` | Documentación técnica, plan de pruebas y guion de demostración |

## App Android
- Registro e inicio de sesión con SQLite (PBKDF2-HMAC-SHA256 + sal).
- Conexión Bluetooth clásico (SPP) con el ESP32 ("TECNOPLANT").
- Lectura de sensores, estado del sistema y control de la bomba.
- Historial de lecturas por usuario.

**Ejecutar:** Android Studio → File > Open → `app_android` → Run ▶ en un celular real (modo desarrollador y depuración USB activados). Se puede instalar en dos celulares.

## ESP32
- Placa: ESP32 Dev Module (ESP32 original, con Bluetooth clásico).
- Librería: "DHT sensor library" (Adafruit).
- Ajustes al inicio del sketch: `USAR_SENSOR_TIERRA`, `UMBRAL_SECO`, `TIPO_DHT`, `RELE_ACTIVO_BAJO` y el PIN de emparejamiento.

### Conexiones
| Pin ESP32 | Componente |
|---|---|
| 3V3 / GND | rieles de la protoboard |
| D4 | DATA del DHT |
| D34 | AOUT del sensor de humedad de tierra |
| D35 | punto medio LDR + 10 kΩ |
| D25 | LED verde (con 220 Ω) |
| D27 | LED rojo (con 220 Ω) |
| D13 | buzzer pasivo (con 220 Ω) |
| D26 | IN del módulo de relé |
| VIN | VCC del módulo de relé |

Bomba: fuente externa (+) → COM del relé; NO → bomba (+); bomba (–) → fuente (–); fuente (–) al GND del ESP32; diodo 1N4007 en paralelo con la bomba.

Más detalle (justificación de herramientas, seguridad, pruebas) en [`docs/Documentacion_Tecnica.md`](docs/Documentacion_Tecnica.md).

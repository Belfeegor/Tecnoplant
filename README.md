# TECNOPLANT

Un sistema de riego automático para plantas. Un ESP32 lee los sensores y maneja una bomba de agua, y una app Android (hecha en Kotlin) sirve para ver los datos y regar desde el celular. Se comunican por Bluetooth.

La idea salió de las sequías y del desperdicio de agua: en vez de regar a una hora fija, se riega cuando la tierra realmente lo necesita.

## Qué hay en el repo

- `app_android/` – el proyecto de Android Studio
- `codigo_arduino/tecnoplant_esp32/` – el código del ESP32
- `apk/` – la app ya compilada, por si no quieres abrir Android Studio
- `docs/` – documentación técnica, pruebas y capturas

## La app

- Crear cuenta e iniciar sesión (las contraseñas se guardan con hash, nunca en texto plano)
- Conectarse por Bluetooth al ESP32
- Ver humedad, luz y el estado del riego
- Botones para regar y detener la bomba
- Historial de lecturas guardado en el celular (SQLite)

Para correrla: abre la carpeta `app_android` en Android Studio, conecta un celular con la depuración USB activada y dale a Run. También puedes instalar el APK directo. Funciona en más de un celular, pero el ESP32 solo acepta una conexión a la vez.

## El ESP32

Hay que usar un ESP32 original (el de Bluetooth clásico). Los modelos S2, S3 y C3 no sirven. En el Arduino IDE elige la placa "ESP32 Dev Module" e instala la librería "DHT sensor library" de Adafruit.

Cosas que conviene revisar al principio del código antes de subirlo:

- `USAR_SENSOR_TIERRA`: déjalo en `true` solo si tienes conectado el sensor de humedad de tierra
- `TIPO_DHT`: DHT11 o DHT22, según el que tengas
- `UMBRAL_SECO`: hay que calibrarlo con tu sensor
- `RELE_ACTIVO_BAJO`: si el relé trabaja al revés, cámbialo
- el PIN de emparejamiento (no dejes el de ejemplo)

### Conexiones

| Pin del ESP32 | Va a |
|---|---|
| 3V3 y GND | los rieles de la protoboard |
| D4 | DATA del DHT |
| D34 | salida del sensor de humedad de tierra |
| D35 | punto medio entre el LDR y la resistencia de 10 kΩ |
| D25 | LED verde (con resistencia de 220 Ω) |
| D27 | LED rojo (con resistencia de 220 Ω) |
| D13 | buzzer pasivo (con resistencia de 220 Ω) |
| D26 | IN del relé |
| VIN | VCC del relé |

La bomba lleva su propia fuente: el positivo va al COM del relé, el NO a la bomba, y el negativo de la bomba al negativo de la fuente. El negativo de la fuente se une al GND del ESP32, y se pone un diodo 1N4007 en paralelo con la bomba.

## Más detalles

En [docs/Documentacion_Tecnica.md](docs/Documentacion_Tecnica.md) está la explicación de por qué se eligieron estas herramientas, cómo funciona el protocolo de mensajes, las medidas de seguridad y la lista de pruebas.

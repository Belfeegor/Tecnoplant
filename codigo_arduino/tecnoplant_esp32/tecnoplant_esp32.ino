// TECNOPLANT - ESP32 completo (Bluetooth + riego + DHT11/DHT22 + buzzer pasivo)
// Placa: "ESP32 Dev Module" (ESP32 ORIGINAL, no S2/S3/C3).
// Libreria necesaria: "DHT sensor library" de Adafruit (Install all).
//
// Si NO tienes sensor de humedad de TIERRA, pon USAR_SENSOR_TIERRA en false:
// no habra riego automatico y la bomba solo se activa desde la app (CMD:RIEGO).
#include <DHT.h>
#include "BluetoothSerial.h"
#if !defined(CONFIG_BT_ENABLED) || !defined(CONFIG_BLUEDROID_ENABLED)
#error "Bluetooth clasico no disponible: usa un ESP32 original"
#endif

BluetoothSerial SerialBT;

// ---------- Pines ----------
const uint8_t PIN_HUMEDAD = 34;  // sensor de tierra (ADC1)
const uint8_t PIN_LUZ     = 35;  // LDR (ADC1)
const uint8_t PIN_RELE    = 26;
const uint8_t LED_VERDE   = 25;
const uint8_t LED_ROJO    = 27;
const uint8_t BUZZER      = 13;  // buzzer PASIVO (tono por PWM)
#define PIN_DHT 4
#define TIPO_DHT DHT11           // cambia a DHT22 si es tu modelo
DHT dht(PIN_DHT, TIPO_DHT);

// ---------- Parametros (CALIBRAR) ----------
const bool USAR_SENSOR_TIERRA = false; // true cuando conectes el sensor de humedad de TIERRA (D34)
const bool RELE_ACTIVO_BAJO   = true;  // la mayoria de los reles se activan con LOW
const int  UMBRAL_SECO = 520;          // escala 0-1023: mayor valor = mas seco
const unsigned long INTERVALO = 2000;  // lectura y envio
const unsigned long T_RIEGO   = 5000;  // duracion maxima de cada riego
const unsigned long T_REPOSO  = 30000; // espera entre riegos automaticos
const byte MAX_INTENTOS = 3;

bool regando = false, alerta = false, sensorOk = true;
byte intentos = 0;
int humedad = 0, luz = 0;
unsigned long tInicio = 0, tFin = 0, tUltimaLectura = 0;

void bomba(bool encender) {
  bool nivelOn = RELE_ACTIVO_BAJO ? LOW : HIGH;
  digitalWrite(PIN_RELE, encender ? nivelOn : !nivelOn);
  regando = encender;
}

// Promedia 8 lecturas de 12 bits y las lleva a escala 0-1023
int leer10bits(uint8_t pin) {
  long s = 0;
  for (int i = 0; i < 8; i++) s += analogRead(pin);
  return (int)((s / 8) >> 2);
}

void iniciarRiego(bool automatico) {
  bomba(true);
  tInicio = millis();
  if (automatico) intentos++;
  SerialBT.println("OK:RIEGO");
}

void detenerRiego() {
  bomba(false);
  tFin = millis();
  SerialBT.println("OK:ESPERA");
}

void leerComandos() {
  while (SerialBT.available()) {
    String l = SerialBT.readStringUntil('\n');
    l.trim();
    if (l == "CMD:RIEGO" && !regando && sensorOk) iniciarRiego(false);
    else if (l == "CMD:STOP" && regando) detenerRiego();
    // cualquier otro texto se ignora
  }
}

// ---- Buzzer pasivo (genera el tono por PWM) ----
const uint8_t CANAL_BUZZER = 0;   // solo se usa con el core 2.x del ESP32

void buzzerInit() {
#if ESP_ARDUINO_VERSION_MAJOR >= 3
  ledcAttach(BUZZER, 2000, 8);
#else
  ledcSetup(CANAL_BUZZER, 2000, 8);
  ledcAttachPin(BUZZER, CANAL_BUZZER);
#endif
}

void buzzerTono(int freq) {       // freq = 0 apaga el sonido
  static int ultima = -1;
  if (freq == ultima) return;
  ultima = freq;
#if ESP_ARDUINO_VERSION_MAJOR >= 3
  ledcWriteTone(BUZZER, freq);
#else
  ledcWriteTone(CANAL_BUZZER, freq);
#endif
}

void setup() {
  pinMode(PIN_RELE, OUTPUT);
  bomba(false);                       // lo primero: bomba apagada
  pinMode(LED_VERDE, OUTPUT);
  pinMode(LED_ROJO, OUTPUT);
  buzzerInit();
  Serial.begin(115200);
  analogReadResolution(12);
  analogSetAttenuation(ADC_11db);
  dht.begin();

#if ESP_ARDUINO_VERSION_MAJOR >= 3
  SerialBT.setPin("4821", 4);         // CAMBIA este PIN
#else
  SerialBT.setPin("4821");
#endif
  SerialBT.begin("TECNOPLANT");       // nombre al emparejar en el celular
  SerialBT.setTimeout(100);
  Serial.println("TECNOPLANT listo. Empareja el celular con 'TECNOPLANT'.");
}

void loop() {
  unsigned long ahora = millis();
  leerComandos();

  // ---- Lectura periodica y envio a la app ----
  if (ahora - tUltimaLectura >= INTERVALO) {
    tUltimaLectura = ahora;

    if (USAR_SENSOR_TIERRA) {
      humedad = leer10bits(PIN_HUMEDAD);
      luz = leer10bits(PIN_LUZ);
      // 0 o 1023 suele indicar cable suelto o cortocircuito
      sensorOk = (humedad > 5 && humedad < 1018);
    }

    float aire = dht.readHumidity();
    float temp = dht.readTemperature();
    bool dhtOk = !(isnan(aire) || isnan(temp));

    Serial.printf("Tierra:%d Luz:%d ok:%d | Aire:%.0f%% Temp:%.1fC\n",
                  humedad, luz, sensorOk, dhtOk ? aire : -1.0, dhtOk ? temp : -1.0);

    if (SerialBT.hasClient()) {
      if (USAR_SENSOR_TIERRA) {
        SerialBT.printf("H:%d,L:%d\n", humedad, luz);
        if (!regando && sensorOk && humedad <= UMBRAL_SECO) SerialBT.println("OK:ESPERA");
      }
      if (dhtOk) SerialBT.printf("A:%d,T:%.1f\n", (int)aire, temp);
    }
  }

  // ---- Seguridad: sin sensor de tierra confiable no se riega ----
  if (USAR_SENSOR_TIERRA && !sensorOk) {
    if (regando) { bomba(false); tFin = ahora; }
    if (!alerta && SerialBT.hasClient()) SerialBT.println("ALERTA");
    alerta = true;
  }

  // ---- Fin del riego por tiempo maximo ----
  if (regando && (ahora - tInicio >= T_RIEGO)) detenerRiego();

  // ---- Riego automatico (solo con sensor de tierra) ----
  if (USAR_SENSOR_TIERRA && sensorOk) {
    if (humedad <= UMBRAL_SECO) { intentos = 0; alerta = false; }
    bool enReposo = (tFin != 0) && (ahora - tFin < T_REPOSO);
    if (!regando && !enReposo && humedad > UMBRAL_SECO) {
      if (intentos >= MAX_INTENTOS) {
        if (!alerta && SerialBT.hasClient()) SerialBT.println("ALERTA");
        alerta = true;                // 3 riegos sin mejora: deposito vacio o bomba con falla
      } else {
        iniciarRiego(true);
      }
    }
  }

  // ---- Indicadores ----
  bool verde = USAR_SENSOR_TIERRA ? (sensorOk && humedad <= UMBRAL_SECO) : !regando;
  digitalWrite(LED_VERDE, verde ? HIGH : LOW);
  digitalWrite(LED_ROJO, (regando || alerta) ? HIGH : LOW);
  buzzerTono((alerta && ((ahora / 500) % 2)) ? 2000 : 0);
}

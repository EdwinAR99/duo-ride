# Design

## Context

- `VoiceGate` compara el nivel de volumen con el mínimo de los últimos 3 s. En sensibilidad media exige 12 dB sobre el ruido y al menos -48 dBFS. Nunca se probó en teléfonos. El diseño anterior ya preveía un detector neuronal si el viento daba problemas.
- Con la sesión conectada, `SignalingLost` lanza `ResetTransport`, que cierra también la `PeerConnection`. Al volver el canal, `SignalingReady` siempre renegocia, lo que crea otra conexión de voz.
- **Causa confirmada el 28-12-2026** con la primera versión del registro: al cerrarse la puerta se silencia la pista, y WebRTC deja de grabar. Android anotó `rec stop` 89 ms después de activar la función y no volvió a grabar hasta apagarla. Sin muestras, la puerta no puede abrirse otra vez, con ninguna sensibilidad. El usuario lo reprodujo desde el otro teléfono.
- Los datos actuales van a logcat, que en la prueba real ya se había borrado al día siguiente.
- **La causa de los cortes sigue siendo una hipótesis**: no hay registros de ellos.

## Goals / Non-Goals

**Goals:**
- Medir primero y confirmar o descartar cada hipótesis con datos.
- Que la activación por voz sirva en marcha, no solo en una habitación.

**Non-Goals:**
- Recuperar el audio anterior a la detección. Exigiría retrasar toda la voz.
- Eliminar los cortes por pérdida de cobertura Wi-Fi: aquí se miden.

## Decisions

### D1. Registro local, acotado y sin contenido
Un archivo de texto en el almacenamiento privado, con un máximo de 1 MB y rotación. Se escribe en un hilo propio, nunca en el de audio. Anota cambios de estado y su motivo, estados ICE, ruta de audio, aperturas de la puerta y, cada 10 s, un resumen: nivel de voz y ruido, pérdida de paquetes, jitter, tiempo de ida y vuelta y audio reconstruido, todo de `getStats`.

No guarda audio, SSID, claves, secretos, IP, nombres de dispositivos ni direcciones del modo trabajo. Los mensajes se construyen con campos cerrados, no copiando textos de error.
- **Alternativa**: seguir con logcat. Se borra solo y exige un cable.

### D2. Silero VAD para reconocer el habla, solo si hace falta
Con D7 la detección mide el audio después del supresor de ruido. Si en el trayecto basta con el volumen, ajustando los umbrales, no se añade Silero. Se usa si no se alcanzan los porcentajes de la spec.

Un `SpeechDetector` detrás de una interfaz pequeña; la implementación usa la variante Silero de `android-vad` (2.0.10), con bloques de 512 muestras a 16 kHz (32 ms). La captura se convierte a 16 kHz mono de 16 bits si llega en otro formato. `VoiceGate` conserva la apertura, los 800 ms de mantenimiento y las tres sensibilidades, y sigue siendo lógica pura.

Dos bloques seguidos con voz abren la puerta: unos 64 ms más el proceso, dentro de los 100 ms de la spec. El detector solo se carga con la función activada. Si no se puede cargar, se usa la detección por volumen actual y se anota en el registro.
- **Ajustar los umbrales actuales**: barato, pero más sensibilidad abre también con el viento.
- **WebRTC VAD**: unos 150 KB, pero menos preciso con ruido. Es la alternativa si Silero no cumple los límites de D3.

### D3. Condición para adoptar Silero
Antes de integrarlo se mide en el teléfono menos potente de los dos: tiempo medio por bloque inferior a 8 ms, crecimiento del APK inferior a 15 MB, y licencias y procedencia de la dependencia revisadas, con la versión fija. Si no cumple, se usa WebRTC VAD detrás de la misma interfaz y se anota aquí.

### D4. La inferencia no bloquea la captura
El callback de WebRTC copia las muestras a una cola corta y un hilo propio las procesa. Si la cola se llena, se descartan los bloques antiguos. Bloquear el hilo de captura provocaría justo los cortes que se quieren evitar.

### D5. Canal de control y voz se recuperan por separado
Con la sesión conectada, `SignalingLost` mantiene el estado `Connected` y la `PeerConnection`, y reintenta solo el canal: el invitado conecta y el anfitrión espera. Si ICE falla o se pierde el enlace, se aplica la recuperación completa de hoy.

Al reconectar, ambos deben coincidir en conservar la voz. `Hello` y `Welcome` llevan un campo opcional que lo indica; solo si los dos lo envían se omite la negociación. En otro caso los dos crean una conexión nueva, como ahora. Una versión anterior no envía el campo y conserva su comportamiento.
- **Alternativa**: que cada lado decida por su cuenta. Si solo uno conserva la conexión, la voz no vuelve.

### D7. Callar las muestras, no la pista
La puerta actúa en el posprocesado de captura de WebRTC (`ExternalAudioProcessingFactory`), después de quitar eco y ruido y antes de codificar. Mide cada bloque de 10 ms y, si la puerta está cerrada, lo pone a cero. El micrófono sigue grabando, y con ceros la transmisión discontinua casi no envía datos. Abrir ya no depende del hilo principal. Los silencios reales (manual, sin audífonos, en llamada) siguen apagando la pista.

La instancia es única por proceso y no se destruye: `destroy()` libera el objeto nativo sin anular su puntero.
- **`setMicrophoneMute`**: borra las muestras antes de entregarlas, así que el detector tampoco oiría.
- **`setAudioRecordDataCallback`**: existe en la 1.3.9 y la 1.3.10, pero no está conectado.
- **Un segundo `AudioRecord` para detectar**: dos capturas a la vez no son fiables en todos los teléfonos.

Probado el 28-12-2026 en un teléfono, en casa y sin audífonos: 19 aperturas en 72 s con las tres sensibilidades, sin que Android dejara de grabar, y el usuario oyó todas las frases en el otro.

### D6. Primero medir
El error de D7 se corrige antes del trayecto, porque impedía medir la activación por voz.

El registro se instala y se usa en un trayecto antes de cambiar la detección y la reconexión. D5 corrige un defecto visible en el código y se hace en cualquier caso; otras causas de cortes que aparezcan se anotan y se tratan en otro change.

## Risks / Trade-offs

- [Los cortes tienen otra causa] → D6: el registro separa pérdida de red, reconexión, ruta Bluetooth y puerta cerrada.
- [Más batería: el micrófono sigue activo aunque no se hable] → Es inevitable para detectar la voz; se mide en el trayecto.
- [Más tamaño de APK con Silero] → D2 y D3.
- [Se pierde el principio de la primera sílaba] → Apertura en 100 ms o menos; se explica en la guía.
- [El detector se abre con la voz del compañero o de otros] → Se prueba con música y con el compañero hablando.
- [La sesión parece conectada con el canal caído y el estado del compañero queda antiguo] → Se reintenta sin límite mientras haya voz y se actualiza al volver.

## Migration Plan

Los ajustes guardados se conservan. Se publica como versión nueva y se instala en los dos teléfonos. Para volver atrás se publica otra versión con el código anterior y un número interno mayor.

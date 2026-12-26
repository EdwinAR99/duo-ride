# Design

## Context

Proyecto nuevo, sin código previo. Lo usan dos personas en la misma moto, cada una con un teléfono Android y audífonos Bluetooth propios (ver proposal.md - Why). La distancia entre los teléfonos es menor de 1 m, así que el alcance no es una restricción. Las restricciones reales son estas:

- **Perfil Bluetooth**: el micrófono de unos audífonos clásicos solo está disponible en el perfil HFP/SCO (mono, 8-16 kHz). Mientras está activo, la música también sale por ese canal en calidad de llamada. LE Audio (LC3) evita esto, pero depende de que el teléfono y los audífonos lo soporten.
- **Coexistencia de radios**: Bluetooth y Wi-Fi a 2.4 GHz comparten banda, y en muchos teléfonos también la antena.
- **Batería**: en modo llamada, la batería de los audífonos TWS suele agotarse antes que la de los teléfonos.
- **Android moderno**: hay límites a los servicios en segundo plano, a los permisos en tiempo de ejecución y a la conexión Wi-Fi desde una app (Android 10+).

## Goals / Non-Goals

**Goals:**
- Una arquitectura sin ningún componente fuera de los dos teléfonos.
- Reutilizar una pila de audio madura (WebRTC) en lugar de escribir captura, códec, jitter buffer y AEC a mano.
- Mantener una sola ruta de transporte, simple y local.

**Non-Goals:**
- Abstraer el transporte para añadir datos móviles más adelante. Si se necesita, será otro change.
- Optimizar la calidad musical: está limitada por el perfil Bluetooth, no por la app.
- Arquitectura multimódulo o inyección de dependencias pesada. Una app de un solo módulo es suficiente.

## Decisions

### D1. Enlace local: Wi-Fi Direct con preferencia por 5 GHz; LocalOnlyHotspot como alternativa
El anfitrión crea un grupo Wi-Fi Direct (`WifiP2pConfig.Builder` con banda de 5 GHz, Android 10+) con un nombre de red y una contraseña generados, que se codifican en el QR.
- **Por qué**: 5 GHz evita interferir con el Bluetooth de los audífonos. Además, el grupo P2P no reemplaza la red con internet del invitado, que conserva sus datos móviles para el GPS.
- **Alternativas**: *LocalOnlyHotspot*: su API es más simple y estable, pero el sistema elige la banda (a menudo 2.4 GHz). Se deja como alternativa detrás de una interfaz pequeña de "enlace local", por si Wi-Fi Direct falla en los modelos concretos de los usuarios. *Bluetooth entre teléfonos*: gasta menos energía, pero compite con los audífonos por la misma radio. *Datos móviles + Firebase/TURN*: innecesarios a <1 m (ver proposal - fuera de alcance).

### D2. Señalización: socket TCP local sobre el enlace, autenticado con el secreto del QR
El anfitrión escucha en un puerto fijo de su IP de grupo (que va en el QR). El invitado se conecta y envía el secreto de sesión; si no coincide, el anfitrión cierra la conexión. Por ese socket se intercambian SDP, candidatos ICE y mensajes de estado: silencio, "en llamada", "sin audífonos", fin de sesión.
- **Por qué**: no hace falta ningún servidor, y el canal sigue disponible para los reinicios ICE.
- **Roles fijos**: el anfitrión siempre envía la oferta y el invitado siempre responde. Así se evita el *glare* sin implementar *perfect negotiation*.
- **Alternativa**: un DataChannel de WebRTC para los mensajes de estado tras la conexión. Se descarta para tener un único canal de control que sobrevive a la caída de la PeerConnection.

### D3. Audio: WebRTC (`io.getstream:stream-webrtc-android`) con una sola pista de audio
- `iceServers` vacío: solo candidatos *host* de la interfaz P2P, sin STUN ni TURN.
- Opus mono, ~16-24 kbps, `usedtx=1`, `ptime` de 40 ms si la pila lo respeta. El canal HFP no reproduce más de 16 kHz, así que más bitrate solo gasta batería.
- AEC, NS y AGC de WebRTC activados por defecto. Se compararán con el procesado de hardware (`VOICE_COMMUNICATION`) en la prueba de campo.
- Silenciar = `audioTrack.setEnabled(false)` y avisar al compañero por el canal de señalización. La PeerConnection sigue abierta, así que la respuesta es inmediata.
- **Alternativa**: UDP crudo + Opus + AudioRecord/AudioTrack propios. Menos dependencias, pero habría que reimplementar el jitter buffer, la ocultación de pérdidas y la AEC. No compensa.

### D4. Enrutamiento de audio: modo comunicación + dispositivo de comunicación explícito
`AudioManager.MODE_IN_COMMUNICATION`, y la salida se fija con `setCommunicationDevice()` (Android 12+) o `startBluetoothSco()` en versiones anteriores. Se prefiere un dispositivo LE Audio (`TYPE_BLE_HEADSET`) si existe, después HFP (`TYPE_BLUETOOTH_SCO`) y, como último recurso, el auricular del teléfono. Un `AudioDeviceCallback` detecta cuando los audífonos se conectan o desconectan (alimenta link-recovery).
- **Música**: la app no pide foco de audio exclusivo (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` o ninguno), así que la música de otras apps sigue sonando y el sistema la mezcla en el canal de comunicación.
- **Llamadas reales**: un `TelephonyCallback` (o la pérdida de foco de audio) pausa la pista local y la reproducción, y notifica "en llamada" al compañero.
- **Alternativa**: integrarse con Telecom (`androidx.core-telecom`, llamada autogestionada). Daría enrutamiento Bluetooth gestionado por el sistema y mejor manejo de llamadas, pero con más complejidad y semántica de "llamada" (pantallas del sistema). Se pospone: se reconsidera solo si D4 da problemas de enrutamiento en los teléfonos reales.

### D5. Segundo plano: Foreground Service `microphone` + WakeLock parcial
Un único servicio `IntercomService` es dueño de la sesión: enlace, señalización, PeerConnection y audio. La Activity solo lo observa y lo controla. El servicio se inicia con la app en primer plano (es obligatorio para el tipo `microphone` en Android 14+). Tiene una notificación persistente con acciones Silenciar/Terminar y retiene un `PARTIAL_WAKE_LOCK` y un `WifiLock` (baja latencia) mientras dura la sesión.
- **Alternativa**: el tipo `phoneCall` con notificación `CallStyle`. Exige ser la app de llamadas por defecto o usar Telecom (ver D4). Se descarta por ahora.

### D6. Máquina de estados de la sesión

```
  IDLE --crear/unirse--> LINKING --enlace ok--> SIGNALING --ICE connected--> CONNECTED
                            ^                                                  |   |
                            |                                ICE disconnected  |   | fin de sesión
                            |                                       v          |   v
                            +---- enlace caído ---------------- RECOVERING <---+  IDLE
                                                                 |  (reintentos 2 min)
                                                                 +--> FAILED (aviso + reconexión manual)
```

- **ICE `disconnected`**: se espera ~3 s, luego el anfitrión lanza un reinicio ICE (nueva oferta por el socket) y se le dan 4 s.
- **ICE `failed`, o se cae el socket o el grupo P2P**: se reconstruye todo desde el enlace. Cada intento tiene 10 s. Si falla de forma conocida antes (Wi-Fi apagado, socket rechazado), se reintenta con backoff de 1, 2, 4, 4… s. El máximo es 4 s, no 10, para que la voz vuelva en menos de 10 s desde que vuelve el enlace (spec link-recovery). Límite: 2 minutos.
- **Arranque**: LINKING y la negociación tras SIGNALING tienen el mismo timeout de 10 s por intento. Si la sesión nunca llegó a conectar, se rinde a los 30 s, no a los 2 min: así un QR de una sesión que ya no existe da un error claro rápido. El anfitrión que espera al invitado (SIGNALING sin canal) no tiene límite.
- Los eventos que llegan mientras se ejecutan efectos se encolan y se procesan en orden, en el hilo principal.
- El estado "Sin audífonos" es ortogonal: se superpone a CONNECTED y no cambia la sesión.

### D7. Emparejamiento persistente
El QR codifica `{v, ssid, passphrase, hostIp, port, sessionSecret}` en JSON compacto. El invitado guarda el último payload, así que si el anfitrión mantiene el mismo grupo y secreto, reconectar no requiere escanear. El anfitrión regenera el secreto en cada sesión nueva.

## Risks / Trade-offs

- [Wi-Fi Direct se comporta de forma distinta según el fabricante (grupos persistentes, diálogos de confirmación, banda ignorada)] → La interfaz de enlace local permite cambiar a LocalOnlyHotspot. La Fase 1 de tareas valida el enlace en los dos teléfonos reales antes de construir más.
- [El micrófono de los audífonos capta demasiado viento dentro del casco] → Prueba de campo antes de programar (tarea 0). Si falla, la mitigación está fuera del software: espuma antiviento, audífonos con mejor ENC o un mic con cable de casco.
- [La música en HFP suena mal] → Es una limitación aceptada y conocida (ver proposal). Se recomienda LE Audio si el equipo lo admite.
- [Los audífonos se quedan sin batería a mitad del viaje] → link-recovery mantiene la sesión. Si da tiempo, la app muestra la batería de los audífonos.
- [Algunos fabricantes (Xiaomi, Samsung…) matan servicios en primer plano] → Asistente de exclusión de batería, más instrucciones manuales por fabricante en el README.
- [El enrutamiento SCO varía entre versiones de Android] → Las rutas de código distintas para Android 12+ y para versiones anteriores se prueban en los dos teléfonos concretos.
- [Coexistencia con 2.4 GHz si el teléfono no admite Wi-Fi Direct en 5 GHz] → Se acepta. Se mide en la Fase 1 si causa cortes audibles.

## Migration Plan

No aplica: es una app nueva. El despliegue consiste en compilar un APK de release firmado con una clave local (guardada fuera del repositorio), instalarlo en ambos teléfonos (ADB o archivo) y desinstalarlo para revertir.

## Open Questions

- ¿Los audífonos y teléfonos de los usuarios soportan LE Audio? No cambia el diseño (D4 ya lo prefiere si existe), solo la calidad esperada.
- ¿Merece la pena mostrar la batería de los audífonos en v1? Es opcional y no afecta a las specs.

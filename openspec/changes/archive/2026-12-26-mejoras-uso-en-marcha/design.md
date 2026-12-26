# Design

## Context

Ver proposal.md - Why. `IntercomService` es dueño de la sesión y publica `IntercomUiState`; `MainActivity` solo la observa. La interfaz usa vistas XML con Material 3. `RtcSession` se recrea en cada reconexión, así que todo ajuste de audio debe volver a aplicarse. No hay nada que guarde ajustes.

Restricciones comprobadas:
- Android 8+ envía el botón multimedia a la última app con `MediaSession` que reprodujo audio, normalmente la de música.
- La batería de los audífonos (`BluetoothDevice.ACTION_BATTERY_LEVEL_CHANGED`) no es una API pública. Requiere `BLUETOOTH_CONNECT` y puede no estar disponible.
- La librería WebRTC incluida ofrece `AudioTrack.setVolume` y `setSamplesReadyCallback` con las muestras del micrófono.

## Goals / Non-Goals

**Goals:**
- Lógica de decisión (activación por voz, avisos de batería, estado de pantalla) en clases puras con tests unitarios, como `SessionStateMachine`.
- Con los ajustes por defecto, la voz se comporta igual que en la v1.

**Non-Goals:**
- Migrar a Compose o rehacer la arquitectura del servicio.
- Cambiar la máquina de estados de la sesión.

## Decisions

### D1. Interfaz: rediseñar con vistas XML y Material 3
Una pantalla con tres disposiciones: inicio (crear, unirse, reconectar), emparejamiento (QR) y sesión (estado, tarjetas "Tú" y "Compañero", micrófono, volumen, terminar). Los ajustes van en un `BottomSheetDialogFragment`. Temas claro y oscuro.
- **Alternativa**: Jetpack Compose. Cambiaría dependencias y compilación para una sola pantalla; no compensa.

### D2. Ajustes: `SettingsStore` sobre SharedPreferences con un `StateFlow`
La pantalla escribe y el servicio observa y aplica al momento, sin nuevos Intents. Es el mismo mecanismo de `LastPartnerStore`.

### D3. Volumen: `AudioTrack.setVolume` en la pista remota
Rango 0,1 a 2,0. `RtcSession` lo aplica al recibir la pista y al cambiar el ajuste.
- **Alternativa**: el volumen del sistema. Afecta también a la música en modo llamada.

### D4. Activación por voz: detector propio y `setEnabled` en la pista local
`VoiceGate` (clase pura) recibe la energía de cada bloque de muestras, estima el ruido de fondo y abre cuando la señal lo supera por un margen según la sensibilidad. Una vez abierta, se mantiene 800 ms. El servicio combina: `micrófono = !silenciado && !sinAudífonos && !enLlamada && (modo abierto || puerta abierta)`.
- Se usa `setEnabled` porque ya es el mecanismo de silencio y la captura debe seguir activa para detectar la voz.
- La puerta cerrada no se comunica como "silenciado": el compañero vería el estado parpadear.
- Las muestras llegan en un hilo de audio: ahí solo se calcula la energía, y al hilo principal solo pasan los cambios de estado.
- **Alternativa**: un detector neuronal (Silero, por ejemplo). Distingue mejor voz y viento, pero añade una dependencia y consumo. Se reconsidera si el viento abre la puerta.

### D5. Botón de audífonos: atender las dos señales posibles
En modo llamada, unos audífonos envían una tecla multimedia y otros la orden de colgar, que puede cerrar el canal de audio. No se ha podido comprobar cuál envían los audífonos del usuario, así que se implementan las dos y se registran los eventos para diagnosticarlo:
1. **Tecla multimedia**: `MediaSession` activa durante la sesión que atiende reproducir/pausar.
2. **Orden de colgar**: si el canal de audio se cierra con los audífonos aún conectados, se interpreta como pulsación, se alterna el silencio y se restablece el canal.
3. **Ninguna señal**: no hay efecto. El texto del ajuste avisa de que no todos los audífonos lo permiten.

La vía 2 solo cuenta si el canal se cierra con la sesión ya conectada: mientras se espera al compañero, Android lo cierra por su cuenta. Las pulsaciones a menos de 500 ms se tratan como una.
- **Alternativa**: integrar Telecom como llamada autogestionada. Cambiaría la gestión de audio que ya funciona; queda para otro change si las vías 1 y 2 no sirven.

### D6. Batería: `BatteryMonitor` con lectura tolerante a fallos
El teléfono, por `ACTION_BATTERY_CHANGED`. Los audífonos, por el aviso no público de nivel de batería, con una lectura inicial por reflexión. Cualquier error o valor fuera de 0-100 da "no disponible". `BatteryAlert` (clase pura) decide los avisos con los umbrales 15/20.

### D7. Protocolo: campos opcionales en `PeerState`
Se añaden `phoneBattery` y `headsetBattery`, que se omiten si no se conocen. La v1 ignora los campos que no conoce, y la versión nueva trata su ausencia como "no disponible". Se envía solo cuando algo cambia.

## Risks / Trade-offs

- [Los audífonos no envían ninguna señal utilizable] → El ajuste no tiene efecto. El silencio sigue en la pantalla y la notificación.
- [El cierre del canal de audio por otra causa se confunde con una pulsación] → Solo cuenta con el ajuste activo, sesión conectada, sin llamada y con los audífonos aún conectados.
- [Mientras el control está activo, el botón no controla la música] → Desactivado por defecto y con aviso.
- [El viento racheado abre la activación por voz] → Sensibilidad baja; el modo abierto sigue siendo el predeterminado.
- [Se pierde el inicio de la primera sílaba] → Apertura en 100 ms o menos. No se añade retardo para no empeorar la latencia.
- [Una versión de Android bloquea la batería de los audífonos] → Se muestra "no disponible".
- [Subir la voz al 200 % puede distorsionar] → Aceptado; el valor inicial es 100 %.

## Migration Plan

Instalar el APK nuevo encima del actual en ambos teléfonos. Se puede actualizar uno antes que el otro. Para volver atrás, instalar el APK de la v1.

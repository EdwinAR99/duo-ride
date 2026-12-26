# Tasks

Una tarea marcada está implementada y compila; no implica que se haya probado en los teléfonos.

## 1. Proyecto base

- [x] 1.1 Crear el proyecto Android en Kotlin (un módulo, minSdk 29, targetSdk actual) y verificar que `./gradlew assembleDebug` compila.
- [x] 1.2 Añadir las dependencias `io.getstream:stream-webrtc-android` y una librería de generación y escaneo de QR, y verificar que el proyecto compila con ellas.
- [x] 1.3 Declarar en el manifiesto los permisos (micrófono, dispositivos Wi-Fi cercanos, Bluetooth connect, notificaciones, cámara, foreground service microphone, wake lock) y añadir la solicitud en tiempo de ejecución.
- [x] 1.4 Crear la pantalla de inicio con los botones "Crear intercom" y "Unirse" y la zona de estado.

## 2. Enlace local y señalización (device-pairing)

- [x] 2.1 Definir la interfaz de enlace local (iniciar como anfitrión / unirse con payload / eventos de estado) con un test unitario de su contrato usando una implementación falsa.
- [x] 2.2 Implementar el anfitrión con Wi-Fi Direct (grupo con red y clave generadas, banda de 5 GHz preferida).
- [x] 2.3 Implementar el invitado uniéndose al grupo con el payload.
- [x] 2.4 Codificar y decodificar el payload QR `{v, ssid, passphrase, hostIp, port, sessionSecret}` con tests unitarios de ida y vuelta y de rechazo de QR inválidos.
- [x] 2.5 Mostrar el QR en el anfitrión y escanearlo en el invitado.
- [x] 2.6 Implementar el socket TCP de señalización con autenticación por secreto y protocolo de mensajes (offer, answer, candidate, state, bye). Verificar con tests unitarios del codec de mensajes y con un test que rechaza un secreto incorrecto (escenario "Tercer dispositivo").
- [ ] 2.7 Solo si Wi-Fi Direct falla en alguno de los teléfonos: implementar la alternativa con LocalOnlyHotspot detrás de la misma interfaz.

## 3. Voz (voice-intercom)

- [x] 3.1 Crear la PeerConnection sin iceServers, con una pista de audio, roles fijos (el anfitrión ofrece) y el intercambio SDP/ICE por el socket.
- [x] 3.2 Ajustar Opus (mono, bitrate bajo, `usedtx=1`, ptime 40) modificando el SDP, con un test unitario de la transformación.
- [x] 3.3 Activar AEC/NS/AGC.
- [x] 3.4 Implementar Silenciar/Activar (`setEnabled` + mensaje de estado al compañero).
- [x] 3.5 Implementar el enrutamiento de audio (modo comunicación, `setCommunicationDevice` o SCO, prioridad LE Audio > HFP > teléfono).
- [x] 3.6 Configurar el foco de audio para no detener la música de otras apps.
- [x] 3.7 Detectar llamadas telefónicas, pausar el intercom, avisar "En llamada" y reanudar al colgar.
- [x] 3.8 Activar el soporte de Wi-Fi Direct en WebRTC (`NetworkMonitorAutoDetect.setIncludeWifiDirect(true)`) antes de crear la fábrica, para que la interfaz P2P genere candidatos ICE.

## 4. Segundo plano (background-operation)

- [x] 4.1 Mover la sesión completa (enlace, señalización, PeerConnection, audio) a `IntercomService` como Foreground Service de tipo microphone, con la Activity como observadora.
- [x] 4.2 Añadir la notificación persistente con estado y las acciones Silenciar/Activar y Terminar.
- [x] 4.3 Retener `PARTIAL_WAKE_LOCK` y `WifiLock` durante la sesión y liberarlos al terminar.
- [x] 4.4 Implementar el aviso de exclusión de ahorro de batería con acceso directo al ajuste. Añadir al README las instrucciones manuales para Xiaomi y Samsung.

## 5. Recuperación (link-recovery)

- [x] 5.1 Implementar la máquina de estados de la sesión (IDLE, LINKING, SIGNALING, CONNECTED, RECOVERING, FAILED) con tests unitarios de todas las transiciones, incluidos el backoff y el límite de 2 minutos.
- [x] 5.2 Implementar el reinicio ICE ante `disconnected` y la reconstrucción completa ante `failed` o la caída del socket o del grupo.
- [x] 5.3 Añadir los tonos de "conectado" y "desconectado" en los audífonos.
- [x] 5.4 Manejar la desconexión y reconexión de los audífonos con `AudioDeviceCallback`.
- [x] 5.5 Implementar la reconexión rápida con el último payload guardado.
- [x] 5.6 Mostrar el estado de la sesión en la app y en la notificación.

## 6. Release

- [x] 6.1 Configurar la firma de release con una clave local fuera del repositorio (ignorada en `.gitignore`) y documentar en el README cómo generar el APK e instalarlo.

## Workflow follow-up

- Archivar el change cuando se decida que la v1 está terminada.

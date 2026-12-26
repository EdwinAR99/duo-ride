# Tasks

## 0. Validación de campo (sin código)

- [ ] 0.1 Hacer una llamada de WhatsApp entre los dos teléfonos con los audífonos Bluetooth bajo el casco y música sonando, a 80-100 km/h. Verificar y anotar en `docs/field-test.md`: si se entiende la voz con el viento, cómo suena la música en modo llamada y cuántos minutos duran los audífonos.
- [ ] 0.2 Comprobar si los teléfonos y audífonos de ambos usuarios soportan LE Audio (ajustes Bluetooth del teléfono / ficha técnica) y anotarlo en `docs/field-test.md`.

## 1. Proyecto base

- [x] 1.1 Crear el proyecto Android en Kotlin (un módulo, minSdk 29, targetSdk actual) y verificar que `./gradlew assembleDebug` compila.
- [x] 1.2 Añadir las dependencias `io.getstream:stream-webrtc-android` y una librería de generación y escaneo de QR, y verificar que el proyecto compila con ellas.
- [ ] 1.3 Declarar en el manifiesto los permisos (micrófono, dispositivos Wi-Fi cercanos, Bluetooth connect, notificaciones, cámara, foreground service microphone, wake lock) y añadir la solicitud en tiempo de ejecución. Verificar en un teléfono que la app pide cada permiso y funciona tras concederlos.
- [ ] 1.4 Crear la pantalla de inicio con los botones "Crear intercom" y "Unirse" y la zona de estado. Verificar que se ve en ambos teléfonos.

## 2. Enlace local y señalización (device-pairing)

- [x] 2.1 Definir la interfaz de enlace local (iniciar como anfitrión / unirse con payload / eventos de estado) con un test unitario de su contrato usando una implementación falsa.
- [ ] 2.2 Implementar el anfitrión con Wi-Fi Direct (grupo con red y clave generadas, banda de 5 GHz preferida). Verificar en el teléfono real que se crea el grupo y anotar en `docs/field-test.md` la banda obtenida.
- [ ] 2.3 Implementar el invitado uniéndose al grupo con el payload. Verificar en los dos teléfonos reales que obtienen conectividad IP entre sí (ping o socket de prueba) y que el invitado conserva sus datos móviles para otras apps.
- [x] 2.4 Codificar y decodificar el payload QR `{v, ssid, passphrase, hostIp, port, sessionSecret}` con tests unitarios de ida y vuelta y de rechazo de QR inválidos.
- [ ] 2.5 Mostrar el QR en el anfitrión y escanearlo en el invitado. Verificar el escenario "Escaneo correcto" y el escenario "QR inválido o caducado" de la spec.
- [x] 2.6 Implementar el socket TCP de señalización con autenticación por secreto y protocolo de mensajes (offer, answer, candidate, state, bye). Verificar con tests unitarios del codec de mensajes y con un test que rechaza un secreto incorrecto (escenario "Tercer dispositivo").
- [ ] 2.7 Si Wi-Fi Direct falla en alguno de los teléfonos: implementar la alternativa con LocalOnlyHotspot detrás de la misma interfaz y verificar 2.3 con ella. Si no hace falta, marcar como hecho con una nota en `docs/field-test.md`.

## 3. Voz (voice-intercom)

- [ ] 3.1 Crear la PeerConnection sin iceServers, con una pista de audio, roles fijos (el anfitrión ofrece) y el intercambio SDP/ICE por el socket. Verificar en Wi-Fi Direct que ambos teléfonos se oyen por el altavoz del teléfono.
- [ ] 3.2 Ajustar Opus (mono, bitrate bajo, `usedtx=1`, ptime 40) modificando el SDP. Verificar con un test unitario de la transformación del SDP y comprobar en `getStats()` el bitrate durante la conversación y en silencio (escenario "Silencio prolongado").
- [ ] 3.3 Activar AEC/NS/AGC. Verificar con audífonos en ambos teléfonos que no hay eco y que el ruido constante se atenúa.
- [ ] 3.4 Implementar Silenciar/Activar (`setEnabled` + mensaje de estado al compañero). Verificar los escenarios "Silenciar" y "Reactivar" y que el compañero ve el estado.
- [ ] 3.5 Implementar el enrutamiento de audio (modo comunicación, `setCommunicationDevice` o SCO, prioridad LE Audio > HFP > teléfono). Verificar los escenarios "Audífonos conectados" y "Sin audífonos" en ambos teléfonos.
- [ ] 3.6 Configurar el foco de audio para no detener la música de otras apps. Verificar el escenario "Música sonando" con Spotify o similar.
- [ ] 3.7 Detectar llamadas telefónicas, pausar el intercom, avisar "En llamada" y reanudar al colgar. Verificar el escenario "Llamada entrante" llamando a uno de los teléfonos.
- [ ] 3.8 Medir la latencia boca-oído (por ejemplo, grabando con un tercer dispositivo un golpe audible en ambos lados) y verificar que es de 300 ms o menos. Anotar el resultado en `docs/field-test.md`.

## 4. Segundo plano (background-operation)

- [ ] 4.1 Mover la sesión completa (enlace, señalización, PeerConnection, audio) a `IntercomService` como Foreground Service de tipo microphone, con la Activity como observadora. Verificar los escenarios "Teléfono bloqueado" y "Otra app en primer plano" durante 10 minutos.
- [ ] 4.2 Añadir la notificación persistente con estado y las acciones Silenciar/Activar y Terminar. Verificar los escenarios "Silenciar desde la notificación" y "Terminar desde la notificación" (terminar cierra la sesión en ambos teléfonos).
- [ ] 4.3 Retener `PARTIAL_WAKE_LOCK` y `WifiLock` durante la sesión y liberarlos al terminar. Verificar el escenario "Sesión terminada" con `adb shell dumpsys power` y `dumpsys wifi`.
- [ ] 4.4 Implementar el aviso de exclusión de ahorro de batería con acceso directo al ajuste. Verificar el escenario "App optimizada" y añadir al README las instrucciones manuales para Xiaomi y Samsung.

## 5. Recuperación (link-recovery)

- [x] 5.1 Implementar la máquina de estados de la sesión (IDLE, LINKING, SIGNALING, CONNECTED, RECOVERING, FAILED) con tests unitarios de todas las transiciones, incluidos el backoff y el límite de 2 minutos.
- [ ] 5.2 Implementar el reinicio ICE ante `disconnected` y la reconstrucción completa ante `failed` o la caída del socket o del grupo. Verificar el escenario "Corte breve" apagando y encendiendo el Wi-Fi de un teléfono, y el escenario "Corte prolongado" dejándolo apagado más de 2 minutos.
- [ ] 5.3 Añadir los tonos de "conectado" y "desconectado" en los audífonos. Verificar los escenarios "Pérdida de conexión" y "Recuperación".
- [ ] 5.4 Manejar la desconexión y reconexión de los audífonos con `AudioDeviceCallback`. Verificar los escenarios "Audífonos al estuche y de vuelta" y "Audífonos desconectados" (el compañero ve "Sin audífonos").
- [ ] 5.5 Implementar la reconexión rápida con el último payload guardado. Verificar el escenario "Reabrir la app".
- [ ] 5.6 Mostrar el estado de la sesión en la app y en la notificación. Verificar el escenario "Reconectando".

## 6. Release e integración

- [ ] 6.1 Configurar la firma de release con una clave local fuera del repositorio (ignorada en `.gitignore`), documentar en el README cómo generar el APK e instalarlo, y verificar que `./gradlew assembleRelease` produce un APK instalable en ambos teléfonos.
- [ ] 6.2 Prueba de integración en ruta: un viaje de al menos 1 hora con ambos teléfonos bloqueados, música sonando y una parada para guardar los audífonos. Verificar que la voz funciona sin tocar el teléfono y anotar el consumo de batería de teléfonos y audífonos en `docs/field-test.md`.

## Workflow follow-up

- Archivar el change cuando la prueba en ruta (6.2) sea satisfactoria.

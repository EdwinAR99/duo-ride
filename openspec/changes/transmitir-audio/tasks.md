# Tasks

## 1. Transporte

- [x] 1.1 Añadir los mensajes de transmisión y el campo de compatibilidad en `PeerState`. Verificar con tests de ida y vuelta y de versiones anteriores.
- [x] 1.2 Crear el búfer de audio (clase pura). Verificar con tests de arranque, exceso, vaciado y cierre.
- [x] 1.3 Crear el servidor y el cliente de audio con autenticación. Verificar con tests por socket local en ambos sentidos, con secreto incorrecto y con reconexión.

## 2. Captura y reproducción

- [x] 2.1 Capturar el audio de otras apps y detectar el silencio, con el permiso y el tipo de servicio. Verificar que compila y que lint no da errores.
- [x] 2.2 Reproducir lo recibido con el volumen de la música y en silencio durante llamadas. Verificar que compila y que lint no da errores.
- [x] 2.3 Integrarlo en `IntercomService`, con un solo emisor y reintento tras cortes. Verificar que pasan los tests y que compila.

## 3. Interfaz y entrega

- [x] 3.1 Añadir el botón y el estado a la tarjeta de música, y detener desde la notificación. Verificar con tests de `ScreenModel`.
- [x] 3.2 Subir a la 0.4.0 y documentarlo en el README. Verificar que pasan los tests y que se genera el APK.

## 4. Comprobación en teléfonos

- [x] 4.1 Instalar la 0.4.0 en ambos teléfonos y confirmar la versión.
- [ ] 4.2 Transmitir desde YouTube Music y anotar en design.md: si se captura, si sigue con la pantalla bloqueada, si la música se pausa al conectar y qué calidad se oye con Bluetooth.

## 5. Ajustes tras la prueba

- [x] 5.1 Controlar la app de música desde ambos teléfonos y mostrar si suena. Verificar con tests de mensajes y de la tarjeta.
- [x] 5.2 Mostrar el volumen de la música en la pantalla de sesión y aplicarle las teclas de volumen. Verificar que compila y que lint no da errores.
- [x] 5.3 Rediseñar la pantalla con Material 3. Verificar con capturas en un teléfono, en claro y oscuro, que el micrófono sigue siendo el control más grande y visible sin desplazar.
- [ ] 5.4 Instalar la 0.5.0 en los dos teléfonos y confirmar la versión.

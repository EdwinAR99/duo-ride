# Tasks

Por decisión del usuario se cierran sin probar en los teléfonos: el botón y la batería de los audífonos, la activación por voz, el volumen del compañero y el tema claro. Una tarea marcada indica implementado.

## 1. Ajustes

- [x] 1.1 Crear `SettingsStore` (volumen 100 %, activación por voz apagada, sensibilidad media, botón de audífonos apagado) con `StateFlow` y límites de valores. Verificar con tests unitarios de los valores por defecto y los límites.

## 2. Volumen y activación por voz (voice-intercom)

- [x] 2.1 Aplicar el volumen a la pista remota en `RtcSession`, al recibirla, al cambiar el ajuste y tras reconectar. Verificar que compila y que cada `RtcSession` nueva recibe el valor guardado.
- [x] 2.2 Crear `VoiceGate` (ruido de fondo adaptativo, tres sensibilidades, apertura ≤ 100 ms, mantenimiento 800 ms). Verificar con tests unitarios de voz, pausa breve, silencio, ruido constante y cada sensibilidad.
- [x] 2.3 Conectar `VoiceGate` a las muestras del micrófono y combinarlo con el silencio manual, los audífonos y las llamadas. Verificar con un test unitario de la regla combinada que el silencio manual siempre gana.

## 3. Baterías (battery-status)

- [x] 3.1 Crear `BatteryMonitor` para teléfono y audífonos, con "no disponible" ante cualquier fallo o falta de permiso. Verificar con tests unitarios de la validación de valores.
- [x] 3.2 Añadir los campos opcionales de batería a `PeerState`. Verificar con tests del codec: ida y vuelta, mensaje de la v1 sin campos y valores fuera de rango.
- [x] 3.3 Crear `BatteryAlert` y su tono. Verificar con tests unitarios el aviso único al 15 % y el rearme por encima del 20 %.
- [x] 3.4 Integrar los niveles propios y del compañero en `IntercomService` e `IntercomUiState`, enviando solo los cambios. Verificar que compila y que pasan todos los tests.

## 4. Interfaz (intercom-ui)

- [x] 4.1 Definir colores claro/oscuro, iconos y textos, y crear una función pura que traduzca `IntercomUiState` a lo que muestra la pantalla. Verificar con tests unitarios de cada estado de sesión.
- [x] 4.2 Rediseñar inicio y emparejamiento, conservando permisos, errores, aviso de ahorro de batería y reconexión. Verificar que compila y que lint no da errores.
- [x] 4.3 Crear la pantalla de sesión: estado, tarjetas de ambos con baterías, micrófono ≥ 96 dp visible sin desplazar, indicador de transmisión, volumen y Terminar con confirmación. Vista en un teléfono en tema oscuro; el claro no se ha visto.
- [x] 4.4 Crear el panel de ajustes conectado a `SettingsStore`. Verificar que los cambios se conservan al reabrir la app.

## 5. Botón de los audífonos (headset-controls)

- [x] 5.1 Registrar las teclas multimedia y los cierres del canal de audio, para saber qué envía cada par de audífonos (`adb logcat -s HeadsetButton AudioRouter IntercomService`).
- [x] 5.2 Implementar las dos vías de D5, con agrupación de pulsaciones y sin actuar durante llamadas. Verificar con tests unitarios de la regla que decide si un evento es una pulsación.
- [x] 5.3 Añadir los tonos de silenciado y activo, y el aviso sobre la música al activar el ajuste.

## 6. Entrega

- [x] 6.1 Subir la versión a 0.2.0 y actualizar el README (ajustes, botón de audífonos, límites de la batería). Verificar que pasan los tests y que `./gradlew assembleDebug` genera el APK.
- [x] 6.2 Instalar el APK en los dos teléfonos. Verificar que ambos muestran la versión 0.2.0.

# Tasks

Por decisión del usuario se cierra sin hacer tres comprobaciones, que quedan sin marcar: la causa del fallo con el punto de acceso encendido (1.1), que la voz no se corta al abrir la guía mientras hablan (5.1, ya implementada) y la conexión entre dos teléfonos con la 0.6.0 (6.2). El tema claro del recorrido tampoco se ha visto.

## 1. Confirmar la causa

- [ ] 1.1 Con el punto de acceso encendido, pulsar "Crear intercom" y guardar la salida de `adb logcat -s WifiDirectLink IntercomService`. Repetir con el punto de acceso apagado y el Wi-Fi encendido. Verificar que el primer caso falla al crear el grupo y el segundo muestra el QR; si no es así, parar y revisar D7.

## 2. Estado y ayuda al conectar (intercom-ui, device-pairing)

- [x] 2.1 Añadir `everConnected` y `linkEstablished` a `IntercomUiState` y unificar los textos de estado de `ScreenModel` y `statusText()` según la tabla de D7. Verificar con tests unitarios de cada celda de la tabla, para anfitrión e invitado.
- [x] 2.2 Mostrar la ayuda de anfitrión e invitado durante los reintentos y al agotarlos, y "Reintentar" si nunca conectó. Verificar con tests unitarios que aparece sin enlace y desaparece al establecerse.
- [x] 2.3 Añadir al inicio que no hacen falta internet ni punto de acceso, y a "Problemas frecuentes" del README qué hacer si no se crea la red. Verificar que el texto se ve completo en la pantalla de inicio.
- [x] 2.4 Esperar al invitado sin límite si la red se crea tras un fallo inicial (D8). Verificar con tests unitarios de la máquina de estados que en marcha se conserva el límite.

## 3. Permisos (user-guide)

- [x] 3.1 Crear `AppPermissions` con los permisos por paso, cuáles son imprescindibles y el registro de los ya pedidos. Verificar con tests unitarios para Android 10, 12, 13 y 14.
- [x] 3.2 Usar `AppPermissions` en "Crear", "Unirse" y "Reconectar con el último anfitrión". Verificar con tests unitarios que un opcional ya rechazado no se vuelve a pedir y que un imprescindible sí.

## 4. Recorrido (user-guide)

- [x] 4.1 Crear `TourActivity` con los nueve pasos de D2, navegación, indicador de paso y "Saltar", en tema claro y oscuro. Verificar en un teléfono que conserva el paso al girar y que se lee con la letra al máximo.
- [x] 4.2 Conectar cada paso con su permiso: concedido, rechazado con su consecuencia y acceso a los ajustes. Verificar en un teléfono conceder, rechazar dos veces y conceder desde los ajustes.
- [x] 4.3 Añadir la exclusión del ahorro de batería al paso 7. Verificar que al volver se muestra como hecha y que desaparece el aviso del inicio.
- [x] 4.4 Abrir el recorrido la primera vez y guardar `tour_seen` al completar o saltar. Verificar con la app recién instalada: aparece, reaparece si se cierra a medias y no vuelve tras saltarlo; con una sesión activa no aparece.

## 5. Guía (user-guide)

- [ ] 5.1 Crear `GuideSheet` y el botón de información junto a Ajustes, con descripción para lectores de pantalla. Verificar que se abre con y sin sesión y que la voz no se corta.
- [x] 5.2 Añadir "Ver el recorrido", solo sin sesión, y describir el recorrido y la guía en el README. Verificar que empieza en el primer paso.

## 6. Entrega

- [x] 6.1 Subir la versión a 0.6.0. Verificar que `./gradlew testDebugUnitTest lintDebug assembleDebug` termina sin errores.
- [ ] 6.2 Instalar el APK en los dos teléfonos y completar el recorrido en uno y saltarlo en el otro. Verificar que ambos conectan, y que con el punto de acceso encendido aparece la ayuda y al apagarlo durante los reintentos sale el QR.

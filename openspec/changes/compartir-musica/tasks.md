# Tasks

## 1. Protocolo y lista compartida

- [x] 1.1 Añadir al canal de control los mensajes de música (puerto de archivos, lista, estado, petición, marca de tiempo) y el campo de compatibilidad en `PeerState`. Verificar con tests de ida y vuelta, mensajes de la 0.2.0 y datos inválidos.
- [x] 1.2 Crear `SharedPlaylist` (clase pura del anfitrión): añadir, quitar, siguiente, anterior, límites, revisión y salto de archivos no reproducibles. Verificar con tests unitarios de cada operación y de peticiones simultáneas.
- [x] 1.3 Crear `ClockSync` (clase pura): diferencia de relojes y posición esperada. Verificar con tests unitarios con retardos simétricos, asimétricos y muestras malas.

## 2. Copia de archivos

- [x] 2.1 Implementar el servidor y el cliente de archivos con autenticación, SHA-256, límite de velocidad y progreso. Verificar con tests JVM por socket local: copia correcta, secreto incorrecto, corte a mitad y suma incorrecta.
- [x] 2.2 Implementar la carpeta temporal: comprobación de espacio, límite de 200 MB y borrado al terminar y al arrancar. Verificar con tests unitarios sobre una carpeta temporal.

## 3. Reproducción

- [x] 3.1 Implementar `MusicPlayer` sobre `MediaPlayer`: preparar, empezar en un instante dado, pausar, saltar, volumen, foco de audio y errores. Verificar que compila y que lint no da errores.
- [x] 3.2 Integrar lista, copia, reloj y reproductor en `IntercomService`, con pausa por llamada, continuidad ante cortes y resincronización. Verificar con tests unitarios de la lógica que decide pausar, continuar o corregir la posición.

## 4. Interfaz

- [x] 4.1 Añadir el volumen de la música a `SettingsStore` y el estado de la música a `IntercomUiState` y `ScreenModel`. Verificar con tests unitarios de sin música, copiando, sonando, en pausa, error y compañero sin actualizar.
- [x] 4.2 Crear la tarjeta de música, el selector de archivos y el panel con la lista y el volumen. Verificar que compila, que lint no da errores y que el botón de micrófono sigue visible sin desplazar.
- [x] 4.3 Añadir Reproducir/Pausar música a la notificación cuando haya lista. Verificar que Silenciar y Terminar siguen presentes.

## 5. Entrega

- [x] 5.1 Subir la versión a 0.3.0 y documentar la música en el README (uso, límites y calidad con Bluetooth). Verificar que pasan los tests y que `./gradlew assembleDebug` genera el APK.
- [x] 5.2 Instalar el APK en los dos teléfonos. Verificado con la 0.4.0, que incluye este change y sustituyó a la 0.3.0 antes de instalarla en el segundo teléfono. La música por archivos no se ha probado entre teléfonos.

# Proposal

## Why

Hoy cada uno oye su propia música. Piloto y copiloto quieren oír lo mismo a la vez, usando canciones o audios guardados en cualquiera de los dos teléfonos, sin internet y sin dejar de hablar.

## What Changes

- Elegir uno o varios archivos de audio del teléfono durante una sesión y añadirlos a una lista compartida.
- La app copia cada archivo al otro teléfono por el enlace local, y los dos lo reproducen a la vez.
- Cualquiera de los dos puede reproducir, pausar, cambiar de canción, quitarla de la lista o detener la música, desde la app. Reproducir y pausar también están en la notificación.
- Volumen de la música compartida propio de cada teléfono, separado de la voz.
- La música se pausa en ambos si entra una llamada telefónica, y sigue sonando si se corta el enlace.
- Las copias recibidas son temporales y se borran al terminar la sesión.

**Fuera de alcance:**
- Transmitir lo que suena en otras apps (Spotify, YouTube): esas apps pueden bloquear la captura.
- Archivos protegidos con DRM y descargas internas de apps de streaming.
- Guardar la canción recibida, listas permanentes, carátulas y letras.
- Mejorar la calidad de los audífonos Bluetooth clásicos: en modo llamada la música suena con calidad de llamada.

## Capabilities

### New Capabilities
- `shared-music`: lista compartida de archivos de audio, copia entre los teléfonos y reproducción sincronizada con control desde ambos.

### Modified Capabilities
<!-- Ninguna: los requisitos de voz, enlace y segundo plano no cambian. -->

## Impact

- Código: un paquete nuevo `music`, más `IntercomService`, `IntercomStore`, `SignalingMessage` y la pantalla de sesión.
- Protocolo: mensajes nuevos en el canal de control y una conexión aparte para los archivos. Si el compañero tiene una versión anterior, la voz funciona igual y la música aparece como no disponible.
- Dependencias y permisos: ninguno nuevo. Los archivos se eligen con el selector del sistema, que da acceso solo a lo elegido.
- Batería y espacio: copiar una canción gasta poco; las copias ocupan espacio temporal mientras dura la sesión.

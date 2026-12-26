# Proposal

## Why

La música compartida de la 0.3.0 solo sirve con archivos guardados en el teléfono. Piloto y copiloto quieren oír juntos lo que uno pone en YouTube Music u otra app, con internet en un solo teléfono.

## What Changes

- Un botón para transmitir al compañero el audio que suena en este teléfono, mientras siguen hablando.
- Android pide permiso cada vez que se empieza a transmitir.
- Anterior, reproducir/pausar y siguiente controlan la app de música del que transmite, desde cualquiera de los dos teléfonos. Cada uno ajusta su volumen.
- Rediseño visual de la pantalla con Material 3 y los colores del sistema.
- Aviso cuando no llega sonido, por ejemplo porque la app de música no permite capturarlo.
- La música por archivos se mantiene para cuando no hay señal.

Fuera de alcance: elegir canciones de la app de música desde el otro teléfono, mostrar el título de la canción, reproducir desde YouTube por vías no oficiales y eludir el bloqueo de las apps que no permiten la captura.

Esta es una versión mínima: sirve para comprobar en los teléfonos la calidad de sonido y la convivencia con el intercomunicador antes de ampliarla.

## Capabilities

### New Capabilities
- `audio-streaming`: transmisión en directo del audio de un teléfono al otro durante la sesión.

### Modified Capabilities

Ninguna.

## Impact

- Permiso nuevo `FOREGROUND_SERVICE_MEDIA_PROJECTION` y tipo `mediaProjection` en el servicio.
- Mensajes nuevos en el canal de control, que las versiones anteriores ignoran, y un puerto local más en el anfitrión.
- Los dos teléfonos necesitan la 0.4.0 para transmitir y la 0.5.0 para controlar la música a distancia.
- Depende de `compartir-musica`: reutiliza su tarjeta y su volumen de música.

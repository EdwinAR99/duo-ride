# Proposal

## Why

La app no explica cómo se conectan los teléfonos. Un usuario creyó que hacía falta el punto de acceso móvil, lo encendió y la sala no se creó: la app solo mostró "Reconectando", sin decir el motivo. Además, los permisos se piden todos juntos al crear o unirse, sin explicar para qué sirve cada uno.

## What Changes

- **Recorrido inicial**: la primera vez que se abre la app, una serie de pasos explica cómo conectarse, hablar, compartir música y usar los ajustes. Se puede saltar.
- **Permisos explicados**: cada permiso se pide en el paso que explica para qué sirve, uno por paso y solo cuando el usuario pulsa el botón. Rechazarlo no bloquea el recorrido.
- **Botón de información** en la pantalla principal: abre una guía de cómo funciona la app, con la opción de repetir el recorrido.
- **Permisos al crear o unirse**: se siguen pidiendo los imprescindibles que falten. Los opcionales ya rechazados no se vuelven a pedir ahí.
- **Fallo al crear la red**: la app indica qué revisar (punto de acceso apagado y Wi-Fi encendido) en lugar de mostrar "Reconectando", que queda solo para sesiones que llegaron a conectar.
- **Pantalla de inicio**: aclara que no hacen falta internet ni punto de acceso.
- **README**: los mismos avisos y el recorrido.

**Fuera de alcance:**
- Que el intercom funcione sobre el punto de acceso móvil.
- Mejorar la calidad de la voz: será otro change.
- Pedir acceso a los archivos: las canciones se eligen con el selector de Android, que no lo necesita.
- Vídeos, animaciones o traducción a otros idiomas.

## Capabilities

### New Capabilities
- `user-guide`: recorrido inicial con permisos explicados y guía de uso disponible en cualquier momento.

### Modified Capabilities
- `intercom-ui`: "Reconectando" se distingue de un primer intento de conexión, y el inicio aclara qué no hace falta.
- `device-pairing`: se añade qué debe ver el usuario cuando no se puede crear la red o unirse a ella.

## Impact

- Código: `MainActivity`, una pantalla nueva para el recorrido, un panel para la guía, `ScreenModel`, `IntercomStore`, `IntercomService`, textos y diseños.
- Permisos del manifiesto: ninguno nuevo.
- Protocolo entre teléfonos: sin cambios. Es compatible con la versión 0.5.1.
- Quien actualice desde una versión anterior también verá el recorrido una vez, con los permisos ya concedidos marcados.
- Riesgo principal: que el punto de acceso sea la causa del fallo se deduce del código y aún no se ha comprobado en los teléfonos.

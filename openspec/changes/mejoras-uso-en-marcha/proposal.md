# Proposal

## Why

La v1 funciona, pero su pantalla es una lista de textos y botones, y casi todo obliga a sacar el teléfono. Piloto y copiloto quieren ver de un vistazo si todo va bien (conexión, micrófonos, baterías) y ajustar o silenciar la voz con el mínimo esfuerzo.

## What Changes

- Pantalla rediseñada: estado de la conexión con color e icono, una tarjeta por persona y un botón de micrófono grande, usable con guantes. Los ajustes van en un panel aparte.
- Silenciar y reactivar el micrófono con el botón de los audífonos. Es opcional y viene desactivado, porque mientras está activo ese botón deja de controlar la música.
- Batería del teléfono y de los audífonos, propia y del compañero, en pantalla, con aviso sonoro cuando la propia está baja.
- Control de volumen de la voz del compañero, independiente del volumen de la música.
- Activación por voz opcional: solo se transmite cuando el usuario habla, con sensibilidad ajustable. Por defecto se mantiene el micrófono abierto.
- Los ajustes se recuerdan entre sesiones.

**Fuera de alcance:**
- Compartir música o audios entre los teléfonos: será otro change.
- Comandos de voz ("silenciar", "subir volumen").
- Batería de cada auricular por separado y del estuche.

## Capabilities

### New Capabilities
- `intercom-ui`: pantalla principal y ajustes: qué se ve en cada estado, controles aptos para guantes y persistencia de los ajustes.
- `headset-controls`: control del intercom con el botón de los audífonos.
- `battery-status`: batería de los teléfonos y audífonos de ambos, y avisos de batería baja.

### Modified Capabilities
- `voice-intercom`: se añaden el volumen de la voz del compañero y la activación por voz. Los requisitos actuales no cambian.

## Impact

- Código: `MainActivity` y recursos de interfaz, `IntercomService`, `IntercomStore`, `RtcSession`, `AudioRouter`, `Tones` y el mensaje de estado de `SignalingMessage`.
- Protocolo: el mensaje de estado gana campos opcionales. Un teléfono con la v1 sigue siendo compatible, sin las baterías.
- Dependencias y permisos: ninguno nuevo. La batería de los audífonos usa el permiso Bluetooth que la app ya pide.
- Riesgo principal: qué envían los audífonos al pulsar su botón durante el modo llamada depende del modelo. No se ha comprobado con los audífonos del usuario.

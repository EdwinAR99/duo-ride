# Proposal

## Why

La pantalla dice "Esperando tu voz" o "Transmitiendo", pero no muestra si el micrófono capta algo ni cuánto falta para que se active. Por eso el fallo de la 0.8.0, en el que el micrófono dejaba de grabar, parecía un problema de sensibilidad, y hoy la sensibilidad se elige a ciegas.

## What Changes

- Barra de nivel del micrófono en la tarjeta del usuario, durante la sesión.
- Color distinto según si el sonido se envía al compañero o solo se capta.
- Con la activación por voz encendida, una marca en el nivel que hay que superar, que se mueve con el ruido de fondo.
- La misma barra en Ajustes, bajo la sensibilidad, para compararla con una sesión abierta.

Versión prevista: 0.9.0.

Fuera de alcance: mostrar el nivel del compañero, encender el micrófono fuera de una sesión, cambiar cómo se detecta la voz y guardar los niveles que muestra la barra.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `intercom-ui`: la pantalla y los ajustes muestran el nivel del micrófono, si se envía y el punto de activación.

## Impact

- `audio/VoiceGate`, `service/IntercomService`, `MainActivity`, `ui/SettingsSheet`, una vista nueva en `ui/`, `activity_main.xml`, `sheet_settings.xml` y `strings.xml`.
- `docs/guia.md` y la captura de la sesión del README.
- Parte del cambio `voz-fiable`: necesita su medición del micrófono, incluida en la 0.8.1.
- Sin dependencias ni permisos nuevos. No cambia lo que se envía al otro teléfono: funciona aunque el compañero tenga otra versión.

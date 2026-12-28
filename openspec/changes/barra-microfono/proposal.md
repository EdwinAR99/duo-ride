# Proposal

## Why

La pantalla dice "Esperando tu voz" o "Transmitiendo", pero no muestra si el micrófono capta algo ni cuánto falta para que se active. Por eso el fallo de la 0.8.0, en el que el micrófono dejaba de grabar, parecía un problema de sensibilidad, y hoy la sensibilidad se elige a ciegas.

## What Changes

- Botón "Probar micrófono" en Ajustes, bajo la sensibilidad, que muestra una barra con lo que capta el micrófono. Funciona sin una sesión.
- La misma barra, opcional y apagada por defecto, en la tarjeta del usuario durante la sesión.
- Color distinto según si el sonido se envía al compañero o solo se capta.
- Con la activación por voz encendida, una marca en el nivel que hay que superar, que se mueve con el ruido de fondo.

Versión prevista: 0.9.0.

Fuera de alcance: mostrar el nivel del compañero, oírse a uno mismo, cambiar cómo se detecta la voz y guardar los niveles que muestra la barra.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `intercom-ui`: prueba del micrófono en los ajustes y nivel opcional en la sesión, con el punto de activación.

## Impact

- `audio/`, `rtc/` (prueba sin sesión), `service/IntercomService`, `service/SettingsStore`, `MainActivity`, `ui/SettingsSheet`, una vista nueva en `ui/`, `activity_main.xml`, `sheet_settings.xml` y `strings.xml`.
- `docs/guia.md` y la captura de la sesión del README.
- Parte del cambio `voz-fiable`: necesita su medición del micrófono, incluida en la 0.8.1.
- Sin dependencias ni permisos nuevos. No cambia lo que se envía al otro teléfono: funciona aunque el compañero tenga otra versión.

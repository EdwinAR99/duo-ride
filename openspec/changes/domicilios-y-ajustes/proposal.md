# Proposal

## Why

"Modo trabajo" no dice para qué sirve: lleva la dirección de un pedido al teléfono de la moto. Los ajustes han crecido hasta ser una sola lista larga, con todo al mismo nivel. Y el README principal está en español, lo que limita quién encuentra y entiende el proyecto.

## What Changes

- "Modo trabajo" pasa a llamarse **"Modo domicilios"** ("Delivery mode") y "Teléfono de trabajo", **"Teléfono de pedidos"** ("Orders phone"). "Teléfono de la moto" no cambia. Los teléfonos ya vinculados siguen funcionando sin volver a escanear el QR.
- Ajustes por apartados: el volumen del compañero queda a la vista y el resto se agrupa en Voz y micrófono, Audífonos, Idioma, Actualizaciones, y Ayuda y diagnóstico. Cada fila muestra su valor actual.
- `README.md` completo en inglés, con capturas en inglés. El español pasa a `README.es.md`, enlazado arriba.
- Se retiran de las características del README, en los dos idiomas, "Actualizaciones desde la app", "Estado de un vistazo" y "Español e inglés": son detalles de la app, no funciones principales. La app las conserva.
- Descripción del repositorio en inglés y temas para que aparezca en las búsquedas de GitHub.

Versión prevista: 0.9.1.

Fuera de alcance: ajustes nuevos, cambios en cómo funciona el modo domicilios, traducir `docs/` y renombrar el código interno.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `intercom-ui`: los ajustes se organizan por apartados.
- `companion-link`: nombre del modo y de los teléfonos. Aún está en el cambio `modo-trabajo`, sin archivar.
- `user-guide`: la sección de la guía cambia de nombre. También está en `modo-trabajo`.

## Impact

- `ui/SettingsSheet.kt` y `res/layout/sheet_settings.xml`.
- Unos 20 textos por idioma en `strings_work.xml`, 2 en `strings_update.xml` y la guía de la app.
- `README.md`, `README.es.md` (nuevo), `README.en.md` (se elimina), `docs/guia.md`, `docs/desarrollo.md` y `docs/capturas/`.
- Descripción y temas del repositorio en GitHub, que son públicos y se cambian solo con aprobación.
- Sin permisos ni dependencias nuevas. No cambian los datos guardados, el QR ni la comunicación entre teléfonos.
- `modo-trabajo` debe archivarse antes que este cambio.

# Proposal

## Why

Al actualizar a la 0.8.1, un teléfono con 14 GB libres mostró un aviso de falta de espacio y hubo que descargar la app a mano desde GitHub, adonde la app no ofrece ningún enlace. Además, la app solo está en español, lo que deja fuera a quien no lo habla.

## What Changes

- La app cuenta como libre el espacio que Android puede recuperar de la caché, y solo dice que falta espacio cuando es así, con las cifras.
- El diagnóstico anota por qué falló una actualización, para encontrar la causa si se repite.
- Enlaces a GitHub: a la página del proyecto desde Ajustes, y a la descarga manual cuando falla una actualización.
- La app en español e inglés, con selector en Ajustes: idioma del teléfono, español o inglés.
- Novedades de cada versión en los dos idiomas.
- README en inglés aparte (`README.en.md`), enlazado desde el español, que sigue siendo el principal.

Versión prevista: 0.9.0, junto con `barra-microfono`.

Fuera de alcance: otros idiomas, traducir `docs/` y reconocer direcciones de fuera de Colombia en el modo trabajo.

## Capabilities

### New Capabilities

- `app-language`: idioma de la app y cómo se elige.

### Modified Capabilities

- `app-updates`: comprobación de espacio, causa de los fallos y descarga manual. Aún está en el cambio `actualizaciones-github`, sin archivar.
- `release-publishing`: novedades en los dos idiomas. También está en `actualizaciones-github`.

## Impact

- `update/` (`Updater`, `UpdateSheet`, `ReleaseInfo`), `diag/DiagEvent`, `ui/SettingsSheet`.
- Todos los textos: unos 230 ya son recursos y unos 65 están escritos en el código (`ScreenModel`, `IntercomStore`, `IntercomService`, música, transmisión y Wi-Fi Direct).
- `scripts/release.py`, `novedades/` y `README.en.md`.
- Sin dependencias ni permisos nuevos. Las versiones anteriores siguen leyendo `version.json`.
- `actualizaciones-github` debe archivarse antes que este cambio.

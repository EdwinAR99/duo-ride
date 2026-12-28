# Design

## Context

- `Updater.download()` muestra "No hay espacio" en cuatro casos: Android no da la carpeta de la app, `usableSpace` es menor que el doble del APK (unos 106 MB), el gestor de descargas dice que falta espacio o lo dice el instalador. El primero no tiene que ver con el espacio, y `usableSpace` no cuenta la caché que Android puede borrar.
- Con 14 GB libres, la cuenta de la caché no explica el fallo visto. El usuario confirma que el aviso era el de la app, "No hay espacio suficiente en el teléfono", al ir a descargar. Eso descarta el instalador y deja tres causas: Android no dio la carpeta, `usableSpace` devolvió poco o cero (también da cero cuando no puede leer la carpeta) o el gestor de descargas rechazó el archivo. **Falta saber cuál**: la 0.8.0 no lo anotaba.
- El APK de depuración no puede actualizarse (otra firma): la descarga real solo se prueba con una versión firmada.
- Unos 65 textos están en clases sin Android, que se prueban en el PC comparando frases en español.
- `minSdk` 29: el idioma por app es del sistema desde Android 13; antes lo gestiona AppCompat, y solo para las pantallas, no para servicios ni notificaciones.

## Goals / Non-Goals

**Goals:**
- Que el próximo fallo de actualización se pueda explicar con el diagnóstico.
- Que no quede ningún texto fuera de los recursos, y que lo detecte una prueba.

**Non-Goals:**
- Un sistema de traducción externo.

## Decisions

### D1. Espacio con `StorageManager.getAllocatableBytes`
Incluye la caché que Android puede borrar. Puede tardar segundos, así que se llama fuera del hilo principal. Si falla con `IOException`, no se bloquea la descarga: decide el gestor de descargas. Si falta espacio, se abre `ACTION_MANAGE_STORAGE` con lo que hace falta.

Se sigue pidiendo el doble del APK, porque al instalar se copia entero otra vez.

### D2. Cada causa, su mensaje y su registro
La carpeta no disponible pasa a ser un fallo de descarga. `DiagEvent` gana un evento con campos cerrados: paso, código de Android, bytes necesarios y disponibles. Sigue sin admitir texto libre, como el resto del diagnóstico.

Antes de programar la corrección se intenta reproducir el fallo en el teléfono donde ocurrió. Si no se puede, se publica igualmente: corrige los dos defectos conocidos, y el registro mostrará si había otro.

### D3. Enlaces fijos
Las direcciones salen de la misma constante que la descarga, no de `version.json`. Se abren con `ACTION_VIEW`; si nada responde, se muestra la dirección.

### D4. Inglés como recurso por defecto
Los textos en español pasan a `values-es` y el inglés queda en `values`. Android usa `values` cuando no hay traducción: así un teléfono en francés ve inglés. La alternativa, dejar el español por defecto, mostraría español en cualquier otro idioma.

### D5. Textos como valores, no como frases
Las clases sin Android devuelven `UiText` (recurso y argumentos) y la pantalla lo convierte en texto. Las pruebas comparan recursos en lugar de frases. Se descarta pasarles un `Context`: dejarían de probarse en el PC.

### D6. Selector con AppCompat
`AppCompatDelegate.setApplicationLocales` con `autoStoreLocales`, más `localeConfig` para los ajustes de Android 13 o superior. La notificación y los avisos del servicio usan un contexto creado con el idioma elegido, porque AppCompat no lo aplica a servicios en Android 12 o anterior. El servicio renueva la notificación al cambiar de idioma.

Cambiar de idioma recrea la pantalla; la sesión vive en el servicio y no se ve afectada.

### D7. Mensajes entre teléfonos
Los motivos de error de la música viajan hoy como texto en español. Se añade un código y se mantiene el texto: las versiones anteriores leen el texto y las nuevas traducen el código. Si llega un texto sin código, se muestra tal cual. El rechazo de una canción añade también el título en su propio campo, porque el texto antiguo los lleva juntos.

### D8. Novedades
`version.json` conserva `notes` en español y añade `notes_en`. Las versiones anteriores ignoran el campo nuevo. `release.py` exige `novedades/<versión>.txt` y `novedades/<versión>.en.txt`.

### D9. README
El español sigue siendo `README.md`, porque es el idioma de quienes usan hoy la app. `README.en.md` es una versión más corta: qué es, capturas, instalación, funciones, límites, privacidad y licencia. Para los pasos de uso remite a la guía incluida en la app, que estará en inglés, porque `docs/guia.md` no se traduce. Dos documentos completos se desincronizarían enseguida.

Si se busca llegar a gente de otros países, basta con intercambiar los dos archivos.

## Risks / Trade-offs

- [Mover todos los textos rompe alguno] → Lint exige que ninguna traducción falte, y una prueba busca textos escritos en el código.
- [El inglés suele ocupar menos, pero algunos botones pueden cortarse] → Revisar las pantallas en los dos idiomas con letra grande.
- [La causa real del aviso de espacio puede ser otra] → D2 la deja anotada, y el enlace de D3 permite actualizar mientras tanto.
- [Choca con `barra-microfono`, que también cambia `strings.xml` y Ajustes] → Empezar cuando ese cambio esté en `main`.

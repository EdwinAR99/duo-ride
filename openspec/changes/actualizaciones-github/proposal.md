# Proposal

## Why

Hoy cada versión se compila en el PC y se instala a mano en los dos teléfonos, que además deben tener la misma. Con el código y las versiones en GitHub, cada teléfono puede avisar de una versión nueva e instalarla desde la propia app.

## What Changes

- **Repositorio público en GitHub** con el código y su historial.
- **Publicación automática**: al subir una etiqueta de versión, GitHub comprueba, compila, firma y publica el APK con sus novedades.
- **Aviso en la app**: al abrirla, como máximo una vez al día, comprueba si hay una versión nueva. También se puede buscar a mano o apagar la comprobación automática.
- **Actualizar desde la app**: muestra las novedades y el tamaño, descarga al pulsar y pide a Android que instale. El usuario confirma siempre.
- **Sin interrumpir**: no se busca, descarga ni instala nada nuevo con un intercom o el modo trabajo activos.
- **Aviso de versiones distintas** al conectar el intercom.
- **BREAKING**: la app pasa a firmarse con una clave propia. También cambia de identificador. Hay que desinstalar una vez la versión actual en cada teléfono; se pierden los ajustes y el vínculo del modo trabajo.

- **Nombre e icono nuevos**: la app pasa a llamarse Dúo Ride, con un icono de dos cascos.

**Fuera de alcance:**
- Instalar sin confirmación o descargar sin que el usuario lo pida.
- Pasar la actualización de un teléfono al otro sin internet.
- Volver a una versión anterior desde la app y canales de prueba.
- Google Play y otras tiendas.

## Capabilities

### New Capabilities
- `app-updates`: buscar, descargar e instalar versiones nuevas desde la app, y avisar si los dos teléfonos tienen versiones distintas.
- `release-publishing`: qué debe cumplir una versión para publicarse y qué contiene.

### Modified Capabilities
- `user-guide`: la guía explica cómo actualizar y qué conexión hace la app para ello.

## Impact

- Código: paquete nuevo `update`, un aviso en el inicio, una sección en Ajustes, textos, guía y README.
- Protocolo del intercom: un campo opcional con la versión. Las versiones anteriores lo ignoran.
- Manifiesto: permiso `REQUEST_INSTALL_PACKAGES`. Android pide al usuario autorizar a la app la primera vez.
- Repositorio: flujos de GitHub Actions, un archivo de novedades por versión y la clave de firma guardada como secreto.
- Dependencias de la app: ninguna nueva.
- Privacidad: la app se conecta a GitHub, que ve la dirección IP del teléfono. No se envía ningún dato del usuario.
- Riesgo principal: perder la clave de firma, porque ninguna app instalada podría actualizarse.
- Incluye el código de `modo-trabajo` (0.7.0), que sigue abierto por pruebas aplazadas.

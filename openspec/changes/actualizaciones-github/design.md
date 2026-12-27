# Design

## Context

Motivación en proposal.md - Why. Condiciones que marcan el diseño:

- No hay remoto, rama `main` ni clave de release. `app/build.gradle.kts` ya lee la firma de `keystore.properties`, pero ese archivo no existe: solo se han generado APK de depuración.
- El APK pesa unos 57 MB, y el teléfono de la moto usa los datos móviles del otro.
- El modo activo ya se conoce: `IntercomStore.state` y `WorkStore.config`.
- `PeerState` ya lleva campos opcionales que las versiones anteriores ignoran.

```
  git push v0.8.0
       |
  Actions: comprobar -> tests -> compilar -> firmar -> publicar
       |
  Release v0.8.0:  duo-ride.apk  +  version.json
       |
  App:  version.json -> ¿más nueva? -> aviso -> [Descargar]
          -> SHA-256 correcto -> [Instalar] -> confirma Android
```

## Goals / Non-Goals

**Goals:**
- Que la app no contenga ningún token ni dependa de un servidor propio.
- Que publicar sea subir una etiqueta.
- Comparación de versiones, lectura de `version.json` y reglas de cuándo actuar en clases puras con tests.

**Non-Goals:**
- Actualizaciones parciales o APK por tipo de procesador.
- Reducir el tamaño del APK.

## Decisions

### D1. Leer un archivo publicado, no la API de GitHub
Cada versión incluye `version.json` con `versionCode`, `versionName`, `size`, `sha256` y `notes`. La app lo pide en `https://github.com/EdwinAR99/<repositorio>/releases/latest/download/version.json`.
- **Alternativa**: `GET /releases/latest`. Sin token admite 60 consultas por hora y dirección IP, y los operadores móviles suelen compartir una IP entre muchos usuarios. Además obliga a comparar nombres de versión en vez de `versionCode`.

La app construye la dirección del APK con `versionName` (`releases/download/v<versión>/duo-ride.apk`), sin aceptar una dirección escrita en el archivo. Así tampoco se mezclan dos versiones si se publica otra a mitad. `versionName` solo se acepta con el formato `n.n.n`; el tamaño máximo de `version.json` es 64 KB.

### D2. Paquete `update`
- `ReleaseInfo`: lectura y validación de `version.json`.
- `UpdateRules`: si toca comprobar, si hay versión nueva y si se puede actuar con el modo actual.
- `UpdateStore`: última comprobación, versión ofrecida, descarga en curso e interruptor. Guarda el estado, para que cerrar la app no pierda la descarga.
- `Updater`: consulta, descarga e instalación.
- `UpdateSheet`: novedades, tamaño, avance y botones.

La consulta usa `HttpURLConnection`: es una sola petición y no justifica una dependencia. El límite de 24 horas cuenta solo las consultas que funcionaron.

### D3. Descargar con `DownloadManager`
Continúa aunque se cierre la app o se pierda la red, y muestra su propia notificación. Guarda en la carpeta externa privada de la app, sin permisos de almacenamiento. El archivo se borra al instalarse, al fallar la comprobación y al aparecer una versión más nueva.
- **Alternativa**: descargar en un servicio propio. Habría que programar la reanudación y sumar otro servicio en primer plano a los dos existentes.

### D4. Instalar con `PackageInstaller`
Comprobados el tamaño y el SHA-256, el APK se copia a una sesión de instalación y Android pide confirmar. Informa de cada fallo (firma distinta, sin espacio, cancelado), que se traduce a un mensaje propio. Requiere `REQUEST_INSTALL_PACKAGES` y que el usuario autorice a la app en Ajustes; se comprueba con `canRequestPackageInstalls()`.
- **Alternativa**: abrir el APK con `ACTION_VIEW`. Es más corto, pero no permite saber por qué falló.
- **Alternativa**: actualizar sin confirmación, posible desde Android 12 con `UPDATE_PACKAGES_WITHOUT_USER_ACTION`. No se usa: la app se cierra al instalar y el usuario debe decidir cuándo.

La garantía de origen es la firma: Android rechaza un APK firmado con otra clave aunque alguien altere la publicación. El SHA-256 solo detecta descargas dañadas, porque está en el mismo sitio que el APK.

### D5. Cuándo se puede actuar
`UpdateRules` permite buscar, descargar e instalar solo sin intercom ni modo trabajo activos. Se vuelve a comprobar justo antes de abrir la instalación. Una descarga ya iniciada no se cancela al empezar una sesión: la hace el sistema y no toca el audio.

### D6. Versión del compañero
`PeerState` añade el campo opcional `ver` con el `versionCode`. Si falta, el otro teléfono es anterior a la 0.8.0. El aviso aparece en la pantalla de la sesión y no suena.
- **Alternativa**: en `Hello` y `Welcome`. `Welcome` no tiene campos y cambiarlo toca la autenticación.

### D7. Firma
Una clave RSA nueva, creada por el usuario en su PC con el comando del README. Hay tres copias: el PC, un sitio seguro fuera de él y los secretos de GitHub. Las contraseñas las escribe el usuario directamente en `keystore.properties` y en `gh secret set`, nunca en una conversación ni en un archivo del repositorio.

El APK de depuración pasa a llamarse `com.duoride.app.debug`, para instalarlo junto al publicado sin choque de firmas. En él, la búsqueda de actualizaciones está desactivada.

### D8. Flujos de GitHub Actions
- `ci.yml`: en `main` y en propuestas de cambio, ejecuta `testDebugUnitTest lintDebug`, sin secretos y con permiso de solo lectura.
- `release.yml`: con etiquetas `v*`. Los secretos están en el entorno `release`, limitado a esas etiquetas. Pasos:
  1. Comprobar que la etiqueta es `versionName`, que `versionCode` supera al del `version.json` publicado (si aún no hay ninguno, se omite) y que existe `novedades/<versión>.txt`.
  2. Ejecutar pruebas y análisis.
  3. Reconstruir la clave en una carpeta temporal y ejecutar `assembleRelease`.
  4. Comprobar con `apksigner` que la huella del certificado es la esperada, escrita en el flujo. La huella es pública.
  5. Generar `version.json` y publicar los dos archivos a la vez con `gh release create`.

Las acciones de terceros se fijan por el identificador del commit. No se usa `pull_request_target`, que daría secretos a propuestas ajenas.

### D9. Repositorio
Nombre propuesto: `duo-ride`, en la cuenta EdwinAR99. La rama `main` se crea desde la actual. Una revisión inicial del historial no encontró claves escritas en el código, ni correos, teléfonos o rutas personales; la tarea 1.2 la repite sobre lo que se vaya a publicar, imágenes incluidas.

### D10. Nombre, icono e identificador
El usuario eligió el nombre "Dúo Ride" y el icono de dos cascos. El nombre anterior se parecía a Intermoto, otra app de intercomunicador. El identificador pasa a `com.duoride.app` ahora, porque después de publicar obligaría a todos a reinstalar. Para Android es otra app: no reemplaza a "Intercom Moto", que hay que desinstalar.
- El paquete del código (`com.interconn.moto`), los estilos y las etiquetas de los QR no cambian: no se ven, y así los QR siguen siendo compatibles.
- Los changes archivados conservan el nombre antiguo.

## Risks / Trade-offs

- [Perder la clave de firma] → Copia fuera del PC antes de publicar nada (tarea 1.1).
- [Se filtra la clave] → Entorno limitado a etiquetas, acciones fijadas y ningún secreto en propuestas ajenas. Si ocurre, hay que cambiar la clave y reinstalar.
- [Google exigirá verificar a los desarrolladores] → Ya se aplica en cuatro países y se extenderá en 2027. Puede impedir instalar en teléfonos certificados las apps sin registrar, salvo por ADB o el flujo avanzado. El registro necesita la identidad del usuario, así que lo decide él; Google ofrece una cuenta para aficionados.
- [Algunos fabricantes añaden avisos propios al instalar] → Se prueba en los dos teléfonos y la guía lo menciona.
- [Una versión publicada con un fallo grave] → No se puede volver atrás desde la app: se publica otra con número mayor.
- [El historial público no se puede retirar] → Revisión antes de subirlo.

## Migration Plan

1. Crear la clave cuanto antes. Si se instala una 0.7.0 firmada con ella antes de la jornada de prueba, el vínculo y los ajustes se pierden solo una vez, al principio.
2. Crear `main` y el repositorio. `modo-trabajo` sigue abierto por las pruebas que el usuario aplazó el 27-12-2026; no bloquea la publicación.
3. Instalar en los dos teléfonos la 0.7.0 firmada, con el actualizador y `versionCode` 8.
4. Publicar la 0.8.0 con `versionCode` 9 y actualizar los teléfonos desde la app. Así la primera publicación también prueba el proceso completo.

Para volver atrás: marcar la versión como borrador deja de ofrecerla; quien ya la instaló necesita una versión posterior.

## Open Questions

- Licencia del código. Sin ella, se puede ver pero no reutilizar. Puede añadirse en cualquier momento.
- Registro en la verificación de desarrolladores de Google. No bloquea la 0.8.0.

# Tasks

## 1. Clave y repositorio

- [x] 1.1 El usuario crea la clave de firma y `keystore.properties` (D7) y guarda una copia fuera del PC. Verificar que `./gradlew assembleRelease` genera un APK firmado, que `apksigner verify --print-certs` muestra su huella y que git ignora los dos archivos.
- [x] 1.2 Revisar todo el historial y las imágenes en busca de claves, datos personales o de clientes. Verificar que no queda ninguno y enseñar el resultado al usuario antes de publicar.
- [x] 1.3 Crear `main` y, tras la confirmación del usuario, el repositorio público (D9). Verificar que el código se ve sin iniciar sesión en GitHub.
- [ ] 1.4 Dar al APK de depuración su propio identificador (D7). Verificar que se instala junto al firmado.
- [ ] 1.5 Cambiar el nombre, el icono y el identificador (D10). Verificar que no queda el nombre antiguo en la app ni en el README, y en un teléfono que el icono se ve completo, también con iconos temáticos.

## 2. Publicación (release-publishing)

- [x] 2.1 Crear `ci.yml` (D8). Verificar que se ejecuta y pasa en `main`, sin acceso a secretos.
- [x] 2.2 El usuario carga la clave y las contraseñas en el entorno `release`, limitado a etiquetas `v*`. Verificar con `gh secret list --env release` que están los nombres esperados.
- [x] 2.3 Escribir en un script las comprobaciones de etiqueta, `versionCode` y novedades, y la creación de `version.json`. Verificar en local los casos correctos y los tres rechazos de la spec.
- [x] 2.4 Crear `release.yml` (D8). Verificar que una etiqueta equivocada falla sin publicar nada, y borrarla después.
- [x] 2.5 Documentar en el README cómo publicar una versión y cómo guardar la clave. Verificar que los pasos coinciden con los flujos.

## 3. Buscar versiones (app-updates)

- [x] 3.1 Crear `ReleaseInfo` (D1). Verificar con tests unitarios: archivo válido, campos ausentes, versión con formato extraño y archivo demasiado grande.
- [x] 3.2 Crear `UpdateRules` y `UpdateStore` (D2, D5). Verificar con tests unitarios: el límite de 24 horas, el interruptor apagado, versión igual, mayor y menor, y cada modo activo.
- [ ] 3.3 Consultar la versión publicada al abrir la app y a mano. Verificar en un teléfono que sin internet la app abre igual y sin errores, y que la búsqueda manual sí informa del fallo.
- [ ] 3.4 Añadir el aviso del inicio y la sección de Ajustes con versión, botón e interruptor. Verificar en los dos temas y con la letra al máximo, y que durante una sesión la búsqueda aparece desactivada con su motivo.

## 4. Descargar e instalar (app-updates)

- [ ] 4.1 Crear `UpdateSheet` y la descarga (D3). Verificar en un teléfono: avance, cancelar, cortar la red a mitad y cerrar la app durante la descarga.
- [x] 4.2 Comprobar tamaño y SHA-256 y borrar los archivos que sobran. Verificar con tests unitarios un archivo alterado y otro incompleto.
- [ ] 4.3 Instalar con `PackageInstaller` y pedir la autorización de Android (D4). Verificar en un teléfono: primera autorización sin repetir la descarga, cancelar la confirmación y un APK con otra firma.
- [ ] 4.4 Bloquear la instalación con un modo activo (D5). Verificar en los teléfonos que, si se crea un intercom durante la descarga, la voz no se corta y la instalación se ofrece al terminar.

## 5. Versión del compañero (app-updates)

- [x] 5.1 Añadir `ver` a `PeerState` y el aviso en la sesión (D6). Verificar con tests unitarios: misma versión, más nueva, más antigua y sin campo; y que un mensaje sin `ver` se sigue leyendo.

## 6. Guía (user-guide)

- [x] 6.1 Añadir la sección de actualizaciones a la guía y al README, cambiar la instalación del README para descargar desde GitHub y actualizar Privacidad con la conexión a GitHub. Verificar que "sin servidores" y "sin cobertura" siguen siendo ciertos donde aparecen.

## 7. Entrega

- [x] 7.1 Instalar en los dos teléfonos la 0.7.0 firmada, que ya lleva el actualizador (`versionCode` 8). Verificar que el intercom conecta y anotar ajustes y vínculo. La conexión del intercom se probó ya con la 0.8.0 (7.4).
- [x] 7.2 Subir a 0.8.0 con `versionCode` 9, escribir `novedades/0.8.0.txt` y, tras la confirmación del usuario, subir la etiqueta. Verificar que se publican el APK y `version.json`, y que su SHA-256 coincide.
- [x] 7.3 Actualizar los dos teléfonos desde la app. Verificar que quedan en la 0.8.0, con los ajustes y el vínculo intactos y sin aviso pendiente.
- [x] 7.4 Probar una sesión de intercom y un envío del modo trabajo con la 0.8.0. Verificar que funcionan como en la 0.7.0.

# Tasks

## 1. Modo domicilios

- [x] 1.1 Cambiar los nombres en `strings_work.xml` y `strings_update.xml` de los dos idiomas, sin tocar identificadores (D1, D2). Verificar que no queda "modo trabajo", "teléfono de trabajo", "work mode" ni "work phone" en los textos, y que pasan `TextsTest` y lint.
- [x] 1.2 Actualizar `docs/guia.md` y `docs/desarrollo.md`, con la sección y el ancla `#modo-domicilios`. Verificar que todos los enlaces internos llevan a un sitio existente.
- [ ] 1.3 Revisar en el teléfono el inicio, la elección de teléfono, el vínculo, la notificación y la guía en los dos idiomas. Verificar que ningún texto se corta con la letra al máximo.
- [ ] 1.4 Instalar la 0.9.1 sobre una 0.9.0 ya vinculada. Verificar que conserva la función del teléfono y el vínculo, y que llega una captura sin escanear otro QR, con uno y con los dos teléfonos actualizados.

## 2. Ajustes por apartados

- [x] 2.1 Crear la función que resume el valor de cada fila (D4). Verificar con pruebas: micrófono siempre abierto y por voz con cada sensibilidad, botón de los audífonos, los tres idiomas, y versión instalada y nueva.
- [ ] 2.2 Dividir `sheet_settings.xml` y `SettingsSheet` en la lista y los cinco apartados (D3). Verificar en el teléfono que cada control sigue guardando y aplicando su valor, con y sin sesión.
- [x] 2.3 Añadir volver, atrás y el apartado guardado. Verificar que atrás vuelve a la lista y luego cierra, y que cambiar el idioma o girar el teléfono mantiene el apartado.
- [x] 2.4 Terminar la prueba del micrófono al salir del apartado (D5). Verificar que el indicador de micrófono de Android se apaga al volver a la lista.
- [x] 2.5 Avisar de una versión nueva en su fila. Verificar con una versión simulada más nueva.
- [x] 2.6 Actualizar los apartados de Ajustes en la guía de la app y en `docs/guia.md`. Verificar que los nombres coinciden con los de la pantalla.
- [x] 2.7 Revisar los ajustes con tema claro y oscuro, letra al máximo, los dos idiomas y TalkBack. Verificar que nada se corta y que TalkBack lee cada fila con su valor y anuncia el apartado al abrirlo.

## 3. README y repositorio

- [x] 3.1 Escribir `README.md` completo en inglés, pasar el español a `README.es.md`, eliminar `README.en.md` y corregir los enlaces de `docs/` (D6). Verificar que los dos tienen las mismas secciones y que ningún enlace está roto.
- [x] 3.2 Retirar de los dos README "Actualizaciones desde la app", "Estado de un vistazo" y "Español e inglés", también de los pies de las capturas. Verificar que quedan cuatro características y que Instalación sigue explicando cómo actualizar.
- [x] 3.3 Hacer las capturas de inicio, QR, modo domicilios y ajustes en inglés, y renovar inicio, modo domicilios y ajustes en español (D7). Verificar que no muestran datos personales ni un QR activo, y que el usuario las aprueba.
- [x] 3.4 Hacer en inglés las capturas de sesión y música, con los dos teléfonos. Verificar que el usuario las aprueba y que `README.md` ya no usa imágenes en español.
- [ ] 3.5 Con aprobación del usuario, cambiar la descripción y los temas del repositorio (D8). Verificar con `gh repo view`.

## 4. Versión 0.9.1

- [x] 4.1 Subir a 0.9.1 (`versionCode` 12) y escribir las novedades en los dos idiomas, con el nombre anterior del modo. Verificar con `scripts/release.py check v0.9.1`.
- [x] 4.2 Pasar todas las pruebas, lint y la compilación. Verificar que no hay errores.
- [ ] 4.3 Hacer una sesión real entre los dos teléfonos y cambiar volumen y sensibilidad desde los ajustes. Verificar que se aplican al momento y que no hay cortes.
- [ ] 4.4 Con aprobación del usuario, publicar la 0.9.1. Verificar el APK publicado y que un teléfono se actualiza desde la app sin perder datos.

## Workflow follow-up

- Archivar `modo-trabajo` antes que este cambio.
- Al archivar, cambiar "modo trabajo" y "teléfono de trabajo" en el resto de `companion-link`, `destination-handoff` y `app-updates`, donde solo son el nombre y no cambian lo exigido.

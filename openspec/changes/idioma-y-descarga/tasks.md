# Tasks

Requiere que `barra-microfono` esté en `main`.

## 1. Descarga y espacio

- [ ] 1.1 Reproducir el aviso de espacio en el teléfono donde ocurrió, y anotar en design.md cuál de las tres causas posibles es. Verificar que la causa queda confirmada o marcada como no reproducida.
- [x] 1.2 Calcular el espacio con `getAllocatableBytes` y separar la carpeta no disponible de la falta de espacio (D1, D2). Verificar con pruebas: espacio de sobra, solo contando la caché, insuficiente, error al consultarlo y sin carpeta.
- [x] 1.3 Anotar cada fallo en el diagnóstico (D2). Verificar con pruebas que aparecen el paso, el código y los bytes, y que no se admite texto libre.
- [ ] 1.4 Mostrar lo que falta y abrir el gestor de almacenamiento. Verificar en un teléfono que el aviso muestra las cifras y que el gestor se abre.

## 2. Enlaces a GitHub

- [ ] 2.1 Añadir el enlace al proyecto en Ajustes y el de descarga manual cuando falla una actualización (D3). Verificar en un teléfono que abren la página correcta y que sin navegador se muestra la dirección.
- [x] 2.2 Mencionar los dos enlaces en `docs/guia.md`. Verificar que los textos coinciden con los de la app.

## 3. Textos fuera del código

- [x] 3.1 Crear `UiText` y pasar a recursos los textos de `ScreenModel`, `IntercomStore` y `UpdateRules` (D5). Verificar que las pruebas actuales pasan comparando recursos.
- [x] 3.2 Pasar a recursos los textos del servicio, Wi-Fi Direct, música y transmisión. Verificar con una prueba que no quedan textos para el usuario escritos en el código.
- [x] 3.3 Enviar los errores de la música con código y texto (D7). Verificar con pruebas los casos nuevo-nuevo, nuevo-anterior y anterior-nuevo.

## 4. Inglés y selector

- [x] 4.1 Mover el español a `values-es` y escribir el inglés en `values` (D4), también el recorrido y la guía de la app. Verificar que lint no encuentra traducciones que falten.
- [ ] 4.2 Añadir el selector en Ajustes y `localeConfig` (D6). Verificar en Android 13 o superior que coincide con los ajustes del sistema y que se conserva al reiniciar; en Android 12 o anterior, con un emulador, lo segundo.
- [x] 4.3 Aplicar el idioma a la notificación y a los avisos del servicio. Verificar que al cambiarlo durante una sesión cambian y la voz no se corta.
- [ ] 4.4 Revisar todas las pantallas en los dos idiomas, con letra normal y máxima. Verificar que nada necesario queda cortado.

## 5. Publicación y README

- [x] 5.1 Añadir `notes_en` a `version.json` y mostrar las novedades en el idioma de la app (D8). Verificar con las pruebas de `release.py` y de `ReleaseInfo`, también con un archivo sin ese campo.
- [x] 5.2 Escribir `README.en.md` y enlazar los dos README al principio (D9). Verificar los enlaces y las imágenes en GitHub.
- [x] 5.3 Explicar en `docs/desarrollo.md` cómo añadir textos y novedades en los dos idiomas. Verificar siguiendo los pasos con un texto de prueba.

## 6. Comprobación final

- [x] 6.1 Ejecutar todas las pruebas y lint. Verificar que no hay fallos ni avisos nuevos.
- [ ] 6.2 Conectar un teléfono en inglés con otro en español que tenga la versión publicada. Verificar voz, música y avisos en cada idioma.
- [ ] 6.3 Actualizar desde la app un teléfono con la versión anterior. Verificar que se instala y conserva los ajustes, y que en español la app sigue en español.

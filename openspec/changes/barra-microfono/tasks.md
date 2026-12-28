# Tasks

Requiere que la 0.8.1 (`voz-fiable`, tareas 2.x) esté en `main`.

## 1. Medición

- [x] 1.1 Exponer en `VoiceGate` el nivel suavizado y el umbral de apertura (D2), sin cambiar cuándo abre. Verificar que las pruebas actuales pasan sin tocarlas y que las nuevas cubren las tres sensibilidades, el aumento de ruido y la puerta abierta.
- [x] 1.2 Crear `MicMeter` con el máximo de los últimos 80 ms y caducidad de 300 ms (D1, D3), y alimentarlo desde `onMicBlock`. Verificar con pruebas: sílaba corta, dos lectores a la vez, lectura caducada y activación por voz encendida y apagada.

## 2. Barra

- [x] 2.1 Crear la función que convierte una lectura en posiciones y aspecto (D4). Verificar con pruebas los extremos de la escala, enviado, no enviado, vacía y con y sin marca.
- [ ] 2.2 Crear `MicLevelView` (D5) y mostrarla en la tarjeta del usuario solo con la opción encendida (D8), actualizada solo con la pantalla visible. Verificar en el teléfono, en tema claro y oscuro, que sin la opción no aparece y que con ella sube al hablar, cambia de aspecto junto con el texto y se vacía al silenciar.
- [ ] 2.3 Comprobar en el teléfono, con letra grande, que el botón de silenciar sigue visible sin desplazar, y con TalkBack que no se anuncian los niveles.

## 3. Prueba del micrófono

- [x] 3.1 Crear `MicGate` y `MicTest` (D7). Verificar con pruebas que la lectura coincide con lo que se envía, y en el teléfono que la prueba funciona con Wi-Fi y en modo avión, y que varias seguidas y una sesión después funcionan.
- [ ] 3.2 Añadir el botón, la barra y los textos en Ajustes, también sin permiso, sin sonido y durante una sesión. Verificar en el teléfono que la marca se mueve con la sensibilidad y, con `dumpsys audio`, que el micrófono solo se usa durante la prueba y se apaga al cerrar los ajustes y al apagar la pantalla.
- [x] 3.3 Explicar la prueba en `docs/guia.md`, junto a la activación por voz. Verificar que los textos coinciden con los de la app.

## 4. Comprobación final

Comprobado el 2026-12-28 en un teléfono, con el otro en la versión publicada: prueba sin sesión y en modo avión, barra en la sesión, silenciar y reactivar. Queda para cuando se use con la otra persona, antes de publicar la 0.9.0: una llamada durante la sesión, los audífonos Bluetooth, la pantalla bloqueada y TalkBack.

- [ ] 4.1 Ejecutar todas las pruebas y lint. Verificar que no hay fallos ni avisos nuevos.
- [ ] 4.2 Sesión real con dos teléfonos, uno con la versión publicada: hablar, silenciar, bloquear la pantalla y simular una llamada. Verificar que la barra cumple la spec y que la voz no cambia.
- [ ] 4.3 Renovar `docs/capturas/sesion.png` con la barra. Verificar que la captura no muestra datos personales y que el usuario la aprueba.

# Tasks

Requiere que la 0.8.1 (`voz-fiable`, tareas 2.x) esté en `main`.

## 1. Medición

- [ ] 1.1 Exponer en `VoiceGate` el nivel suavizado y el umbral de apertura (D2), sin cambiar cuándo abre. Verificar que las pruebas actuales pasan sin tocarlas y que las nuevas cubren las tres sensibilidades, el aumento de ruido y la puerta abierta.
- [ ] 1.2 Crear `MicMeter` con el máximo por tramos de 100 ms y caducidad de 300 ms (D1, D3), y alimentarlo desde `onMicBlock`. Verificar con pruebas: sílaba corta, dos lectores a la vez, lectura caducada y activación por voz encendida y apagada.

## 2. Barra en la sesión

- [ ] 2.1 Crear la función que convierte una lectura en posiciones y aspecto (D4). Verificar con pruebas los extremos de la escala, enviado, no enviado, vacía y con y sin marca.
- [ ] 2.2 Crear `MicLevelView` (D5) y ponerla en la tarjeta del usuario, actualizada solo con la pantalla visible. Verificar en el teléfono, en tema claro y oscuro, que sube al hablar, cambia de aspecto junto con el texto y se vacía al silenciar.
- [ ] 2.3 Comprobar en el teléfono, con letra grande, que el botón de silenciar sigue visible sin desplazar, y con TalkBack que no se anuncian los niveles.

## 3. Barra en Ajustes

- [ ] 3.1 Añadir la barra bajo la sensibilidad y el texto para cuando no hay sesión conectada. Verificar en una sesión que la marca se mueve al cambiar de sensibilidad, y sin sesión que Android no registra uso del micrófono (`dumpsys audio`).
- [ ] 3.2 Explicar la barra y la marca en `docs/guia.md`, junto a la activación por voz. Verificar que los textos coinciden con los de la app.

## 4. Comprobación final

- [ ] 4.1 Ejecutar todas las pruebas y lint. Verificar que no hay fallos ni avisos nuevos.
- [ ] 4.2 Sesión real con dos teléfonos, uno con la versión publicada: hablar, silenciar, bloquear la pantalla y simular una llamada. Verificar que la barra cumple la spec y que la voz no cambia.
- [ ] 4.3 Renovar `docs/capturas/sesion.png` con la barra. Verificar que la captura no muestra datos personales y que el usuario la aprueba.

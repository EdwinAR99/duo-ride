# Design

## Context

- `CaptureTap` entrega el nivel de cada bloque de 10 ms, ya sin eco ni ruido, a `IntercomService.onMicBlock`, en el hilo de audio. Ese hilo no debe bloquearse.
- `VoiceGate` calcula un nivel suavizado, el ruido de fondo y el umbral, pero solo devuelve si la puerta está abierta. Con la activación por voz apagada no procesa nada.
- `IntercomService.publish()` reconstruye todo `IntercomUiState`, y `MainActivity.render` repinta toda la pantalla con cada cambio.
- Con el micrófono silenciado WebRTC deja de grabar: no llegan bloques, ni siquiera de silencio.

## Goals / Non-Goals

**Goals:**
- Mostrar exactamente lo que usa la puerta, para que la barra y la activación nunca se contradigan.
- No añadir trabajo apreciable al hilo de audio.

**Non-Goals:**
- Medir con precisión de laboratorio: es una ayuda visual, sin cifras en dB.

## Decisions

### D1. Los niveles van por un canal propio
Un objeto `MicMeter` guarda la última lectura (nivel, umbral o ninguno, si se envía y hora) y la pantalla la consulta cada 70 ms. No pasa por `IntercomUiState`: repintaría toda la pantalla 14 veces por segundo. Que la pantalla consulte, en lugar de recibir avisos, hace que con la pantalla apagada no haya ningún trabajo extra salvo guardar la lectura.

Alternativa descartada: publicar un `StateFlow` desde el hilo de audio, 100 veces por segundo.

### D2. La puerta expone su nivel y su umbral
`VoiceGate` ofrece el nivel suavizado y el umbral de apertura: el mayor entre ruido + margen y el mínimo absoluto de la sensibilidad. La marca usa siempre el umbral de apertura, sin la histéresis de 3 dB, para que no salte al empezar a hablar.

Con la activación por voz apagada se muestra el nivel del bloque con el mismo suavizado y sin umbral. El cálculo del suavizado se comparte, no se copia.

Como la pantalla lee cada 70 ms y los bloques son de 10 ms, `MicMeter` da el nivel más alto de los últimos 80 ms. Así no se pierden sílabas cortas. En la sesión y en Ajustes puede haber dos barras a la vez: leer no borra el máximo. La ventana es deslizante: con tramos fijos de 100 ms, la barra podía tardar 300 ms en bajar, y la spec exige 200.

### D3. Una lectura vieja cuenta como vacía
Si la última lectura tiene más de 300 ms, la barra se vacía. Cubre el silencio, las llamadas y cualquier fallo en que Android deje de entregar audio, que es justo lo que la 0.8.0 ocultaba. Con lecturas cada 70 ms, se cumple el máximo de 500 ms.

### D4. Escala fija
De -70 a -10 dBFS, recortada en los extremos. Incluye los mínimos de las tres sensibilidades (-55, -48 y -40) lejos de los bordes. Una escala que se adapte haría que la misma voz se viera distinta de un momento a otro.

### D5. Vista propia
`MicLevelView` dibuja fondo, nivel y marca con los colores del tema, sin crear objetos al dibujar. `LinearProgressIndicator` no permite la marca y anima cada cambio. La vista no es accesible para lectores de pantalla: el texto del micrófono ya da la información.

La conversión de lectura a posiciones y aspecto es una función sin Android, probada en el PC como `ScreenModel`.

### D6. Si cambia el detector de voz
`voz-fiable` puede sustituir la detección por volumen por un detector de habla (sus D2 y D3). En ese caso superar un volumen no garantiza la activación y la marca engañaría: habría que revisar este requisito antes de publicar los dos cambios juntos.

### D7. Prueba sin sesión: el teléfono conectado consigo mismo
WebRTC solo graba cuando una conexión está lista para enviar. `MicTest` crea dos conexiones en el mismo teléfono, unidas por la interfaz local, y así el sonido pasa por el mismo micrófono, procesado y puerta que en una sesión. Se silencia lo recibido.

Alternativa descartada: grabar con `AudioRecord`. Sin la supresión de ruido de WebRTC los niveles serían otros, y la sensibilidad elegida en la prueba no valdría en la sesión.

`AudioRouter` elige el micrófono, también el de los audífonos. `MicGate` reúne la puerta y la lectura, y la usan la sesión y la prueba. `CaptureTap` admite un solo oyente: una sesión que empieza termina la prueba. Si en 8 s no llega sonido, la prueba falla con un aviso.

### D8. En la sesión, solo si se pide
La barra sirve sobre todo para elegir la sensibilidad. En la sesión es una opción apagada por defecto.

## Risks / Trade-offs

- [La prueba necesita una conexión local, que podría fallar sin red] → Comprobarla en modo avión.
- [Con audífonos Bluetooth, la prueba pasa la música al canal de voz] → Solo mientras dura; se explica en la guía.

- [El umbral cambia según el ruido y la marca podría temblar] → El ruido es el mínimo de 3 s, que varía despacio. Si tiembla en el teléfono, se suaviza solo el dibujo.
- [Más consumo de batería] → Solo se actualiza con la barra visible, y únicamente se redibuja la barra.
- [La tarjeta crece y empuja el contenido en pantallas pequeñas] → Barra fina; comprobar con letra grande que el botón de silenciar sigue visible sin desplazar.
- [Dos hilos comparten la lectura] → Se publica como un único valor inmutable, sin bloqueos.

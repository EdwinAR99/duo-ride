# Recorrido de pruebas para cerrar la 0.7.0

Cubre las 14 tareas pendientes de tasks.md: cinco bloques en casa y uno en la calle. Los tests unitarios que piden 3.3 y 5.4 ya existen; aquí solo está la parte de los teléfonos. El orden importa: "sin vincular" solo se puede probar antes de vincular.

**T** es el teléfono de trabajo y **M** el de la moto.

## Resultado

- **27-12-2026:** el usuario informa de que las pruebas en los teléfonos salieron bien, hechas con "Intercom Moto", la app antes del cambio de nombre. No se anotó el resultado de cada fila.
- **Falta anotar:** cuántas direcciones se leyeron bien (C3).
- **Aplazada por el usuario:** la jornada real (F).
- **Repetido con Dúo Ride 0.8.0 (27-12-2026):** el usuario informa de que el intercom y el modo trabajo funcionan bien. No se anotó el resultado de cada fila.
- **Aplazada por el usuario:** la captura de la sesión para el README (E5).

## Preparación

- Instalar en los dos el mismo APK firmado, `app/build/outputs/apk/release/app-release.apk`, compilado con el código actual.
- En T, borrar los datos de Dúo Ride desde los ajustes de Android. También se borran los ajustes del intercom.
- En M, encender los datos móviles si tiene SIM.
- Tener en la galería de T unas 10 capturas reales de pedidos, una foto sin texto y un archivo de texto renombrado a `.jpg`. No guardar las capturas en el repositorio.

## A. Vincular (2.4, 3.1, 7.4)

| # | Hacer | Debe pasar | Resultado |
|---|---|---|---|
| A1 | En T, compartir una captura sin configurar nada | "No se envió", falta vincular | |
| A2 | Elegir el rol en cada teléfono. En M, escanear un QR cualquiera | Avisa de que no es del modo trabajo | |
| A3 | En M, escanear el QR de T. Cerrar y abrir la app en los dos | Cada uno recuerda su rol, sin volver a escanear | |
| A4 | Encender el punto de acceso de T, conectar M, activar el modo y enviar una captura | "Enviado" en T y la captura en M | |
| A5 | Apagar y encender el punto de acceso. Enviar otra | Llega sin escanear | |
| A6 | En T, generar otro QR y enviar sin escanearlo | "No llegó" a los 30 s | |
| A7 | En M, apagar el modo, escanear el QR nuevo y activarlo. En T, pulsar "Reintentar" | Llega | |

## B. Enviar y recibir (3.2, 4.1, 4.2, 5.3, 5.4)

| # | Hacer | Debe pasar | Resultado |
|---|---|---|---|
| B1 | Enviar con Waze navegando en M | Sale el aviso, Waze sigue con internet y al tocarlo se abre la captura | |
| B2 | Enviar con la pantalla de M apagada unos 10 minutos | Llega | |
| B3 | Tocar la captura y ampliarla | El texto pequeño se lee bien | |
| B4 | Corregir un número y abrir Waze; volver y abrir Maps | Los dos usan la dirección corregida | |
| B5 | Enviar la foto sin texto | Lo indica y deja escribir la dirección | |
| B6 | Compartir el `.jpg` falso | "No se puede abrir la imagen" | |
| B7 | Compartir una imagen desde M | Explica que es el teléfono de la moto | |
| B8 | Desinstalar Waze o inhabilitar Maps y volver a la captura | Su botón se desactiva y dice por qué | |
| B9 | Apagar el modo desde la notificación y enviar otra vez | En M desaparece la notificación; en T, "No llegó" | |

## C. Sin internet (5.2, 7.4)

| # | Hacer | Debe pasar | Resultado |
|---|---|---|---|
| C1 | En T, apagar los datos móviles y dejar encendido el punto de acceso. En M, activar el modo avión y volver a encender solo el Wi-Fi. Si Android avisa de que la red no tiene internet, seguir conectado | M sigue conectado a T | |
| C2 | Activar el modo trabajo en M y enviar las 10 capturas reales | Llegan todas y se lee su texto | |
| C3 | Contar las direcciones leídas bien y anotar el formato de las que fallen, sin datos del cliente | Mínimo propuesto: 8 de 10 | |

## D. Aspecto (5.3, 8.2)

| # | Hacer | Debe pasar | Resultado |
|---|---|---|---|
| D1 | Con la letra de Android al máximo y tema claro, repasar el inicio, el modo trabajo con una captura y la guía | Todo se puede usar y la barra de estado se ve bien | |
| D2 | Lo mismo con el tema oscuro | Igual, con los colores de noche | |

## E. Intercom (3.3, 7.3, 8.2, 8.3)

| # | Hacer | Debe pasar | Resultado |
|---|---|---|---|
| E1 | Con el modo activo en M, intentar crear un intercom | Pide apagarlo antes | |
| E2 | Apagar el modo y el punto de acceso. Crear el intercom y probar voz y música | Funciona como en la 0.6.0 | |
| E3 | Durante la sesión, compartir una captura desde T | "No se envió" y la voz no se corta | |
| E4 | Poner la letra al máximo en la sesión | Se ven el estado y el micrófono sin desplazar | |
| E5 | Con letra normal, capturar el inicio y la sesión | Sirven para renovar las imágenes del README | |

## F. Jornada real (7.2)

Hacerla cuando A, B y C estén bien.

| Dato | Anotación |
|---|---|
| Batería de M al empezar y al terminar, y si estuvo cargando | |
| Consumo de la app según los ajustes de Android | |
| Pedidos totales | |
| Pedidos en los que hubo que escribir o corregir la dirección | |
| ¿El modo seguía activo al final sin haberlo reabierto? | |
| Paso que más estorbó | |

## Cuándo cerrar

- **Impiden cerrar:** un fallo en A, B1, B2, B4, C1, C2, E2 o E3, o que el servicio se cierre solo en la jornada.
- **Los decide el usuario:** el consumo de batería y los aciertos de lectura. Con menos de 8 de 10, conviene revisar `AddressFinder` antes de la jornada.
- **Se pueden corregir sin repetir todo:** los fallos de aspecto o de textos.

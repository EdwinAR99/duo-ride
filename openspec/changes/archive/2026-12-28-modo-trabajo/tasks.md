# Tasks

## 1. Comprobar la base

- [x] 1.1 Con el teléfono de la moto en el punto de acceso del de trabajo, abrir un puerto TCP de prueba en el de trabajo y conectar desde el otro a la puerta de enlace, con una prueba desechable fuera del código de la app. Verificar que conecta y que el rechazo sin nadie escuchando es inmediato; si no conecta, parar y revisar D2.
- [x] 1.2 Abrir los dos enlaces de D9 en el teléfono de la moto con una dirección real. Verificar que Waze y Maps muestran el destino correcto, y anotar en design.md si Maps inicia la navegación con `travelmode=two-wheeler`.

## 2. Vínculo y protocolo (companion-link)

- [x] 2.1 Crear el QR `icm-work` y su lectura (D3). Verificar con tests unitarios que rechaza QR del intercom, de otras apps y claves de tamaño incorrecto, y que `PairingPayload` rechaza el nuevo.
- [x] 2.2 Crear `WorkStore` con rol, clave y estado del modo. Verificar con tests unitarios que un QR nuevo sustituye la clave y que cambiar el rol no toca los datos del intercom.
- [x] 2.3 Implementar el protocolo cifrado (D4). Verificar con tests unitarios sobre sockets locales: envío correcto, clave equivocada, envío repetido, tamaño excesivo, corte a mitad y una conexión ajena simultánea.
- [x] 2.4 Obtener la puerta de enlace y conectar por la red Wi-Fi (D2). Verificar en un teléfono con SIM que la conexión sale por Wi-Fi y que funciona tras reiniciar el punto de acceso.

## 3. Pantallas y servicio (companion-link)

- [x] 3.1 Añadir "Modo trabajo" al inicio y crear `WorkActivity` con la elección de rol, el QR y el escáner, en tema claro y oscuro. Verificar en los teléfonos que se vinculan, que el rol se recuerda y que un QR equivocado muestra el aviso.
- [x] 3.2 Crear `WorkService` con notificación fija y botón de apagar (D6). Verificar que recibe con Waze en pantalla y con la pantalla apagada.
- [x] 3.3 Impedir el intercom y el modo trabajo a la vez, en los dos sentidos. Verificar con tests unitarios de la regla y, en un teléfono, que compartir durante el intercom no corta la voz.

## 4. Enviar la captura (destination-handoff)

- [x] 4.1 Crear `ShareActivity` y preparar la imagen (D5). Verificar en un teléfono que aparece en Compartir, que una imagen dañada muestra el error y que el texto de la captura sigue legible.
- [x] 4.2 Mostrar enviando, enviado y sin respuesta con "Reintentar". Verificar en los teléfonos: envío normal, modo apagado en la moto, y teléfono sin vincular.
- [x] 4.3 Empezar un envío nuevo cada vez que se comparte, aunque siga abierta la pantalla del anterior. Verificar en los teléfonos: dos capturas seguidas sin pulsar "Cerrar" y que llegan las dos.

## 5. Dirección y navegación (destination-handoff)

- [x] 5.1 Crear `AddressFinder` (D8). Verificar con tests unitarios: abreviaturas, "Bis", letras, direcciones en dos líneas, dos direcciones, y precios, horas y teléfonos que no deben aparecer como direcciones.
- [ ] 5.2 Añadir ML Kit y leer la captura recibida. Verificar en modo avión con capturas reales de la app de domicilios, sin guardarlas en el repositorio, y anotar en design.md cuántas direcciones se leyeron bien y cuánto creció el APK.
- [x] 5.3 Mostrar la captura ampliable, las direcciones, la edición y los casos sin dirección o sin texto. Verificar en un teléfono con la letra al máximo que todo se puede usar.
- [x] 5.4 Añadir los botones de Waze y Maps (D9). Verificar con tests unitarios que `#`, tildes y espacios se codifican bien y, en un teléfono, que sin la app instalada el botón se desactiva.
- [x] 5.5 Añadir los recientes y su borrado (D10). Verificar con tests unitarios el límite de 10 y el borrado al apagar y tras un cierre inesperado.

## 6. Guía (user-guide)

- [x] 6.1 Añadir la sección del modo trabajo a `GuideSheet` y al README: punto de acceso, vínculo, uso con la moto detenida y capturas que quedan en la galería del teléfono de trabajo. Actualizar también la sección Privacidad. Verificar que no contradice las instrucciones del intercom sobre el punto de acceso.

## 7. Entrega

- [x] 7.1 Subir la versión a 0.7.0. Verificar que `./gradlew testDebugUnitTest lintDebug assembleDebug` termina sin errores.
- [ ] 7.2 Usarlo en una jornada real con los dos teléfonos. Verificar que los pedidos pasan de la captura a la navegación sin escribir la dirección, que el servicio sigue activo al final y que el consumo de batería es aceptable. Aplazada por el usuario el 27-12-2026: hasta hacerla, el consumo y el servicio durante horas están sin comprobar.
- [x] 7.3 Con el modo trabajo apagado y el punto de acceso apagado, crear un intercom entre los dos teléfonos. Verificar que la voz y la música funcionan como en la 0.6.0.
- [x] 7.4 Comprobar en los teléfonos dos casos de la spec companion-link sin tarea propia. Verificar que, con los datos móviles del teléfono de trabajo apagados y su punto de acceso encendido, las capturas llegan; y que, tras generar un QR nuevo, el teléfono vinculado antes deja de recibir hasta escanearlo.

## 8. Rediseño (intercom-ui)

- [x] 8.1 Crear los colores, la letra y los estilos de día y de noche, y aplicarlos a todas las pantallas sin quitar funciones (D11). Verificar con imágenes de cada pantalla en los dos temas y con letra grande.
- [x] 8.2 Verificar en un teléfono los dos temas, la barra de estado y la letra al máximo.
- [x] 8.3 Renovar las imágenes del README con las pantallas nuevas.

## Pendiente al archivar

Se archivó por decisión del usuario el 28-12-2026, con la función publicada y en uso. Quedan sin hacer las mediciones de 5.2 (direcciones leídas bien y tamaño del APK) y 7.2 (jornada real y consumo de batería).

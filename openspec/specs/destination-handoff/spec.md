# destination-handoff Specification

## Purpose
Lleva la dirección de un pedido desde una captura del teléfono de pedidos hasta la app de navegación del teléfono de la moto, sin escribirla a mano.

## Requirements

### Requirement: Enviar una captura al compartirla
Dúo Ride SHALL aparecer en el menú Compartir de Android para una imagen. En el teléfono de pedidos vinculado, elegirla SHALL enviarla sin más pasos y SHALL mostrar si llegó.

#### Scenario: Envío correcto
- **WHEN** el usuario comparte una captura y el teléfono de la moto está activo en el punto de acceso
- **THEN** la captura llega y el teléfono de pedidos muestra "Enviado"

#### Scenario: Otra captura con la pantalla anterior abierta
- **WHEN** el usuario comparte otra captura sin haber cerrado la pantalla del envío anterior
- **THEN** empieza un envío nuevo con la captura nueva, sin mostrar el resultado del anterior

#### Scenario: El teléfono de la moto no responde
- **WHEN** pasan 30 segundos sin que el teléfono de la moto reciba la captura
- **THEN** la app indica que se revise el punto de acceso y que el modo esté activo en la moto, y ofrece reintentar

#### Scenario: Teléfono sin vincular
- **WHEN** el usuario comparte una imagen desde un teléfono sin vincular o configurado como el de la moto
- **THEN** la app explica qué falta y no envía nada

#### Scenario: Archivo que no se puede leer
- **WHEN** la imagen compartida está dañada o no se puede abrir
- **THEN** la app lo indica y no envía nada

### Requirement: Ver la captura recibida
El teléfono de la moto SHALL mostrar la captura más reciente y SHALL permitir ampliarla para ver el recorrido.

#### Scenario: Consultar el recorrido
- **WHEN** el usuario toca la captura recibida
- **THEN** se ve a pantalla completa y se puede ampliar

### Requirement: Encontrar las direcciones
El sistema SHALL leer el texto de la captura en el propio teléfono, sin internet, y SHALL proponer las direcciones que encuentre. Si hay varias, SHALL mostrarlas todas para que el usuario elija.

#### Scenario: Una dirección
- **WHEN** la captura contiene "Cra 15 # 93-60"
- **THEN** esa dirección aparece seleccionada

#### Scenario: Recogida y entrega
- **WHEN** la captura contiene dos direcciones
- **THEN** aparecen las dos, en el orden de la captura, y ninguna se abre sin que el usuario la elija

#### Scenario: Ninguna dirección reconocida
- **WHEN** hay texto pero ninguna línea parece una dirección
- **THEN** la app muestra las líneas leídas para elegir una y permite escribir la dirección

#### Scenario: Captura sin texto
- **WHEN** no se puede leer texto en la captura
- **THEN** la app lo indica, sigue mostrando la captura y permite escribir la dirección

### Requirement: Confirmar antes de navegar
El sistema SHALL mostrar la dirección elegida y permitir corregirla antes de usarla. SHALL NOT abrir la navegación sin una pulsación del usuario.

#### Scenario: Corregir una lectura
- **WHEN** la app leyó mal un número y el usuario lo corrige
- **THEN** la navegación usa la dirección corregida

### Requirement: Abrir Waze o Google Maps
El sistema SHALL ofrecer un botón para Waze y otro para Google Maps, de al menos 56 dp de alto, que abran la app con la dirección elegida como destino.

#### Scenario: Waze
- **WHEN** el usuario pulsa "Waze" con una dirección elegida
- **THEN** Waze se abre con esa dirección como destino

#### Scenario: Google Maps
- **WHEN** el usuario pulsa "Maps" con una dirección elegida
- **THEN** Google Maps se abre con la ruta hacia esa dirección

#### Scenario: App no instalada
- **WHEN** Waze o Google Maps no está instalada
- **THEN** su botón aparece desactivado con el motivo

#### Scenario: Sin dirección
- **WHEN** no hay ninguna dirección elegida o escrita
- **THEN** los botones de navegación están desactivados

### Requirement: Capturas recientes y su borrado
El teléfono de la moto SHALL conservar hasta 10 capturas recientes con la dirección usada. SHALL borrarlas al apagar el modo. Ninguna SHALL guardarse en la galería.

#### Scenario: Volver a un pedido anterior
- **WHEN** el usuario elige una captura reciente
- **THEN** ve esa captura y su dirección, y puede abrir de nuevo la navegación

#### Scenario: Fin de la jornada
- **WHEN** el usuario apaga el modo domicilios
- **THEN** las capturas y direcciones recibidas se borran del teléfono de la moto

#### Scenario: Cierre inesperado
- **WHEN** Android cierra la app sin que el usuario apague el modo
- **THEN** las capturas se borran la próxima vez que se abra la app con el modo apagado

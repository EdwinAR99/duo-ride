# companion-link Specification

## Purpose
Mantiene vinculados el teléfono de pedidos y el de la moto sobre el punto de acceso de uno de ellos, para pasar información de forma privada sin afectar al intercom.

## Requirements

### Requirement: Apartado independiente del intercom
La pantalla de inicio SHALL ofrecer "Modo domicilios" como apartado separado. Configurarlo o usarlo SHALL NOT cambiar los ajustes, el emparejamiento ni el funcionamiento del intercom.

#### Scenario: Entrar desde el inicio
- **WHEN** el usuario pulsa "Modo domicilios" sin una sesión de intercom activa
- **THEN** se abre el apartado y el inicio sigue ofreciendo crear un intercom o unirse

#### Scenario: Volver al intercom
- **WHEN** el usuario configuró el modo domicilios, lo apaga y crea un intercom
- **THEN** el intercom funciona igual que antes de configurarlo

### Requirement: Un solo modo activo por teléfono
Un teléfono SHALL NOT tener a la vez una sesión de intercom y el modo domicilios. El sistema SHALL explicar qué hay que terminar antes.

#### Scenario: Intercom con el modo domicilios activo
- **WHEN** el modo domicilios está activo en el teléfono de la moto y el usuario intenta crear un intercom o unirse
- **THEN** la app pide apagar antes el modo domicilios y no inicia la sesión

#### Scenario: Compartir durante el intercom
- **WHEN** el usuario comparte una captura desde un teléfono con una sesión de intercom activa
- **THEN** la app indica que debe terminarla y la sesión continúa

### Requirement: Rol de cada teléfono
La primera vez, el sistema SHALL pedir elegir entre "Teléfono de pedidos" y "Teléfono de la moto", y SHALL recordar la elección. El usuario SHALL poder cambiarla.

#### Scenario: Aperturas siguientes
- **WHEN** el usuario ya eligió el rol y vuelve a abrir el modo domicilios
- **THEN** aparece la pantalla de ese rol sin volver a preguntar

### Requirement: Vinculación única por QR
El teléfono de pedidos SHALL mostrar un QR y el de la moto SHALL escanearlo para vincularse. El vínculo SHALL conservarse al cerrar la app, reiniciar el teléfono o cambiar la dirección de red.

#### Scenario: Vincular
- **WHEN** el teléfono de la moto escanea el QR del teléfono de pedidos
- **THEN** queda vinculado sin escribir ningún dato

#### Scenario: Otro día
- **WHEN** el punto de acceso se apaga y se vuelve a encender con otra dirección de red
- **THEN** los teléfonos se comunican sin escanear de nuevo

#### Scenario: QR equivocado
- **WHEN** el usuario escanea un QR del intercom o de otra app
- **THEN** la app avisa de que no es un QR del modo domicilios y permite reintentar

#### Scenario: Vincular de nuevo
- **WHEN** el teléfono de pedidos genera un QR nuevo
- **THEN** el teléfono vinculado antes deja de recibir envíos

### Requirement: Comunicación por el punto de acceso
Los teléfonos SHALL comunicarse directamente por la red del punto de acceso, sin servidores externos y sin que el teléfono de la moto pierda su conexión a internet.

#### Scenario: Sin cobertura
- **WHEN** el teléfono de pedidos no tiene datos móviles y su punto de acceso sigue encendido
- **THEN** las capturas llegan al teléfono de la moto

#### Scenario: Navegar mientras recibe
- **WHEN** el teléfono de la moto recibe una captura con Waze abierto
- **THEN** Waze conserva su conexión a internet

### Requirement: Envíos privados
Los envíos SHALL ir cifrados, y cada teléfono SHALL aceptar solo al teléfono con el que está vinculado. Un intento ajeno SHALL NOT recibir datos ni interrumpir un envío legítimo.

#### Scenario: Otro dispositivo en el punto de acceso
- **WHEN** un dispositivo no vinculado se conecta durante un envío
- **THEN** no recibe la captura y el teléfono de la moto todavía puede recibirla

### Requirement: Recepción en segundo plano
Con el modo activo, el teléfono de la moto SHALL recibir capturas aunque otra app esté en pantalla. Una notificación fija SHALL indicar que está activo y permitir apagarlo.

#### Scenario: Waze en pantalla
- **WHEN** llega una captura con Waze en pantalla
- **THEN** aparece un aviso que, al tocarlo, abre la captura recibida

#### Scenario: Apagar
- **WHEN** el usuario apaga el modo desde la pantalla o la notificación
- **THEN** el teléfono deja de recibir y la notificación desaparece

### Requirement: Vínculo conservado tras el cambio de nombre
El cambio de nombre del modo y de los teléfonos SHALL NOT exigir volver a elegir la función del teléfono ni a escanear el QR, y SHALL permitir usar un teléfono con el nombre anterior junto a otro con el nuevo.

#### Scenario: Actualizar teléfonos ya vinculados
- **WHEN** dos teléfonos vinculados en la 0.9.0 se actualizan
- **THEN** conservan su función y las capturas llegan sin escanear otro QR

#### Scenario: Solo un teléfono actualizado
- **WHEN** un teléfono tiene la 0.9.0 y el otro la 0.9.1
- **THEN** pueden vincularse y pasar capturas

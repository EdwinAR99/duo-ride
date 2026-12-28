# Spec Delta

## ADDED Requirements

### Requirement: Vínculo conservado tras el cambio de nombre
El cambio de nombre del modo y de los teléfonos SHALL NOT exigir volver a elegir la función del teléfono ni a escanear el QR, y SHALL permitir usar un teléfono con el nombre anterior junto a otro con el nuevo.

#### Scenario: Actualizar teléfonos ya vinculados
- **WHEN** dos teléfonos vinculados en la 0.9.0 se actualizan
- **THEN** conservan su función y las capturas llegan sin escanear otro QR

#### Scenario: Solo un teléfono actualizado
- **WHEN** un teléfono tiene la 0.9.0 y el otro la 0.9.1
- **THEN** pueden vincularse y pasar capturas

## MODIFIED Requirements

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

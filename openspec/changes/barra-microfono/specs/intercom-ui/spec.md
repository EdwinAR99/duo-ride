# Spec Delta

## ADDED Requirements

### Requirement: Nivel del micrófono visible
Durante una sesión conectada, la tarjeta del usuario SHALL mostrar una barra con el nivel de sonido que capta su micrófono. La barra SHALL reflejar un cambio de nivel en 200 ms o menos.

#### Scenario: Hablar
- **WHEN** el usuario habla con el micrófono abierto
- **THEN** la barra sube al hablar y baja al callar

#### Scenario: Micrófono apagado
- **WHEN** el micrófono está silenciado, por el usuario o por falta de audífonos, o hay una llamada telefónica
- **THEN** la barra aparece vacía

#### Scenario: Deja de llegar sonido
- **WHEN** el teléfono deja de captar audio del micrófono con la sesión conectada
- **THEN** la barra queda vacía en 500 ms o menos, en lugar de conservar el último nivel

### Requirement: Distinguir sonido captado y enviado
La barra SHALL verse distinta cuando el sonido se envía al compañero y cuando solo se capta. El color SHALL NOT ser el único indicador: el texto del micrófono SHALL decir lo mismo.

#### Scenario: Ruido que no activa la voz
- **WHEN** la activación por voz está encendida y hay un sonido que no llega a activarla
- **THEN** la barra se mueve con el aspecto de "no enviado" y el texto dice "Esperando tu voz"

#### Scenario: Voz enviada
- **WHEN** la activación por voz detecta que el usuario habla
- **THEN** la barra cambia al aspecto de "enviado" y el texto dice "Transmitiendo"

#### Scenario: Activación por voz apagada
- **WHEN** la activación por voz está apagada y el micrófono está abierto
- **THEN** la barra se muestra siempre con el aspecto de "enviado"

### Requirement: Punto de activación visible
Con la activación por voz encendida y el micrófono abierto, la barra SHALL marcar el nivel que el sonido debe alcanzar para empezar a transmitir, según la sensibilidad y el ruido de fondo del momento.

#### Scenario: Cambiar la sensibilidad
- **WHEN** el usuario sube la sensibilidad durante una sesión, con el mismo ruido de fondo
- **THEN** la marca baja, y hace falta menos sonido para transmitir

#### Scenario: Aumenta el ruido
- **WHEN** aumenta el ruido de fondo de forma constante
- **THEN** la marca sube tras adaptarse al ruido

#### Scenario: Sin activación por voz
- **WHEN** la activación por voz está apagada
- **THEN** la barra no muestra la marca

### Requirement: Nivel del micrófono en los ajustes
Los ajustes SHALL mostrar la misma barra junto a la sensibilidad mientras haya una sesión conectada. Sin ella, SHALL explicar que hace falta una sesión y SHALL NOT encender el micrófono.

#### Scenario: Ajustar durante la sesión
- **WHEN** el usuario abre los ajustes con la sesión conectada y habla
- **THEN** ve la barra y la marca, y al cambiar la sensibilidad la marca se mueve sin cerrar los ajustes

#### Scenario: Ajustes sin sesión
- **WHEN** el usuario abre los ajustes sin una sesión conectada
- **THEN** ve un texto que indica que la barra funciona durante una sesión, y el micrófono sigue apagado

### Requirement: Barra sin molestias
La barra SHALL actualizarse solo mientras esté visible en pantalla. Los lectores de pantalla SHALL NOT anunciar sus cambios de nivel.

#### Scenario: Pantalla apagada
- **WHEN** el usuario bloquea el teléfono durante una sesión
- **THEN** la barra deja de actualizarse y la voz sigue funcionando igual

#### Scenario: Lector de pantalla
- **WHEN** TalkBack está activo y el usuario habla
- **THEN** no se anuncian los niveles y el texto del micrófono sigue siendo accesible

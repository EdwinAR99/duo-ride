# Spec Delta

## ADDED Requirements

### Requirement: Nivel del micrófono en la sesión
Los ajustes SHALL permitir mostrar, en la tarjeta del usuario y durante una sesión conectada, una barra con el sonido que capta su micrófono. SHALL estar apagado por defecto. La barra SHALL reflejar un cambio de nivel en 200 ms o menos.

#### Scenario: Sin activar la opción
- **WHEN** el usuario no ha cambiado la opción y conecta una sesión
- **THEN** su tarjeta no muestra la barra

#### Scenario: Hablar
- **WHEN** la opción está encendida y el usuario habla con el micrófono abierto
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

### Requirement: Probar el micrófono
Los ajustes SHALL ofrecer una prueba del micrófono, con o sin sesión, que muestre la barra y diga si el compañero oiría al usuario con los ajustes actuales. Sin sesión, SHALL usar el mismo micrófono y el mismo procesado de voz que una sesión.

#### Scenario: Probar sin sesión
- **WHEN** el usuario pulsa "Probar micrófono" sin una sesión y habla
- **THEN** la barra se mueve con su voz y un texto indica si su compañero lo oiría

#### Scenario: Ajustar la sensibilidad
- **WHEN** el usuario cambia la sensibilidad durante la prueba
- **THEN** la marca se mueve sin reiniciar la prueba

#### Scenario: Probar durante la sesión
- **WHEN** el usuario pulsa "Probar micrófono" con la sesión conectada
- **THEN** la barra muestra el micrófono de la sesión y la voz no se corta

#### Scenario: No se puede usar el micrófono
- **WHEN** falta el permiso o el micrófono no entrega sonido
- **THEN** un texto lo explica y la prueba termina

### Requirement: Prueba privada
El sonido de la prueba SHALL NOT guardarse, reproducirse ni salir del teléfono. El micrófono SHALL encenderse solo cuando el usuario inicia la prueba y SHALL apagarse al terminarla, cerrar los ajustes, cambiar de app, apagar la pantalla o empezar una sesión.

#### Scenario: Abrir los ajustes
- **WHEN** el usuario abre los ajustes y no pulsa "Probar micrófono"
- **THEN** el micrófono sigue apagado

#### Scenario: Cerrar durante la prueba
- **WHEN** el usuario cierra los ajustes o apaga la pantalla durante la prueba
- **THEN** el micrófono se apaga y la prueba no sigue al volver

### Requirement: Barra sin molestias
La barra SHALL actualizarse solo mientras esté visible en pantalla. Los lectores de pantalla SHALL NOT anunciar sus cambios de nivel.

#### Scenario: Pantalla apagada
- **WHEN** el usuario bloquea el teléfono durante una sesión
- **THEN** la barra deja de actualizarse y la voz sigue funcionando igual

#### Scenario: Lector de pantalla
- **WHEN** TalkBack está activo y el usuario habla
- **THEN** no se anuncian los niveles y el texto del micrófono sigue siendo accesible

# background-operation Specification

## Purpose

Mantiene el intercom funcionando durante todo el viaje con la pantalla apagada o con otras apps en primer plano, y lo hace controlable sin abrir la app, con el menor consumo de batería posible.

## Requirements

### Requirement: Funcionamiento con pantalla apagada
Mientras haya una sesión activa, el sistema SHALL seguir capturando, enviando y reproduciendo voz con la pantalla apagada, el teléfono bloqueado u otra app en primer plano.

#### Scenario: Teléfono bloqueado
- **WHEN** el usuario bloquea el teléfono con el intercom activo
- **THEN** la conversación continúa sin cortes

#### Scenario: Otra app en primer plano
- **WHEN** el usuario abre la app de navegación o de música
- **THEN** la conversación continúa sin cortes

### Requirement: Notificación persistente con controles
Mientras haya una sesión activa, el sistema SHALL mostrar una notificación persistente con el estado de la conexión y los controles Silenciar/Activar y Terminar.

#### Scenario: Silenciar desde la notificación
- **WHEN** el usuario pulsa "Silenciar" en la notificación
- **THEN** el micrófono se silencia sin abrir la app

#### Scenario: Terminar desde la notificación
- **WHEN** el usuario pulsa "Terminar" en la notificación
- **THEN** la sesión termina en ambos teléfonos y la notificación desaparece

### Requirement: Asistente de exclusión de ahorro de batería
El sistema SHALL detectar si la app está sometida a optimizaciones de batería y ofrecer al usuario un acceso directo al ajuste del sistema para excluirla.

#### Scenario: App optimizada
- **WHEN** el usuario abre la app y esta no está excluida del ahorro de batería
- **THEN** la app muestra un aviso con un botón que lleva al ajuste correspondiente

### Requirement: Sin consumo fuera de sesión
Sin una sesión activa, el sistema SHALL NOT mantener abiertos el micrófono ni el enlace local, ni impedir que el teléfono entre en reposo.

#### Scenario: Sesión terminada
- **WHEN** el usuario termina la sesión
- **THEN** se liberan el micrófono, el enlace local y cualquier bloqueo de reposo

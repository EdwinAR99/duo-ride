# link-recovery Specification

## Purpose

Recupera el intercom automáticamente tras caídas del enlace Wi-Fi local o desconexiones de los audífonos Bluetooth, para que ningún usuario tenga que tocar el teléfono durante la marcha.

## Requirements

### Requirement: Reconexión automática del enlace local
Si se pierde el enlace entre los dos teléfonos durante una sesión activa, el sistema SHALL intentar restablecerlo y reanudar la voz sin intervención del usuario.

#### Scenario: Corte breve
- **WHEN** el enlace local se interrumpe durante unos segundos y vuelve a estar disponible
- **THEN** la voz se reanuda automáticamente en un plazo de 10 segundos desde que el enlace vuelve

#### Scenario: Corte prolongado
- **WHEN** el enlace no se recupera tras 2 minutos de reintentos
- **THEN** el sistema deja de reintentar, avisa al usuario y ofrece reconectar manualmente

### Requirement: Aviso sonoro de cambios de estado
El sistema SHALL reproducir un aviso sonoro breve y distinguible en los audífonos al perder la conexión con el compañero y al recuperarla, porque durante la marcha no se mira la pantalla.

#### Scenario: Pérdida de conexión
- **WHEN** se pierde la conexión con el compañero
- **THEN** el usuario oye el tono de "desconectado"

#### Scenario: Recuperación
- **WHEN** la conexión con el compañero se restablece
- **THEN** el usuario oye el tono de "conectado"

### Requirement: Recuperación tras desconectar los audífonos
Si los audífonos Bluetooth se desconectan durante una sesión, el sistema SHALL mantener la sesión con el compañero y volver a enrutar el audio a los audífonos automáticamente cuando se reconecten.

#### Scenario: Audífonos al estuche y de vuelta
- **WHEN** el usuario guarda los audífonos en el estuche y luego vuelve a ponérselos
- **THEN** la sesión sigue activa y el audio vuelve a sonar por los audífonos sin tocar el teléfono

#### Scenario: Audífonos desconectados
- **WHEN** los audífonos se desconectan y no se reconectan
- **THEN** el compañero ve el estado "Sin audífonos" en su notificación y el micrófono de ese usuario queda silenciado

### Requirement: Estado de conexión visible
El sistema SHALL mostrar en todo momento, en la app y en la notificación, el estado de la sesión: conectado, reconectando, desconectado o sin audífonos.

#### Scenario: Reconectando
- **WHEN** el sistema está intentando restablecer el enlace
- **THEN** la app y la notificación muestran "Reconectando"

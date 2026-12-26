# headset-controls Specification

## Purpose

Permite controlar el intercom con el botón de los audífonos, para no tener que tocar el teléfono durante la marcha.

## Requirements

### Requirement: Silenciar con el botón de los audífonos
Con el control por audífonos activado y una sesión conectada, el sistema SHALL alternar el silencio del micrófono cuando reciba la pulsación del botón de reproducir/pausar o de llamada de los audífonos.

#### Scenario: Pulsar para silenciar
- **WHEN** el usuario pulsa el botón de los audífonos con el micrófono activo
- **THEN** el micrófono se silencia, la sesión sigue conectada y el audio sigue en los audífonos

#### Scenario: Pulsar para reactivar
- **WHEN** el usuario pulsa el botón con el micrófono silenciado por él
- **THEN** el micrófono se reactiva

### Requirement: Confirmación sonora
Al cambiar el silencio con los audífonos, el sistema SHALL reproducir en ellos un tono distinto para silenciado y para activo.

#### Scenario: Confirmación sin mirar
- **WHEN** el usuario silencia o reactiva el micrófono desde los audífonos
- **THEN** oye el tono correspondiente al nuevo estado

### Requirement: Control por audífonos opcional
El control por audífonos SHALL estar desactivado por defecto. Al activarlo, el sistema SHALL avisar de que el botón puede dejar de controlar la música durante la sesión.

#### Scenario: Desactivado
- **WHEN** el control está desactivado y el usuario pulsa el botón
- **THEN** el intercom no cambia el estado del micrófono

### Requirement: Llamadas telefónicas con prioridad
Durante una llamada telefónica real, el sistema SHALL NOT usar el botón de los audífonos para el intercom.

#### Scenario: Colgar una llamada
- **WHEN** el usuario pulsa el botón durante una llamada telefónica
- **THEN** el botón actúa sobre la llamada y el silencio del intercom no cambia

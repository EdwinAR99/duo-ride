# Spec Delta

## ADDED Requirements

### Requirement: Voz independiente del canal de control
Si durante una sesión se pierde solo el canal de control y la voz sigue llegando, el sistema SHALL mantener la voz sin interrupción ni tono de desconexión y restablecer el canal por separado.

#### Scenario: Se cae solo el canal de control
- **WHEN** se corta el canal de control con el enlace de voz activo
- **THEN** ambos siguen oyéndose, y el canal vuelve sin intervención

#### Scenario: Estado al volver el canal
- **WHEN** el compañero silenció su micrófono mientras el canal estaba caído y el canal vuelve
- **THEN** la pantalla muestra su estado actual

#### Scenario: También se pierde la voz
- **WHEN** el enlace de voz falla mientras el canal de control está caído
- **THEN** se aplica la reconexión automática completa, con su tono de aviso

#### Scenario: Versiones distintas
- **WHEN** uno de los teléfonos tiene una versión que no admite conservar la voz
- **THEN** la sesión se recupera con una reconexión completa

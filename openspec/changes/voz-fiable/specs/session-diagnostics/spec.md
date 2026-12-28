# Spec Delta

## Purpose

Guarda en el teléfono lo ocurrido durante las sesiones de intercom, para averiguar después del viaje la causa de un corte o de un fallo sin comprometer la privacidad.

## ADDED Requirements

### Requirement: Registro de la sesión
Durante una sesión, el sistema SHALL registrar con fecha y hora los cambios de conexión y su motivo, los cambios de ruta de audio, la calidad de la red y la actividad del micrófono. El registro SHALL seguir disponible tras cerrar la app.

#### Scenario: Corte durante un viaje
- **WHEN** la voz se corta durante una sesión y el usuario revisa el registro al día siguiente
- **THEN** el registro permite distinguir si se perdió la red, se reconectó la sesión, cambió la ruta de audio o se cerró la activación por voz

### Requirement: Registro sin datos privados
El registro SHALL NOT contener audio, claves, secretos de sesión, nombres de redes o dispositivos, direcciones IP ni direcciones de pedidos. SHALL NOT salir del teléfono sin una acción del usuario.

#### Scenario: Revisar el contenido
- **WHEN** se revisa el registro tras emparejar, hablar y usar el modo trabajo
- **THEN** no aparece ninguno de esos datos

### Requirement: Tamaño limitado
El registro SHALL ocupar como máximo 1 MB y descartar primero lo más antiguo.

#### Scenario: Muchas sesiones
- **WHEN** el registro alcanza su límite
- **THEN** se conservan los datos más recientes y no crece más

### Requirement: Compartir y borrar
Los ajustes SHALL permitir compartir el registro con la app que elija el usuario y borrarlo.

#### Scenario: Compartir
- **WHEN** el usuario pulsa "Compartir diagnóstico"
- **THEN** Android muestra las apps disponibles y no se envía nada hasta que elija una

#### Scenario: Borrar
- **WHEN** el usuario borra el diagnóstico
- **THEN** el registro queda vacío

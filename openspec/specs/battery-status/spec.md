# battery-status Specification

## Purpose

Muestra la batería de los teléfonos y audífonos de ambos participantes y avisa a tiempo, para que nadie se quede sin intercom a mitad del viaje por sorpresa.

## Requirements

### Requirement: Batería propia
El sistema SHALL mostrar el porcentaje de batería del teléfono y el de los audífonos conectados, y actualizarlos cuando cambien.

#### Scenario: Audífonos que informan su batería
- **WHEN** hay audífonos conectados que informan su nivel
- **THEN** la pantalla muestra el porcentaje del teléfono y el de los audífonos

#### Scenario: Nivel desconocido
- **WHEN** los audífonos no informan su nivel o falta el permiso para leerlo
- **THEN** la pantalla lo indica como no disponible y no muestra un número inventado

### Requirement: Batería del compañero
Durante la sesión, cada teléfono SHALL enviar al otro sus niveles por el enlace local, y la pantalla SHALL mostrar los del compañero.

#### Scenario: Cambio de nivel
- **WHEN** cambia la batería del teléfono o de los audífonos del compañero
- **THEN** la pantalla del usuario muestra el nuevo nivel

#### Scenario: Compañero con una versión anterior
- **WHEN** el compañero usa una versión de la app que no envía baterías
- **THEN** la voz funciona con normalidad y sus baterías aparecen como no disponibles

### Requirement: Aviso de batería baja
Durante una sesión, el sistema SHALL reproducir un aviso sonoro una sola vez cuando la batería propia del teléfono o de los audífonos baje al 15 % o menos. El aviso SHALL rearmarse cuando ese nivel vuelva a superar el 20 %.

#### Scenario: Audífonos bajos
- **WHEN** la batería de los audífonos del usuario baja del 16 % al 15 %
- **THEN** el usuario oye el aviso una vez y la pantalla resalta ese nivel

#### Scenario: Sigue bajando
- **WHEN** la batería sigue bajando después del aviso
- **THEN** el aviso no se repite

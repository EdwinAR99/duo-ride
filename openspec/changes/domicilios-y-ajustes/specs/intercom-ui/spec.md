# Spec Delta

## ADDED Requirements

### Requirement: Ajustes por apartados
Los ajustes SHALL mostrar el volumen del compañero y una lista de apartados: Voz y micrófono, Audífonos, Idioma, Actualizaciones, y Ayuda y diagnóstico. Cada apartado SHALL abrir solo sus opciones y permitir volver a la lista.

#### Scenario: Abrir los ajustes
- **WHEN** el usuario abre los ajustes
- **THEN** ve el volumen del compañero y los cinco apartados, sin las opciones de cada uno

#### Scenario: Volver a la lista
- **WHEN** el usuario está en un apartado y pulsa atrás
- **THEN** vuelve a la lista de apartados y los ajustes siguen abiertos

#### Scenario: Cambiar el idioma
- **WHEN** el usuario elige otro idioma en su apartado
- **THEN** los ajustes siguen en ese apartado, ya en el idioma elegido

#### Scenario: Actualizar desde una versión anterior
- **WHEN** el usuario instala esta versión sobre una anterior
- **THEN** todos los ajustes conservan su valor

### Requirement: Valor actual en cada apartado
La fila de Voz y micrófono, Audífonos, Idioma y Actualizaciones SHALL mostrar el valor actual de su apartado. La de Actualizaciones SHALL avisar cuando se conozca una versión nueva.

#### Scenario: Cambiar un valor
- **WHEN** el usuario enciende la activación por voz con sensibilidad media y vuelve a la lista
- **THEN** la fila de Voz y micrófono lo indica

#### Scenario: Versión nueva
- **WHEN** la app ya sabe que hay una versión más nueva y el usuario abre los ajustes
- **THEN** la fila de Actualizaciones la anuncia

### Requirement: Prueba del micrófono dentro de su apartado
La prueba del micrófono SHALL estar junto a la sensibilidad y SHALL terminar al salir del apartado.

#### Scenario: Salir durante la prueba
- **WHEN** el usuario prueba el micrófono sin una sesión activa y vuelve a la lista
- **THEN** la prueba termina y el micrófono se apaga

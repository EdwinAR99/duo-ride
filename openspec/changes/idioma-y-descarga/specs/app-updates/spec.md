# Spec Delta

## ADDED Requirements

### Requirement: Espacio calculado como lo hace Android
Antes de descargar, el sistema SHALL comparar lo que necesita la actualización con el espacio que Android puede ofrecer, incluida la caché que puede borrar. SHALL NOT decir que falta espacio cuando el fallo tiene otra causa.

#### Scenario: Teléfono con la caché llena
- **WHEN** el espacio libre no alcanza, pero sí al sumar la caché que Android puede borrar
- **THEN** la descarga empieza

#### Scenario: Falta espacio de verdad
- **WHEN** no hay espacio suficiente ni borrando la caché
- **THEN** la app indica cuánto necesita y cuánto hay, y ofrece abrir el gestor de almacenamiento del teléfono

#### Scenario: Carpeta no disponible
- **WHEN** el teléfono no da acceso a la carpeta de descargas de la app
- **THEN** la app informa de que no se pudo descargar, y no de que falta espacio

### Requirement: Causa del fallo en el diagnóstico
Cada fallo de una actualización SHALL quedar anotado en el diagnóstico con el paso en que ocurrió, el motivo que dio Android y el espacio necesario y disponible.

#### Scenario: Compartir tras un fallo
- **WHEN** una actualización falla y el usuario comparte el diagnóstico
- **THEN** el archivo permite saber en qué paso falló y con cuánto espacio

### Requirement: Descarga manual desde GitHub
Cuando una actualización falla, la app SHALL ofrecer abrir en el navegador la página de la última versión en GitHub.

#### Scenario: Seguir a mano
- **WHEN** la descarga o la instalación falla y el usuario toca el enlace
- **THEN** se abre en el navegador la página con el APK de la última versión

### Requirement: Enlace al proyecto
Los ajustes SHALL incluir un enlace a la página del proyecto en GitHub, disponible aunque la app esté al día.

#### Scenario: Abrir el proyecto
- **WHEN** el usuario toca el enlace en los ajustes
- **THEN** se abre la página del proyecto en el navegador

#### Scenario: Sin navegador
- **WHEN** ninguna app del teléfono puede abrir el enlace
- **THEN** la app muestra la dirección y no se cierra

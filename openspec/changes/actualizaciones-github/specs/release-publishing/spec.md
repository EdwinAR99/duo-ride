# Spec Delta

## Purpose

Garantiza que cada versión publicada se pueda instalar sobre la anterior, pase las comprobaciones del proyecto y se publique sin pasos manuales ni claves expuestas.

## ADDED Requirements

### Requirement: Publicación desde una etiqueta
Al subir una etiqueta de versión, el sistema SHALL ejecutar las pruebas y el análisis, compilar y firmar el APK y publicarlo en GitHub. Si algún paso falla, SHALL NOT publicar nada.

#### Scenario: Publicación correcta
- **WHEN** se sube la etiqueta de una versión válida
- **THEN** aparece como la última versión en GitHub, con el APK firmado y sus novedades

#### Scenario: Prueba fallida
- **WHEN** una prueba falla para esa etiqueta
- **THEN** no se publica ninguna versión y la última publicada no cambia

### Requirement: Versión coherente
El sistema SHALL rechazar una publicación si la etiqueta no coincide con la versión de la app, si su número interno no supera al de la última publicada o si faltan las novedades.

#### Scenario: Etiqueta equivocada
- **WHEN** se sube la etiqueta de una versión distinta a la del código
- **THEN** la publicación falla e indica las dos versiones

#### Scenario: Número interno sin subir
- **WHEN** el número interno es igual o menor que el de la última versión publicada
- **THEN** la publicación falla e indica los dos números

### Requirement: Firma constante
Todas las versiones publicadas SHALL estar firmadas con la misma clave, y el sistema SHALL comprobarlo antes de publicar.

#### Scenario: Clave distinta
- **WHEN** el APK está sin firmar o firmado con otra clave
- **THEN** la publicación falla

### Requirement: Claves protegidas
La clave de firma y sus contraseñas SHALL NOT aparecer en el repositorio, en su historial, en los archivos publicados ni en los registros. Las propuestas de cambio de terceros SHALL NOT tener acceso a ellas.

#### Scenario: Propuesta de un tercero
- **WHEN** alguien ajeno propone un cambio al repositorio
- **THEN** se ejecutan las pruebas sin acceso a la clave de firma

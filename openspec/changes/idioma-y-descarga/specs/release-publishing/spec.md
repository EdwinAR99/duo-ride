# Spec Delta

## ADDED Requirements

### Requirement: Novedades en dos idiomas
Cada publicación SHALL incluir las novedades en español y en inglés, y SHALL NOT completarse si falta alguna. La app SHALL mostrarlas en su idioma. Las versiones anteriores de la app SHALL seguir viendo las novedades en español.

#### Scenario: App en inglés
- **WHEN** hay una versión nueva y la app está en inglés
- **THEN** las novedades se muestran en inglés

#### Scenario: Falta una traducción
- **WHEN** se intenta publicar una versión sin las novedades en inglés
- **THEN** la publicación se detiene e indica qué archivo falta

#### Scenario: Teléfono con la 0.8.1
- **WHEN** un teléfono con una versión anterior busca actualizaciones
- **THEN** encuentra la versión nueva y ve las novedades en español

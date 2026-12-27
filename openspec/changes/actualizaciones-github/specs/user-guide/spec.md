# Spec Delta

## ADDED Requirements

### Requirement: Guía de actualizaciones
La guía SHALL explicar cómo actualizar la app, que los dos teléfonos deben tener la misma versión, y que para buscar versiones la app se conecta a GitHub sin enviar datos del usuario.

#### Scenario: Consultar cómo actualizar
- **WHEN** el usuario abre la guía
- **THEN** encuentra una sección sobre actualizaciones que indica dónde buscarlas y cómo apagar la comprobación automática

#### Scenario: Permiso de instalación
- **WHEN** el usuario lee la sección de actualizaciones
- **THEN** se le explica que Android pide permitir a la app instalar aplicaciones la primera vez

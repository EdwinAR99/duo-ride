# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: Guía del modo trabajo`
- TO: `### Requirement: Guía del modo domicilios`

## MODIFIED Requirements

### Requirement: Guía del modo domicilios
La guía SHALL explicar cómo vincular los teléfonos en el modo domicilios, compartir una captura y abrir la navegación. SHALL aclarar que este modo necesita el punto de acceso encendido, al contrario que el intercom.

#### Scenario: Consultar la guía
- **WHEN** el usuario abre la guía
- **THEN** encuentra una sección del modo domicilios, separada de la del intercom, que indica qué teléfono enciende el punto de acceso

#### Scenario: Uso seguro
- **WHEN** el usuario lee la sección del modo domicilios
- **THEN** se le indica que elija la dirección con la moto detenida

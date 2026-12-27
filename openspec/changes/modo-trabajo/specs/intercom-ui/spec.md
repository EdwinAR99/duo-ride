# intercom-ui Specification Delta

## ADDED Requirements

### Requirement: Identidad visual propia de día y de noche
La app SHALL usar sus propios colores y tipo de letra en todas las pantallas, sin tomarlos del fondo de pantalla, con una versión clara y otra oscura según el tema de Android. Los iconos de la barra de estado SHALL distinguirse del color que tienen detrás.

#### Scenario: Cambio de tema
- **WHEN** Android pasa de tema claro a oscuro
- **THEN** la app cambia a su versión oscura, con las mismas funciones

#### Scenario: Otro fondo de pantalla
- **WHEN** el usuario cambia el fondo de pantalla del teléfono
- **THEN** los colores de la app no cambian

### Requirement: Uso con letra grande
Con el tamaño de letra más grande de Android, todas las funciones SHALL seguir disponibles, desplazando la pantalla si hace falta, y el control de micrófono SHALL verse sin desplazarla.

#### Scenario: Letra al máximo durante una sesión
- **WHEN** el usuario abre una sesión con la letra al máximo
- **THEN** ve el estado y el control de micrófono sin desplazar la pantalla

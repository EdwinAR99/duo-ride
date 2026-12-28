# user-guide Specification

## Purpose
Enseña a usar el intercom sin ayuda externa: un recorrido la primera vez, con cada permiso explicado antes de pedirlo, y una guía que se puede consultar en cualquier momento.

## Requirements

### Requirement: Recorrido en el primer uso
La primera vez que se abre la app sin una sesión activa, el sistema SHALL mostrar un recorrido por pasos. Una vez completado o saltado, SHALL NOT volver a aparecer por sí solo.

#### Scenario: Primera apertura
- **WHEN** el usuario abre la app por primera vez
- **THEN** aparece el primer paso del recorrido

#### Scenario: Aperturas siguientes
- **WHEN** el usuario completó o saltó el recorrido y vuelve a abrir la app
- **THEN** aparece directamente la pantalla de inicio

#### Scenario: Recorrido interrumpido
- **WHEN** la app se cierra antes de completar o saltar el recorrido
- **THEN** el recorrido vuelve a aparecer en la siguiente apertura

#### Scenario: Actualización con una sesión activa
- **WHEN** el usuario abre la app con una sesión activa y aún no ha visto el recorrido
- **THEN** aparece la sesión y el recorrido queda para la siguiente apertura sin sesión

### Requirement: Contenido del recorrido
El recorrido SHALL explicar cómo se conectan los dos teléfonos, el micrófono, las llamadas, la notificación, el uso con la pantalla apagada, la música compartida y los ajustes. SHALL indicar que se necesitan dos teléfonos y que no hace falta punto de acceso.

#### Scenario: Conexión entre teléfonos
- **WHEN** el usuario llega al paso sobre la conexión
- **THEN** se explica que un teléfono crea el intercom, el otro escanea su QR, el Wi-Fi debe estar encendido y el punto de acceso apagado

#### Scenario: Música sin acceso a los archivos
- **WHEN** el usuario llega al paso sobre la música
- **THEN** se explica que la app solo recibe las canciones que él elija y que Android pide confirmación cada vez que se transmite audio

### Requirement: Navegación del recorrido
El recorrido SHALL permitir avanzar, retroceder y saltarlo desde cualquier paso, y SHALL mostrar en qué paso está el usuario y cuántos hay.

#### Scenario: Saltar
- **WHEN** el usuario pulsa "Saltar"
- **THEN** aparece la pantalla de inicio sin pedir ningún permiso

#### Scenario: Girar el teléfono
- **WHEN** el teléfono gira durante el recorrido
- **THEN** el recorrido sigue en el mismo paso

#### Scenario: Letra grande
- **WHEN** el teléfono usa el tamaño de letra máximo
- **THEN** todo el texto se puede leer y los botones siguen accesibles

### Requirement: Permisos explicados antes de pedirlos
El recorrido SHALL explicar para qué sirve cada permiso y si es imprescindible, y SHALL pedirlo solo cuando el usuario pulse el botón de ese paso. Un paso SHALL NOT pedir permisos que no explica.

#### Scenario: Conceder el micrófono
- **WHEN** el usuario pulsa "Permitir" en el paso del micrófono y acepta el aviso de Android
- **THEN** el paso muestra el permiso como concedido y permite continuar

#### Scenario: Permiso ya concedido
- **WHEN** el usuario llega a un paso cuyo permiso ya está concedido
- **THEN** el paso lo muestra como concedido y no lo pide

#### Scenario: Permiso que no existe en esa versión
- **WHEN** la versión de Android no exige un permiso, como el de notificaciones antes de Android 13
- **THEN** el recorrido no lo pide

### Requirement: Permisos rechazados
Rechazar un permiso SHALL NOT impedir continuar el recorrido. El sistema SHALL explicar qué deja de funcionar y, si Android ya no permite volver a pedirlo, ofrecer un acceso a los ajustes de la app.

#### Scenario: Rechazar un permiso opcional
- **WHEN** el usuario rechaza el permiso de notificaciones
- **THEN** el paso explica la consecuencia y el usuario puede continuar

#### Scenario: Android ya no muestra el aviso
- **WHEN** el usuario pulsa "Permitir" y Android rechaza el permiso sin mostrar el aviso
- **THEN** el paso ofrece abrir los ajustes de la app

#### Scenario: Conceder desde los ajustes
- **WHEN** el usuario concede el permiso en los ajustes de Android y vuelve al recorrido
- **THEN** el paso lo muestra como concedido

### Requirement: Permisos pendientes al iniciar una sesión
Al crear un intercom o unirse, el sistema SHALL pedir los permisos imprescindibles que falten. Los opcionales SHALL pedirse ahí solo si nunca se pidieron antes.

#### Scenario: Recorrido saltado
- **WHEN** el usuario saltó el recorrido y pulsa "Crear intercom"
- **THEN** Android pide los permisos que faltan y, si los imprescindibles se conceden, se crea el intercom

#### Scenario: Opcional rechazado antes
- **WHEN** el usuario rechazó un permiso opcional en el recorrido y pulsa "Crear intercom"
- **THEN** el intercom se crea sin volver a pedirlo

### Requirement: Guía siempre disponible
La pantalla principal SHALL ofrecer un botón de información, con o sin sesión, que abra una guía de cómo conectar los teléfonos, compartir música, usar los ajustes y resolver los problemas frecuentes. Abrirla SHALL NOT afectar a la sesión.

#### Scenario: Consultar durante una sesión
- **WHEN** el usuario pulsa el botón de información con el intercom conectado
- **THEN** se abre la guía y la conversación continúa

#### Scenario: Repetir el recorrido
- **WHEN** el usuario elige "Ver el recorrido" en la guía sin una sesión activa
- **THEN** el recorrido empieza desde el primer paso

#### Scenario: Recorrido no disponible en sesión
- **WHEN** el usuario abre la guía con una sesión activa
- **THEN** la guía no ofrece repetir el recorrido

### Requirement: Guía del modo domicilios
La guía SHALL explicar cómo vincular los teléfonos en el modo domicilios, compartir una captura y abrir la navegación. SHALL aclarar que este modo necesita el punto de acceso encendido, al contrario que el intercom.

#### Scenario: Consultar la guía
- **WHEN** el usuario abre la guía
- **THEN** encuentra una sección del modo domicilios, separada de la del intercom, que indica qué teléfono enciende el punto de acceso

#### Scenario: Uso seguro
- **WHEN** el usuario lee la sección del modo domicilios
- **THEN** se le indica que elija la dirección con la moto detenida

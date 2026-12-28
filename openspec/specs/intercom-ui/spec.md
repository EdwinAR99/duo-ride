# intercom-ui Specification

## Purpose

Define la pantalla principal y los ajustes del intercom, para que el estado se entienda de un vistazo y los controles importantes se usen sin precisión, incluso con guantes.

## Requirements

### Requirement: Estado comprensible de un vistazo
La pantalla SHALL mostrar el estado de la sesión con un texto corto, un icono y un color, distintos para conectado, en proceso y desconectado. El color SHALL NOT ser el único indicador. "Reconectando" SHALL mostrarse solo si la sesión llegó a estar conectada.

#### Scenario: Conectado
- **WHEN** la sesión está conectada
- **THEN** la pantalla muestra "Conectado" con el icono y el color de conexión correcta

#### Scenario: Reconectando
- **WHEN** la sesión está recuperando la conexión
- **THEN** la pantalla muestra "Reconectando" con un icono y un color distintos a los de conectado

#### Scenario: Reintento sin conexión previa
- **WHEN** falla el primer intento de crear la red o de unirse y la app vuelve a intentarlo
- **THEN** la pantalla y la notificación muestran que se está creando la red, uniéndose o conectando, y no "Reconectando"

#### Scenario: Primer intento agotado
- **WHEN** la app deja de intentarlo sin haber conectado nunca
- **THEN** la pantalla muestra "No se pudo conectar" y un botón "Reintentar"

### Requirement: Información de ambos participantes
Durante una sesión conectada, la pantalla SHALL mostrar por separado al usuario y al compañero, cada uno con el estado de su micrófono, de sus audífonos y sus baterías.

#### Scenario: Compañero silenciado
- **WHEN** el compañero silencia su micrófono
- **THEN** su tarjeta muestra el micrófono silenciado y la del usuario no cambia

### Requirement: Controles aptos para guantes
Durante una sesión, el control de micrófono SHALL ser el elemento más grande de la pantalla, con al menos 96 dp de alto, y SHALL verse sin desplazar la pantalla. Los demás botones de la sesión SHALL medir al menos 56 dp de alto.

#### Scenario: Silenciar desde la pantalla
- **WHEN** el usuario toca el control de micrófono
- **THEN** el micrófono cambia de estado y el control muestra el nuevo estado

### Requirement: Evitar terminar por accidente
Terminar una sesión conectada desde la pantalla SHALL pedir confirmación.

#### Scenario: Toque accidental
- **WHEN** el usuario toca "Terminar" con la sesión conectada y no confirma
- **THEN** la sesión sigue activa

### Requirement: Ajustes persistentes
Los ajustes de volumen del compañero, activación por voz, sensibilidad y botón de los audífonos SHALL estar disponibles con o sin sesión, aplicarse al momento y conservarse entre sesiones.

#### Scenario: Nueva sesión
- **WHEN** el usuario cambia un ajuste, termina la sesión e inicia otra
- **THEN** la nueva sesión usa el ajuste guardado

### Requirement: Requisitos claros en el inicio
La pantalla de inicio SHALL indicar que el intercom no necesita internet ni punto de acceso.

#### Scenario: Pantalla de inicio
- **WHEN** el usuario abre la app sin una sesión activa y con el recorrido ya visto
- **THEN** la pantalla indica que no hacen falta internet ni punto de acceso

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

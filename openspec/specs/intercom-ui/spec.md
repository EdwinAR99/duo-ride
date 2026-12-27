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

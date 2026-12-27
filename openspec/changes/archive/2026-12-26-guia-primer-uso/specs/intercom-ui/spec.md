# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: Requisitos claros en el inicio
La pantalla de inicio SHALL indicar que el intercom no necesita internet ni punto de acceso.

#### Scenario: Pantalla de inicio
- **WHEN** el usuario abre la app sin una sesión activa y con el recorrido ya visto
- **THEN** la pantalla indica que no hacen falta internet ni punto de acceso

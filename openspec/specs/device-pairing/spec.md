# device-pairing Specification

## Purpose

Permite que dos teléfonos Android cercanos se encuentren y establezcan un enlace local privado para el intercom, sin cuentas de usuario, servidores ni conexión a internet.

## Requirements

### Requirement: Roles de anfitrión e invitado
El sistema SHALL permitir que un teléfono actúe como anfitrión (crea el enlace local) y el otro como invitado (se une a él). El usuario elige el rol en la pantalla de inicio.

#### Scenario: Elegir anfitrión
- **WHEN** el usuario pulsa "Crear intercom"
- **THEN** el teléfono crea un enlace local y muestra un código QR de emparejamiento

#### Scenario: Elegir invitado
- **WHEN** el usuario pulsa "Unirse"
- **THEN** el teléfono abre la cámara para escanear el QR del anfitrión

### Requirement: Emparejamiento por QR
El QR del anfitrión SHALL contener todo lo necesario para unirse al enlace y autenticarlo: identificador de red, credencial y un secreto de sesión de un solo uso. No se pide al usuario que escriba nada.

#### Scenario: Escaneo correcto
- **WHEN** el invitado escanea un QR de anfitrión válido
- **THEN** se une al enlace local y la sesión de voz se establece sin más acciones del usuario

#### Scenario: QR inválido o caducado
- **WHEN** el invitado escanea un QR que no es de la app o cuya sesión ya no existe
- **THEN** el sistema muestra un mensaje de error claro y permite volver a escanear

### Requirement: Enlace sin internet ni servidores
El enlace entre los dos teléfonos SHALL funcionar sin conexión a internet ni cobertura móvil, y sin contactar con ningún servicio externo.

#### Scenario: Sin cobertura
- **WHEN** ninguno de los dos teléfonos tiene datos móviles ni Wi-Fi con internet
- **THEN** el emparejamiento y la voz funcionan con normalidad

### Requirement: Conservar la conexión a internet del invitado
Unirse al enlace local SHALL NOT quitarle al invitado su conexión a internet para otras apps (por ejemplo, el navegador GPS).

#### Scenario: GPS durante el intercom
- **WHEN** el invitado está conectado al intercom y usa una app de navegación
- **THEN** la app de navegación sigue usando los datos móviles del invitado

### Requirement: Solo dos participantes
Una sesión SHALL admitir exactamente un anfitrión y un invitado. Cualquier intento de conexión que no presente el secreto de sesión vigente SHALL ser rechazado.

#### Scenario: Tercer dispositivo
- **WHEN** un dispositivo sin el secreto de sesión intenta conectarse al anfitrión
- **THEN** el anfitrión rechaza la conexión y la sesión existente no se ve afectada

### Requirement: Re-emparejamiento rápido
El sistema SHALL recordar el último compañero emparejado y ofrecer reconectarse con él sin escanear de nuevo, mientras el anfitrión mantenga la misma sesión.

#### Scenario: Reabrir la app
- **WHEN** el invitado cierra y vuelve a abrir la app y el anfitrión sigue con la sesión activa
- **THEN** el invitado puede reconectarse con un solo toque, sin escanear el QR

### Requirement: Ayuda cuando no se establece el enlace
Si el enlace local no se puede crear o el invitado no logra unirse, el sistema SHALL mostrar qué revisar mientras sigue intentándolo y también al dejar de intentarlo. La ayuda SHALL desaparecer cuando el enlace se establezca.

#### Scenario: Crear con el punto de acceso encendido
- **WHEN** el usuario pulsa "Crear intercom" y el teléfono no puede crear la red porque el punto de acceso está encendido
- **THEN** la pantalla pide apagar el punto de acceso y dejar el Wi-Fi encendido

#### Scenario: Corregirlo durante los reintentos
- **WHEN** el usuario apaga el punto de acceso, deja el Wi-Fi encendido y la app todavía está reintentando
- **THEN** la red se crea, aparece el QR y la ayuda desaparece

#### Scenario: Esperar tras un fallo inicial
- **WHEN** la red se crea durante los reintentos y el invitado aún no se ha unido
- **THEN** el anfitrión sigue mostrando el QR sin límite de tiempo

#### Scenario: Reintentos agotados al crear
- **WHEN** la app deja de intentar crear la red
- **THEN** la ayuda sigue visible y el usuario puede reintentar o terminar

#### Scenario: El invitado no logra unirse
- **WHEN** el invitado escanea un QR válido y no logra unirse a la red
- **THEN** la pantalla pide comprobar que el Wi-Fi está encendido, que el punto de acceso está apagado y que el anfitrión sigue mostrando ese QR

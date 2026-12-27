# Spec Delta

## ADDED Requirements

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

# audio-streaming Specification

## Purpose
Permite que un teléfono transmita en directo al otro la música o el audio de sus apps durante la sesión, sin dejar de hablar y con internet solo en el que transmite.

## Requirements

### Requirement: Transmitir el audio del teléfono
Durante una sesión conectada, cada usuario SHALL poder transmitir al compañero el audio multimedia de las apps de su teléfono, previa autorización en el aviso del sistema. Las llamadas, las notificaciones y el sonido del propio intercomunicador SHALL NOT transmitirse.

#### Scenario: Poner música en otra app
- **WHEN** el usuario empieza a transmitir y pone música en una app que permite la captura
- **THEN** el compañero la oye en sus audífonos y ambos pueden seguir hablando

#### Scenario: Permiso rechazado
- **WHEN** el usuario rechaza el aviso del sistema
- **THEN** no se transmite nada y la conversación continúa

#### Scenario: Pantalla bloqueada
- **WHEN** el usuario bloquea el teléfono mientras transmite
- **THEN** el compañero sigue oyendo la música

### Requirement: Un solo emisor
Solo un teléfono SHALL transmitir a la vez.

#### Scenario: El compañero ya transmite
- **WHEN** el compañero está transmitiendo
- **THEN** el usuario ve que la música viene del compañero y no puede empezar otra transmisión

### Requirement: Detener la transmisión
Quien transmite SHALL poder detenerla desde la app y desde la notificación. Terminar la sesión SHALL detenerla.

#### Scenario: Dejar de transmitir
- **WHEN** quien transmite la detiene
- **THEN** el compañero deja de oírla y la conversación continúa

### Requirement: Volumen propio
Quien recibe SHALL poder ajustar el volumen de la música sin cambiar el de la voz ni el del otro teléfono. Durante una llamada telefónica SHALL NOT oír la música transmitida.

#### Scenario: Bajar la música
- **WHEN** quien recibe baja el volumen de la música
- **THEN** la música baja en su teléfono y la voz sigue igual

#### Scenario: Teclas de volumen
- **WHEN** suena música, la app está en pantalla y el usuario pulsa una tecla de volumen
- **THEN** cambian la voz y la música de su teléfono

### Requirement: Controlar la música transmitida
Mientras se transmite, ambos usuarios SHALL poder reproducir, pausar y cambiar a la canción anterior o siguiente en la app de música del teléfono que transmite. Ambos SHALL ver si suena o está en pausa.

#### Scenario: El que recibe cambia de canción
- **WHEN** quien recibe pulsa Siguiente
- **THEN** la app de música del otro teléfono pasa a la siguiente canción y ambos la oyen

### Requirement: Aviso sin sonido
El sistema SHALL avisar a quien transmite cuando no se capture ningún sonido durante los primeros 5 segundos.

#### Scenario: App que no permite la captura
- **WHEN** la app de música no permite capturar su audio
- **THEN** quien transmite ve que no llega sonido y la posible causa

### Requirement: Continuidad y acceso
Tras un corte del enlace, la transmisión SHALL reanudarse sola si sigue activa. El audio SHALL viajar solo por el enlace local y solo hacia un teléfono con el secreto de la sesión.

#### Scenario: Corte breve
- **WHEN** el enlace se cae y vuelve mientras se transmite
- **THEN** el compañero vuelve a oír la música en directo sin que nadie haga nada

#### Scenario: Dispositivo ajeno
- **WHEN** un dispositivo sin el secreto intenta escuchar o enviar audio
- **THEN** la conexión se rechaza

### Requirement: Compatibilidad entre versiones
Si el compañero usa una versión sin transmisión, el sistema SHALL desactivar el botón y explicar que debe actualizar.

#### Scenario: Compañero sin actualizar
- **WHEN** el compañero usa la 0.3.0
- **THEN** la voz funciona y el botón de transmitir aparece desactivado con el motivo

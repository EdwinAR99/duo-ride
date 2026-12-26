# voice-intercom Specification

## Purpose

Proporciona un canal de voz bidireccional y permanente entre piloto y copiloto, con micrófono abierto y audio por los audífonos Bluetooth, que convive con la música que cada uno reproduce.

## Requirements

### Requirement: Voz bidireccional permanente
Una vez emparejados, el sistema SHALL mantener un canal de voz full-duplex abierto: ambos pueden hablar y escuchar a la vez, sin marcar ni aceptar llamadas.

#### Scenario: Conversación simultánea
- **WHEN** piloto y copiloto hablan al mismo tiempo
- **THEN** cada uno oye al otro sin que una voz corte a la otra

### Requirement: Latencia baja
La latencia de boca a oído SHALL ser de 300 ms o menos en condiciones normales del enlace local, para poder conversar con naturalidad.

#### Scenario: Medición de latencia
- **WHEN** se mide el retardo entre hablar en un teléfono y oírlo en el otro con el enlace estable
- **THEN** el retardo es de 300 ms o menos

### Requirement: Micrófono abierto con silencio
El micrófono SHALL estar abierto por defecto. Cada usuario SHALL poder silenciar y reactivar su propio micrófono al instante, sin cortar la conexión.

#### Scenario: Silenciar
- **WHEN** el usuario pulsa "Silenciar"
- **THEN** el compañero deja de oírlo en menos de 200 ms y la conexión sigue activa

#### Scenario: Reactivar
- **WHEN** el usuario pulsa "Activar micrófono"
- **THEN** el compañero vuelve a oírlo en menos de 200 ms

### Requirement: Supresión de ruido
El sistema SHALL aplicar supresión de ruido y cancelación de eco a la voz capturada, para reducir el viento y el ruido del motor.

#### Scenario: Ruido de viento constante
- **WHEN** hay ruido constante de viento y nadie habla
- **THEN** el compañero oye silencio o un ruido de fondo muy atenuado

### Requirement: Ahorro de datos en silencio
Mientras un usuario no habla, el sistema SHALL reducir de forma drástica el audio que transmite (transmisión discontinua), para ahorrar batería.

#### Scenario: Silencio prolongado
- **WHEN** ninguno de los dos habla durante un minuto
- **THEN** el tráfico de audio entre los teléfonos cae a una fracción del que hay durante la conversación

### Requirement: Audio por los audífonos Bluetooth
El sistema SHALL capturar la voz con el micrófono de los audífonos Bluetooth conectados y reproducir la voz del compañero por ellos. Si no hay audífonos, SHALL usar el micrófono y el auricular del teléfono.

#### Scenario: Audífonos conectados
- **WHEN** el usuario tiene audífonos Bluetooth conectados al iniciar el intercom
- **THEN** la captura y la reproducción de voz usan esos audífonos

#### Scenario: Sin audífonos
- **WHEN** no hay audífonos Bluetooth conectados
- **THEN** el intercom usa el micrófono y el auricular del teléfono y avisa al usuario

### Requirement: Convivencia con la música local
La voz del compañero SHALL mezclarse con la música que el usuario reproduce en su propio teléfono con otra app, sin detener la música.

#### Scenario: Música sonando
- **WHEN** el usuario escucha música en otra app y el compañero habla
- **THEN** el usuario oye la voz del compañero sobre la música, y la música sigue sonando

### Requirement: Llamadas telefónicas entrantes
Cuando el teléfono reciba o haga una llamada telefónica real, el sistema SHALL ceder el audio a la llamada, avisar al compañero y reanudar el intercom automáticamente al terminar.

#### Scenario: Llamada entrante
- **WHEN** entra una llamada telefónica y el usuario la contesta
- **THEN** el intercom se pausa en ese teléfono, el compañero ve el estado "En llamada" y el intercom se reanuda al colgar

### Requirement: Volumen de la voz del compañero
El usuario SHALL poder ajustar el volumen de la voz del compañero entre el 10 % y el 200 % del nivel original, sin cambiar el volumen de la música ni lo que oye el compañero.

#### Scenario: Subir la voz con música
- **WHEN** el usuario sube el volumen del compañero mientras suena música
- **THEN** la voz se oye más fuerte y el volumen de la música no cambia

#### Scenario: Tras una reconexión
- **WHEN** la conexión se cae y se recupera
- **THEN** la voz del compañero conserva el volumen elegido

### Requirement: Activación por voz
El sistema SHALL ofrecer un modo de activación por voz, desactivado por defecto. Con él activo, SHALL transmitir la voz solo mientras detecte que el usuario habla, abrir en 100 ms o menos desde que la detecta y mantener la transmisión 800 ms tras la última voz.

#### Scenario: Empezar a hablar
- **WHEN** el usuario habla con la activación por voz encendida
- **THEN** el compañero empieza a oírlo sin que nadie toque el teléfono

#### Scenario: Pausa breve
- **WHEN** el usuario hace una pausa de menos de 800 ms entre palabras
- **THEN** la transmisión no se corta

#### Scenario: Sin voz
- **WHEN** el usuario deja de hablar durante más de 800 ms
- **THEN** el compañero deja de recibir su ruido de fondo

#### Scenario: Silencio manual
- **WHEN** el usuario silencia el micrófono y habla con la activación por voz encendida
- **THEN** el compañero no lo oye

### Requirement: Sensibilidad ajustable
La activación por voz SHALL adaptarse al ruido de fondo y ofrecer sensibilidad baja, media y alta. La pantalla SHALL mostrar cuándo está transmitiendo.

#### Scenario: Ruido constante
- **WHEN** hay un ruido de fondo constante y nadie habla
- **THEN** tras adaptarse al ruido, la transmisión permanece cerrada

#### Scenario: Comprobar la sensibilidad
- **WHEN** el usuario habla durante una sesión con la activación por voz encendida
- **THEN** la pantalla indica que está transmitiendo

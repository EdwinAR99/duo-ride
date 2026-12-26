# Spec Delta

## ADDED Requirements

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

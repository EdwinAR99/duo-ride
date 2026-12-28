# Spec Delta

## MODIFIED Requirements

### Requirement: Activación por voz
El sistema SHALL ofrecer un modo de activación por voz, desactivado por defecto. Con él activo, SHALL transmitir solo mientras reconozca habla, distinguiéndola del viento y del motor, abrir en 100 ms o menos desde que la detecta y mantener la transmisión 800 ms tras la última voz.

#### Scenario: Empezar a hablar
- **WHEN** el usuario habla con la activación por voz encendida
- **THEN** el compañero empieza a oírlo sin que nadie toque el teléfono

#### Scenario: Volver a hablar tras un silencio largo
- **WHEN** el usuario pasa varios minutos callado con la activación por voz encendida y vuelve a hablar
- **THEN** el compañero lo oye sin que nadie toque el teléfono

#### Scenario: Hablar en marcha
- **WHEN** el usuario dice 20 frases a volumen normal, en marcha, con audífonos y sensibilidad media
- **THEN** el compañero oye al menos 18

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
La activación por voz SHALL ofrecer sensibilidad baja, media y alta: a mayor sensibilidad, SHALL aceptar como habla sonidos menos claros. La pantalla SHALL mostrar cuándo está transmitiendo.

#### Scenario: Ruido constante
- **WHEN** hay un ruido de fondo constante y nadie habla
- **THEN** la transmisión permanece cerrada

#### Scenario: Viento variable
- **WHEN** el usuario circula 5 minutos sin hablar con sensibilidad media
- **THEN** la transmisión está abierta menos del 5 % del tiempo

#### Scenario: Comprobar la sensibilidad
- **WHEN** el usuario habla durante una sesión con la activación por voz encendida
- **THEN** la pantalla indica que está transmitiendo

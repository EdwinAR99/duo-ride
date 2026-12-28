# Tasks

## 1. Diagnóstico (session-diagnostics)

- [x] 1.1 Crear el registro local con campos cerrados, rotación y límite de 1 MB (D1). Verificar con tests unitarios el límite, el orden y que un secreto, una IP o un SSID no se pueden escribir.
- [ ] 1.2 Registrar estados, ICE, ruta de audio, puerta y el resumen de red y niveles cada 10 s. Verificar en una sesión real que aparecen y que nada se escribe desde el hilo de audio.
- [ ] 1.3 Añadir a Ajustes "Compartir diagnóstico" y "Borrar diagnóstico", y explicar el registro en la guía y en la privacidad del README. Verificar en un teléfono que se comparte, se borra y se lee con letra grande.

## 2. Micrófono activo con la puerta cerrada (voice-intercom)

- [x] 2.1 Medir y callar las muestras en el posprocesado de captura, sin silenciar la pista (D7). Verificar con tests unitarios que la puerta cerrada pone el bloque a cero y que tras un silencio largo vuelve a abrirse.
- [x] 2.2 Probarlo en un teléfono con la función activada. Verificar que Android sigue grabando con la puerta cerrada, que la puerta se abre varias veces al hablar, que el compañero oye la voz y que una segunda sesión funciona igual.

## 3. Medir en la moto

- [ ] 3.1 Instalar la versión de diagnóstico en los dos teléfonos y hacer un trayecto de al menos 20 minutos, la mitad con activación por voz. Verificar que los dos registros se pueden leer después.
- [ ] 3.2 Analizar los registros y anotar en design.md los niveles de voz y ruido, y la causa de cada corte (D6). Verificar que cada hipótesis queda confirmada, descartada o sin datos.

## 4. Activación por voz (voice-intercom)

- [ ] 4.1 Decidir con los datos de 3.2 si basta con ajustar los umbrales (D2); en ese caso, omitir 4.2 y 4.4 y anotarlo en design.md. Si no, medir Silero en el teléfono menos potente y revisar su licencia y procedencia (D3). Verificar tiempo por bloque y tamaño del APK, y anotar en design.md el detector elegido.
- [ ] 4.2 Crear la interfaz del detector y la conversión a 16 kHz mono (D2). Verificar con tests unitarios los formatos de captura y los bloques incompletos.
- [ ] 4.3 Cambiar `VoiceGate` para usar el detector, con las tres sensibilidades y la alternativa por volumen si no carga. Verificar con tests unitarios apertura en 100 ms o menos, pausa breve, cierre, ruido y fallo de carga.
- [ ] 4.4 Procesar en un hilo propio con cola corta y liberar el detector al terminar o apagar el ajuste (D4). Verificar con un test que un detector lento no bloquea la captura.
- [ ] 4.5 Actualizar la fila de activación por voz en `docs/guia.md` y los textos de la app. Verificar que describen las tres sensibilidades.

## 5. Canal de control (link-recovery)

- [ ] 5.1 Añadir a `Hello` y `Welcome` el campo opcional para conservar la voz (D5). Verificar con tests unitarios las cuatro combinaciones y los mensajes sin el campo.
- [ ] 5.2 Mantener `Connected` al perder solo el canal y reintentarlo aparte. Verificar con tests de la máquina de estados la caída del canal, la de ICE durante los reintentos y la del enlace.
- [ ] 5.3 Aplicarlo en `IntercomService` en los dos roles, sin renegociar si ambos conservan la voz. Verificar en los teléfonos, forzando el cierre del canal desde cada lado, que la voz no se corta y que el estado y la música se actualizan al volver.

## 6. Comprobación final

- [ ] 6.1 Ejecutar pruebas unitarias y lint. Verificar que pasan sin avisos nuevos.
- [ ] 6.2 Repetir el trayecto con la versión nueva: 20 frases en marcha, 5 minutos sin hablar, y con música y el compañero hablando. Verificar los porcentajes de la spec y anotar los cortes y el consumo de batería frente a 3.1.

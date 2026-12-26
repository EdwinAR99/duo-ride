# Proposal

## Why

Piloto y copiloto de una misma moto quieren hablar durante el viaje sin comprar intercomunicadores de casco: solo tienen dos teléfonos Android y audífonos Bluetooth. Como los dos teléfonos van a menos de un metro, un enlace Wi-Fi local entre ellos basta. No hace falta servidor, ni datos móviles, ni servicios de pago, y funciona sin cobertura.

## What Changes

- Nueva app Android nativa (Kotlin) que se instala a mano en los dos teléfonos mediante un APK firmado (sin publicarla en tiendas).
- Emparejamiento local entre los dos teléfonos por Wi-Fi Direct (banda de 5 GHz si está disponible). La alternativa es LocalOnlyHotspot. Se empareja con un QR, sin cuentas de usuario.
- Canal de voz bidireccional permanente con WebRTC P2P: Opus mono a bajo bitrate con DTX, supresión de ruido y cancelación de eco.
- Micrófono abierto por defecto, con un control para silenciarlo desde la app y desde la notificación.
- Audio enrutado a los audífonos Bluetooth de cada usuario (perfil de llamada HFP, o LE Audio si el equipo lo admite). Convive con la música que cada uno reproduce en su propio teléfono.
- Funciona con la pantalla apagada mediante un Foreground Service de tipo `microphone` y un WakeLock parcial. También guía al usuario para excluir la app del ahorro de batería.
- Reconexión automática cuando se cae el enlace Wi-Fi o cuando los audífonos se desconectan y vuelven a conectarse.

**Fuera de alcance (v1):**
- Comunicación entre dos motos o a larga distancia por datos móviles (Firebase, STUN/TURN).
- Transmitir música de un teléfono al otro: con audífonos Bluetooth en modo llamada se oiría en mono, así que no compensa la batería que gasta.
- Más de dos participantes, iOS y publicación en tiendas.
- Modo pulsar para hablar (PTT).

## Capabilities

### New Capabilities
- `device-pairing`: descubrir, emparejar y conectar los dos teléfonos por un enlace Wi-Fi local, sin cuentas ni servidores, incluida la señalización WebRTC por ese enlace.
- `voice-intercom`: canal de voz bidireccional permanente, con micrófono abierto, silencio, procesado de audio y enrutado a los audífonos Bluetooth junto con la música local.
- `background-operation`: mantener el intercom activo con la pantalla apagada o con otra app en primer plano, con control desde la notificación y con poco consumo de batería.
- `link-recovery`: detectar y recuperar automáticamente las caídas del enlace Wi-Fi y las desconexiones de los audífonos Bluetooth.

### Modified Capabilities
<!-- Ninguna: el proyecto no tiene specs existentes. -->

## Impact

- Proyecto nuevo: no hay código existente afectado.
- Dependencias: `io.getstream:stream-webrtc-android` (WebRTC precompilado), las APIs de Android para Wi-Fi P2P/LocalOnlyHotspot, AudioManager/Bluetooth y una librería para generar y escanear QR.
- Plataforma: Android 10+ como mínimo, para elegir la banda de Wi-Fi Direct y para el modelo actual de Foreground Service. Hay que gestionar en tiempo de ejecución los permisos de micrófono, dispositivos cercanos (Wi-Fi/Bluetooth), notificaciones y cámara (QR).
- Coste: $0. Sin servicios en la nube y sin licencias de tienda.
- Riesgo principal sin validar: la calidad del micrófono de los audífonos con viento dentro del casco, y la calidad de la música en el perfil HFP. Se valida con una prueba de campo antes de implementar.

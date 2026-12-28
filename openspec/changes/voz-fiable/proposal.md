# Proposal

## Why

En la primera prueba real de la 0.8.0 el intercom funcionó bien, pero la activación por voz casi nunca abría el micrófono y hubo algunos cortes de voz. No quedó ningún registro que permita saber la causa.

## What Changes

- Registro de diagnóstico de las sesiones, guardado solo en el teléfono y sin audio, que el usuario puede compartir o borrar desde Ajustes.
- La activación por voz reconoce el habla en lugar de comparar solo el volumen, para que funcione con viento y motor.
- La caída del canal de control deja de cortar la voz: se recupera aparte mientras el audio siga llegando.
- Pruebas en la moto antes y después, para confirmar las causas y la mejora.

Fuera de alcance: cambiar WebRTC, Wi-Fi Direct o el códec, y rediseñar los ajustes.

## Capabilities

### New Capabilities

- `session-diagnostics`: registro local de lo ocurrido en las sesiones, para averiguar la causa de cortes y fallos.

### Modified Capabilities

- `voice-intercom`: la activación por voz distingue el habla del ruido y la sensibilidad se define sobre esa detección.
- `link-recovery`: perder solo el canal de control no interrumpe la voz.

## Impact

- `audio/VoiceGate`, `rtc/RtcSession`, `service/IntercomService`, `session/SessionStateMachine`, `signaling/` y `ui/SettingsSheet`.
- Dependencia nueva para detectar voz, que aumenta el tamaño del APK.
- Los dos teléfonos deben llevar la versión nueva para que la voz sobreviva a la caída del canal de control. Con versiones distintas se mantiene el comportamiento actual.
- Privacidad del README y `docs/guia.md`, por el registro local.

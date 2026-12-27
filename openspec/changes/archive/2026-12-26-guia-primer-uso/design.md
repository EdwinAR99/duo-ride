# Design

## Context

Motivación en proposal.md - Why. Hoy `MainActivity` es la única pantalla propia y pide todos los permisos juntos en `withPermissions`. La interfaz usa vistas XML con Material 3, y la lógica de pantalla está en `ScreenModel`, una clase pura con tests.

Causa probable del fallo con el punto de acceso, según el código: `WifiDirectLink` no logra crear el grupo y emite `onLinkError(fatal = false)`. La máquina pasa a `Recovering(wasConnected = false)`, que `ScreenModel` e `IntercomUiState.statusText()` muestran como "Reconectando". El motivo solo va al registro. A los 30 s pasa a `Failed`.

## Goals / Non-Goals

**Goals:**
- Una sola definición de permisos para el recorrido y para "Crear intercom" / "Unirse".
- La lógica (pasos, permisos por versión, textos de estado) en clases puras con tests.

**Non-Goals:**
- Cambiar `WifiDirectLink`, los tiempos de reintento o el protocolo. `SessionStateMachine` solo cambia en lo que dice D8.
- Detectar si el punto de acceso está encendido: Android no ofrece una API pública para apps normales.

## Decisions

### D1. Recorrido: `TourActivity` con `ViewPager2`
Pantallas completas, una idea por paso, con "Atrás", "Siguiente" y "Saltar" fijos abajo y el contenido desplazable. `ViewPager2` ya llega con Material y conserva el paso al girar. El botón atrás del sistema retrocede un paso; en el primero equivale a saltar.
- **Alternativa**: globos sobre los botones reales. Los controles principales solo existen durante una sesión con dos teléfonos, así que no se podrían señalar la primera vez.

### D2. Pasos y permisos

| Paso | Explica | Pide |
|---|---|---|
| 1. Bienvenida | Dos teléfonos, audífonos, sin internet ni punto de acceso | - |
| 2. Conectar | Crear, unirse, Wi-Fi encendido | 13+: dispositivos cercanos (Wi-Fi y Bluetooth). 12: ubicación y Bluetooth. 10-11: ubicación |
| 3. Escanear | El invitado lee el QR | Cámara |
| 4. Hablar | Voz y botón Silenciar | Micrófono (imprescindible) |
| 5. Llamadas | El intercom se aparta en una llamada | Estado del teléfono |
| 6. Notificación | Silenciar y terminar sin abrir la app | Notificaciones (13+) |
| 7. Pantalla apagada | El ahorro de batería puede cortar la voz | Exclusión del ahorro de batería |
| 8. Música | Canciones propias y transmitir audio | - |
| 9. Ajustes | Volumen, activación por voz, botón de audífonos | - |

- Wi-Fi cercano y Bluetooth van en el mismo paso porque Android 13+ los agrupa en un solo aviso. El de Wi-Fi (o la ubicación) es imprescindible; el de Bluetooth, opcional.
- En Android 10-12 el paso 2 explica por qué se pide la ubicación, que la app no la usa para localizar y que también debe estar activada.
- La cámara solo hace falta para unirse. Si falta, la sigue pidiendo el escáner, como hoy.
- Sin permiso que pedir en esa versión de Android, el paso se muestra igual, solo con la explicación.

### D3. `AppPermissions`: qué se pide y cuándo
Una clase pura recibe la versión de Android y devuelve, por paso, los permisos y si son imprescindibles. `MainActivity` deja de tener sus propias listas. Se guarda qué permisos se han pedido alguna vez: "Crear" y "Unirse" piden los imprescindibles que falten y los opcionales nunca pedidos.

### D4. Rechazo definitivo
Android no informa de él directamente. Se considera definitivo si, tras pedirlo, sigue denegado y `shouldShowRequestPermissionRationale` es falso. En ese caso el botón cambia a "Abrir ajustes de la app". El estado se recalcula en `onResume`, así se nota lo concedido desde los ajustes.
- Cerrar el aviso sin responder puede dar la misma señal. Por eso el botón de ajustes se añade y "Permitir" no desaparece.

### D5. Cuándo aparece
Una marca en SharedPreferences, `tour_seen`, se guarda al completar o saltar, no al empezar. `MainActivity` la comprueba al crearse y solo abre el recorrido sin sesión activa. Repetirlo desde la guía no la borra.

### D6. Guía: `GuideSheet`
Un `BottomSheetDialogFragment`, como `SettingsSheet`, con un botón junto a Ajustes de 56 dp. Tiene cuatro secciones: conectar, música, ajustes y problemas frecuentes. "Ver el recorrido" solo aparece sin sesión. Los textos que coinciden con el recorrido usan los mismos recursos.

### D7. Estado sin conexión previa
`IntercomUiState` gana `everConnected` y `linkEstablished` (que hubo enlace en esta sesión), datos que el servicio ya tiene. `ScreenModel` y `statusText()` comparten una función:

| Estado | Nunca conectó | Ya conectó |
|---|---|---|
| `Recovering`, sin enlace | "Creando red…" / "Uniéndose…" + ayuda | "Reconectando" |
| `Recovering`, con enlace | "Conectando…" | "Reconectando" |
| `Failed` | "No se pudo conectar", "Reintentar" | "Desconectado", "Reconectar" |

La ayuda depende del estado y no del código de error, porque Android puede devolver errores distintos, o ninguno, por la misma causa. Está redactada como comprobación ("Apaga el punto de acceso y deja el Wi-Fi encendido"), válida también con el Wi-Fi apagado. En `Failed` sin conexión previa sustituye al mensaje de `NotifyFailed`.
- **Alternativa**: un estado nuevo en la máquina. No hace falta: solo cambia lo que se muestra.

### D8. Esperar al invitado tras un fallo inicial
Si la red se crea durante los reintentos, el anfitrión seguía en `Recovering` y la sesión se rendía a los 30 s del primer fallo, con el QR en pantalla. El servicio avisa con `WaitingForPeer` cuando el enlace está arriba y no hay invitado; sin conexión previa, la máquina pasa a `Signaling` y cancela el temporizador. En marcha se mantiene el límite de 2 minutos, y el invitado no cambia.

## Risks / Trade-offs

- [El punto de acceso no es la causa] → La primera tarea lo comprueba en un teléfono antes de escribir código. Si la causa es otra, se revisan D7 y la spec `device-pairing`; el recorrido y la guía no dependen de ello.
- [Nueve pasos pueden cansar] → Textos de dos o tres frases y "Saltar" siempre visible.
- [Algunos teléfonos sí admiten las dos redes a la vez] → La ayuda solo aparece si la conexión falla.
- [Textos repetidos entre recorrido, guía y README] → Recorrido y guía comparten recursos; el README se revisa en la misma tarea.

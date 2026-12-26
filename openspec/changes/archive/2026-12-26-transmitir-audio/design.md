# Design

## Context

Ver proposal.md - Why. `IntercomService` es dueño de la sesión y corre en primer plano. La voz va por WebRTC y los archivos de música, por una conexión TCP aparte autenticada con el secreto del QR. Android permite capturar el audio de otras apps (`AudioPlaybackCapture`) con permiso del usuario y si la app de origen no se excluye. En el teléfono de pruebas, YouTube Music 9.31.51 declara que lo permite.

## Goals / Non-Goals

**Goals:**
- Comprobar cuanto antes, con teléfonos reales, si la transmisión suena bien y convive con la voz.
- Que la música no pueda afectar a la voz.

**Non-Goals:**
- Sincronizar ambos teléfonos al milisegundo. El retraso es pequeño y cada uno oye sus audífonos.
- Comprimir el audio en esta versión.

## Decisions

### D1. Captura solo de audio, sin pantalla virtual
Se pide el permiso de captura de pantalla del sistema, el único que da acceso al audio, pero nunca se crea un `VirtualDisplay`.
- **Por qué**: desde Android 15 QPR1 la captura se detiene al bloquear el teléfono. El código actual de Android exime a las sesiones sin pantalla virtual, aunque la documentación no lo menciona. En la moto el teléfono va bloqueado, así que hay que comprobarlo en un dispositivo.
- Se capturan los usos `MEDIA`, `GAME` y `UNKNOWN`, y se excluye la propia app para no reenviar lo recibido.

### D2. PCM sin comprimir por una conexión TCP propia
48 kHz, estéreo, 16 bits, en bloques de 20 ms: unos 1,5 Mbps, asumibles en Wi-Fi Direct.
- **Alternativa**: una segunda pista WebRTC. La librería solo admite el micrófono como origen de audio desde Kotlin.
- **Alternativa**: Opus o AAC con `MediaCodec`. Ahorra ancho de banda, pero añade retardo y diferencias entre fabricantes. Se reconsidera si hay cortes con poca cobertura entre motos.

### D3. El invitado siempre abre la conexión
El anfitrión tiene la dirección fija: abre un puerto y lo anuncia. El invitado se conecta con el secreto y dice si va a escuchar o a enviar. Si se corta, reintenta mientras la transmisión siga activa.

### D4. Búfer que prefiere el directo
Se acumulan 120 ms antes de empezar. Si se juntan más de 400 ms, se descarta lo más antiguo. Al vaciarse, se vuelve a acumular. Así un tropiezo de la red causa un corte breve y no un retraso que crece. El emisor aplica la misma regla.

### D5. Un solo emisor
Con uno transmitiendo, el otro no puede empezar. Si ambos empiezan a la vez, gana el anfitrión. Al empezar se pausa la música por archivos.

### D6. Tipo de servicio
Al conceder el permiso, el servicio añade el tipo `mediaProjection` al de micrófono, antes de obtener la captura, como exige Android 14. No lo quita hasta terminar la sesión: cambiar los tipos en segundo plano puede fallar y cortaría la voz.

### D7. Control por tecla multimedia
Los botones envían una tecla multimedia del sistema en el teléfono que transmite, como unos audífonos. Sirve con cualquier app y no pide permisos. Quien recibe lo pide por el canal de control. Si está activo "Silenciar con los audífonos", la app libera su sesión multimedia un segundo para no recibir su propia tecla.
- **Alternativa**: acceso a notificaciones, que daría además el título. Pide un permiso muy amplio.

### D8. Volumen
En modo comunicación Android aplica las teclas de volumen a la voz. Con la app abierta y música sonando, la pantalla ajusta también el volumen multimedia. Con otra app delante o la pantalla bloqueada decide Android.

### D9. Material 3
Colores dinámicos del sistema en Android 12 o posterior y la paleta propia en los anteriores. Los colores de estado se mantienen fijos para reconocerlos de un vistazo.

## Risks / Trade-offs

- [Los audífonos Bluetooth clásicos bajan a calidad de llamada con el micrófono activo] → Limitación del perfil. Es lo primero que hay que escuchar en la prueba.
- [Una app o canción no permite la captura] → Llega silencio. La app lo detecta y avisa a quien transmite.
- [La app de música se pausa al iniciar el intercomunicador] → La app no pide foco de audio para la voz. Hay que confirmarlo en la prueba.
- [Android corta la captura al bloquear] → Ver D1. Si ocurre, se avisa y la voz sigue.
- [Se captura también el sonido de otras apps, como vídeos] → El permiso del sistema lo advierte. No se incluyen notificaciones ni llamadas.

## Migration Plan

Instalar el APK 0.4.0 en ambos teléfonos. Para volver atrás, instalar la 0.3.0.

## Resultado de la prueba (0.4.0, 2026-12-26)

- Anfitrión transmitiendo a otro teléfono por Wi-Fi Direct durante 92 s: conexión de audio estable, sonido capturado en todo momento y ningún bloque descartado en el emisor.
- La voz siguió activa a la vez.
- El usuario confirmó que todo funcionó salvo los controles de sonido, corregidos en la 0.5.0 (D7 y D8).
- Sin confirmar: el comportamiento con la pantalla bloqueada (no consta en los registros), la calidad concreta con Bluetooth y la versión oficial de YouTube Music. La última sesión multimedia registrada en el teléfono era la de otro reproductor.

Con la 0.5.0 en ambos teléfonos, el usuario confirmó que los botones de control funcionan. El change se archiva a petición suya con la tarea 4.2 incompleta: sigue sin confirmar lo indicado arriba.

Después de archivar, con la 0.5.1, el usuario confirmó que la música sigue sonando con la pantalla bloqueada (D1). De la tarea 4.2 quedan sin anotar la calidad con Bluetooth y la prueba con la versión oficial de YouTube Music.

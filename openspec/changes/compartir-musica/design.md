# Design

## Context

Ver proposal.md - Why. `IntercomService` es dueño de la sesión; los dos teléfonos comparten un canal de control por líneas JSON que ignora los mensajes que no conoce. El anfitrión tiene una dirección fija en el enlace, y ambos conocen el secreto del QR. El audio de la app va a los audífonos en modo comunicación.

## Goals / Non-Goals

**Goals:**
- Que la música no pase por WebRTC ni pueda afectar a la voz.
- Lógica de lista, sincronización y protocolo en clases puras con tests unitarios.

**Non-Goals:**
- Reproducir mientras se descarga. Con el enlace local, una canción normal se copia en pocos segundos.
- Bajar la música automáticamente cuando alguien habla. Puede ser un change posterior.

## Decisions

### D1. Copiar el archivo y reproducirlo en cada teléfono
Cada teléfono reproduce su copia local. La música sobrevive a los cortes del enlace y no consume ancho de banda mientras suena.
- **Alternativa**: mezclar la música en la pista de voz. La supresión de ruido y el códec de voz la degradarían, y un corte la detendría.
- **Alternativa**: una segunda pista WebRTC. Transmite sin parar y obliga a decodificar e inyectar el audio a mano.

### D2. Archivos por una conexión TCP aparte
El anfitrión abre un segundo puerto libre y lo anuncia por el canal de control. El invitado se conecta y se autentica con el secreto, igual que en la señalización. Por ahí van los archivos en ambos sentidos: cabecera con identificador y tamaño, contenido y suma SHA-256. Se copia de uno en uno, con un límite de velocidad para dejar sitio a la voz.
- **Por qué**: por el canal de control, un archivo grande retrasaría los mensajes de estado y silencio.
- Tras un corte, el archivo incompleto se vuelve a copiar entero.

### D3. El anfitrión decide el estado
El anfitrión guarda la lista, el elemento actual, la posición y si suena, con un número de revisión. El invitado le envía peticiones (reproducir, pausar, siguiente, quitar) y aplica el estado que recibe. Así dos pulsaciones a la vez no dejan los teléfonos en estados distintos.
- Durante un corte, el invitado aplica sus controles solo en su teléfono. Al reconectar, manda el estado del anfitrión.

### D4. Sincronización por reloj compartido
Los teléfonos intercambian marcas de tiempo por el canal de control y estiman la diferencia entre sus relojes, usando la muestra con menor ida y vuelta. El estado indica "posición P en el instante T". Cada teléfono corrige su posición al empezar, al reanudar, al reconectar y cuando el desfase supera 150 ms, comprobado cada 10 s.

### D5. Reproductor: `MediaPlayer` del sistema
Con uso de audio `MEDIA`, foco de audio propio y volumen por `setVolume`. Se prepara el elemento con antelación para empezar a tiempo.
- **Alternativa**: Media3/ExoPlayer. Admite más formatos, pero añade una dependencia que aquí no hace falta. Se reconsidera si el arranque o el salto de posición no son precisos.

### D6. Selección y almacenamiento
`ACTION_OPEN_DOCUMENT` con `audio/*` y selección múltiple. El que añade reproduce desde el archivo original. El que recibe lo guarda en la caché privada de la app, en una carpeta que se vacía al terminar la sesión y al arrancar.

### D7. Interfaz
Una tarjeta de música en la pantalla de sesión, debajo de las personas: título, progreso, anterior, reproducir/pausar, siguiente y "Añadir". La lista y el volumen se abren en un panel. El botón de micrófono sigue siendo el control más grande. En la notificación solo se añade Reproducir/Pausar música.

### D8. Compatibilidad
El mensaje de estado gana un campo opcional que indica que la app admite música. Sin él, los controles se muestran desactivados con el motivo.

## Risks / Trade-offs

- [Con audífonos Bluetooth clásicos la música suena con calidad de llamada] → Limitación del perfil Bluetooth, igual que hoy con cualquier app.
- [Audífonos distintos añaden retardos distintos] → La sincronización no los mide. Cada uno oye solo los suyos, así que apenas se nota.
- [La copia provoca cortes en la voz] → Conexión aparte, límite de velocidad y un solo archivo a la vez.
- [Un formato se reproduce en un teléfono y no en el otro] → Cada teléfono comprueba el archivo antes de empezar; si falla en uno, se salta en ambos.
- [Android limita la reproducción con la pantalla apagada] → La reproducción vive en el servicio en primer plano que ya mantiene la voz.
- [Falta espacio en el teléfono que recibe] → Se comprueba antes de copiar y se avisa.

## Migration Plan

Instalar el APK 0.3.0 encima del actual en ambos teléfonos. Para volver atrás, instalar la 0.2.0.

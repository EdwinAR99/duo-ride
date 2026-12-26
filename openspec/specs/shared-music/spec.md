# shared-music Specification

## Purpose
Permite que piloto y copiloto escuchen a la vez canciones o audios guardados en cualquiera de los dos teléfonos, por el enlace local y sin dejar de hablar.

## Requirements

### Requirement: Elegir archivos de audio
Durante una sesión conectada, cada usuario SHALL poder elegir uno o varios archivos de audio de su teléfono y añadirlos a una lista común, visible en ambos. La app SHALL acceder solo a los archivos elegidos.

#### Scenario: Añadir varias canciones
- **WHEN** el usuario elige tres archivos de audio
- **THEN** los tres aparecen en la lista de ambos teléfonos, en el orden elegido

#### Scenario: Archivo no reproducible
- **WHEN** el archivo está dañado, protegido o en un formato que alguno de los teléfonos no admite
- **THEN** ambos ven que no se puede reproducir y la lista continúa con el siguiente

### Requirement: Límites de la lista
La lista SHALL admitir hasta 50 archivos de 200 MB como máximo cada uno. El sistema SHALL avisar cuando no pueda añadir uno por tamaño, cantidad o falta de espacio en el otro teléfono.

#### Scenario: Archivo demasiado grande
- **WHEN** el usuario elige un archivo de más de 200 MB
- **THEN** ese archivo no se añade y el usuario ve el motivo

### Requirement: Copia por el enlace local
El sistema SHALL copiar los archivos al otro teléfono solo por el enlace local y solo tras comprobar el secreto de la sesión. La copia SHALL NOT interrumpir la voz.

#### Scenario: Hablar durante la copia
- **WHEN** se está copiando una canción y los usuarios hablan
- **THEN** la conversación continúa sin cortes

#### Scenario: Dispositivo ajeno
- **WHEN** un dispositivo sin el secreto de sesión pide o envía un archivo
- **THEN** la conexión se rechaza

#### Scenario: Corte durante la copia
- **WHEN** el enlace se cae a mitad de una copia y luego vuelve
- **THEN** la copia se reintenta sin que el usuario haga nada

### Requirement: Reproducción sincronizada
Una canción SHALL empezar cuando ambos teléfonos la tengan completa, y los dos SHALL reproducirla con una diferencia de 150 ms o menos entre las señales que emiten, sin contar el retardo propio de los audífonos.

#### Scenario: Empezar una canción
- **WHEN** un usuario pulsa reproducir y ambos tienen el archivo
- **THEN** la canción empieza en los dos teléfonos a la vez

#### Scenario: Copia pendiente
- **WHEN** un usuario pulsa reproducir y el otro teléfono aún está recibiendo el archivo
- **THEN** ambos ven el progreso y la canción empieza al terminar la copia

### Requirement: Control desde ambos teléfonos
Cualquiera de los dos SHALL poder reproducir, pausar, pasar a la siguiente o a la anterior, quitar un elemento de la lista y detener la música. El cambio SHALL aplicarse en ambos.

#### Scenario: Pausar desde el otro teléfono
- **WHEN** el copiloto pausa una canción que añadió el piloto
- **THEN** la música se pausa en los dos teléfonos en el mismo punto

#### Scenario: Pausar desde la notificación
- **WHEN** hay música compartida sonando y el usuario pulsa "Pausar música" en la notificación
- **THEN** la música se pausa en ambos sin abrir la app

### Requirement: Volumen propio de la música compartida
Cada usuario SHALL poder ajustar el volumen de la música compartida en su teléfono, sin cambiar el del compañero ni el de la voz. El ajuste SHALL conservarse entre sesiones.

#### Scenario: Bajar la música
- **WHEN** el usuario baja el volumen de la música compartida
- **THEN** la oye más baja, la voz sigue igual y el compañero no nota ningún cambio

### Requirement: Convivencia con la voz y otras apps
La voz del compañero SHALL oírse mientras suena la música compartida. Al empezar la música compartida, el sistema SHALL pedir a las otras apps de música que se pausen.

#### Scenario: Hablar con música compartida
- **WHEN** suena la música compartida y el compañero habla
- **THEN** el usuario oye su voz sobre la música

#### Scenario: Otra app de música sonando
- **WHEN** el usuario oye música en otra app y empieza la música compartida
- **THEN** la otra app recibe la petición de pausarse

### Requirement: Llamadas y cortes de enlace
Una llamada telefónica real en cualquiera de los teléfonos SHALL pausar la música compartida en ambos. Un corte del enlace SHALL NOT detenerla: cada teléfono sigue con los archivos que tiene y ambos se sincronizan al reconectar.

#### Scenario: Llamada entrante
- **WHEN** uno de los dos recibe una llamada con música compartida sonando
- **THEN** la música se pausa en ambos y se reanuda al terminar la llamada

#### Scenario: Corte breve del enlace
- **WHEN** el enlace se cae y se recupera durante una canción
- **THEN** la música no se detiene y vuelve a estar sincronizada tras reconectar

### Requirement: Copias temporales
Las copias recibidas SHALL NOT aparecer en la galería ni en otras apps, y SHALL borrarse al terminar la sesión. Si la app se cerró de forma inesperada, SHALL borrarse al abrirla de nuevo.

#### Scenario: Fin de la sesión
- **WHEN** la sesión termina
- **THEN** la música se detiene y los archivos recibidos se borran; los originales no se tocan

### Requirement: Compatibilidad con versiones anteriores
Si el compañero usa una versión sin música compartida, el sistema SHALL indicarlo y mantener la voz con normalidad.

#### Scenario: Compañero sin actualizar
- **WHEN** el compañero tiene la versión 0.2.0
- **THEN** los controles de música indican que debe actualizar la app y la voz funciona

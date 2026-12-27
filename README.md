<div align="center">

<img src="docs/icono.svg" alt="" width="112">

# Dúo Ride

Habla y escucha música con tu copiloto usando dos teléfonos Android y sus audífonos.<br>
Sin servidores, sin cuentas y sin cobertura.

<img src="docs/inicio.png" alt="Pantalla de inicio con los botones Unirse y Crear intercom" width="240">
&nbsp;&nbsp;
<img src="docs/sesion.png" alt="Sesión conectada, con el estado de ambos, los controles de música y el botón Silenciar" width="240">

</div>

## Qué hace

- **Voz en los dos sentidos** entre teléfonos conectados directamente por Wi-Fi Direct. Se emparejan con un QR.
- **Música juntos**: transmite lo que suena en YouTube Music u otra app, o comparte canciones guardadas en el teléfono.
- **Pensado para la moto**: botón de silenciar grande, funcionamiento con la pantalla apagada, tonos de aviso y reconexión automática.
- **Estado de un vistazo**: conexión, micrófono y batería de los teléfonos y audífonos de ambos.
- **Ajustes propios en cada teléfono**: volumen del compañero y de la música, activación por voz y silencio con el botón de los audífonos.

- **Modo trabajo**: aparte del intercom, pasa la dirección de un pedido desde el teléfono de trabajo a Waze o Google Maps en el de la moto.

## Qué necesitas

- Dos teléfonos con Android 10 o superior y Wi-Fi Direct, con la misma versión de la app.
- Audífonos con micrófono para cada uno, Bluetooth o con cable.
- Internet solo para instalar o actualizar la app, y en el teléfono que transmite música de una app en línea.

## Empezar

1. [Instala la app](#instalar-y-actualizar) en los dos teléfonos. La primera vez, un recorrido explica cada función y pide los permisos. Se puede saltar.
2. En uno, pulsa **Crear intercom**. Aparece un QR.
3. En el otro, pulsa **Unirse** y escanéalo.
4. Cuando ponga **Conectado**, ya pueden hablar. Pueden bloquear los teléfonos.

No conectes un teléfono al punto de acceso del otro: la app crea su propia red. Deja el Wi-Fi encendido y el punto de acceso apagado en los dos.

El icono de información, arriba a la derecha, abre una guía de uso, también durante una sesión. Desde ella se puede repetir el recorrido.

**Silenciar** y **Terminar** también están en la notificación.

Si se pierde la conexión, la app reintenta sola durante 2 minutos y avisa con un tono. Mientras el anfitrión no termine la sesión, el invitado puede volver con **Reconectar con el último anfitrión**, sin escanear.

> [!TIP]
> Antes del primer viaje, excluye la app del [ahorro de batería](#la-app-se-cierra-sola). Es la causa más habitual de cortes con la pantalla apagada.

## Instalar y actualizar

Desde cada teléfono, descarga `duo-ride.apk` de la [última versión](https://github.com/EdwinAR99/duo-ride/releases/latest) y ábrelo. Android te pedirá permitir instalar apps desde el navegador.

Después, la app avisa en el inicio cuando hay una versión nueva. Tócalo para ver las novedades, descargarla e instalarla. La primera vez, Android pide permitir que Dúo Ride instale aplicaciones.

- Los dos teléfonos deben tener la misma versión. Si no, la app avisa al conectar.
- No busca ni instala nada durante un intercom o con el modo trabajo activo.
- Los ajustes y el vínculo del modo trabajo se conservan.

> [!IMPORTANT]
> Si tenías "Intercom Moto", el nombre anterior, desinstálala: para Android, Dúo Ride es otra app. Se pierden los ajustes y el vínculo del modo trabajo, solo esa vez.

## Música

Hay dos formas de compartirla, siempre con el intercom conectado:

| | Transmitir audio | Canciones del teléfono |
|---|---|---|
| **Para** | YouTube Music y otras apps | Archivos MP3, M4A... |
| **Internet** | Solo en el teléfono que transmite | No hace falta |
| **Si se corta el enlace** | Se detiene y vuelve sola | Sigue sonando |
| **Suena en los dos** | Con un pequeño retraso | A la vez |

Los botones de anterior, reproducir y siguiente funcionan desde cualquiera de los dos teléfonos. El volumen de la música es propio de cada uno. Con la app abierta y música sonando, las teclas de volumen cambian la voz y la música a la vez.

### Transmitir audio

Pulsa **Transmitir audio**, acepta el aviso de Android y pon música en tu app.

- Android pide permiso cada vez y habla de capturar la pantalla. La app solo usa el sonido, no la imagen.
- Se transmite todo el audio multimedia, también el de vídeos. No se transmiten llamadas ni notificaciones.
- Algunas apps o canciones no permiten la captura. Si no llega sonido, la app avisa.
- Transmite un solo teléfono a la vez.

### Canciones del teléfono

Pulsa **Canciones** y elige los archivos. La app los copia al otro teléfono y los reproduce en ambos.

- Hasta 50 archivos de 200 MB cada uno. Las copias se borran al terminar la sesión.
- En **Lista** se eligen o se quitan canciones.
- Una llamada pausa la música en los dos.

## Modo trabajo

Para repartidores con dos teléfonos: uno guardado, con la app de domicilios, y otro en el soporte con el mapa. Es un apartado distinto del intercom y no se usan a la vez.

**Al contrario que el intercom, necesita el punto de acceso encendido** en el teléfono de trabajo, con el de la moto conectado a él.

Una sola vez:

1. En el teléfono de trabajo, abre **Modo trabajo** y elige **Teléfono de trabajo**. Aparece un QR.
2. En el de la moto, elige **Teléfono de la moto** y escanéalo.

Cada día, pulsa **Activar modo trabajo** en el de la moto. En cada pedido:

1. En el teléfono de trabajo, haz una captura donde se vea la dirección, pulsa **Compartir** y elige **Enviar a la moto**. Cuando ponga **Enviado**, puedes bloquearlo.
2. En el de la moto, toca el aviso, comprueba la dirección y pulsa **Waze** o **Maps**.

- Elige la dirección siempre con la moto detenida.
- Reconoce direcciones colombianas, como "Cra 15 # 93-60". Con otras, elige una de las líneas leídas o escríbela.
- La captura no gasta datos móviles y se lee sin internet. Waze y Maps sí los usan.
- Se guardan las 10 últimas capturas hasta que apagas el modo.

## Ajustes

Se abren con el icono de arriba a la derecha y se recuerdan entre viajes.

| Ajuste | Por defecto | Qué hace |
|---|---|---|
| **Volumen del compañero** | 100 % | Cambia su voz del 10 % al 200 %, sin tocar la música. También está en la sesión. |
| **Activación por voz** | Apagada | Transmite solo cuando hablas. Si el viento la activa, baja la sensibilidad; si corta tu voz, súbela. |
| **Silenciar con los audífonos** | Apagado | El botón de reproducir o de llamada silencia tu micrófono, con un tono. Depende del modelo, y ese botón puede dejar de controlar la música. |
| **Buscar al abrir la app** | Encendido | Comprueba como máximo una vez al día si hay una versión nueva. También se puede buscar a mano. |

## Problemas frecuentes

### La app se cierra sola

Si la app muestra un aviso de batería, pulsa **Excluir del ahorro de batería**. Algunos fabricantes, además, cierran apps en segundo plano por su cuenta:

- **Samsung**: Ajustes > Batería > Límites de uso en segundo plano > quitar Dúo Ride de "Aplicaciones en suspensión" y "en suspensión profunda". En Ajustes > Aplicaciones > Dúo Ride > Batería, elegir **Sin restricciones**.
- **Xiaomi / Redmi / POCO (MIUI / HyperOS)**: Ajustes > Aplicaciones > Administrar aplicaciones > Dúo Ride > activar **Inicio automático**, y en Ahorro de batería elegir **Sin restricciones**. En la vista de apps recientes, mantener pulsada la app y tocar el **candado**.
- Otros fabricantes: ver <https://dontkillmyapp.com>.

### No se crea la red o no aparece el QR

- Apaga el **punto de acceso** móvil: muchos teléfonos no pueden mantenerlo junto con Wi-Fi Direct.
- Enciende el **Wi-Fi**, aunque no esté conectado a ninguna red.
- La app reintenta durante unos 30 segundos. Si se detiene, pulsa **Reintentar**.

### No encuentra el otro teléfono

- En Android 10 a 12, activa la **ubicación**. La app no la usa, pero el sistema la exige para Wi-Fi Direct.
- Si el anfitrión empezó una sesión nueva, escanea su nuevo QR.

### La música suena como una llamada

Muchos audífonos Bluetooth bajan la calidad mientras el micrófono está activo. Es un límite del perfil Bluetooth HFP, no de la app. Con teléfono y audífonos compatibles con **LE Audio**, la app lo usa automáticamente.

### La batería de los audífonos no aparece

Android no ofrece a las apps una forma oficial de leerla. Si no se puede, aparece "no disponible".

## Privacidad

La voz y la música van directamente de un teléfono al otro. La app no tiene servidores, cuentas ni estadísticas propias. Solo se conecta un teléfono que haya escaneado el QR de la sesión.

Para buscar versiones nuevas, la app consulta GitHub, que ve la dirección IP del teléfono como cualquier página web. No envía datos tuyos y la búsqueda automática se puede apagar en Ajustes.

En el modo trabajo, las capturas van cifradas al otro teléfono, no se guardan en su galería y se borran al apagar el modo. La original sigue en la galería del teléfono de trabajo: bórrala si tiene datos de clientes. La dirección que eliges sí se entrega a Waze o Google Maps.

El lector de texto es ML Kit, de Google. Lee la captura en el teléfono y no la envía, pero [manda a Google métricas de uso y datos del dispositivo](https://developers.google.com/ml-kit/android-data-disclosure), como el modelo y la versión de Android.

## Límites conocidos

- El modo trabajo envía una foto, no la pantalla en vivo: cada dirección nueva necesita otra captura.
- Está pensada para una misma moto: el alcance de Wi-Fi Direct no sirve entre dos motos.
- Las canciones del teléfono, el botón de los audífonos y la activación por voz están programados, pero aún no se han probado entre dos teléfonos.

## Para desarrollar

App nativa en Kotlin, con vistas XML y Material 3. La voz usa WebRTC. Las letras Overpass y Barlow se incluyen bajo la licencia SIL Open Font License ([textos](app/src/main/assets/licenses)).

### Compilar e instalar

Hacen falta JDK 17 o superior y el Android SDK (platform 36). El wrapper descarga Gradle.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Se instala como **Dúo Ride (dev)**, aparte de la app publicada y con sus propios datos. No busca actualizaciones.

Sin cable: copia `app-debug.apk` al teléfono y ábrelo. Android te pedirá permitir instalar apps desde esa fuente.

Pruebas y análisis, sin teléfono:

```sh
./gradlew testDebugUnitTest lintDebug
```

### Estructura

El código está en [app/src/main/java/com/interconn/moto/](app/src/main/java/com/interconn/moto/):

| Carpeta | Contenido |
|---|---|
| `service/` | Servicio en primer plano, dueño de la sesión, y ajustes |
| `session/` | Máquina de estados: conectar, recuperar y terminar |
| `link/`, `pairing/`, `signaling/` | Wi-Fi Direct, QR y mensajes entre teléfonos |
| `rtc/`, `audio/` | Voz con WebRTC, ruta de audio, activación por voz y botón de audífonos |
| `music/`, `stream/` | Canciones compartidas y transmisión en directo |
| `work/` | Modo trabajo: vínculo, envío cifrado de capturas, lectura de direcciones y navegación |
| `update/` | Buscar, descargar e instalar versiones nuevas |
| `battery/`, `ui/` | Baterías y pantallas |

Los requisitos están en [openspec/specs/](openspec/specs/) y las decisiones de diseño de cada cambio, en [openspec/changes/archive/](openspec/changes/archive/).

### Clave de firma

Android solo actualiza una app si la versión nueva lleva la misma firma. Genera la clave **una sola vez** y guarda una copia fuera del PC: si la pierdes, nadie podrá actualizar sin desinstalar.

1. Crea la clave. Te pedirá una contraseña (usa solo letras y números) y tus datos, que puedes dejar en blanco; al final, confirma. En PowerShell:

   ```powershell
   New-Item -ItemType Directory -Force "$HOME\claves"
   & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -v -keystore "$HOME\claves\duo-ride.jks" -alias duoride -keyalg RSA -keysize 2048 -validity 10000
   ```

2. Crea `keystore.properties` en la raíz del proyecto (está en `.gitignore`). Las dos contraseñas son la misma:

   ```properties
   storeFile=C:/Users/<tu-usuario>/claves/duo-ride.jks
   storePassword=...
   keyAlias=duoride
   keyPassword=...
   ```

3. Compila y mira la huella SHA-256 del certificado. Cópiala en `CERT_SHA256`, en [release.yml](.github/workflows/release.yml). Es pública.

   ```sh
   ./gradlew assembleRelease
   apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
   ```

   `apksigner` está en la carpeta `build-tools` del Android SDK. Sin `keystore.properties`, el APK sale sin firmar y no se puede instalar.

4. En GitHub, crea el entorno `release` (Settings > Environments), limítalo a etiquetas `v*` y guarda ahí la clave. `gh` pide cada valor sin mostrarlo:

   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\claves\duo-ride.jks")) | gh secret set KEYSTORE_BASE64 --env release
   gh secret set STORE_PASSWORD --env release
   gh secret set KEY_ALIAS --env release
   gh secret set KEY_PASSWORD --env release
   ```

### Publicar una versión

1. Sube `versionCode` y `versionName` en [app/build.gradle.kts](app/build.gradle.kts).
2. Escribe las novedades en `novedades/<versión>.txt`, por ejemplo `novedades/0.8.0.txt`. Se ven en GitHub y en la app.
3. Haz commit y sube la etiqueta:

   ```sh
   git tag v0.8.0
   git push origin main v0.8.0
   ```

GitHub ejecuta las pruebas, firma el APK y lo publica junto a `version.json`, el archivo que consulta la app. Si algo no cuadra, no publica nada. Para comprobar la versión antes de subirla: `python scripts/release.py check v0.8.0`.

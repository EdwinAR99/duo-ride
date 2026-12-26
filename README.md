# Intercom Moto

Intercom de voz entre piloto y copiloto de una misma moto, con dos teléfonos Android y sus audífonos Bluetooth. Los teléfonos se conectan directamente por Wi-Fi Direct. No usa servidores, datos móviles ni cuentas, y funciona sin cobertura.

Requisitos: [openspec/specs/](openspec/specs/). Diseño de la v1: [design.md](openspec/changes/archive/2026-12-26-intercom-moto-local/design.md).

## Requisitos

- Dos teléfonos con Android 10 o superior, con Wi-Fi Direct.
- Para compilar: JDK 17 o superior y el Android SDK (platform 36). Gradle lo descarga el wrapper.

## Compilar e instalar (debug)

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Sin cable: copia `app-debug.apk` al teléfono y ábrelo. Android te pedirá permitir instalar apps desde esa fuente.

Tests unitarios (no necesitan teléfono):

```sh
./gradlew testDebugUnitTest
```

## Uso

1. En el teléfono **anfitrión**, pulsa **Crear intercom**. Aparece un QR.
2. En el otro teléfono, pulsa **Unirse (escanear QR)** y escanéalo.
3. Cuando ponga **Conectado**, ya pueden hablar: el micrófono está abierto. Pueden bloquear el teléfono.
4. **Silenciar** y **Terminar** también están en la notificación.

Si se pierde la conexión, la app reintenta sola durante 2 minutos y avisa con un tono en los audífonos. La siguiente vez, el invitado puede usar **Reconectar con el último anfitrión** sin escanear, mientras el anfitrión no haya terminado la sesión.

En Android 10-12, Wi-Fi Direct necesita la **ubicación activada** (la app no la usa, pero el sistema lo exige).

## Ajustes

Se abren con el icono de arriba a la derecha, con o sin sesión, y se recuerdan entre viajes. Cada teléfono tiene los suyos.

- **Volumen del compañero**: del 10 % al 200 %, sin cambiar el de la música. También está en la pantalla de la sesión.
- **Activación por voz** (apagada por defecto): transmite solo cuando hablas. Si el viento la activa sola, baja la sensibilidad; si corta tu voz, súbela.
- **Silenciar con los audífonos** (apagado por defecto): el botón de reproducir o de llamada silencia y activa tu micrófono, con un tono de confirmación. Depende del modelo de audífonos, y durante el intercom ese botón puede dejar de controlar la música.

La pantalla muestra la batería de los teléfonos y audífonos de ambos, y suena un aviso cuando una de las tuyas baja al 15 %. Android no ofrece a las apps una forma oficial de leer la batería de los audífonos: si no se puede, aparece "no disponible".

## Música compartida

Con el intercom conectado, pulsa **+** en la tarjeta de música y elige canciones o audios de tu teléfono. La app los copia al otro por el enlace local, sin gastar datos, y suenan a la vez en los dos.

- Cualquiera puede reproducir, pausar, cambiar o quitar canciones. Reproducir y pausar también están en la notificación.
- El volumen de la música es propio de cada teléfono: se cambia en el botón de lista.
- Una llamada pausa la música en ambos. Si se corta el enlace, sigue sonando.
- Hasta 50 archivos de 200 MB cada uno. Las copias se borran al terminar la sesión.
- Solo sirve para archivos de audio normales (MP3, M4A...). Para YouTube Music, ver la sección siguiente.
- Con audífonos Bluetooth clásicos suena en calidad de llamada (ver Limitaciones).
- Los dos teléfonos necesitan la versión 0.3.0 o posterior.

## Transmitir el audio (YouTube Music y otras apps)

Con el intercom conectado, pulsa **Transmitir audio**, acepta el aviso de Android y pon música en tu app. Tu compañero la oye en directo, con un pequeño retraso. Solo necesita internet el teléfono que transmite.

- Android pide permiso cada vez y muestra un aviso de captura de pantalla. La app solo usa el audio, no la imagen.
- Se transmite todo el audio multimedia del teléfono, también el de vídeos. No se transmiten llamadas ni notificaciones.
- Algunas apps o canciones no permiten la captura. Si no llega sonido, la app avisa.
- Transmite un solo teléfono a la vez. Los botones de anterior, reproducir y siguiente controlan su app de música desde cualquiera de los dos (con la 0.5.0 en ambos).
- El volumen de la música está en la pantalla principal. Con la app abierta, las teclas de volumen cambian la voz y la música a la vez.
- Los dos teléfonos necesitan la versión 0.4.0 o posterior.

## Ahorro de batería

Si la app sale con un aviso naranja, pulsa **Excluir del ahorro de batería**. Algunos fabricantes, además, cierran apps en segundo plano por su cuenta:

- **Samsung**: Ajustes > Batería > Límites de uso en segundo plano > quitar Intercom Moto de "Aplicaciones en suspensión" y "en suspensión profunda". En Ajustes > Aplicaciones > Intercom Moto > Batería, elegir **Sin restricciones**.
- **Xiaomi / Redmi / POCO (MIUI / HyperOS)**: Ajustes > Aplicaciones > Administrar aplicaciones > Intercom Moto > activar **Inicio automático**, y en Ahorro de batería elegir **Sin restricciones**. En la vista de apps recientes, mantener pulsada la app y tocar el **candado**.
- Otros fabricantes: ver <https://dontkillmyapp.com>.

## APK de release (firmado)

1. Genera una clave **una sola vez** y guárdala fuera del repositorio. Si la pierdes, no podrás actualizar la app instalada sin desinstalarla.

   ```sh
   keytool -genkeypair -v -keystore ~/claves/intercom-moto.jks -alias intercom -keyalg RSA -keysize 2048 -validity 10000
   ```

2. Crea `keystore.properties` en la raíz del proyecto (está en `.gitignore`):

   ```properties
   storeFile=C:/Users/<tu-usuario>/claves/intercom-moto.jks
   storePassword=...
   keyAlias=intercom
   keyPassword=...
   ```

3. Compila e instala en ambos teléfonos:

   ```sh
   ./gradlew assembleRelease
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

Sin `keystore.properties`, `assembleRelease` genera un APK sin firmar que no se puede instalar.

## Limitaciones conocidas

- Con audífonos Bluetooth clásicos, mientras el intercom está activo la música suena en calidad de llamada (mono). Es una limitación del perfil Bluetooth HFP, no de la app. Con audífonos y teléfono compatibles con **LE Audio**, la app lo usa automáticamente.
- El alcance de Wi-Fi Direct sobra para la misma moto, pero no sirve entre dos motos.

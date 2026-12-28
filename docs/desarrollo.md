# Desarrollo

[← Volver al README](../README.es.md)

- [Compilar e instalar](#compilar-e-instalar)
- [Estructura](#estructura)
- [Textos e idiomas](#textos-e-idiomas)
- [Clave de firma](#clave-de-firma)
- [Publicar una versión](#publicar-una-versión)

App nativa en Kotlin, con vistas XML y Material 3. La voz usa WebRTC. El código tiene [licencia MIT](../LICENSE) y las dependencias conservan sus propios términos. Las letras Overpass y Barlow se incluyen bajo la licencia SIL Open Font License ([textos](../app/src/main/assets/licenses)).

## Compilar e instalar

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

## Estructura

El código está en [app/src/main/java/com/interconn/moto/](../app/src/main/java/com/interconn/moto/):

| Carpeta | Contenido |
|---|---|
| `service/` | Servicio en primer plano, dueño de la sesión, y ajustes |
| `session/` | Máquina de estados: conectar, recuperar y terminar |
| `link/`, `pairing/`, `signaling/` | Wi-Fi Direct, QR y mensajes entre teléfonos |
| `rtc/`, `audio/` | Voz con WebRTC, ruta de audio, activación por voz y botón de audífonos |
| `music/`, `stream/` | Canciones compartidas y transmisión en directo |
| `work/` | Modo domicilios: vínculo, envío cifrado de capturas, lectura de direcciones y navegación |
| `update/` | Buscar, descargar e instalar versiones nuevas |
| `diag/` | Registro local de diagnóstico de las sesiones |
| `battery/`, `ui/` | Baterías y pantallas |

Los requisitos están en [openspec/specs/](../openspec/specs/) y las decisiones de diseño de cada cambio, en [openspec/changes/archive/](../openspec/changes/archive/).

## Textos e idiomas

La app está en español y en inglés. El inglés es el idioma por defecto de Android: lo ven los teléfonos en cualquier otro idioma.

Para añadir un texto:

1. Escríbelo en inglés en `app/src/main/res/values/` y en español, con el mismo nombre, en `values-es/`. Usa el archivo del mismo tema, por ejemplo `strings_work.xml`.
2. En una pantalla, úsalo con `@string/...` o `getString`. En una clase que no conoce Android, devuelve `uiText(R.string....)`, y quien lo muestra llama a `resolve`. En un servicio, resuélvelo con `inAppLanguage()`.
3. Ejecuta las pruebas y lint. Fallan si falta una traducción, si los argumentos no coinciden o si queda un texto escrito en el código.

Los avisos que un teléfono envía al otro llevan un código, y cada uno lo muestra en su idioma. El texto en español de `MusicError` forma parte del protocolo, porque es lo único que leen las versiones anteriores a la 0.9.0: no lo cambies.

## Clave de firma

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

3. Compila y mira la huella SHA-256 del certificado. Cópiala en `CERT_SHA256`, en [release.yml](../.github/workflows/release.yml). Es pública.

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

## Publicar una versión

1. Sube `versionCode` y `versionName` en [app/build.gradle.kts](../app/build.gradle.kts).
2. Escribe las novedades en español, en `novedades/<versión>.txt`, y en inglés, en `novedades/<versión>.en.txt`. La app las muestra en su idioma. En GitHub se ven las españolas.
3. Haz commit y sube la etiqueta:

   ```sh
   git tag v0.8.0
   git push origin main v0.8.0
   ```

GitHub ejecuta las pruebas, firma el APK y lo publica junto a `version.json`, el archivo que consulta la app. Si algo no cuadra, no publica nada. Para comprobar la versión antes de subirla: `python scripts/release.py check v0.8.0`.

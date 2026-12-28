<div align="center">

<img src="docs/icono.svg" alt="Icono de Dúo Ride: dos cascos" width="120">

# Dúo Ride

**Habla y escucha música con tu copiloto usando dos teléfonos Android y sus audífonos.**<br>
Sin servidores propios, sin cuentas y sin cobertura.

**Español** · [English](README.en.md)

[![Última versión](https://badgen.net/github/tag/EdwinAR99/duo-ride?label=versi%C3%B3n&color=C73E08)](https://github.com/EdwinAR99/duo-ride/releases/latest)
[![Pruebas](https://github.com/EdwinAR99/duo-ride/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/EdwinAR99/duo-ride/actions/workflows/ci.yml)
![Android 10 o superior](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)

[**Descargar APK**](https://github.com/EdwinAR99/duo-ride/releases/latest/download/duo-ride.apk) ·
[Guía de uso](docs/guia.md) ·
[Desarrollo](docs/desarrollo.md) ·
[Informar de un problema](https://github.com/EdwinAR99/duo-ride/issues)

</div>

## Capturas

<table>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/inicio.png" alt="Pantalla de inicio, con los botones Crear intercom, Unirse y Modo trabajo" width="240"><br><b>Inicio</b><br>Crea un intercom o únete a uno</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/qr.png" alt="Pantalla del anfitrión, que espera al compañero con el QR de la sesión" width="240"><br><b>Conectar</b><br>El otro teléfono escanea el QR</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/sesion.png" alt="Sesión conectada, con el micrófono, los audífonos y la batería de cada uno, y el botón Silenciar" width="240"><br><b>Hablar</b><br>El estado de los dos, de un vistazo</td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/musica.png" alt="Sesión transmitiendo audio, con los botones de anterior, pausa y siguiente" width="240"><br><b>Música</b><br>Los dos oyen lo que suena en un teléfono</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/modo-trabajo.png" alt="Modo trabajo, con la elección entre teléfono de trabajo y teléfono de la moto" width="240"><br><b>Modo trabajo</b><br>Elige qué hace cada teléfono</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/ajustes.png" alt="Ajustes, con el volumen del compañero, la activación por voz y las actualizaciones" width="240"><br><b>Ajustes</b><br>Volumen, micrófono y actualizaciones</td>
  </tr>
</table>

## Características

| Función | Qué hace |
|---|---|
| 🎙️ **Voz en los dos sentidos** | Los teléfonos se conectan directamente por Wi-Fi Direct y se emparejan con un QR. |
| 🎵 **Música juntos** | Transmite lo que suena en YouTube Music u otra app, o comparte canciones del teléfono. |
| 🏍️ **Pensado para la moto** | Botón de silenciar grande, uso con la pantalla apagada, tonos de aviso y reconexión automática. |
| 🔋 **Estado de un vistazo** | Conexión, micrófono y batería de los teléfonos y audífonos de ambos. |
| 📍 **Modo trabajo** | Pasa la dirección de un pedido del teléfono de trabajo a Waze o Google Maps en el de la moto. |
| 🔄 **Actualizaciones desde la app** | Avisa de las versiones nuevas y las instala cuando tú lo decides. |
| 🌐 **Español e inglés** | Usa el idioma del teléfono o el que elijas. Desde la 0.9.0. |

## Requisitos

- Dos teléfonos con **Android 10 o superior** y Wi-Fi Direct, con la misma versión de la app.
- Audífonos con micrófono para cada uno, Bluetooth o con cable.
- Internet solo para instalar o actualizar la app, para Waze y Maps, y en el teléfono que transmite música de una app en línea.

## Instalación

1. En cada teléfono, descarga [**duo-ride.apk**](https://github.com/EdwinAR99/duo-ride/releases/latest/download/duo-ride.apk).
2. Ábrelo y permite instalar apps desde el navegador cuando Android lo pida.
3. Sigue el recorrido inicial, que explica cada permiso antes de pedirlo.

Las siguientes versiones se instalan [desde la propia app](docs/guia.md#instalar-y-actualizar).

> [!IMPORTANT]
> Si tenías "Intercom Moto", el nombre anterior, desinstálala: para Android, Dúo Ride es otra app.

## Primeros pasos

**Intercom**

1. Enciende el Wi-Fi y apaga el punto de acceso en los dos teléfonos.
2. En uno, pulsa **Crear intercom**. Aparece un QR.
3. En el otro, pulsa **Unirse** y escanéalo.
4. Cuando ponga **Conectado**, ya pueden hablar y bloquear los teléfonos.

**Modo trabajo**, para repartidores con dos teléfonos. Este sí necesita el punto de acceso encendido en el teléfono de trabajo: [cómo configurarlo](docs/guia.md#modo-trabajo).

> [!TIP]
> Antes del primer viaje, excluye la app del [ahorro de batería](docs/guia.md#la-app-se-cierra-sola). Es la causa más habitual de cortes con la pantalla apagada.

## Cómo funciona

```mermaid
flowchart LR
    subgraph Intercom
        A["Piloto"] <-->|"Voz y música<br>Wi-Fi Direct"| B["Copiloto"]
    end
    subgraph Trabajo["Modo trabajo"]
        C["Teléfono de trabajo"] -->|"Captura cifrada<br>punto de acceso"| D["Teléfono de la moto"]
        D --> E["Waze o Google Maps"]
    end
```

Nada pasa por un servidor intermedio. La dirección se lee en el propio teléfono, sin internet.

## Documentación

| Documento | Contenido |
|---|---|
| [Guía de uso](docs/guia.md) | Música, modo trabajo, ajustes, actualizaciones y problemas frecuentes |
| [Desarrollo](docs/desarrollo.md) | Compilar, estructura del código, firma y publicación de versiones |
| [Especificaciones](openspec/specs/) | Qué debe cumplir cada función |
| [Versiones](https://github.com/EdwinAR99/duo-ride/releases) | Novedades y descargas |

## Privacidad

La voz y la música van directamente de un teléfono al otro. La app no tiene servidores, cuentas ni estadísticas propias. Solo se conecta un teléfono que haya escaneado el QR de la sesión.

Para buscar versiones nuevas, la app consulta GitHub, que ve la dirección IP del teléfono como cualquier página web. No envía datos tuyos y la búsqueda automática se puede apagar en Ajustes.

Para investigar fallos, la app anota en el teléfono los cortes, la calidad de la red y el nivel del micrófono de cada sesión, sin audio ni datos personales. Solo sale del teléfono si lo compartes, y se puede borrar en Ajustes.

En el modo trabajo, las capturas van cifradas al otro teléfono, no se guardan en su galería y se borran al apagar el modo. La original sigue en la galería del teléfono de trabajo: bórrala si tiene datos de clientes. La dirección que eliges sí se entrega a Waze o Google Maps.

El lector de texto es ML Kit, de Google. Lee la captura en el teléfono y no la envía, pero [manda a Google métricas de uso y datos del dispositivo](https://developers.google.com/ml-kit/android-data-disclosure), como el modelo y la versión de Android.

## Límites conocidos

- El modo trabajo envía una foto, no la pantalla en vivo: cada dirección nueva necesita otra captura.
- El modo trabajo aún no se ha probado durante una jornada completa: no se conoce su consumo de batería.
- Está pensada para una misma moto: el alcance de Wi-Fi Direct no sirve entre dos motos.
- La voz puede tener algún corte ocasional. Se está investigando la causa.
- La activación por voz se corrigió en la 0.8.1 y funciona en casa, pero aún no se ha probado con viento y motor. En la 0.8.0 no vuelve a abrir el micrófono tras el primer silencio.
- Las canciones del teléfono y el botón de los audífonos están programados, pero aún no se han probado entre dos teléfonos.

## Desarrollo

App nativa en Kotlin, con vistas XML, Material 3 y WebRTC. Con JDK 17 o superior y el Android SDK (platform 36):

```sh
git clone https://github.com/EdwinAR99/duo-ride.git
cd duo-ride
./gradlew assembleDebug
```

Más detalles en [Desarrollo](docs/desarrollo.md). Los errores y las ideas se reciben en [Issues](https://github.com/EdwinAR99/duo-ride/issues).

## Licencia

El código se publica bajo la [licencia MIT](LICENSE): puedes usarlo, modificarlo y distribuirlo si conservas el aviso de autoría.

La licencia no cubre el material de terceros. Las letras Overpass y Barlow se incluyen bajo la [SIL Open Font License](app/src/main/assets/licenses), y las dependencias, como WebRTC y ML Kit, tienen sus propios términos.

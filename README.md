<div align="center">

<img src="docs/icono.svg" alt="Dúo Ride icon: two helmets" width="120">

# Dúo Ride

**Talk and listen to music with your passenger using two Android phones and your headsets.**<br>
No servers of its own, no accounts and no mobile coverage needed.

**English** · [Español](README.es.md)

[![Latest version](https://badgen.net/github/tag/EdwinAR99/duo-ride?label=version&color=C73E08)](https://github.com/EdwinAR99/duo-ride/releases/latest)
[![Tests](https://github.com/EdwinAR99/duo-ride/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/EdwinAR99/duo-ride/actions/workflows/ci.yml)
![Android 10 or later](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)

[**Download APK**](https://github.com/EdwinAR99/duo-ride/releases/latest/download/duo-ride.apk) ·
[User guide (Spanish)](docs/guia.md) ·
[Development (Spanish)](docs/desarrollo.md) ·
[Report a problem](https://github.com/EdwinAR99/duo-ride/issues)

</div>

## Screenshots

<table>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/en/inicio.png" alt="Home screen, with the Create intercom, Join and Delivery mode buttons" width="240"><br><b>Home</b><br>Create an intercom or join one</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/en/qr.png" alt="Host screen showing the session QR code while it waits for the other phone" width="240"><br><b>Connect</b><br>The other phone scans the QR code</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/sesion.png" alt="Connected session, with each person's microphone, headset and battery, and the mute button. Shown in Spanish" width="240"><br><b>Talk</b><br>Mute with a single tap</td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/musica.png" alt="Session streaming audio, with previous, pause and next buttons. Shown in Spanish" width="240"><br><b>Music</b><br>You both hear what one phone plays</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/en/modo-domicilios.png" alt="Delivery mode, choosing between the orders phone and the bike phone" width="240"><br><b>Delivery mode</b><br>Choose what each phone does</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/en/ajustes.png" alt="Settings, with the partner volume and the sections, each showing its current value" width="240"><br><b>Settings</b><br>Volume, microphone and headset</td>
  </tr>
</table>

## Features

| Feature | What it does |
|---|---|
| 🎙️ **Two-way voice** | The phones connect directly over Wi-Fi Direct and pair with a QR code. |
| 🎵 **Music together** | Stream what's playing in YouTube Music or another app, or share songs from your phone. |
| 🏍️ **Made for the bike** | Big mute button, works with the screen off, alert tones and automatic reconnection. |
| 📍 **Delivery mode** | For couriers with two phones: sends the address of an order from the orders phone to Waze or Google Maps on the bike phone. |

## Requirements

- Two phones with **Android 10 or later** and Wi-Fi Direct, both with the same version of the app.
- A headset with a microphone for each person, Bluetooth or wired.
- Internet only to install or update the app, for Waze and Maps, and on the phone that streams music from an online app.

## Installation

1. On each phone, download [**duo-ride.apk**](https://github.com/EdwinAR99/duo-ride/releases/latest/download/duo-ride.apk).
2. Open it and allow installing apps from your browser when Android asks.
3. Follow the tour, which explains each permission before asking for it.

Later versions install [from the app itself](docs/guia.md#instalar-y-actualizar).

> [!IMPORTANT]
> If you had "Intercom Moto", the app's previous name, uninstall it: Android treats Dúo Ride as a different app.

## Getting started

**Intercom**

1. Turn on Wi-Fi and turn off the hotspot on both phones.
2. On one, tap **Create intercom**. A QR code appears.
3. On the other, tap **Join** and scan it.
4. When it says **Connected**, you can talk and lock the phones.

**Delivery mode**, for couriers with two phones. This one does need the hotspot on, on the orders phone. **How it works**, inside the app, explains how to set it up. The [full guide](docs/guia.md#modo-domicilios) is in Spanish.

> [!TIP]
> Before your first ride, exclude the app from [battery saving](docs/guia.md#la-app-se-cierra-sola). It's the most common cause of dropouts with the screen off.

## How it works

```mermaid
flowchart LR
    subgraph Intercom
        A["Rider"] <-->|"Voice and music<br>Wi-Fi Direct"| B["Passenger"]
    end
    subgraph Delivery["Delivery mode"]
        C["Orders phone"] -->|"Encrypted screenshot<br>hotspot"| D["Bike phone"]
        D --> E["Waze or Google Maps"]
    end
```

Nothing goes through a server in between. The address is read on the phone itself, without internet.

## Documentation

The documents are in Spanish. **How it works**, inside the app, is also in English.

| Document | Contents |
|---|---|
| [User guide](docs/guia.md) | Music, delivery mode, settings, updates and common problems |
| [Development](docs/desarrollo.md) | Building, code structure, signing and publishing versions |
| [Specifications](openspec/specs/) | What each feature must do |
| [Releases](https://github.com/EdwinAR99/duo-ride/releases) | What's new and downloads |

## Privacy

Voice and music go straight from one phone to the other. The app has no servers, accounts or statistics of its own. Only a phone that has scanned the session's QR code can connect.

To look for new versions, the app asks GitHub, which sees the phone's IP address as any web page would. It doesn't send any of your data, and you can turn off automatic checks in Settings.

To investigate problems, the app records each session's dropouts, network quality and microphone level on the phone, without audio or personal data. This only leaves the phone if you share it, and you can delete it in Settings.

In delivery mode, screenshots travel encrypted to the other phone, aren't saved to its gallery and are deleted when you turn the mode off. The original stays in the orders phone's gallery: delete it if it contains customer details. The address you choose is passed to Waze or Google Maps.

The text reader is Google's ML Kit. It reads the screenshot on the phone and doesn't send it, but [it does send Google usage metrics and device data](https://developers.google.com/ml-kit/android-data-disclosure), such as the model and Android version.

## Known limits

- Delivery mode sends a picture, not the live screen: each new address needs another screenshot.
- Delivery mode hasn't been tested over a full working day yet, so its battery use is unknown.
- It recognizes Colombian addresses. With others, you choose a line from the screenshot or type the address.
- It's meant for two people on the same bike: Wi-Fi Direct doesn't reach far enough between two bikes.
- Voice may drop out occasionally. The cause is being investigated.
- Voice activation was fixed in 0.8.1 and works at home, but hasn't been tested with wind and engine noise yet. In 0.8.0 it doesn't reopen the microphone after the first silence.
- Songs from the phone and the headset button are in the app, but haven't been tested between two phones yet.

## Development

Native Kotlin app with XML views, Material 3 and WebRTC. With JDK 17 or later and the Android SDK (platform 36):

```sh
git clone https://github.com/EdwinAR99/duo-ride.git
cd duo-ride
./gradlew assembleDebug
```

More details in [Development](docs/desarrollo.md). Bugs and ideas are welcome in [Issues](https://github.com/EdwinAR99/duo-ride/issues), in English or Spanish.

## License

The code is released under the [MIT license](LICENSE): you can use, modify and distribute it if you keep the copyright notice.

The license doesn't cover third-party material. The Overpass and Barlow fonts are included under the [SIL Open Font License](app/src/main/assets/licenses), and dependencies such as WebRTC and ML Kit have their own terms.

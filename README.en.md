<div align="center">

<img src="docs/icono.svg" alt="Dúo Ride icon: two helmets" width="120">

# Dúo Ride

**Talk and listen to music with your passenger using two Android phones and your headsets.**<br>
No servers of its own, no accounts and no mobile coverage needed.

[Español](README.md) · **English**

[![Latest version](https://badgen.net/github/tag/EdwinAR99/duo-ride?label=version&color=C73E08)](https://github.com/EdwinAR99/duo-ride/releases/latest)
[![Tests](https://github.com/EdwinAR99/duo-ride/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/EdwinAR99/duo-ride/actions/workflows/ci.yml)
![Android 10 or later](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)

[**Download APK**](https://github.com/EdwinAR99/duo-ride/releases/latest/download/duo-ride.apk) ·
[Report a problem](https://github.com/EdwinAR99/duo-ride/issues)

</div>

The app is available in English from version 0.9.0. It follows your phone's language, and you can change it in Settings. The rest of the documentation is in Spanish.

## Screenshots

These show the app in Spanish.

<table>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/inicio.png" alt="Home screen, with buttons to create an intercom, join one and open work mode" width="240"><br><b>Home</b><br>Create an intercom or join one</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/qr.png" alt="Host screen showing the session QR code while it waits for the other phone" width="240"><br><b>Connect</b><br>The other phone scans the QR code</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/sesion.png" alt="Connected session, with each person's microphone, headset and battery, and the mute button" width="240"><br><b>Talk</b><br>Both phones' status at a glance</td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/musica.png" alt="Session streaming audio, with previous, pause and next buttons" width="240"><br><b>Music</b><br>You both hear what one phone plays</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/modo-trabajo.png" alt="Work mode, choosing between the work phone and the bike phone" width="240"><br><b>Work mode</b><br>Choose what each phone does</td>
    <td align="center" valign="top" width="33%"><img src="docs/capturas/ajustes.png" alt="Settings, with partner volume, voice activation and updates" width="240"><br><b>Settings</b><br>Volume, microphone and updates</td>
  </tr>
</table>

## Features

- **Two-way voice.** The phones connect directly over Wi-Fi Direct and pair with a QR code.
- **Music together.** Stream what's playing in YouTube Music or another app, or share songs from your phone.
- **Made for the bike.** Big mute button, works with the screen off, alert tones and automatic reconnection.
- **Work mode, for couriers with two phones.** Sends the address of an order from the work phone to Waze or Google Maps on the bike phone.
- **Updates from the app.** It tells you about new versions and installs them when you decide.

## Installation

You need two phones with **Android 10 or later** and Wi-Fi Direct, both with the same version of the app, and a headset with a microphone for each person.

1. On each phone, download [**duo-ride.apk**](https://github.com/EdwinAR99/duo-ride/releases/latest/download/duo-ride.apk).
2. Open it and allow installing apps from your browser when Android asks.
3. Follow the tour, which explains each permission before asking for it.

To start talking, turn on Wi-Fi and turn off the hotspot on both phones. Tap **Create intercom** on one and **Join** on the other, then scan the QR code. **How it works**, inside the app, covers music, work mode and common problems.

## Privacy

Voice and music go straight from one phone to the other. The app has no servers, accounts or statistics of its own, and only a phone that has scanned the session's QR code can connect.

- **Updates:** the app asks GitHub for new versions, and GitHub sees the phone's IP address as any web page would. You can turn off automatic checks in Settings.
- **Diagnostics:** the app records dropouts, network quality and microphone level on the phone, without audio or personal data. They only leave the phone if you share them.
- **Work mode:** screenshots travel encrypted to the other phone and are deleted when you turn the mode off. The originals stay in the work phone's gallery. The address you choose is passed to Waze or Google Maps.
- **Text reader:** Google's ML Kit reads the screenshot on the phone and doesn't send it, but [it does send Google usage metrics and device data](https://developers.google.com/ml-kit/android-data-disclosure).

## Known limits

- It's meant for two people on the same bike: Wi-Fi Direct doesn't reach far enough between two bikes.
- Voice may drop out occasionally. The cause is being investigated.
- Voice activation works at home, but hasn't been tested with wind and engine noise yet.
- Sharing songs from the phone and the headset button haven't been tested between two phones yet.
- Work mode sends a picture, not the live screen: each new address needs another screenshot. Its battery use over a full day is unknown.

## Development

Native Kotlin app with XML views, Material 3 and WebRTC. With JDK 17 or later and the Android SDK (platform 36):

```sh
git clone https://github.com/EdwinAR99/duo-ride.git
cd duo-ride
./gradlew assembleDebug
```

Bugs and ideas are welcome in [Issues](https://github.com/EdwinAR99/duo-ride/issues), in English or Spanish.

## License

The code is released under the [MIT license](LICENSE). It doesn't cover third-party material: the Overpass and Barlow fonts are included under the [SIL Open Font License](app/src/main/assets/licenses), and dependencies such as WebRTC and ML Kit have their own terms.

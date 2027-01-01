<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/hero-dark.png">
  <img src="docs/images/hero.png" width="100%" alt="Watch Mixer: mix your own watch face on the phone, wear it on your Wear OS watch">
</picture>

<br>

[![Build](https://github.com/jnbp/watch-mixer/actions/workflows/build.yml/badge.svg)](https://github.com/jnbp/watch-mixer/actions/workflows/build.yml)
[![Wear OS](https://img.shields.io/badge/Wear%20OS-6%2B-1C62D6?logo=wearos&logoColor=white)](#install)
[![Android](https://img.shields.io/badge/Android-12%2B-1C62D6?logo=android&logoColor=white)](#install)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-0C1E3E)](LICENSE)
[![No ads, no account](https://img.shields.io/badge/no%20ads%20%C2%B7%20no%20account-0C1E3E)](#privacy-and-battery)

**Pick a face, change every part of it, send it to your wrist.**

[Features](#features) · [Install](#install) · [How it works](#how-it-works) · [Build](#build) · [Privacy](#privacy-and-battery) · [Roadmap](#roadmap)

</div>

<br>

<p align="center"><img src="docs/images/templates.png" width="820" alt="The 155 templates of Watch Mixer"></p>
<p align="center"><i>155 templates to start from. Each of them is only a starting point.</i></p>

<table>
<tr>
<td align="center" width="25%"><img src="docs/images/app/1_discover.png" width="190" alt="Templates to start from"></td>
<td align="center" width="25%"><img src="docs/images/app/3_hands.png" width="190" alt="The mixer with the choice of hands"></td>
<td align="center" width="25%"><img src="docs/images/app/4_looks.png" width="190" alt="Saved looks"></td>
<td align="center" width="25%"><img src="docs/images/app/6_colors.png" width="190" alt="Colours in the dark theme"></td>
</tr>
</table>

> [!NOTE]
> Watch Mixer is at an early stage. The core works from the template to the watch; see the [roadmap](#roadmap) for what is missing.

## Features

<table>
<tr>
<td width="33%" valign="top"><b>Mix every part</b><br>Numerals, 23 fonts or one of your own, markers, hands, seconds, date, surface and colours: every part can be changed on its own, and the preview follows at once.</td>
<td width="33%" valign="top"><b>Shuffle</b><br>Lock what you like and roll the dice for the rest. Undo brings the last mix back.</td>
<td width="33%" valign="top"><b>Analogue, digital or both</b><br>Classic dials, large digits, lines of text, a digital panel, or a small time beside round values.</td>
</tr>
<tr>
<td valign="top"><b>Weather, moon, weekdays</b><br>Right on the dial, with the forecast of the next hours around it, and lines along the rim for battery, steps or the course of the day.</td>
<td valign="top"><b>Landscapes and materials</b><br>Hills, mountains, sea or city with a sun and a moon that follow the time. Wood, brushed metal, terrain, a large moon, or up to four photos of yours that take turns.</td>
<td valign="top"><b>Fields of your own</b><br>Own text, countdown, date in your format, second time zone, a daily goal to tap, moon, photo and battery temperature. They work on any watch face.</td>
</tr>
<tr>
<td valign="top"><b>Four round fields</b><br>Steps, heart rate, the next appointment, sunrise and other short complications of your watch. Size and distance are adjustable. Each look can add values of its own, or a ring of apps to open with a tap.</td>
<td valign="top"><b>Battery of phone and watch</b><br>As two fields, or both in a single one.</td>
<td valign="top"><b>Automatic looks</b><br>One look for work, one for the weekend, others for rain or a low battery. The watch changes by itself.</td>
</tr>
<tr>
<td valign="top"><b>Your colours</b><br>Ready-made sets, your own mix, colours out of a photo, or the Material You colours of your phone. The watch follows when they change.</td>
<td valign="top"><b>Light and dark</b><br>Always light, always dark, black, or light by day and dark by night.</td>
<td valign="top"><b>Quiet always-on display</b><br>Thin shapes on black, so that few pixels are lit.</td>
</tr>
<tr>
<td valign="top"><b>See it in 3D</b><br>Turn your watch, take it apart into its layers, or look at it as on your wrist.</td>
<td valign="top"><b>Guided setup</b><br>Finds your watch, gets the app onto it and sends the first look.</td>
<td valign="top"><b>Backup</b><br>Looks, fields and time plan are part of Android's own backup, and the settings show when Android last collected them.</td>
</tr>
<tr>
<td valign="top"><b>Tiles</b><br>Both batteries, the countdown, the daily goal, and your looks to switch between with a tap.</td>
<td valign="top"><b>Share a look</b><br>As a QR code. Everything is in the code itself, nothing is uploaded.</td>
<td valign="top"><b>On the home screen</b><br>Your first look as a clock widget on the phone.</td>
</tr>
</table>

<p align="center"><img src="docs/images/fields.png" width="700" alt="Four looks with round fields for steps and the battery of phone and watch"></p>
<p align="center"><img src="docs/images/always-on.png" width="700" alt="The always-on display of four looks"></p>

The app speaks English and German.

## Install

You need a phone with **Android 12 or later** and a round watch with **Wear OS 6 or later**. Watches on Wear OS 5 or earlier, such as the first Pixel Watch, do not let apps install watch faces.

1. Download both APKs of the same version from [Releases](https://github.com/jnbp/watch-mixer/releases).
2. Open `watch-mixer-<version>.apk` on the phone.
3. On the watch, turn on **Developer options** (tap the build number seven times) and **Wireless debugging**, and choose **Pair new device**. Then install the watch app from a computer with [adb](https://developer.android.com/tools/adb):

   ```
   adb pair <address and port shown for pairing>
   adb connect <address and port of wireless debugging>
   adb install watch-mixer-wear-<version>.apk
   ```

4. Open Watch Mixer once on the watch, then pick a look on the phone and send it.

Phone and watch app must come from the same place. They are signed with the same key, and only then do they find each other.

## How it works

```mermaid
flowchart LR
    D[Design] --> S[Scene of simple shapes]
    S --> P[Preview on the phone]
    S --> X[Watch Face Format document]
    X --> A[Signed and checked package]
    A -->|Bluetooth or Wi-Fi| W[Watch app]
    W -->|Watch Face Push| F[Watch face]
```

Preview and watch face are made from the same scene, so the preview shows what the watch will show. The phone puts the document into a small resource-only package, signs it with a key that never leaves the Android Keystore and checks it with Google's validator. The watch app installs it through [Watch Face Push](https://developer.android.com/training/wearables/watch-face-push).

All saved looks travel in one watch face. You can switch between them on the watch, even without the phone.

| Module | What it is |
|---|---|
| [`app`](app) | The phone app: templates, mixer, saved looks, packaging (Kotlin, Jetpack Compose) |
| [`wear`](wear) | The watch app: receives and installs the face, offers complications and tiles |
| [`watchface`](watchface) | The resource-only template that every face is made from |
| [`shared`](shared) | Fonts and surfaces used by the preview and the watch face |

## Build

Open the folder in Android Studio and run `app` on the phone and `wear` on the watch, or use the command line. You need JDK 21 or later; Gradle fetches the JDK it runs on by itself.

```
./gradlew :app:assembleDebug :wear:assembleDebug
./gradlew :app:testDebugUnitTest
```

You do not need a computer for it: every push to `main` and every pull request builds both apps on GitHub, and the APKs are attached to the [run](https://github.com/jnbp/watch-mixer/actions/workflows/build.yml). The Release workflow builds the signed release as a draft, see [docs/release.md](docs/release.md).

## Privacy and battery

- No account, no ads, no analytics. The app has no server, and your looks stay on your phone and watch (and in Android's own backup, if you use it).
- The watch face is drawn by the system, not by this app. Weather and steps come from Wear OS, and only the fields of Watch Mixer come from the watch app.
- The phone app does not run in the background. Android wakes it for a moment when the colours of the system change and your watch face uses them, or when the watch asks: for the battery of the phone, about every 15 minutes and only while a field shows it, or for another look.

The full text is in [docs/privacy.md](docs/privacy.md).

## Roadmap

- A watch face from a photo of a watch
- More field positions
- Music, notifications and appointments, only if you turn them on
- Google Play

Ideas and bug reports are welcome in the [issues](https://github.com/jnbp/watch-mixer/issues).

## License

[GPL-3.0](LICENSE) with an [additional permission for app stores and Google Play services](LICENSE-EXCEPTION.md). The fonts are under the SIL Open Font License or drawn for this app, see [NOTICE](NOTICE).

Wear OS, Pixel Watch and Google Play are trademarks of Google LLC. Watch Mixer is an independent project.

# Bindas Music

**Created by Bhupati Sahu (Bindas B)**

Bindas Music is an **ad-free** native Android music player for both **Phone** and **Android Auto**, crafted with **Kotlin**, **Jetpack Compose**, **Media3 MediaLibraryService**, **Material 3 Expressive + Monet Dynamic Color**, and an animated borderless **Liquid Glass** interface.

## Highlights

- **Unified Phone + Android Auto Playback**: The phone UI (`MediaController`) and Android Auto head unit connect to the exact same `BindasPlaybackService` (`MediaLibraryService`), keeping your queue, artwork, Hi-Res 32-bit float PCM output, Equalizer, and 3D Surround Sound completely in sync.
- **Animated Liquid Glass UI**: Zero-stroke translucent glass cards with spring-press micro-interactions, an animated Monet aurora backdrop that reacts to playback, smooth spring tab transitions, glowing album-art scale animations, and live animated audio visualizer bars.
- **Built-in Hi-Res & 3D Audio DSP**: Multi-band Equalizer, Bass Boost, 3D Surround Virtualizer, 3D Room Reverb, Android 12+/13+ Spatializer telemetry, and 32-bit float PCM output.
- **Automated Signed Release APK**: Every push to `main` builds `Bindas-Music-v1.1.0-signed.apk` on GitHub Actions and publishes it directly to **GitHub Releases**.

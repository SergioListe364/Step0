# Step0

[Español](README.md) · English

**Get back the hours you lose scrolling videos.** Step0 is a free, open source Android app that stops Reels, Shorts and TikTok without locking you out of your phone. No accounts, no internet, no ads.

<p align="center">
  <img src="docs/capturas/01-bienvenida.png" width="22%" alt="Welcome screen (in Spanish)">
  <img src="docs/capturas/08-panel.png" width="22%" alt="Home screen (in Spanish)">
  <img src="docs/capturas/12-app-bloqueada.png" width="22%" alt="Blocked app (in Spanish)">
  <img src="docs/capturas/14-panel-oscuro.png" width="22%" alt="Home screen in dark mode (in Spanish)">
</p>

**[Download the latest APK](../../releases/latest)** · Android 8.0 or later · English and Spanish

## What it does

- **Vertical videos:** gets you out of Instagram Reels, Shorts, TikTok, Facebook Reels and Snapchat Spotlight; messages, profiles and regular videos keep working. On Instagram you choose how far the filter goes: for example, watch reels from people you follow one at a time, or hide Explore.
- **Browsers:** also in Chrome, Brave, Edge, Firefox and Samsung Internet (with a hidden address bar, only YouTube Shorts).
- **Limits:** block apps, daily time or opens, app groups with a shared budget, a different weekend limit, a pause before opening and strict mode.
- **While you use an app:** a notice after a long stretch and an on-screen counter (both optional).
- **Focus:** sessions, Pomodoro and schedules.
- **Real usage per app:** what you used each day (optional, needs usage access).
- **Widget and Quick Settings tile.**
- **Backup** of your limits and settings to a file; usage and history are not included.

It is not parental control: you can always turn it off in Android. Filters may break when other apps change. With **Advanced Protection**, Android 17 does not let apps like Step0 use accessibility: the app warns you, and it is your choice whether to keep it on.

## Install

1. Download the `.apk`, open it and allow installing from that source.
2. Open Step0 and follow the setup guide: before opening accessibility it shows what it reads and asks for your consent, and it explains each permission (accessibility, battery and, depending on your phone, restricted or manufacturer settings).

## Privacy

It has no internet permission. What the accessibility service reads is processed on the spot and is not stored or logged; your settings stay on your phone. See the [privacy policy](docs/privacy.md).

## For developers

Kotlin and Jetpack Compose, minSdk 26.

- `./gradlew testDebugUnitTest`: unit tests.
- `scripts/e2e.sh`: blocking test on an emulator (also on GitHub Actions).
- `scripts/capturas.sh`: takes the screenshots.

## License

[GPL-3.0](LICENSE). The [Manrope](https://github.com/sharanda/manrope) typeface is bundled under the [SIL Open Font License 1.1](app/src/main/res/raw/manrope_ofl.txt).

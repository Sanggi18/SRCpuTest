<p align="center">
  <img src="logo.webp" height="128">
  <h1 align="center">CPU Test</h1>
</p>

<p align="center">
  <a href="https://github.com/Sanggi18/SRCpuTest/actions/workflows/android.yml">
    <img src="https://github.com/Sanggi18/SRCpuTest/actions/workflows/android.yml/badge.svg">
  </a>
</p>

A lightweight, 100% offline Android CPU throttling benchmark and real-time per-core monitor built with Kotlin and Material 3 (Jetpack Compose).

## Screenshots

![CPU Test home screen](screenshots/home.webp)

## Features

- **Multi-threaded CPU Throttling Test** — Measures sustained performance in GIPS with a real-time left-to-right graph, configurable thread count (`1–100`), and auto-stop timer (`5–480 min`).
- **Thermal Throttling Analysis** — Automatically calculates Max / Avg / Min GIPS and detects throttling percentage on runs of 5 minutes or longer.
- **Per-Core Live Monitor** — Tracks real-time CPU frequency and temperature per core with configurable update interval (`250 ms – 10 s`) and history depth (`50–200 entries`).
- **Optional SuperUser Mode** — Reads `/sys` frequency and thermal nodes via `su` on devices with strict SELinux rules; works out of the box without root on most devices.
- **Material 3 & Dynamic Color** — Follows system wallpaper accents on Android 12+ with Follow System / Light / Dark theme modes.
- **Ultra-Lightweight & Private** — Sub-1 MB APK, zero internet permission, zero ads, zero trackers.

## Download

Grab the latest APK from [Releases](https://github.com/Sanggi18/SRCpuTest/releases):

| Build | Target Devices |
| :--- | :--- |
| `arm64-v8a` | Most modern Android phones (Recommended) |
| `armeabi-v7a` | Older 32-bit ARM devices |
| `universal` | Works on all supported ABIs |

**Requirements:** Android 7.0 (API 24) or higher.

## Notes

- Keep **SuperUser** OFF if CPU frequencies and temperatures already read normally without root, to avoid extra `su` overhead during benchmarks.
- Run a test for at least **5 minutes** to get a full thermal throttling verdict.

## Build

Requires Android Studio, or JDK 21 + Android SDK 36 on the command line.

```sh
./gradlew assembleDebug
```

The debug APK lands in `build/outputs/apk/debug/`. Every push to `main` also builds it on GitHub Actions — download the APK from that run's Artifacts.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).

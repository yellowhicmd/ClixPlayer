
# Clix Player

<p align="center">
  <img src="pictures/Banner1.png" alt="Clix Player — Android music player" width="100%">
</p>

<p align="center">
  **Your music. Your library. Your experience.**
</p>

<p align="center">
  A native Android music player for your locally stored music, featuring library management, playback controls, audio customisation, personalisation, and backup tools.
</p>

<p align="center">
  <a href="https://github.com/yellowhicmd/ClixPlayer">GitHub</a> ·
  <a href="https://github.com/yellowhicmd/ClixPlayer/releases/latest">Download</a> ·
  <a href="https://clixplayer.pages.dev">Website</a> ·
  <a href="https://github.com/yellowhicmd/ClixPlayer/issues">Report an issue</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-green" alt="Platform: Android">
  <img src="https://img.shields.io/badge/Language-Kotlin-purple" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-blue" alt="UI: Jetpack Compose">
  <img src="https://img.shields.io/badge/Playback-Offline-orange" alt="Offline playback">
  <img src="https://img.shields.io/badge/Version-1.0-informational" alt="Version 1.0">
  <a href="https://www.gnu.org/licenses/gpl-3.0"><img src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue.svg" alt="License: GPL-3.0-or-later"></a>
</p>

---

## Table of Contents

- [About](#about)
- [Philosophy](#philosophy)
- [Screenshots](#screenshots)
- [Features](#features)
- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Download](#download)
- [Permissions](#permissions)
- [Backup and Restore](#backup-and-restore)
- [Known Issues and Limitations](#known-issues-and-limitations)
- [Website](#website)
- [Contributing](#contributing)
- [License](#license)
- [Links](#links)

---

## About

Clix Player is a native Android application for playing and managing music stored on your device.

It is designed around local and offline music playback. It is **not a music streaming service**, and it is **not a web application wrapped inside an Android app**.

Built with Kotlin, Jetpack Compose, and Android Media3, Clix Player provides tools for organising a music collection, controlling playback, customising audio, personalising the interface, and preserving application data.

Users can browse and manage music by songs, albums, artists, playlists, and folders.

## Philosophy

Clix Player is built around three principles.

### Local music first

Your music library is stored on your device. Clix Player focuses on playing and organising your existing audio files rather than requiring an online streaming subscription.

### Personalisation

A music player should be adaptable to its user. Clix Player includes options for themes, colours, artwork, app icons, playback, and equaliser settings.

### Control over your library

Music organisation, playback queues, listening history, statistics, and backups should remain accessible and manageable by the user.

## Screenshots

<p align="center">
  <img src="pictures/Banner2.png" alt="Clix Player interface preview" width="100%">
</p>

Additional application screenshots:

| Home / Library | Equaliser | Settings |
|---|---|---|
| ![Home / Library](pictures/screenshot-home.jpg) | ![Equaliser](pictures/screenshot-equalizer.jpg) | ![Settings](pictures/screenshot-settings.jpg) |

---

## Features

### Library

Organise and navigate your music collection.

- Browse songs, albums, artists, playlists, and folders.
- Search your music library.
- Shuffle all songs.
- Shuffle albums and artists.
- Open dedicated album and artist detail screens.
- Exclude selected folders from the library.
- Reorder library tabs.
- View music organised by folder location.

### Playback

A local playback experience with system integration.

- Play and pause controls.
- Previous and next track controls.
- Adjustable playback speed.
- Background playback.
- Persistent mini-player.
- Full-screen Now Playing interface.
- Next Up queue.
- Android MediaSession integration.
- System media controls and playback notifications.

### Queue

Manage upcoming music.

- View upcoming tracks.
- Reorder queued songs.
- Remove individual tracks.
- Undo queue removals.
- View queue history.

### Audio

Customise sound using the built-in equaliser.

- Equaliser presets, including Flat and Pop.
- Adjustable equaliser bands.
- Custom equaliser configurations.
- Undo recent equaliser changes.
- Reset to the selected preset.
- Equaliser history.
- Device audio capability detection.
- Bass Boost, Virtualizer, and Loudness Enhancer where supported.

**Note:** Audio effects depend on Android's audio implementation and device support. Not every effect is available on every device.

### Artwork and Metadata

Personalise the appearance and information associated with your music.

- Album artwork.
- Artist artwork.
- Custom cover artwork.
- View music metadata.
- Edit supported metadata fields.

### Listening Statistics

Keep track of listening activity.

- Listening history.
- Recently played tracks.
- Individual play counts.

### Backup and Restore

Preserve your Clix Player experience using the custom `.clix` backup format.

- Create backups with or without audio files.
- Preserve listening statistics and history.
- Preserve recently played tracks and play counts.
- Preserve application settings.
- Preserve custom artwork.
- Preserve equaliser configurations.
- Preserve library tab order.
- Prompt before overwriting existing application data.
- Match restored songs using file hashes, metadata, and duration, with file-based fallback matching.

The previous playback queue is intentionally not restored.

See [Backup and Restore](#backup-and-restore) for more information.

### Personalisation

Make the application look and feel the way you prefer.

- Light and dark themes.
- Material You wallpaper-based colours.
- Manual accent colour selection.
- Custom application icon.

### Casting

- Cast button using Android's default casting functionality.

Additional integrations are deferred to a future release, currently planned for v1.1.

---

## Technology Stack

Clix Player is built using native Android technologies.

| Technology | Purpose |
|---|---|
| Kotlin | Primary programming language |
| Jetpack Compose | Native declarative UI |
| Material 3 / Material You | Interface design system |
| Android Media3 | Media playback infrastructure |
| ExoPlayer | Audio playback engine |
| MediaSession | System playback integration |
| Gradle Kotlin DSL | Build configuration |

### Build Configuration

| Component | Version / Configuration |
|---|---|
| Gradle | 9.8.2 |
| Android Gradle Plugin | 9.4.0 |
| Kotlin Compose Plugin | 2.4.10 |
| Android compile SDK | 37.1 |
| Android target SDK | 35 |
| Minimum SDK | 26 |
| Compose BOM | 2026.12.00 |
| Activity Compose | 1.11.0 |
| Material 3 | 1.5.0 |
| Android Media3 | 1.9.1 |
| Java compatibility | 17 |

---

## Project Structure

The Android application lives at the repository root. The website is maintained separately inside `/web`. Platform-specific build guides are maintained inside `/Readme`.

```text
ClixPlayer/
│
├── app/
│   └── src/
│       └── main/
│           ├── java/
│           │   └── com/clix/player/
│           ├── res/
│           └── AndroidManifest.xml
│
├── web/
│   └── Website source files
│
├── Readme/
│   ├── BuildwithWindows.md
│   └── BuildwithLinux.md
│
├── pictures/
│   ├── Banner1.png
│   ├── Banner2.png
│   ├── screenshot-home.jpg
│   ├── screenshot-equalizer.jpg
│   └── screenshot-settings.jpg
│
├── .github/
│   └── workflows/
│
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/
├── gradlew
├── gradlew.bat
├── LICENSE
└── README.md
```

This is a simplified overview, not an exhaustive list of every project file.

---

## Getting Started

You can build Clix Player from source using Android Studio or another compatible Android development environment.

This section provides the essential instructions for building the application. More detailed platform-specific instructions are available in the separate build guides.

### Prerequisites

To build Clix Player locally, you will need:

- Android Studio or a compatible Android development environment.
- JDK 17.
- Android SDK 37.1.
- Git.
- An internet connection for downloading build dependencies.

### Platform-specific build guides

For more detailed instructions, including environment setup and troubleshooting:

- **Windows:** [BuildwithWindows.md](Readme/BuildwithWindows.md)
- **Linux:** [BuildwithLinux.md](Readme/BuildwithLinux.md)

### 1. Clone the repository

Open a terminal and run:

```bash
git clone https://github.com/yellowhicmd/ClixPlayer.git
```

Enter the project directory:

```bash
cd ClixPlayer
```

### 2. Build a Debug APK

Run the following command from the project root:

**Windows:**

```powershell
.\gradlew.bat :app:assembleDebug
```

**Linux:**

```bash
./gradlew :app:assembleDebug
```

The generated APK is normally located under:

```text
app/build/outputs/apk/debug/
```

**Performance note:** Debug builds are noticeably slower than release builds. Release builds use R8 optimisation, which significantly improves performance. For realistic performance testing, use a release build rather than judging performance from a debug build.

### 3. Build a Release APK

**Windows:**

```powershell
.\gradlew.bat :app:assembleRelease
```

**Linux:**

```bash
./gradlew :app:assembleRelease
```

For AndroidIDE / Code-on-the-Go, the following command is used:

```bash
bash ./gradlew -Pandroid.aapt2FromMavenOverride=/data/data/com.itsaky.androidide/files/home/android-sdk/build-tools/36.0.0/aapt2 :app:assembleRelease -x :app:produceReleaseComposeMapping -x :app:mergeReleaseComposeMapping -x :app:lintVitalAnalyzeRelease --console=plain
```

The generated release APK is normally located under:

```text
app/build/outputs/apk/release/
```

Release builds are recommended for evaluating application performance.

**Publishing note:** The current release configuration uses a local debug signing key for development and testing. A private release keystore must be configured before publishing production releases.

### 4. Install the APK

After building, locate the generated APK in the appropriate output directory and install it on a compatible Android device.

For additional setup details and troubleshooting, refer to the platform-specific build guides linked above.

---

## Download

The latest published Android release is available here:

[**Download Clix Player — Latest Release**](https://github.com/yellowhicmd/ClixPlayer/releases/latest)

Visit the Releases page for available versions, release notes, and APK downloads.

[View all releases](https://github.com/yellowhicmd/ClixPlayer/releases)

---

## Permissions

Clix Player is designed for local music playback.

Its media access is used to:

- Discover audio files stored on the device.
- Display songs and associated music information.
- Play locally stored audio.
- Access music files through supported Android media access mechanisms.

The application does not require a music streaming account to play local music.

Android media permissions and access behaviour can vary depending on the Android version.

---

## Backup and Restore

Clix Player uses its own `.clix` backup format to preserve application data.

Two backup modes are available:

1. **Backup without audio files:** Preserves supported Clix Player data without including the actual music files.
2. **Backup with audio files:** Includes the music files along with supported application data.

### Data preserved

The backup system is designed to preserve:

- Listening statistics.
- Listening history.
- Recently played tracks.
- Play counts.
- Application settings.
- Custom artwork.
- Equaliser configuration.
- Library tab order.

### Song matching

During restoration, Clix Player attempts to identify existing music using:

1. File hashes.
2. Music metadata.
3. Track duration.
4. File-based fallback matching.

This helps reconnect restored library information with existing music files.

### Restoration safeguards

- The application prompts the user before overwriting existing data.
- The previous playback queue is not restored.
- Backups without audio files require the corresponding music files to be available separately for normal playback.

**Important:** Keep an additional copy of important music and backup files. Do not treat a single backup archive as the only copy of your personal music collection.

---

## Known Issues and Limitations

The following limitations are currently known or intentional:

- **Debug performance:** Debug builds can be noticeably slower than release builds because release builds use R8 optimisation.
- **Audio effects:** Bass Boost, Virtualizer, and Loudness Enhancer availability depends on device support.
- **Android compatibility:** Media access and certain system behaviours can differ across Android versions and device manufacturers.
- **Deferred integrations:** Some additional integrations are planned for v1.1 and are not part of the current release.
- **Casting:** Casting uses Android's default casting functionality and depends on compatible devices and system services.

Further issues can be reported through [GitHub Issues](https://github.com/yellowhicmd/ClixPlayer/issues).

---

## Website

The official Clix Player website is maintained in the `/web` directory of this repository.

**Website:** [https://clixplayer.pages.dev](https://clixplayer.pages.dev)

The website is separate from the Android application:

- Android application source: repository root.
- Website source: `/web`.
- Website deployment: Cloudflare Pages.

Changes to the website can be maintained and deployed independently of the Android application.

---

## Contributing

Contributions, suggestions, and bug reports are welcome.

Before submitting a contribution:

1. Check existing issues to avoid duplicating reports.
2. Describe the problem or proposed improvement clearly.
3. Keep changes focused on the intended issue.
4. Preserve existing application functionality and compatibility.
5. Test relevant changes before submitting a pull request.

### Reporting Bugs

When reporting a bug, include:

- Android version.
- Device model.
- Clix Player version.
- Steps to reproduce the issue.
- Expected behaviour.
- Actual behaviour.
- Relevant logs or screenshots, when available.

[Report a bug or request a feature](https://github.com/yellowhicmd/ClixPlayer/issues).

---

## License [![License: GPL-3.0-or-later](https://img.shields.io/badge/License-GPL--3.0--or--later-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

Clix Player is free software licensed under the **GNU General Public License, version 3.0 or any later version (GPL-3.0-or-later)**.

You can redistribute and/or modify Clix Player under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

Clix Player is distributed in the hope that it will be useful, but **WITHOUT ANY WARRANTY**; without even the implied warranty of **MERCHANTABILITY** or **FITNESS FOR A PARTICULAR PURPOSE**. See the GNU General Public License for more details.

- Full license text: [LICENSE](LICENSE)
- Official license: [GNU General Public License v3.0](https://www.gnu.org/licenses/gpl-3.0)

Third-party libraries, dependencies, and assets may be subject to their own licenses. Their respective notices and license terms remain applicable.

---

## Links

| Resource | Link |
|---|---|
| GitHub Repository | [yellowhicmd/ClixPlayer](https://github.com/yellowhicmd/ClixPlayer) |
| Latest Release | [Download](https://github.com/yellowhicmd/ClixPlayer/releases/latest) |
| All Releases | [Release History](https://github.com/yellowhicmd/ClixPlayer/releases) |
| Issues | [Bug Reports and Feature Requests](https://github.com/yellowhicmd/ClixPlayer/issues) |
| Website | [clixplayer.pages.dev](https://clixplayer.pages.dev) |
| Privacy Policy | [Privacy Policy](https://clixplayer.pages.dev/privacy-policy) |

---

<p align="center">
  <strong>Clix Player</strong><br>
  Your music. Your library. Your experience.
</p>

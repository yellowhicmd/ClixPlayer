# Clix Player

<p align="center">
  <img src="pictures/Banner1.png" alt="Clix Player — Android music player" width="100%">
</p>

<p align="center">
  <strong>Your music. Your library. Your experience.</strong>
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

<!-- TODO: verify these filenames exist under pictures/ before pushing -->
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

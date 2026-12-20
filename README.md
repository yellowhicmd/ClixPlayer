<div align="center">

<img src="pictures/Banner-1.png" alt="Clix Player" width="100%">

# Clix Player

### Your music. Your device. Your experience.

A modern, customizable offline music player for Android.

[![Android](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com/)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)](https://developer.android.com/compose)
[![License: GPL-3.0-or-later](https://img.shields.io/badge/License-GPL--3.0--or--later-blue.svg)](https://www.gnu.org/licenses/gpl-3.0.html)

[Website](https://clixplayer.pages.dev/) · [Releases](https://github.com/yellowhicmd/ClixPlayer/releases) · [Report an issue](https://github.com/yellowhicmd/ClixPlayer/issues)

</div>

---

## About Clix Player

Clix Player is a native Android music player for people who want to enjoy and manage music already stored on their devices. It combines a modern Material 3 interface with local music playback, library organization, audio controls, personalization, listening history and a dedicated backup format.

Clix Player is **not a music-streaming service** and does not require a streaming subscription. Its purpose is to give your local music library a complete, polished home.

## Screenshots

<div align="center">
<img src="web/assets/screenshots/home.jpg" alt="Clix Player home screen" width="300">
</div>

More genuine application screenshots are available on the [Clix Player website](https://clixplayer.pages.dev/screenshots/).

## Features

### Music library
- Browse local music by **Songs, Albums, Artists, Playlists and Folders**.
- Search your music library from its dedicated search area.
- Shuffle the complete library, or use available album and artist shuffle actions.
- View folder paths and manage excluded folders.
- Reorder supported library tabs and personalize library organization.
- Open dedicated album and artist views.

### Playback experience
- Play, pause, skip forward and return to the previous track.
- Continue listening while using other apps with background playback.
- Use the persistent mini-player while navigating the application.
- Open the full Now Playing screen from the mini-player.
- View and manage the **Next Up** queue.
- Reorder or remove queued tracks and undo supported queue changes.
- Use Android media-session controls where available.
- Adjust playback speed.

### Equalizer and audio effects
- Choose built-in equalizer presets, including Flat and Pop.
- Adjust available frequency bands and create a custom sound profile.
- Undo the most recent supported equalizer adjustment.
- Reset to the currently selected preset.
- Use Bass Boost, Virtualizer and Loudness Enhancer when the device exposes support for them. Unsupported effects are unavailable rather than being presented as working controls.

### Artwork and music information
- Display available album and artist artwork.
- Use custom artwork for supported album and artist views.
- Work with metadata available in local music files.

### Listening history and statistics
- Keep track of recently played music.
- View supported listening statistics and play counts.
- Preserve supported listening data through Clix backups.

### Backup and restore
Clix Player uses its own `.clix` backup format. The backup system is designed to preserve the wider Clix experience, not just a list of songs. Depending on the selected backup mode and available data, this includes settings, supported listening history and statistics, artwork, equalizer configuration and library preferences.

- Create backups with or without including audio files.
- Restore supported application data from a `.clix` backup.
- Match music using available identifiers such as hashes, metadata and duration, with file-based fallback matching where applicable.
- Review restore choices when the installation already contains data.
- The current playback queue is intentionally not restored.

Keep a separate copy of important audio files. A backup without audio files relies on the original music remaining available for matching.

### Personalization
- Light and dark appearance options.
- System wallpaper-based colors, with manual accent customization available.
- Supported library and interface preferences.
- Available light and dark launcher icon variants.

### Casting
Clix Player includes a cast control backed by AndroidX Media3 Cast. Available destinations and casting behavior depend on the device, network and compatible receiver setup.

## Technology

| Component | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose |
| Design system | Material 3 |
| Playback | AndroidX Media3 / ExoPlayer |
| Media controls and session | AndroidX Media3 MediaSession |
| Casting | AndroidX Media3 Cast |
| Music metadata | Jaudiotagger |
| Build system | Gradle |

## Project structure

```text
ClixPlayer/
├── app/                  # Native Android application
├── gradle/               # Gradle wrapper configuration
├── web/                  # Clix Player website source
├── README.md             # Project overview and documentation
├── BuildwithWindows.md   # Build APK on Windows
└── BuildwithLinux.md     # Build APK on Linux
```

## Build from source

You can build Clix Player on Windows or Linux. The platform-specific guides provide setup instructions and commands.

- **[Build an APK on Windows](BuildwithWindows.md)**
- **[Build an APK on Linux](BuildwithLinux.md)**

The project uses Gradle Wrapper, so a separate Gradle installation is not required. The checked-in wrapper specifies Gradle **9.8.2**. The Android build configuration uses Android Gradle Plugin **9.4.0**, Kotlin Compose plugin **2.4.10**, Java **17** compatibility, and Android SDK platform **37.1**.

## Download

Get the latest published APK from [GitHub Releases](https://github.com/yellowhicmd/ClixPlayer/releases). Check the release notes and make sure you download the intended release.

## Website

The official website is [clixplayer.pages.dev](https://clixplayer.pages.dev/). Its source is maintained in the repository's `web/` directory and is deployed as a static site on Cloudflare Pages.

- [Home](https://clixplayer.pages.dev/)
- [Features](https://clixplayer.pages.dev/features/)
- [Screenshots](https://clixplayer.pages.dev/screenshots/)
- [About](https://clixplayer.pages.dev/about/)
- [Privacy policy](https://clixplayer.pages.dev/privacy-policy)

## Permissions and privacy

Android permissions are declared for specific application functions. Depending on Android version and the feature being used, these include access to local audio, background media playback, audio settings and network/device discovery functions used by casting. The manifest also declares legacy external-storage permissions with Android-version limits for older devices.

Clix Player's core purpose is local music playback. Review Android's permission prompts on your device and the [Privacy Policy](https://clixplayer.pages.dev/privacy-policy) for further information.

## Known limitations and notes

- The availability of individual audio effects depends on the Android device and its audio-effect implementation.
- Casting requires a compatible receiver and a suitable network environment.
- Music-library visibility depends on Android media access and the files being indexed or otherwise accessible.
- Restoring a backup without audio files requires the original audio to be present for successful matching.
- Debug and release builds can have different runtime performance characteristics. Use a release build when evaluating normal-use performance.
- The current Gradle release configuration signs the release variant with the **debug signing configuration** (as explicitly noted in `app/build.gradle.kts`). This is suitable for local testing, not a secure public release-signing setup. Configure a private release keystore before publishing your own distributable build.

## Contributing and issue reports

Bug reports, suggestions and contributions are welcome. Please include the device model, Android version, Clix Player version and clear reproduction steps when reporting a problem.

- [Open an issue](https://github.com/yellowhicmd/ClixPlayer/issues)
- [View the repository](https://github.com/yellowhicmd/ClixPlayer)

## License

Clix Player is intended to be distributed under **GNU General Public License v3.0 or later (GPL-3.0-or-later)**. See the repository's `LICENSE` file when present, or read the [official GNU GPL v3 text](https://www.gnu.org/licenses/gpl-3.0.txt). The program is distributed without warranty, to the extent permitted by applicable law; see the license for the complete warranty disclaimer and terms.

---

<div align="center">
<img src="pictures/Banner-2.png" alt="Clix Player" width="100%">

**Clix Player — Made for your music.**
</div>

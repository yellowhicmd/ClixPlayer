Write a complete, production-quality README.md for Clix Player, a native Android local/offline music player.

## Images to use
The repository has a `pictures/` folder containing:
- `pictures/Banner-1.png`
- `pictures/Banner-2.png`

Use `pictures/Banner-1.png` as the main hero banner right under the title (full-width image markdown, centered if possible).
Use `pictures/Banner-2.png` as a secondary banner in the "Screenshots" or "About" section.
Reference them with relative paths so they work on GitHub: `pictures/Banner-1.png`, `pictures/Banner-2.png`.
Do not invent any other image filenames. If you want additional screenshots, use clearly marked placeholders like `pictures/screenshot-home.png` and note them as TODO.

## Project facts
- Name: Clix Player
- Package: com.clix.player
- Repo: https://github.com/yellowhicmd/ClixPlayer
- Website: https://clixplayer.pages.dev
- Platform: Android
- Type: Local/offline music player — NOT streaming, NOT a web wrapper
- Stack: Kotlin, Jetpack Compose, Material 3 / Material You, Android Media3, ExoPlayer, MediaSession
- Build config: Gradle 9.8.2, compileSdk 36, targetSdk 35, minSdk 26, Compose BOM 2025.10.00, Activity Compose 1.11.0, build-tools 36.0.0
- Website lives in `/web`; Android project is at repo root

## Implemented features
- Library: songs, albums, artists, playlists, folders, search, shuffle all, album/artist detail, folder exclusion, reorderable tabs
- Playback: play/pause, prev/next, playback speed, Next Up queue, background playback, MediaSession, system controls, persistent mini-player, full Now Playing
- Queue: view upcoming, reorder, remove, undo removal, queue history
- Audio: equalizer with presets (Flat, Pop, custom), adjustable bands, undo, reset, history, device capability detection, Bass Boost / Virtualizer / Loudness Enhancer where supported
- Artwork & metadata: album/artist artwork, custom cover artwork, metadata read/edit
- Listening stats: history, recently played, play counts
- Backup & restore: custom `.clix` format; modes with and without audio files; preserves stats, history, recently played, play counts, settings, artwork, equalizer config, tab order; does NOT restore previous queue; prompts before overwriting; matches by hash, metadata, duration with file fallback
- Personalisation: light/dark theme, Material You wallpaper colours, manual accent colour, custom app icon
- Casting: Cast button using Android default cast
- First-launch experience: intro animation and popup separate from main UI

## Honesty requirements
- Debug builds are noticeably slower than release builds (release uses R8). Say this clearly.
- Audio effects are device-dependent; do not claim every effect works on every device.
- Some integrations are deferred to v1.1.
- No fake metrics: no star counts, download counts, user numbers, ratings, awards, or testimonials.

## Build commands
Release (AndroidIDE / Code-on-the-Go):
bash ./gradlew -Pandroid.aapt2FromMavenOverride=/data/data/com.itsaky.androidide/files/home/android-sdk/build-tools/36.0.0/aapt2 :app:assembleRelease -x :app:produceReleaseComposeMapping -x :app:mergeReleaseComposeMapping -x :app:lintVitalAnalyzeRelease --console=plain

Debug:
./gradlew :app:assembleDebug

## Required sections
1. Hero: `Banner-1.png` + title + one-line tagline
2. Short intro paragraph
3. Badges (static only; do not invent data-backed badges)
4. Table of contents
5. About / philosophy (local music, ownership, personalisation)
6. Screenshots section (use `Banner-2.png` + clearly marked placeholders for more)
7. Features (grouped: Library, Playback, Queue, Audio, Artwork & Metadata, Statistics, Backup & Restore, Personalisation, Casting)
8. Tech stack
9. Project structure (Android at root, website in `/web`, `pictures/` folder)
10. Getting started: prerequisites, debug build, release build command above
11. Download: link to GitHub Releases (`https://github.com/yellowhicmd/ClixPlayer/releases/latest`) — not a hardcoded APK filename
12. Permissions (only local media/audio access; do not invent permissions)
13. Backup & restore (`.clix` format, guarantees listed above)
14. Known issues / limitations
15. Website (`/web` + https://clixplayer.pages.dev)
16. Contributing
17. Licence / third-party notices (write "Licence: to be added" if unknown — do not invent one)
18. Links (GitHub, Releases, Issues, Website, Privacy Policy path)

## Formatting
- GitHub-flavoured Markdown
- Keep it clean, modern, scannable
- No marketing clichés ("revolutionize", "unlock the power", "ultimate")
- Use `<!-- TODO: ... -->` or `[Placeholder]` for anything unknown
- Output the full README.md in one code block, then list the TODO items to fill before publishing

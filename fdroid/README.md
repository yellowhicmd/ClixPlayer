# F-Droid distribution

The `fdroid` product flavor builds a separate Clix Player package (`com.clix.player.fdroid`) without Google Cast, Cast-specific permissions, or the GitHub APK sideload updater. The normal `full` flavor retains the complete GitHub edition, including Cast and its updater.

Cast implementation files live only in `app/src/full`; the F-Droid flavor supplies its own playback service and no-op distribution actions. This keeps Cast classes and dependencies out of the F-Droid variant without removing them from the full edition.

## Release signing

The normal release variants use a private keystore. Copy `keystore.properties.example` to `keystore.properties`, set the real keystore filename, passwords and alias, and place the keystore at the configured path. Both `keystore.properties` and keystore files are ignored by Git. Never commit or share the real credentials.

```sh
./gradlew assembleFullRelease
```

This produces a privately signed full-edition APK at `app/build/outputs/apk/full/release/app-full-release.apk`.

## F-Droid build

F-Droid must sign its own APK, so build the F-Droid release with the explicit property below. This skips private signing validation and leaves the APK unsigned:

```sh
./gradlew assembleFdroidRelease -PfdroidBuild=true
```

Expected output: `app/build/outputs/apk/fdroid/release/app-fdroid-release-unsigned.apk`.

For a locally installable F-Droid development build, use the debug variant:

```sh
./gradlew assembleFdroidDebug
```

Do not use `-PfdroidBuild=true` with the `full` release task: that property is specifically for F-Droid's unsigned build.

## Official repository submission

`com.clix.player.fdroid.yml` is a draft metadata file for the separate F-Droid data repository. It is not consumed automatically from this app repository. Before submitting:

1. Publish the completed source changes to GitHub and create the `v1.0.0` tag.
2. Replace `REPLACE_WITH_FULL_40_CHARACTER_COMMIT_SHA` with the full commit hash for that tag.
3. Confirm the build task and metadata against the current F-Droid tooling.
4. Run the F-Droid build and verify that its APK is unsigned, has application ID `com.clix.player.fdroid`, and contains no Cast dependencies or Cast-only permissions.
5. Check the target repository's public-development eligibility requirements.

Do not submit this metadata until the tagged source is public and the F-Droid build has been verified. The recipe intentionally remains a draft until the source changes are committed and published.

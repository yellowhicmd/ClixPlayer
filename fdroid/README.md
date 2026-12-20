# F-Droid distribution

The `fdroid` product flavor builds a separate Clix Player package (`com.clix.player.fdroid`) without Google Cast, Cast-specific permissions, or the GitHub APK sideload updater. The normal `full` flavor retains the complete GitHub edition.

## Build

```sh
./gradlew assembleFullRelease
./gradlew assembleFdroidRelease -PfdroidBuild=true
```

The `fdroidBuild=true` property leaves the F-Droid release unsigned so F-Droid can sign it. For a locally installable test APK, omit that property; the project's existing debug signing configuration will be used.

Expected APK paths:

- Full GitHub edition: `app/build/outputs/apk/full/release/app-full-release.apk`
- F-Droid edition: `app/build/outputs/apk/fdroid/release/app-fdroid-release-unsigned.apk` when built with `-PfdroidBuild=true`

## Official repository submission

`com.clix.player.fdroid.yml` is a draft metadata file for the separate `fdroiddata` repository. It is not consumed automatically from this app repository. Before submitting:

1. Publish the completed source changes to GitHub and create the `v1.0.0` tag.
2. Replace `REPLACE_WITH_FULL_40_CHARACTER_COMMIT_SHA` with the full commit hash for that tag.
3. Confirm the build task and metadata against the current F-Droid tooling.
4. Check the official repository's public-development eligibility requirement.

Do not submit this metadata until the tagged source is public and the F-Droid build has been verified.

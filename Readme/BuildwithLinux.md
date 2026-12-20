# Build Clix Player on Linux

[← Back to Repository](https://github.com/yellowhicmd/ClixPlayer/tree/main/Readme)

This guide explains how to build the Clix Player Android application as an APK on Linux using the project's Gradle Wrapper.

## 1. Requirements

You need:

- A supported 64-bit Linux distribution.
- **JDK 17**.
- Android SDK command-line tools or Android Studio with the Android SDK installed.
- Android SDK Platform **37 (extension level 1 / 37.1)**, where available, plus Android SDK Build-Tools and Platform-Tools.
- Internet access for the initial Gradle distribution and dependency downloads.

The project currently specifies Gradle Wrapper **9.8.2**, Android Gradle Plugin **9.4.0**, Kotlin Compose plugin **2.4.10**, Java 17 compatibility, compile SDK **37.1**, min SDK **26** and target SDK **35**.

## 2. Install Java 17

On Debian or Ubuntu-based distributions:

```bash
sudo apt update
sudo apt install openjdk-17-jdk
```

On Fedora:

```bash
sudo dnf install java-17-openjdk-devel
```

On Arch Linux:

```bash
sudo pacman -S jdk17-openjdk
```

Package names and availability vary by distribution. Verify the active Java installation:

```bash
java -version
javac -version
```

Both should report version 17. If multiple JDKs are installed, select JDK 17 using your distribution's alternatives mechanism and set `JAVA_HOME` to the JDK 17 directory.

## 3. Install and configure the Android SDK

Install Android Studio, or install the Android command-line tools from the [official Android developer site](https://developer.android.com/studio#command-line-tools-only).

Install these SDK packages using Android Studio's SDK Manager or `sdkmanager`:

- Android SDK Platform 37 (extension level 1 / 37.1, where available).
- Android SDK Build-Tools.
- Android SDK Platform-Tools.
- Android SDK Command-line Tools (latest).

For a typical SDK installation under `$HOME/Android/Sdk`, set:

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin"
```

Add these exports to `~/.bashrc`, `~/.zshrc` or the startup file for your shell if you want them to persist. Adjust the SDK path if yours is different.

Accept SDK licences:

```bash
sdkmanager --licenses
```

If `sdkmanager` is not found, check that the command-line tools are installed and their `bin` directory is on `PATH`.

## 4. Get the source code

```bash
git clone https://github.com/yellowhicmd/ClixPlayer.git
cd ClixPlayer
```

Alternatively, extract the repository ZIP and change into the project root. You should see `settings.gradle.kts`, `gradlew` and the `app/` directory.

## 5. Make the Gradle wrapper executable

From the project root:

```bash
chmod +x ./gradlew
```

You do not need to install Gradle system-wide. The wrapper downloads and uses the version pinned by the project.

## 6. Build a debug APK

```bash
./gradlew :app:assembleDebug --console=plain
```

Output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 7. Build a release APK

```bash
./gradlew :app:assembleRelease --console=plain
```

Output is normally located at:

```text
app/build/outputs/apk/release/app-release.apk
```

The exact output name can vary if the Gradle configuration changes.

> **Signing warning:** The current `app/build.gradle.kts` explicitly assigns the debug signing configuration to the release build for local testing. This is not a secure production signing setup. Before publishing your own release, configure a private release keystore, keep key material and passwords out of Git, and update the release signing configuration.

## 8. Build using Android Studio (alternative)

1. Open Android Studio.
2. Select **Open** and choose the project root containing `settings.gradle.kts`.
3. Wait for Gradle sync to complete.
4. Run `assembleDebug` or `assembleRelease` from the Gradle tool window, or use the terminal commands above.
5. Find the APK under `app/build/outputs/apk/`.

## 9. Troubleshooting

<details>
<summary><strong>Gradle cannot find Java</strong></summary>

Check `java -version`, `javac -version` and `echo "$JAVA_HOME"`. Make sure JDK 17 is installed and selected. Set `JAVA_HOME` to the JDK installation directory and reopen the terminal.
</details>

<details>
<summary><strong>Permission denied when running gradlew</strong></summary>

Run `chmod +x ./gradlew` from the project root, then retry the Gradle command.
</details>

<details>
<summary><strong>Android SDK location is not configured</strong></summary>

Set `ANDROID_HOME` (and optionally `ANDROID_SDK_ROOT`) to the actual SDK directory. If needed, create `local.properties` in the project root with your local SDK path, for example:

```properties
sdk.dir=/home/your-user/Android/Sdk
```

Do not commit a machine-specific `local.properties` file.
</details>

<details>
<summary><strong>Required SDK platform is missing</strong></summary>

Install Android SDK Platform 37, extension level 1 where available, through SDK Manager. Also install Build-Tools and Platform-Tools. The Android Gradle Plugin selects the Build-Tools version because the project does not explicitly pin one.
</details>

<details>
<summary><strong>Gradle cannot download dependencies</strong></summary>

Check DNS, internet access, proxy configuration and firewall rules. The project uses Google's Maven repository, Maven Central, JitPack and the Gradle distribution service.
</details>

<details>
<summary><strong>The APK cannot update an installed copy</strong></summary>

An update must use a compatible package identity and signing certificate. If the signing key differs, Android may require uninstalling the existing app first. Uninstalling can erase local app data, so make a backup before doing so.
</details>

## 10. Useful Gradle commands

```bash
./gradlew tasks
./gradlew clean
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

---

[← Back to Repository](https://github.com/yellowhicmd/ClixPlayer/tree/main/Readme) · [Build on Windows](BuildwithWindows.md)

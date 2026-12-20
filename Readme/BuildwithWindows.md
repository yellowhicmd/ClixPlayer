# Build Clix Player on Windows

[← Back to Repository](https://github.com/yellowhicmd/ClixPlayer/tree/main/Readme)

This guide explains how to build the Clix Player Android application as an APK on Windows using the project's Gradle Wrapper.

## 1. Requirements

Install:

1. **64-bit Windows 10 or Windows 11.**
2. **JDK 17** (a full JDK, not only a JRE). Configure `JAVA_HOME` to point to it.
3. **Android Studio** with the Android SDK components below, or the Android command-line tools with equivalent SDK packages.
4. An internet connection for the first Gradle sync/build.

The project currently specifies:

| Component | Project version/configuration |
|---|---|
| Gradle Wrapper | 9.8.2 |
| Android Gradle Plugin | 9.4.0 |
| Kotlin Compose plugin | 2.4.10 |
| Java source/target compatibility | 17 |
| Android compile SDK | 37.1 |
| Minimum Android version | API 26 (Android 8.0) |
| Target Android version | API 35 |

Install Android SDK Platform **37 (extension level 1 / 37.1)** through SDK Manager if available in your SDK channel. Also install Android SDK Build-Tools and Platform-Tools. The project does not pin a separate Build-Tools version, so the Android Gradle Plugin selects it.

## 2. Get the source code

Clone the repository:

```powershell
git clone https://github.com/yellowhicmd/ClixPlayer.git
cd ClixPlayer
```

If you downloaded a ZIP instead, extract it and open PowerShell in the extracted project root. It is the folder containing `settings.gradle.kts`, `gradlew.bat` and the `app` directory.

## 3. Configure Java and Android SDK

Check Java:

```powershell
java -version
```

The output should report Java 17. If Java is not found, set `JAVA_HOME` to your JDK 17 installation and add `%JAVA_HOME%\bin` to `Path`.

For the current PowerShell session (change the path to match your installation):

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

If Android Studio is installed in its default location, it normally manages the SDK path. Otherwise set `ANDROID_HOME`, for example:

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
```

Make sure the SDK contains the required platform and build tools. Accept SDK licences in Android Studio's SDK Manager or with `sdkmanager --licenses` if using command-line tools.

## 4. Build a debug APK

From the project root:

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
```

Output:

```text
app\build\outputs\apk\debug\app-debug.apk
```

A debug APK is intended for development and testing.

## 5. Build a release APK

Run:

```powershell
.\gradlew.bat :app:assembleRelease --console=plain
```

Output is normally located at:

```text
app\build\outputs\apk\release\app-release.apk
```

The exact output name can vary if the Gradle configuration changes.

> **Signing warning:** The current `app/build.gradle.kts` explicitly assigns the debug signing configuration to the release build for local testing. Do not treat that as a secure production signing setup. Before publishing your own release, configure a private release keystore, keep its passwords and key material out of Git, and update the release signing configuration.

## 6. Build using Android Studio (alternative)

1. Start Android Studio.
2. Choose **Open** and select the `ClixPlayer` project root.
3. Allow Gradle sync to finish.
4. Use the Gradle tool window to run `assembleDebug` or `assembleRelease`.
5. Find the APK in the output directories above.

## 7. Troubleshooting

<details>
<summary><strong>Gradle says the Java version is unsupported</strong></summary>

Check `java -version` and `JAVA_HOME`. Use JDK 17 and restart the terminal or Android Studio after changing environment variables.
</details>

<details>
<summary><strong>Android SDK platform or build tools are missing</strong></summary>

Open **Tools → SDK Manager** in Android Studio. Install Android SDK Platform 37 (extension level 1 where available), Android SDK Build-Tools and Platform-Tools. Then sync and build again.
</details>

<details>
<summary><strong>Gradle cannot download dependencies</strong></summary>

Check internet connectivity, proxy settings, firewall and access to Google's Maven repository, Maven Central, JitPack and Gradle distribution services.
</details>

<details>
<summary><strong>PowerShell says gradlew.bat cannot be found</strong></summary>

Make sure the current directory is the project root. Confirm that `gradlew.bat` and `settings.gradle.kts` are present.
</details>

<details>
<summary><strong>The APK cannot update an existing installation</strong></summary>

An in-place update requires a compatible package identity and signing certificate. A build signed with a different key may require uninstalling the previous build, which can erase app data. Back up important data first.
</details>

## 8. Useful Gradle commands

```powershell
.\gradlew.bat tasks
.\gradlew.bat clean
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
```

---

[← Back to Repository](https://github.com/yellowhicmd/ClixPlayer/tree/main/Readme) · [Build on Linux](BuildwithLinux.md)

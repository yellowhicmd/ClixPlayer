
import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// F-Droid must receive an unsigned APK so its build infrastructure can sign it.
// Normal release builds use the private, local-only signing credentials below.
val fdroidBuild = providers.gradleProperty("fdroidBuild").orNull == "true"
val keystorePropertiesFile: File = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystorePropertiesFile.isFile) {
    keystorePropertiesFile.inputStream().use { input ->
        keystoreProperties.load(input)
    }
}
val releaseStoreFilePath: String? = keystoreProperties.getProperty("storeFile")
val releaseStoreFile: File? = releaseStoreFilePath
    ?.takeIf { it.isNotBlank() }
    ?.let { rootProject.file(it) }
val releaseStorePassword = keystoreProperties.getProperty("storePassword")
val releaseKeyAlias = keystoreProperties.getProperty("keyAlias")
val releaseKeyPassword = keystoreProperties.getProperty("keyPassword")

val verifyReleaseSigning = tasks.register("verifyReleaseSigning") {
    group = "verification"
    description = "Checks that the private release keystore and credentials are available."
    doLast {
        check(keystorePropertiesFile.isFile) {
            "Missing ${keystorePropertiesFile.name}. Create it from keystore.properties.example before building a signed release."
        }
        check(!releaseStoreFilePath.isNullOrBlank()) { "keystore.properties must define storeFile." }
        check(!releaseStorePassword.isNullOrBlank()) { "keystore.properties must define storePassword." }
        check(!releaseKeyAlias.isNullOrBlank()) { "keystore.properties must define keyAlias." }
        check(!releaseKeyPassword.isNullOrBlank()) { "keystore.properties must define keyPassword." }
        check(releaseStoreFile?.isFile == true) {
            "The release keystore was not found at '${releaseStoreFile?.path}'. Check storeFile in keystore.properties."
        }
    }
}

android {
    namespace = "com.clix.player"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.clix.player"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    buildFeatures {
        compose = true
    }

    signingConfigs {
        create("release") {
            storeFile = releaseStoreFile
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            dimension = "distribution"
        }
        create("fdroid") {
            dimension = "distribution"
            applicationIdSuffix = ".fdroid"
            versionName = "1.0.0"
        }
    }

    buildTypes {
        release {
            // Leave the F-Droid variant unsigned when requested; F-Droid signs it.
            // Every other release must use the private release key, never the debug key.
            if (!fdroidBuild) {
                signingConfig = signingConfigs.getByName("release")
            }
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Attach signing validation only to signed release builds. The F-Droid build
// explicitly opts out because its output is intentionally unsigned.
if (!fdroidBuild) {
    tasks.configureEach {
        if (name.startsWith("pre") && name.endsWith("ReleaseBuild")) {
            dependsOn(verifyReleaseSigning)
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))

    // Jetpack Compose
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    // Pin Material 3 1.5.0 explicitly so ContainedLoadingIndicator is present.
    // The loading indicator itself remains behind ExperimentalMaterial3ExpressiveApi.
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("sh.calvin.reorderable:reorderable-android:3.1.0")

    // Media3 playback engine and background media session
    implementation("androidx.media3:media3-exoplayer:1.9.1")
    implementation("androidx.media3:media3-session:1.9.1")
    implementation("com.github.Adonai:jaudiotagger:2.3.14")

    add("fullImplementation", "androidx.media3:media3-cast:1.9.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}


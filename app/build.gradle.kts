
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val fdroidBuild = providers.gradleProperty("fdroidBuild").orNull == "true"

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
            // Use the local debug key only so this test-release APK can be installed
            // directly over the development build for a fair on-device comparison.
            // Replace this with a private release keystore before publishing.
            if (!fdroidBuild) {
                signingConfig = signingConfigs.getByName("debug")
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


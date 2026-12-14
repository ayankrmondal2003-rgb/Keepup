plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization) // type-safe navigation routes
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

room {
    // Room writes a JSON snapshot of the database schema here on every build.
    // Commit these files: they are needed to write and test migrations later.
    schemaDirectory("$projectDir/schemas")
}

android {
    namespace = "com.ayan.keepup"
    // Android now ships minor SDK releases; current Compose needs 37.1+, so compile
    // against the latest stable, 37.2. (targetSdk only takes the major version.)
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.ayan.keepup"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // BuildConfig.DEBUG: debug builds offer 1-minute timer choices for quick phone tests.
        buildConfig = true
    }

    testOptions {
        // Robolectric (used for Room DAO tests) needs the merged Android resources.
        unitTests.isIncludeAndroidResources = true
    }

    sourceSets {
        // MigrationTestHelper rebuilds old database versions from the exported JSON
        // schemas, reading them as assets. Robolectric unit tests only see the *debug*
        // app's assets, so add them there (a few KB in debug builds, never in release).
        getByName("debug").assets.directories.add("$projectDir/schemas")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    // CameraX: camera2 is the engine, lifecycle opens/closes the camera with the screen,
    // view provides PreviewView, video provides VideoCapture + Recorder (the segments).
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.video)

    // Media3: ExoPlayer plays a session's segments back to back (a playlist) on the recap;
    // ui-compose draws the video inside Compose.
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui.compose)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing) // MigrationTestHelper for the 1 → 2 upgrade test
}

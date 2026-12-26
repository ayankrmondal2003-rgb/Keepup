import groovy.json.JsonSlurper
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization) // type-safe navigation routes
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

// Crash reports (Part B step 12): Firebase reads its project details from app/google-services.json,
// which the owner downloads from the Firebase console (gitignored; see docs/firebase-setup.md). The
// two Firebase plugins run only when that file is there. Without it the app still builds and runs;
// crash reports then simply stay off, because no Firebase app gets set up.
val hasFirebaseConfig = file("google-services.json").exists()
if (hasFirebaseConfig) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
    apply(plugin = libs.plugins.firebase.crashlytics.get().pluginId)
}

// Google sign-in (Part C step 13) needs the project's *web* OAuth client ID (Credential Manager's
// "server client ID"; Firebase checks the Google ID token against it). It is in google-services.json
// (client_type 3) once Google sign-in is turned on in the Firebase console. Read here into
// BuildConfig, so the app still compiles without the file: an empty ID means "this build can't sign in".
fun googleWebClientId(): String {
    val json = file("google-services.json")
    if (!json.exists()) return ""
    @Suppress("UNCHECKED_CAST")
    val clients = (JsonSlurper().parse(json) as Map<String, Any?>)["client"] as? List<Map<String, Any?>> ?: return ""
    return clients
        .flatMap { (it["oauth_client"] as? List<Map<String, Any?>>).orEmpty() }
        .firstOrNull { it["client_type"]?.toString() == "3" }
        ?.get("client_id")?.toString()
        .orEmpty()
}

// Release signing (Part B step 10): the upload key's details live in keystore.properties at the
// project root (gitignored, never committed; see docs/release-guide.md). Without that file, release
// builds are signed with the debug key: fine for trying a release build on a phone, but Google Play
// rejects them.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val hasUploadKey = keystoreProperties.getProperty("storeFile") != null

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
        // versionName is the release ("0.4.0" = Part B, "0.5.0" = Part C's first build for friends
        // through App Distribution, "0.6.0" = the Momentum look with light mode, "0.7.0" = following and friends' sessions, "0.8.0" = kudos and 720p / 1080p video). versionCode must go up with every upload (Play and App
        // Distribution): major × 10000 + minor × 100 + patch (0.5.0 → 500, 0.5.1 → 501, 1.0.0 → 10000).
        versionCode = 800
        versionName = "0.8.0"
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${googleWebClientId()}\"")
    }

    signingConfigs {
        if (hasUploadKey) {
            create("upload") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Owner (B12): debug builds never send crash reports, so development crashes stay out
            // of the Firebase console. (CrashReporter also keeps them off; this covers the moments
            // before the app's own code runs.)
            manifestPlaceholders["crashReportsByDefault"] = "false"
        }
        release {
            // Crash reports start on; Profile → Settings → Crash reports turns them off.
            manifestPlaceholders["crashReportsByDefault"] = "true"
            // R8 shrinks, optimises and renames the code, and drops unused resources. The
            // libraries bring their own keep rules; ours are in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName(if (hasUploadKey) "upload" else "debug")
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
    implementation(libs.androidx.glance.appwidget)

    // Crash reports (B12): Crashlytics only. The BoM keeps Firebase's libraries in step.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    // Google sign-in (Part C step 13): Firebase Auth keeps the account; Credential Manager +
    // Google's ID option show Android's account sheet and hand back a Google ID token.
    implementation(libs.firebase.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    // Session sync (Part C step 14): signed-in users' session details (never video) in Firestore.
    implementation(libs.firebase.firestore)
    // Notifications (Part C step 16): the background check for cheers, nudges and group news runs
    // as a periodic WorkManager job (every 15 minutes, only online).
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing) // MigrationTestHelper for the 1 → 2 upgrade test
}

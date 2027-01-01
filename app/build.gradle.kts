import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

// Apply Google Services only when google-services.json is present, so the build
// stays green before Firebase is configured. Drop app/google-services.json in
// and it activates automatically on the next build.
if (file("google-services.json").exists()) {
  apply(plugin = "com.google.gms.google-services")
  // Crashlytics needs the Google Services plugin; apply it in the same guard so
  // the build stays green when google-services.json is absent.
  apply(plugin = "com.google.firebase.crashlytics")
}

// Release signing is read from keystore.properties (gitignored) if present, so
// a signed release can be produced without hardcoding secrets. Without it, the
// release build falls back to debug signing so the project still builds anywhere.
val keystorePropsFile = rootProject.file("keystore.properties")
val hasReleaseKeystore = keystorePropsFile.exists()
val keystoreProps = Properties().apply {
    if (hasReleaseKeystore) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "com.astroveda.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.devstudioworks.pushya"
        minSdk = 24
        targetSdk = 36
        versionCode = 1000019
        versionName = "1.2.10"
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release")
                            else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // astrocore uses java.time (timezone/DST); desugaring backports it to minSdk 24.
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = true
      shaders = false
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
    }

    lint {
      // This app is a ComponentActivity + Compose app with no Fragments, so the
      // Fragment-version check false-fires on activity-result launchers (used
      // for the notification-permission request, notif/NotificationPermission.kt)
      // and fatally blocks assembleRelease. Safe to disable.
      disable += "InvalidFragmentVersionForActivityResult"
    }

    testOptions {
      // Let JVM unit tests hit unstubbed android.jar calls harmlessly (return
      // defaults) instead of throwing; the app tests target pure logic.
      unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    jvmToolchain(17)
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
  // On-device astrology engine (kundli + Guna Milan)
  implementation(project(":astrocore"))
  // Today's day score and Panchang for the JeeveAstro watch app (wear/), sent over the Wear OS Data Layer.
  implementation(project(":wearlink"))
  implementation(libs.play.services.wearable)
  coreLibraryDesugaring(libs.desugar.jdk.libs)

  // AI "intelligence" via Firebase AI Logic (Gemini) — no server needed for v1.
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.ai)
  // Auth (phone OTP / Google sign-in)
  implementation(libs.firebase.auth)
  // In-app purchases (wallet recharge)
  implementation(libs.billing.ktx)
  // App Check protects the AI endpoint from abuse.
  implementation(libs.firebase.appcheck.playintegrity)
  debugImplementation(libs.firebase.appcheck.debug)
  // Crash/ANR reporting, product analytics, server-tunable flags, and cloud DB.
  // Collection is gated on privacy consent (see data/FirebaseServices.kt).
  implementation(libs.firebase.crashlytics)
  implementation(libs.firebase.analytics)
  implementation(libs.firebase.config)
  implementation(libs.firebase.firestore)

  // Persisted user profile (saved kundli survives restarts)
  implementation(libs.androidx.datastore.preferences)

  // Daily-horoscope reminder scheduling (survives reboot; no server / FCM needed)
  implementation(libs.androidx.work.runtime.ktx)

  // Life Planner goals and their checklists (data/planner)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  ksp(libs.androidx.room.compiler)

  // Play in-app review prompt (feedback/ReviewPrompt.kt)
  implementation(libs.play.review.ktx)

  // Android 12+ branded splash screen (backport to older versions)
  implementation(libs.androidx.core.splashscreen)

  // Chat backend networking (SSE) — the self-host/scale path (see backend/).
  implementation(libs.okhttp)
  implementation(libs.okhttp.sse)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.android)

  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}

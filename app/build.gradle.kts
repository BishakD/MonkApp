import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun resolveConfig(key: String): String {
    val raw = (localProps.getProperty(key) ?: System.getenv(key) ?: "").trim()
    return raw.replace("\\", "\\\\").replace("\"", "\\\"")
}

android {
    namespace = "com.brainguard.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.brainguard.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 59
        versionName = "3.16"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "SUPABASE_URL", "\"${resolveConfig("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${resolveConfig("SUPABASE_ANON_KEY")}\"")
    }

    val ciKeystorePath = System.getenv("SIGNING_KEYSTORE_PATH")
    val ciStorePass = System.getenv("SIGNING_STORE_PASSWORD")
    val ciKeyAlias = System.getenv("SIGNING_KEY_ALIAS")
    val ciKeyPass = System.getenv("SIGNING_KEY_PASSWORD")
    val hasPersistentKeystore = !ciKeystorePath.isNullOrBlank() &&
        file(ciKeystorePath).exists() &&
        !ciStorePass.isNullOrBlank() &&
        !ciKeyAlias.isNullOrBlank() &&
        !ciKeyPass.isNullOrBlank()

    signingConfigs {
        if (hasPersistentKeystore) {
            create("persistent") {
                storeFile = file(ciKeystorePath!!)
                storePassword = ciStorePass
                keyAlias = ciKeyAlias
                keyPassword = ciKeyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasPersistentKeystore) {
                signingConfig = signingConfigs.getByName("persistent")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
            if (hasPersistentKeystore) {
                signingConfig = signingConfigs.getByName("persistent")
            }
        }
        create("dist") {
            initWith(getByName("release"))
            applicationIdSuffix = ".debug"
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            matchingFallbacks += listOf("release")
            signingConfig = if (hasPersistentKeystore) {
                signingConfigs.getByName("persistent")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3:1.5.0-alpha18")
    implementation("androidx.graphics:graphics-shapes:1.0.1")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.navigation:navigation-compose:2.8.5")

    // Local Room database (source of truth for on-device tracking)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // DataStore preferences
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Home screen widget (Jetpack Glance)
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    // Optional Friends cloud sync (Supabase REST + Edge Functions)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Unit testing
    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

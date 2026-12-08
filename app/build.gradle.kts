plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val termuxRevision = providers.gradleProperty("termuxRevision").get()
val termuxGithubKey = providers.environmentVariable("TERMUX_X_COEXIST_KEYSTORE").orNull
val releaseKeystorePath = providers.environmentVariable("TERMUX_X_RELEASE_KEYSTORE").orNull
val releaseStorePassword = providers.environmentVariable("TERMUX_X_RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("TERMUX_X_RELEASE_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("TERMUX_X_RELEASE_KEY_PASSWORD").orNull

android {
    namespace = "com.termux.x"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.termux.x"
        minSdk = 24
        targetSdk = 28
        versionCode = 7
        versionName = "0.1.6"
        buildConfigField("boolean", "COEXIST_BUILD", "false")
    }

    signingConfigs {
        if (termuxGithubKey != null) {
            create("termuxGithub") {
                // Public development key from the upstream GitHub APK build (coexist UID match).
                storeFile = file(termuxGithubKey)
                storePassword = "xrj45yWGLbsO7W0v"
                keyAlias = "alias"
                keyPassword = storePassword
            }
        }
        if (releaseKeystorePath != null &&
            releaseStorePassword != null &&
            releaseKeyAlias != null &&
            releaseKeyPassword != null
        ) {
            create("formalRelease") {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("formalRelease")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        create("coexist") {
            // Release-grade optimization (non-debuggable + R8 + resource shrinking)
            // with upstream GitHub key confined to the coexistence build.
            initWith(getByName("release"))
            signingConfig = signingConfigs.findByName("termuxGithub")
            matchingFallbacks += "release"
            buildConfigField("boolean", "COEXIST_BUILD", "true")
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
        buildConfig = true
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        // Termux intentionally targets API 28 for W^X native binary execution on Android 10+.
        disable += "ExpiredTargetSdkVersion"
    }
}

tasks.configureEach {
    if (name == "preCoexistBuild") {
        doFirst {
            check(termuxGithubKey != null && file(termuxGithubKey).isFile) {
                "Set TERMUX_X_COEXIST_KEYSTORE to the pinned Termux GitHub dev_keystore.jks."
            }
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("com.termux.termux-app:terminal-view:$termuxRevision")
    implementation("com.termux.termux-app:terminal-emulator:$termuxRevision")
    implementation("com.google.guava:listenablefuture:9999.0-empty-to-avoid-conflict-with-guava")
    implementation("com.termux.termux-app:termux-shared:$termuxRevision")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

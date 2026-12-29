plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.goldai.analyst"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.goldai.analyst.test"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.1-test"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures { compose = true }
}

android {
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                // Robolectric downloads android-all jars at test runtime; steer it to Google's
                // official Central mirror because repo.maven.apache.org 429-limits some IPs
                // (Gradle already uses the same mirror fallback in settings.gradle.kts).
                test.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
                test.systemProperty("robolectric.dependency.repo.id", "maven-central-gcs-mirror")
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Signal journal persistence (approved decision C): Room replaces the JSON-only store.
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
    // Real org.json implementation for unit tests; the android.jar stub throws on use.
    testImplementation("org.json:json:20240303")
    // Robolectric lets the Room-backed journal store run REAL database tests on the JVM.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
}

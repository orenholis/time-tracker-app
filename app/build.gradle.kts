plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val configuredApi = providers.gradleProperty("apiBaseUrl").orNull
val apiUrl = configuredApi ?: "http://10.0.2.2:8080/api/"

require(apiUrl.endsWith("/")) { "apiBaseUrl musí končit lomítkem" }

require(apiUrl.startsWith("http://") || apiUrl.startsWith("https://")) {
    "apiBaseUrl musí být HTTP(S) URL"
}

android {
    namespace = "cz.trexify.timetracker"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "cz.trexify.timetracker"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField(
            "String",
            "API_BASE_URL",
            "\"${apiUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"",
        )
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

tasks
    .matching { it.name == "preReleaseBuild" }
    .configureEach {
        doFirst {
            require(configuredApi?.startsWith("https://") == true) {
                "Release vyžaduje -PapiBaseUrl=https://…/api/"
            }
        }
    }

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    systemProperty("mockApiUrl", providers.gradleProperty("mockApiUrl").getOrElse(""))
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.03.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.9")
    implementation("androidx.datastore:datastore-preferences:1.1.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.1")
}

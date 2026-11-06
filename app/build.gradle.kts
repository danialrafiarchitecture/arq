plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
}
android {
    namespace = "com.ledgerai.personal"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.ledgerai.personal"
        minSdk = 28
        targetSdk = 35
        manifestPlaceholders["appLabel"]="arq."
        versionCode = 19
        versionName = "0.3.0.7"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true; buildConfig = true }
    bundle { language { enableSplit=false } } // Both UI languages remain available offline.
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    // Prefer the user's existing debug key so locally delivered APKs remain upgrade-compatible.
    signingConfigs.getByName("debug") {
        val existingKey = providers.gradleProperty("arqDebugKeystore").orNull?.let(::file)
            ?: file("${System.getProperty("user.home")}/.android/debug.keystore")
        if (existingKey.exists()) {
            storeFile = existingKey
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    // Keep source metadata compatible with the existing Room processor; the 2.2
    // compiler can still consume LiteRT-LM's Kotlin 2.2 library metadata.
    kotlinOptions { jvmTarget = "17"; languageVersion = "2.0"; apiVersion = "2.0" }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    testBuildType=providers.gradleProperty("arqTestBuildType").orElse("debug").get()
    buildTypes {
        release { isMinifyEnabled = false }
        create("deviceTest") {
            initWith(getByName("debug"))
            applicationIdSuffix=".benchmark"
            manifestPlaceholders["appLabel"]="arq. Benchmark"
            versionNameSuffix="-benchmark"
            matchingFallbacks+=listOf("debug")
        }
    }
}
kapt { arguments { arg("room.schemaLocation", "$projectDir/schemas") } }
dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    kapt("androidx.room:room-compiler:2.7.2")
    implementation("net.zetetic:sqlcipher-android:4.9.0@aar")
    implementation("androidx.sqlite:sqlite-ktx:2.4.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("androidx.biometric:biometric:1.1.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    // Compose's older transitive Espresso reflects InputManager.getInstance, removed on API37.
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.room:room-testing:2.7.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

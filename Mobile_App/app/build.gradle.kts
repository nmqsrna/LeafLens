plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.leaflens.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.leaflens.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

dependencies {

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)

    implementation("androidx.viewpager2:viewpager2:1.1.0")

    // CameraX (live camera preview, frame analysis, photo capture)
    val cameraxVersion = "1.3.4"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // OkHttp: sends images to the Flask server
    implementation("com.squareup.okhttp3:okhttp:4.12.0")


    // Firebase (Authentication + Firestore)
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    // Guava: provides ListenableFuture for CameraX (needed after adding Firebase)
    implementation("com.google.guava:guava:33.3.1-android")

    //date:23_11_2026
    // Room (local SQLite database)
    val roomVersion = "2.6.1"   // stores Room version in one variable
    implementation("androidx.room:room-runtime:$roomVersion") // main Room library for database operations
    annotationProcessor("androidx.room:room-compiler:$roomVersion") //generates Room database code and checks SQL queries

    // on-device ai model (tensorflow lite, now called LiteRT)
    implementation("com.google.ai.edge.litert:litert:1.0.1")
}
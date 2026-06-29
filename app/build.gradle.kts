plugins {
    id("com.android.application")
}

android {
    namespace = "com.fkeller.oculosregulavel"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fkeller.oculosregulavel"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.1.1"
    }
}

dependencies {
    val cameraXVersion = "1.6.1"

    implementation("androidx.activity:activity-ktx:1.12.1")
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")
    implementation("androidx.core:core-ktx:1.17.0")
}

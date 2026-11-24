plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.lgtm.core.sensors"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 31

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    api(project(":core:model"))
    api(libs.kotlinx.coroutines.android)

    implementation(libs.play.services.location)           // Fused Location Provider (plan 9.3)
    implementation(libs.kotlinx.coroutines.play.services) // Task.await()
}
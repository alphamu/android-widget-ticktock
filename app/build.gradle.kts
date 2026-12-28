plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.alimuzaffar.sample.ticktock"
    compileSdk = property("compileSdk").toString().toInt()

    defaultConfig {
        applicationId = "com.alimuzaffar.sample.ticktock"
        minSdk = property("minSdk").toString().toInt()
        targetSdk = 36
        versionCode = 2
        versionName = property("VERSION_NAME").toString()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":ticktock"))
    implementation(project(":ticktock-compose"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.foundation)
}

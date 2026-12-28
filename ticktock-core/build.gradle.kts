plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

description = "Timing and geometry shared by the TickTock widgets."

android {
    namespace = "com.alimuzaffar.lib.widgets.ticktock.core"
}

dependencies {
    implementation(libs.androidx.annotation)
}

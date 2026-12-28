plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

description = "A circular view that counts down or up."

android {
    namespace = "com.alimuzaffar.lib.widgets.ticktock"
}

dependencies {
    implementation(project(":ticktock-core"))
}

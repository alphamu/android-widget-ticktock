plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
}

description = "A circular composable that counts down or up."

android {
    namespace = "com.alimuzaffar.lib.widgets.ticktock.compose"
}

dependencies {
    // api: its types show up in the signature of TickTock.
    api(libs.compose.ui)
    implementation(project(":ticktock-core"))

    testImplementation(project(":ticktock"))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

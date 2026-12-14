plugins {
    alias(libs.plugins.mediatheq.android.library)
    alias(libs.plugins.mediatheq.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// GitHub Releases: the newest published version of the app, for the update check.
android {
    namespace = "io.github.kentprodan.mediatheq.provider.github"
}

dependencies {
    implementation(projects.core.server)
    implementation(projects.core.network)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}

plugins {
    alias(libs.plugins.mediatheq.android.library)
    alias(libs.plugins.mediatheq.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// OpenSubsonic (Navidrome) provider (ADR 0042, #248).
android {
    namespace = "io.github.kentprodan.mediatheq.provider.subsonic"
}

dependencies {
    implementation(projects.core.server)
    implementation(projects.core.network)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}

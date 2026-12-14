plugins {
    alias(libs.plugins.mediatheq.android.feature)
}

// The home screen widget (owner 2026-12-13), built with Glance (ADR 0057).
android {
    namespace = "io.github.kentprodan.mediatheq.feature.widget"
}

dependencies {
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.androidx.work.runtime)
    implementation(libs.coil.compose)
}

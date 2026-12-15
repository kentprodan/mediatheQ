import io.github.kentprodan.mediatheq.buildlogic.collectLicenseNotices

plugins {
    alias(libs.plugins.mediatheq.android.application)
    alias(libs.plugins.mediatheq.android.hilt)
    alias(libs.plugins.mediatheq.android.screenshot)
    alias(libs.plugins.mediatheq.android.tv)
    alias(libs.plugins.aboutlibraries.android)
}

// The TV app (ADR 0038): its own APK, the shared core, the TV design system; never the phone UI (checked on build).
aboutLibraries {
    offlineMode = true
    // The same license texts as the phone app (ADR 0022).
    collect.configPath = rootProject.file("app/aboutlibraries")
    license {
        strictMode = com.mikepenz.aboutlibraries.plugin.StrictMode.FAIL
        // GPL-3.0-only: the FFmpeg audio decoder (ADR 0054); the app is GPL-3.0-or-later, so the whole ships as 3.0.
        allowedLicenses.addAll("Apache-2.0", "BSD-3-Clause", "MIT", "GPL-3.0-or-later", "GPL-3.0-only")
        additionalLicenses.add("GPL-3.0-or-later")
    }
}

// NOTICE files of the shipped libraries, for the licenses list (#243, ADR 0022), as on the phone.
androidComponents {
    onVariants { collectLicenseNotices(it) }
}

android {
    namespace = "io.github.kentprodan.mediatheq.tv"

    defaultConfig {
        applicationId = "io.github.kentprodan.mediatheq.tv"
        // The release workflow sets both from the tag and its run number; local builds stay 1 / the catalog's name.
        versionCode = providers.environmentVariable("MQ_VERSION_CODE").orNull?.toInt() ?: 1
        versionName =
            providers.environmentVariable("MQ_VERSION_NAME").orNull ?: libs.versions.mediatheqVersionName.get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    implementation(projects.core.designsystemTv)
    implementation(projects.core.uiTv)
    // The shared core (ADR 0038): one repository layer and provider for both apps.
    implementation(projects.core.common)
    implementation(projects.core.navigation)
    implementation(projects.core.data)
    implementation(projects.core.network)
    implementation(projects.core.server)
    implementation(projects.core.datastore)
    implementation(projects.core.database)
    implementation(projects.core.playback)
    // The download cache the player and the sync need (ADR 0038); no Downloads screen on TV 1.
    implementation(projects.core.download)
    implementation(projects.provider.jellyfin)
    implementation(projects.provider.subsonic)
    implementation(projects.provider.lrclib)
    implementation(projects.featureTv.onboarding)
    implementation(projects.featureTv.home)
    implementation(projects.featureTv.library)
    implementation(projects.featureTv.album)
    implementation(projects.featureTv.artist)
    implementation(projects.featureTv.nowplaying)
    implementation(projects.featureTv.search)
    implementation(projects.featureTv.video)
    // Live updates and remote commands follow the app in the foreground (#389).
    implementation(libs.androidx.lifecycle.process)
    // The Google TV home's Continue watching (#386).
    implementation(libs.androidx.tvprovider)
    implementation(projects.featureTv.settings)
    // Covers through the app's OkHttp client (ADR 0013), like the phone.
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.androidx.media3.session)
    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.serialization.json)
}

// LicensesReportTest checks what the release build ships, also when the unit tests run on debug (#243).
tasks.withType<Test>().configureEach {
    val report = layout.buildDirectory.file("generated/aboutLibraries/release/res/raw/aboutlibraries.json")
    val license = rootProject.file("LICENSE")
    val notices = layout.buildDirectory.file("generated/res/collectReleaseLicenseNotices/raw/license_notices.json")
    dependsOn("prepareLibraryDefinitionsRelease", "collectReleaseLicenseNotices")
    inputs.file(report).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(notices).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(license).withPathSensitivity(PathSensitivity.RELATIVE)

    // Relative to the module, the tests' working directory: absolute paths would tie the build cache to this machine.
    fun relative(file: File) = file.relativeTo(projectDir).invariantSeparatorsPath
    systemProperty("mediatheq.licensesReport", relative(report.get().asFile))
    systemProperty("mediatheq.license", relative(license))
    systemProperty("mediatheq.licenseNotices", relative(notices.get().asFile))
}

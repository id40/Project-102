plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
}

// Keep Gradle build outputs outside OneDrive to prevent file-locking during builds
subprojects {
    layout.buildDirectory.set(
        file("${System.getenv("LOCALAPPDATA") ?: System.getProperty("java.io.tmpdir")}/TrinetraBuild/${project.name}")
    )
}

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ktlint)
}

subprojects {
    apply(
        plugin =
            rootProject.libs.plugins.ktlint
                .get()
                .pluginId,
    )

    ktlint {
        android.set(true)
        // Generated sources (R.kt, BuildConfig, KSP output) are never linted.
        filter {
            exclude { it.file.path.contains("${layout.buildDirectory.get()}") }
        }
    }
}

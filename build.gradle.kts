plugins {
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.dokka) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ktlint)
    alias(libs.plugins.maven.publish) apply false
}

ktlint {
    version.set(libs.versions.ktlint)
}

// The modules check themselves. The scripts of the root and build-logic, a build of its own, are checked from here.
tasks.check { dependsOn(tasks.ktlintCheck) }
tasks.ktlintCheck { dependsOn(gradle.includedBuild("build-logic").task(":convention:ktlintCheck")) }
tasks.ktlintFormat { dependsOn(gradle.includedBuild("build-logic").task(":convention:ktlintFormat")) }

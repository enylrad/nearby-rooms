package buildlogic

import org.gradle.api.Project
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

/** The iPhones and iPads of today, and the simulator of a Mac with Apple silicon. */
internal fun KotlinMultiplatformExtension.iosTargets(project: Project) {
    iosArm64()
    iosSimulatorArm64()
    // A klib remembers where each source file was. Relative to the repository, that says nothing about the computer
    // that built it.
    targets.withType<KotlinNativeTarget>().configureEach {
        compilerOptions { freeCompilerArgs.add("-Xklib-relative-path-base=${project.rootDir.absolutePath}") }
    }
}

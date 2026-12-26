package buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeCompile

/**
 * The sample as Xcode gets it: a framework with the screens and the radio. It depends on the module that binds Google's
 * library, so only a Mac builds it, and it has no tests: see docs/adr/0003.
 */
class SampleIosConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        pluginManager.apply("org.jetbrains.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        configureKtlint()
        configureDetekt()

        extensions.configure<KotlinMultiplatformExtension> {
            compilerOptions { refuseWarnings() }
            iosTargets(target)
            targets.withType<KotlinNativeTarget>().configureEach {
                binaries.framework {
                    baseName = FRAMEWORK_NAME
                    // Google's classes are looked for when Xcode links the app, which is where its package is.
                    isStatic = true
                    binaryOption("bundleId", FRAMEWORK_ID)
                }
            }
            sourceSets.iosMain.dependencies {
                implementation(libs.lib("compose-runtime"))
                implementation(libs.lib("compose-ui"))
            }
        }
        compileOnlyForEachTarget()
        leaveReleaseOutOfAssemble()
    }

    /**
     * Kotlin also compiles the code the two targets share by itself, for whoever depends on the module, and nobody
     * does. There it finds the libraries that Compose copies from AndroidX twice, and warns. The same code is compiled
     * for each target, where a warning of its own is still an error.
     */
    private fun Project.compileOnlyForEachTarget() = tasks.withType<KotlinNativeCompile>().configureEach {
        if (name.endsWith("KotlinMetadata")) enabled = false
    }

    /**
     * A release framework takes minutes to link, and `assemble` runs before every push. Xcode asks by its name for the
     * one it needs, so `assemble` only makes the debug ones, which are enough to know that the framework links.
     */
    private fun Project.leaveReleaseOutOfAssemble() = tasks.named("assemble") {
        setDependsOn(dependsOn.filterNot { it is TaskProvider<*> && it.name.startsWith("linkRelease") })
    }

    private companion object {
        /** What Swift imports. */
        const val FRAMEWORK_NAME = "Sample"

        /** Not the one of the app: Apple asks for each of them to be different. */
        const val FRAMEWORK_ID = "es.enylrad.nearbyrooms.sample.framework"
    }
}

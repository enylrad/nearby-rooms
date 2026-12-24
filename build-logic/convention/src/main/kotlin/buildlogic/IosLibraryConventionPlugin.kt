package buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A module for iOS alone, which binds a library of Apple's platforms. Only a Mac can read the headers of such a
 * library, so only a Mac builds the module: on any other computer its code is checked for style and nothing more.
 */
class IosLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        configureKtlint()
        configureDetekt()

        extensions.configure<KotlinMultiplatformExtension> {
            explicitApi()
            compilerOptions { refuseWarnings() }
            iosTargets(target)
        }
    }
}

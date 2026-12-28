package buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

/**
 * A library for Android and iOS, and for the JVM without a radio. It keeps a promise to the apps that use it: what is
 * public, and its shape.
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        configureKmpModule {
            compileSdk = libs.intVersion("compileSdk")
            // Left alone, the AAR asks an app for the compileSdk of the library itself.
            aarMetadata { minCompileSdk = libs.intVersion("minCompileSdk") }
        }

        extensions.configure<KotlinMultiplatformExtension> {
            // An app whose shared code also compiles for the JVM, to test it there, can depend on the library from it.
            jvm {
                compilerOptions {
                    jvmTarget.set(LOWEST_JVM)
                }
            }
            // What an app can use is said on purpose: a declaration is public only where it is written so.
            explicitApi()
            // `check` compares what an app compiles against with the files in `api/`: see CLAUDE.md.
            @OptIn(ExperimentalAbiValidation::class)
            abiValidation()
        }
    }
}

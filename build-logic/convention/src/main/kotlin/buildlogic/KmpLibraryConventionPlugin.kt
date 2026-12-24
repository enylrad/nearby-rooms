package buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

/** A module for Android and iOS. Its common tests run on this computer's JVM and, on a Mac, on the iOS simulator. */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        pluginManager.apply("com.android.kotlin.multiplatform.library")
        // Without it, lint never looks at a multiplatform module.
        pluginManager.apply("com.android.lint")
        configureKtlint()
        configureDetekt("detektMainAndroid", "detektHostTestAndroid")

        extensions.configure<KotlinMultiplatformExtension> {
            // What an app can use is said on purpose: a declaration is public only where it is written so.
            explicitApi()
            compilerOptions { refuseWarnings() }

            extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                compileSdk = libs.intVersion("compileSdk")
                minSdk = libs.intVersion("minSdk")
                // Left alone, the AAR asks an app for the compileSdk of the library itself.
                aarMetadata { minCompileSdk = libs.intVersion("minCompileSdk") }
                // Lower than the JVM of the build, on purpose: many apps still target 11, and an app can't inline the
                // functions of a library built for a higher JVM than its own.
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_11)
                }
                withHostTestBuilder {}
                lint { refuseWarnings() }
            }

            iosArm64()
            iosSimulatorArm64()
            // A klib remembers where each source file was. Relative to the repository, that says nothing about the
            // computer that built it.
            targets.withType<KotlinNativeTarget>().configureEach {
                compilerOptions { freeCompilerArgs.add("-Xklib-relative-path-base=${rootDir.absolutePath}") }
            }

            // The clock of the tests is experimental, and there is no other way to move it.
            sourceSets.matching { sourceSet -> sourceSet.name.endsWith("Test") }.configureEach {
                languageSettings.optIn("kotlinx.coroutines.ExperimentalCoroutinesApi")
            }
            sourceSets.commonTest.dependencies {
                implementation(libs.lib("kotlin-test"))
                implementation(libs.lib("kotlinx-coroutines-test"))
            }
        }
    }
}

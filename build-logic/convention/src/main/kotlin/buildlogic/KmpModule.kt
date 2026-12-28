package buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Lower than the JVM of the build, on purpose: many apps still target 11, and an app can't inline the functions of a
 * library built for a higher JVM than its own.
 */
internal val LOWEST_JVM = JvmTarget.JVM_11

/**
 * What every module for Android and iOS has: its checks, and common tests that run on this computer's JVM and, on a
 * Mac, on the iOS simulator. [configureAndroid] adds what only that module asks of its Android target.
 */
internal fun Project.configureKmpModule(configureAndroid: KotlinMultiplatformAndroidLibraryTarget.() -> Unit) {
    pluginManager.apply("org.jetbrains.kotlin.multiplatform")
    pluginManager.apply("com.android.kotlin.multiplatform.library")
    // Without it, lint never looks at a multiplatform module.
    pluginManager.apply("com.android.lint")
    configureKtlint()
    configureDetekt("detektMainAndroid", "detektHostTestAndroid")

    extensions.configure<KotlinMultiplatformExtension> {
        compilerOptions { refuseWarnings() }

        extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
            minSdk = libs.intVersion("minSdk")
            compilerOptions {
                jvmTarget.set(LOWEST_JVM)
            }
            withHostTestBuilder {}
            lint { refuseWarnings() }
            configureAndroid()
        }

        iosTargets(this@configureKmpModule)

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

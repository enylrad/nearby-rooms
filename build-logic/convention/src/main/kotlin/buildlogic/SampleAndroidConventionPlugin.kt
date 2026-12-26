package buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/** The sample as an Android app: what is installed on a phone to try the library between real ones. */
class SampleAndroidConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        configureKtlint()
        configureDetekt("detektDebug")

        extensions.configure<ApplicationExtension> {
            compileSdk { sampleVersionOf(libs) }
            defaultConfig {
                minSdk = libs.intVersion("minSdk")
                targetSdk = libs.intVersion("sampleTargetSdk")
                // The sample is never released: it has the version of the library it was built with.
                versionCode = 1
                versionName = providers.gradleProperty("VERSION_NAME").get()
            }
            compileOptions.sourceCompatibility = JavaVersion.VERSION_11
            compileOptions.targetCompatibility = JavaVersion.VERSION_11
            buildFeatures.compose = true
            lint.refuseWarnings()
        }
        extensions.configure<KotlinAndroidProjectExtension> {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_11)
                refuseWarnings()
            }
        }
    }
}

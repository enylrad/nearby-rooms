package buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * What the sample has on every platform: its screens, in Compose, and what they show. It is no library: nothing of it
 * is published, so it promises nothing to anybody.
 */
class SampleSharedConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        configureKmpModule {
            compileSdk { sampleVersionOf(libs) }
        }
        pluginManager.apply("org.jetbrains.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        extensions.configure<KotlinMultiplatformExtension> {
            // The bar at the top of a screen and the sheet that comes up from below are still experimental in Material.
            sourceSets.configureEach { languageSettings.optIn("androidx.compose.material3.ExperimentalMaterial3Api") }
            sourceSets.commonMain.dependencies {
                implementation(libs.lib("compose-runtime"))
                implementation(libs.lib("compose-foundation"))
                implementation(libs.lib("compose-material3"))
                implementation(libs.lib("compose-ui"))
                implementation(libs.lib("compose-ui-tooling-preview"))
                implementation(libs.lib("androidx-navigationevent-compose"))
            }
        }

        // Android Studio draws the previews of shared code with it. It does not reach the app.
        dependencies.add("androidRuntimeClasspath", libs.lib("compose-ui-tooling"))
        Unit
    }
}

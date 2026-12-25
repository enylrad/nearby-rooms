import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.buildlogic.ios.library)
    alias(libs.plugins.dokka)
    alias(libs.plugins.maven.publish)
}

kotlin {
    targets.withType<KotlinNativeTarget>().configureEach {
        compilations.named("main") {
            // Its definition is `src/nativeInterop/cinterop/nearbyCoreAdapter.def`, where Kotlin looks for it.
            cinterops.create("nearbyCoreAdapter") {
                includeDirs(layout.projectDirectory.dir("src/nativeInterop/cinterop/google-nearby"))
            }
        }
    }

    sourceSets {
        iosMain.dependencies {
            // The radio is given to an `IosNearbyLink`, so whoever adds this module names the types of the other.
            api(project(":nearby-rooms"))
        }
    }
}

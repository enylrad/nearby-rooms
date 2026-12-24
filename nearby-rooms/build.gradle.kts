plugins {
    alias(libs.plugins.buildlogic.kmp.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.dokka)
    alias(libs.plugins.maven.publish)
}

kotlin {
    android {
        namespace = "es.enylrad.nearbyrooms"
    }

    sourceSets {
        commonMain.dependencies {
            // Their types are in the public API (`Flow`, `CoroutineScope`, the serializer of a `Profile`), so an app
            // gets them with the library. The rest stays out of what an app compiles against.
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.core)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.play.services.nearby)
        }
    }
}

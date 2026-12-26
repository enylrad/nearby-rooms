plugins {
    alias(libs.plugins.buildlogic.sample.shared)
}

kotlin {
    android {
        namespace = "es.enylrad.nearbyrooms.sample"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":nearby-rooms"))
        }
    }
}

plugins {
    alias(libs.plugins.buildlogic.sample.android)
}

android {
    namespace = "es.enylrad.nearbyrooms.sample.android"

    defaultConfig {
        applicationId = "es.enylrad.nearbyrooms.sample"
    }
}

dependencies {
    implementation(project(":nearby-rooms"))
    implementation(project(":sample:shared"))
    implementation(libs.androidx.activity.compose)
}

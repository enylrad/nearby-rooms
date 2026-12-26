plugins {
    alias(libs.plugins.buildlogic.sample.ios)
}

kotlin {
    sourceSets {
        iosMain.dependencies {
            implementation(project(":nearby-rooms-ios-radio"))
            implementation(project(":sample:shared"))
        }
    }
}

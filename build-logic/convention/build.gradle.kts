import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
    alias(libs.plugins.ktlint)
}

group = "buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

ktlint {
    version.set(libs.versions.ktlint)
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.detekt.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.ktlint.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("iosLibrary") {
            id = "buildlogic.ios.library"
            implementationClass = "buildlogic.IosLibraryConventionPlugin"
        }
        register("kmpLibrary") {
            id = "buildlogic.kmp.library"
            implementationClass = "buildlogic.KmpLibraryConventionPlugin"
        }
        register("sampleAndroid") {
            id = "buildlogic.sample.android"
            implementationClass = "buildlogic.SampleAndroidConventionPlugin"
        }
        register("sampleIos") {
            id = "buildlogic.sample.ios"
            implementationClass = "buildlogic.SampleIosConventionPlugin"
        }
        register("sampleShared") {
            id = "buildlogic.sample.shared"
            implementationClass = "buildlogic.SampleSharedConventionPlugin"
        }
    }
}

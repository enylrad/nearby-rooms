package buildlogic

import com.android.build.api.dsl.CompileSdkSpec
import org.gradle.api.artifacts.VersionCatalog

/** The Android the sample compiles against: the one of the library, in the minor version Compose asks for. */
internal fun CompileSdkSpec.sampleVersionOf(libs: VersionCatalog) {
    version = release(libs.intVersion("compileSdk")) {
        minorApiLevel = libs.intVersion("sampleCompileSdkMinor")
    }
}

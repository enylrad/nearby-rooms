package buildlogic

import com.android.build.api.dsl.Lint
import org.jetbrains.kotlin.gradle.dsl.KotlinCommonCompilerOptions

/** The Kotlin compiler refuses any warning, including its extra ones: an unused variable is only reported there. */
internal fun KotlinCommonCompilerOptions.refuseWarnings() {
    allWarningsAsErrors.set(true)
    extraWarnings.set(true)
}

/** Android Lint refuses any warning, except what only says that something newer exists. */
internal fun Lint.refuseWarnings() {
    warningsAsErrors = true
    // They depend on the day, on what this computer has installed or on what Google Play says of a library, and not on
    // the change: as errors, they would stop a pull request that did nothing wrong.
    informational += listOf(
        "AndroidGradlePluginVersion",
        "GradleDependency",
        "NewerVersionAvailable",
        "OldTargetApi",
        "OutdatedLibrary",
        "PlaySdkIndexDeprecated",
        "PlaySdkIndexGenericIssues",
    )
}

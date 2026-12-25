package buildlogic

import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import java.util.concurrent.atomic.AtomicBoolean

/**
 * detekt looks for complexity and common mistakes on `check`: its default rules, with the changes in
 * `config/detekt/detekt.yml`.
 *
 * The `detekt` task reads every source set but skips the rules that need to know types. [typedTasks] are the ones that
 * compile the code and run those rules too.
 */
internal fun Project.configureDetekt(vararg typedTasks: String) {
    pluginManager.apply("dev.detekt")
    extensions.configure<DetektExtension> {
        buildUponDefaultConfig.set(true)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        // By default it only looks at `src/main` and `src/test`, which a multiplatform module does not have.
        source.setFrom("src")
    }
    // What the tools generate is part of a compilation, but nobody writes it.
    val generated = layout.buildDirectory.get().asFile
    tasks.withType<Detekt>().configureEach {
        exclude { it.file.startsWith(generated) }
        refuseCompilerErrors()
    }
    tasks.named("check") { dependsOn(*typedTasks) }
}

/** What detekt prints when it could not compile some of the code it is about to judge. */
private const val COMPILER_ERRORS_NOTICE = "compiler errors found during analysis"

private const val COMPILER_ERRORS_HELP =
    "detekt could not compile this code. With `debug.set(true)` in Detekt.kt it says what it did not understand."

/**
 * Fails the task when detekt could not compile the code. By itself it says so in one line and goes on, with the rules
 * that need to know types blind to whatever it did not understand.
 *
 * It knows no compiler plugin, so what a plugin generates is what it usually can't compile: write
 * `Json.encodeToString<T>(value)`, which the library declares, and not `T.serializer()`, which the plugin adds.
 */
private fun Detekt.refuseCompilerErrors() {
    val couldNotCompile = AtomicBoolean(false)
    doFirst {
        logging.addStandardOutputListener { if (COMPILER_ERRORS_NOTICE in it) couldNotCompile.set(true) }
        logging.addStandardErrorListener { if (COMPILER_ERRORS_NOTICE in it) couldNotCompile.set(true) }
    }
    doLast {
        if (couldNotCompile.get()) throw GradleException(COMPILER_ERRORS_HELP)
    }
}

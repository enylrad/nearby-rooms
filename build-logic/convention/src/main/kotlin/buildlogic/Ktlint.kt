package buildlogic

import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jlleitschuh.gradle.ktlint.KtlintExtension
import org.jlleitschuh.gradle.ktlint.tasks.KtLintCheckTask

/** ktlint checks the code style on `check`; `ktlintFormat` fixes it. The rules live in `.editorconfig`. */
internal fun Project.configureKtlint() {
    pluginManager.apply("org.jlleitschuh.gradle.ktlint")
    extensions.configure<KtlintExtension> {
        version.set(libs.version("ktlint"))
        val generated = layout.buildDirectory.get().asFile
        filter { exclude { it.file.startsWith(generated) } }
    }
    // After a failure it looks at everything again. By itself it only looks at what changed, and it goes on refusing a
    // file that was deleted.
    val reports = layout.buildDirectory.dir("reports/ktlint").get().asFileTree.matching { include("*Check/*.txt") }
    tasks.withType<KtLintCheckTask>().configureEach {
        outputs.upToDateWhen { reports.none { it.length() > 0 } }
    }
}

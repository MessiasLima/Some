package dev.appoutlet.some.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Fails when [actualDump] differs from the committed [referenceDump].
 */
@DisableCachingByDefault(because = "Verification task without outputs")
abstract class AndroidAbiCheckTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val actualDump: RegularFileProperty

    /** The committed dump. A file collection rather than a file property, so a missing dump is reported clearly. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val referenceDump: ConfigurableFileCollection

    /** Path of the committed dump relative to the root project, used in failure messages. */
    @get:Input
    abstract val referenceDumpPath: Property<String>

    @TaskAction
    fun check() {
        val reference = referenceDump.singleFile
        val fix = "If the change is intended, run './gradlew updateKotlinAbi' and commit the updated dump."

        if (!reference.isFile) {
            throw GradleException("Expected the public API dump '${referenceDumpPath.get()}' to exist. $fix")
        }

        val expectedLines = reference.readLines()
        val actualLines = actualDump.get().asFile.readLines()
        if (expectedLines == actualLines) return

        val removed = expectedLines - actualLines.toSet()
        val added = actualLines - expectedLines.toSet()
        val diff = (removed.map { "- $it" } + added.map { "+ $it" }).joinToString("\n")

        throw GradleException(
            "The public API differs from '${referenceDumpPath.get()}'. $fix\n\n$diff"
        )
    }
}

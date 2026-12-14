package dev.appoutlet.some.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.workers.WorkerExecutor
import javax.inject.Inject

/**
 * Writes the public ABI of the compiled classes in [jars] and [directories] to [dumpFile].
 *
 * The dump runs in a worker with an isolated classloader, so the ABI tools (and the ASM / Kotlin metadata versions
 * they bring) never clash with the versions AGP loads into the build.
 */
@CacheableTask
abstract class AndroidAbiDumpTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val jars: ListProperty<RegularFile>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val directories: ListProperty<Directory>

    @get:Classpath
    abstract val abiToolsClasspath: ConfigurableFileCollection

    @get:OutputFile
    abstract val dumpFile: RegularFileProperty

    @get:Inject
    abstract val workerExecutor: WorkerExecutor

    @TaskAction
    fun dump() {
        workerExecutor
            .classLoaderIsolation { it.classpath.from(abiToolsClasspath) }
            .submit(AbiDumpWorkAction::class.java) { parameters ->
                parameters.inputFiles.from(jars, directories)
                parameters.dumpFile.set(dumpFile)
            }
    }
}

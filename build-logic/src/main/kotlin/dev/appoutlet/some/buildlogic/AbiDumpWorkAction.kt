package dev.appoutlet.some.buildlogic

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.workers.WorkAction
import org.gradle.workers.WorkParameters
import org.jetbrains.kotlin.abi.tools.AbiFilters
import org.jetbrains.kotlin.abi.tools.AbiTools
import java.io.File

/**
 * Prints a JVM ABI dump with `org.jetbrains.kotlin:abi-tools`, the engine behind KGP's ABI validation, so the dump
 * format matches the one KGP writes for the JVM modules.
 */
abstract class AbiDumpWorkAction : WorkAction<AbiDumpWorkAction.Parameters> {
    interface Parameters : WorkParameters {
        val inputFiles: ConfigurableFileCollection
        val dumpFile: RegularFileProperty
    }

    override fun execute() {
        // AbiTools accepts class files and jars, so expand class directories into their class files.
        val classFiles = parameters.inputFiles.files
            .flatMap { file -> if (file.isDirectory) file.classFiles() else listOf(file) }
            .filter { it.isFile }
            .sortedBy { it.path }

        val dumpFile = parameters.dumpFile.get().asFile
        dumpFile.parentFile.mkdirs()
        dumpFile.bufferedWriter().use { writer ->
            AbiTools.getInstance().printJvmDump(writer, classFiles, AbiFilters.EMPTY)
        }
    }

    private fun File.classFiles(): List<File> =
        walk().filter { it.isFile && it.extension == "class" }.toList()
}

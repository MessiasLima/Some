package dev.appoutlet.some.buildlogic

import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import com.android.build.api.variant.ScopedArtifacts
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.Copy
import org.gradle.language.base.plugins.LifecycleBasePlugin

/**
 * Public API (ABI) validation for an Android library that uses AGP's built-in Kotlin.
 *
 * KGP's `abiValidation` does not pick up the compilations of AGP's built-in Kotlin, so this plugin registers the
 * same tasks as KGP does for the JVM modules, backed by the same `org.jetbrains.kotlin:abi-tools` engine:
 *
 * - `checkKotlinAbi` fails when the release variant's public API differs from `api/<project>.api`
 *   (also wired into `check`).
 * - `updateKotlinAbi` overwrites `api/<project>.api` with the current public API.
 */
class AndroidAbiValidationPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.withPlugin("com.android.library") { configure(project) }
    }

    private fun configure(project: Project) {
        val dumpFileName = "${project.name}.api"
        val referenceDir = project.layout.projectDirectory.dir(REFERENCE_DIR)
        val abiToolsClasspath = project.configurations.detachedConfiguration(abiToolsDependency(project))

        val dumpTask = project.tasks.register(DUMP_TASK, AndroidAbiDumpTask::class.java) { task ->
            task.description = "Dumps the public ABI of the release variant into the build directory."
            task.abiToolsClasspath.from(abiToolsClasspath)
            task.dumpFile.set(project.layout.buildDirectory.file("kotlin/abi/$dumpFileName"))
        }

        val androidComponents = project.extensions.getByType(LibraryAndroidComponentsExtension::class.java)
        androidComponents.onVariants(androidComponents.selector().withBuildType(RELEASE_BUILD_TYPE)) { variant ->
            variant.artifacts.forScope(ScopedArtifacts.Scope.PROJECT)
                .use(dumpTask)
                .toGet(ScopedArtifact.CLASSES, AndroidAbiDumpTask::jars, AndroidAbiDumpTask::directories)
        }

        val checkTask = project.tasks.register(CHECK_TASK, AndroidAbiCheckTask::class.java) { task ->
            task.group = LifecycleBasePlugin.VERIFICATION_GROUP
            task.description = "Checks that the public ABI of the release variant matches $REFERENCE_DIR/$dumpFileName."
            task.actualDump.set(dumpTask.flatMap { it.dumpFile })
            task.referenceDump.from(referenceDir.file(dumpFileName))
            task.referenceDumpPath.set("${project.projectDir.name}/$REFERENCE_DIR/$dumpFileName")
        }

        project.tasks.register(UPDATE_TASK, Copy::class.java) { task ->
            task.description = "Writes the public ABI of the release variant to $REFERENCE_DIR/$dumpFileName."
            task.from(dumpTask.flatMap { it.dumpFile })
            task.into(referenceDir)
        }

        project.tasks.named(LifecycleBasePlugin.CHECK_TASK_NAME) { it.dependsOn(checkTask) }
    }

    private fun abiToolsDependency(project: Project) =
        project.extensions.getByType(VersionCatalogsExtension::class.java)
            .named("libs")
            .findLibrary(ABI_TOOLS_LIBRARY)
            .orElseThrow { GradleException("Version catalog 'libs' must declare the '$ABI_TOOLS_LIBRARY' library.") }
            .get()
            .let(project.dependencies::create)

    private companion object {
        const val ABI_TOOLS_LIBRARY = "kotlin-abi-tools"
        const val RELEASE_BUILD_TYPE = "release"
        const val REFERENCE_DIR = "api"

        // Same task names as KGP's ABI validation, so `./gradlew checkKotlinAbi` covers every module.
        const val DUMP_TASK = "internalDumpKotlinAbi"
        const val CHECK_TASK = "checkKotlinAbi"
        const val UPDATE_TASK = "updateKotlinAbi"
    }
}

// Used only by the pull-request workflow's test matrix:
//   ./gradlew test --init-script .github/scripts/test-jdk.init.gradle.kts -PtestJavaVersion=25
// Runs every Test task on the given JDK. Compilation keeps using the JDK 17 toolchain,
// so the bytecode is the same as in a normal build.
allprojects {
    val testJavaVersion = providers.gradleProperty("testJavaVersion")

    tasks.withType<Test>().configureEach {
        val toolchains = project.extensions.getByType<JavaToolchainService>()
        javaLauncher.set(
            toolchains.launcherFor {
                languageVersion.set(testJavaVersion.map { JavaLanguageVersion.of(it) })
            }
        )

        val launcher = javaLauncher
        doFirst {
            logger.lifecycle("$path running on JDK ${launcher.get().metadata.javaRuntimeVersion}")
        }
    }
}

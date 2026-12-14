plugins {
    `java-gradle-plugin`
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // Provided at runtime by AGP, which the consuming build already has on its classpath.
    compileOnly(libs.android.gradle.api)
    // Provided at runtime by the isolated worker classpath (see AndroidAbiDumpTask).
    compileOnly(libs.kotlin.abi.tools.api)
}

gradlePlugin {
    plugins {
        register("androidAbiValidation") {
            id = "dev.appoutlet.some.android-abi-validation"
            implementationClass = "dev.appoutlet.some.buildlogic.AndroidAbiValidationPlugin"
        }
    }
}

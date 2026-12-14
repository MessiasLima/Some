import kotlinx.kover.gradle.aggregation.settings.dsl.minBound
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

pluginManagement {
    includeBuild("build-logic")

    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        maven("https://plugins.gradle.org/m2/")
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("org.jetbrains.kotlinx.kover.aggregation") version "0.9.11"
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "Some"

include(":core")
include(":android")
include(":kotest")
include(":retrofit")
include(":kotlin-fixture")

kover {
    enableCoverage()
    reports {
        verify {
            rule {
                name = "Minimum coverage"
                minBound(95, CoverageUnit.LINE)
                minBound(95, CoverageUnit.INSTRUCTION)
                minBound(90, CoverageUnit.BRANCH)
            }
        }
    }
}

import com.adarshr.gradle.testlogger.theme.ThemeType
import org.gradle.plugin.compatibility.compatibility

plugins {
    `java-gradle-plugin`
    alias(libs.plugins.gradlePublish)
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.testLogger)
}

repositories {
    mavenCentral()
}

testing {
    suites {
        val test =
            named<JvmTestSuite>("test") {
                useKotlinTest("2.4.0")
            }

        val functionalTest =
            register<JvmTestSuite>("functionalTest") {
                useKotlinTest("2.4.0")

                dependencies {
                    implementation(project())
                }

                targets {
                    all {
                        // This test suite should run after the built-in test suite has run its tests
                        testTask.configure { shouldRunAfter(test) }
                    }
                }
            }
    }
}

gradlePlugin {
    val roseau =
        plugins.create("roseau") {
            id = "io.github.rahulsom.roseau"
            implementationClass = "com.github.rahulsom.RoseauPlugin"
            displayName = "Roseau Plugin"
            description = "Analyzes binary compatibility of Java libraries using Roseau."
            tags.set(mutableSetOf("roseau", "binary-compatibility", "java"))
            compatibility {
                features {
                    configurationCache = true
                }
            }
        }
    website.set("https://github.com/rahulsom/roseau-plugin")
    vcsUrl.set("https://github.com/rahulsom/roseau-plugin.git")
}

gradlePlugin.testSourceSets.add(sourceSets["functionalTest"])

tasks.named<Task>("check") {
    dependsOn(testing.suites.named("functionalTest"))
}

dependencies {
    testImplementation(libs.assertj)
    "functionalTestImplementation"(libs.assertj)
}

testlogger {
    theme = ThemeType.MOCHA
}

listOf("final", "candidate").forEach { taskName ->
    rootProject.tasks.named(taskName).configure {
        dependsOn(tasks.named("publishPlugins"))
    }
}

tasks.named("publishPlugins").configure {
    mustRunAfter("check")
}

// Package the catalog version so consuming builds do not need our version catalog.
val roseauVersion = libs.roseau.cli.map { it.versionConstraint.requiredVersion }

tasks.processResources {
    val version = roseauVersion.get()
    inputs.property("roseauVersion", version)
    filesMatching("com/github/rahulsom/roseau.properties") {
        expand("roseauVersion" to version)
    }
}

tasks.withType<Test>().configureEach {
    systemProperty("expectedRoseauVersion", roseauVersion.get())
}

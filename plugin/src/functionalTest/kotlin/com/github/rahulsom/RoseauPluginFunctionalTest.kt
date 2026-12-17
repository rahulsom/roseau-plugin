package com.github.rahulsom

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test

class RoseauPluginFunctionalTest {
    @field:TempDir
    lateinit var projectDir: File

    private val buildFile by lazy { projectDir.resolve("build.gradle.kts") }
    private val settingsFile by lazy { projectDir.resolve("settings.gradle.kts") }

    @Test fun `default version is packaged for builds without a version catalog`() {
        settingsFile.writeText("rootProject.name = \"consumer\"")
        buildFile.writeText(
            """
            plugins {
                id("io.github.rahulsom.roseau")
            }
            tasks.register("verifyVersion") {
                doLast {
                    check(roseau.version.get() == "${System.getProperty("expectedRoseauVersion")}")
                    check(configurations["roseau"].dependencies.single().version == roseau.version.get())
                }
            }
            """.trimIndent(),
        )

        GradleRunner
            .create()
            .withPluginClasspath()
            .withProjectDir(projectDir)
            .withArguments("verifyVersion")
            .build()
    }

    @Test fun `roseau runs with a reused configuration cache`() {
        // Set up the test build
        settingsFile.writeText(
            @Language("kotlin")
            """
            rootProject.name = "nothing-java"
            """,
        )
        buildFile.writeText(
            @Language("kotlin")
            """
            plugins {
                id("io.github.rahulsom.roseau")
                id("java")
            }
            repositories {
                mavenCentral()
            }
            group = "com.github.rahulsom"
            """,
        )

        // Run the build
        val runner = GradleRunner.create()
        runner.forwardOutput()
        runner.withPluginClasspath()
        runner.withArguments("roseau", "--configuration-cache", "--configuration-cache-problems=fail")
        runner.withProjectDir(projectDir)
        val firstRun = runner.build()
        assertThat(firstRun.output).contains("Configuration cache entry stored.")

        val secondRun = runner.build()
        assertThat(secondRun.output)
            .contains("Configuration cache entry reused.")
            .contains("Breaking Changes found:")
            .contains("1 (1 binary-breaking, 1 source-breaking)")
            .contains("✗ com.github.rahulsom.nothing.java.Foo TYPE_REMOVED")
            .contains("✗ binary-breaking ✗ source-breaking")
            .contains("→ com/github/rahulsom/nothing/java/Foo.java:-1")
    }
}

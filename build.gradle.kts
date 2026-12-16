/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class CheckSourceFileSizeTask : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val sourceFiles: ConfigurableFileCollection

    @get:Input abstract val maxLines: Property<Int>

    @get:Input abstract val maxBytes: Property<Long>

    @TaskAction
    fun check() {
        data class Violation(val path: String, val lines: Int, val bytes: Long)

        val violations =
            sourceFiles.files
                .mapNotNull { file ->
                    val lineCount = file.useLines { lines -> lines.count() }
                    if (lineCount > maxLines.get() || file.length() > maxBytes.get()) {
                        Violation(
                            path = file.relativeTo(project.rootDir).invariantSeparatorsPath,
                            lines = lineCount,
                            bytes = file.length(),
                        )
                    } else {
                        null
                    }
                }
                .sortedBy(Violation::path)

        if (violations.isNotEmpty()) {
            throw GradleException(
                buildString {
                    appendLine(
                        "Source files must not exceed ${maxLines.get()} lines or " + "${maxBytes.get() / 1024} KiB:",
                    )
                    violations.forEach { violation ->
                        appendLine(
                            "- ${violation.path}: ${violation.lines} lines, " + "${violation.bytes} bytes",
                        )
                    }
                    append("Split each file by responsibility instead of suppressing this check.")
                },
            )
        }
    }
}

plugins {
    base
    id("com.diffplug.spotless") version "8.12.0"
    id("com.mikepenz.aboutlibraries.plugin.android") version "15.3.0" apply false
    id("com.android.application") version "9.5.3" apply false
    // Android modules use AGP's built-in Kotlin, so no separate Kotlin Android plugin is needed.
    // Release runs use the stable CodeQL scanner, which reads Kotlin 2.5 from version 2.27.8 on.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("dev.detekt") version "2.0.0-alpha.8" apply false
}

spotless {
    kotlin {
        target("KritzelGuess/src/**/*.kt")
        licenseHeaderFile(rootProject.file("config/license-header.txt"))
        ktfmt("0.65.1").kotlinlangStyle().configure { it.setMaxWidth(120) }
    }
    kotlinGradle {
        target("*.gradle.kts", "KritzelGuess/*.gradle.kts")
        licenseHeaderFile(rootProject.file("config/license-header.txt"), "(import|plugins|pluginManagement)\\b")
        ktfmt("0.65.1").kotlinlangStyle().configure { it.setMaxWidth(120) }
    }
}

val checkSourceFileSize =
    tasks.register<CheckSourceFileSizeTask>("checkSourceFileSize") {
        group = "verification"
        description = "Rejects human-maintained source files that are too large to review efficiently."
        maxLines.set(500)
        maxBytes.set(64L * 1024L)
        sourceFiles.from(
            fileTree(rootDir) {
                include(
                    "**/*.kt",
                    "**/*.kts",
                    "**/*.java",
                    "**/*.xml",
                    "**/*.gradle",
                    "**/*.properties",
                    "**/*.md",
                    "**/*.py",
                    "**/*.yml",
                    "**/*.yaml",
                    "**/*.toml",
                    "**/*.pro",
                    "**/*.sh",
                    "**/*.bat",
                    "**/*.ps1",
                )
                exclude(
                    "**/.git/**",
                    "**/.idea/**",
                    "**/.gradle/**",
                    "**/.kotlin/**",
                    "**/build/**",
                    "**/.device/**",
                    "**/.signing/**",
                )
            },
        )
    }

tasks.named("check") {
    dependsOn(checkSourceFileSize)
    dependsOn(":KritzelGuess:check")
}

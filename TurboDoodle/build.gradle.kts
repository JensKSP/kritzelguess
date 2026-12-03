/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
import java.util.Properties
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class GenerateDependencyNoticesTask : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val archives: ConfigurableFileCollection

    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val appLicense: RegularFileProperty

    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory = outputDirectory.get().asFile
        directory.deleteRecursively()
        val licenses = directory.resolve("licenses").apply { mkdirs() }
        appLicense.get().asFile.copyTo(licenses.resolve("TurboDoodle-MIT.txt"), overwrite = true)
        val dependencies = licenses.resolve("dependencies").apply { mkdirs() }
        fun collect(input: java.io.InputStream, prefix: String, notices: MutableList<String>) {
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val name = entry.name.substringAfterLast('/').uppercase()
                    if (
                        name.contains("LICENSE") ||
                            name.contains("NOTICE") ||
                            name.contains("COPYING") ||
                            name == "COPYRIGHT"
                    ) {
                        notices += "$prefix${entry.name}\n\n${zip.readBytes().toString(Charsets.UTF_8)}"
                    } else if (entry.name.endsWith(".jar")) {
                        collect(zip.readBytes().inputStream(), "$prefix${entry.name}!/", notices)
                    }
                }
            }
        }
        archives.files
            .sortedBy { it.name }
            .forEach { archive ->
                if (archive.extension in setOf("jar", "aar")) {
                    val notices = mutableListOf<String>()
                    collect(archive.inputStream(), "", notices)
                    if (notices.isNotEmpty()) {
                        dependencies.resolve("${archive.name}.txt").writeText(notices.joinToString("\n\n-----\n\n"))
                    }
                }
            }
    }
}

abstract class GenerateGitBuildInfoTask : DefaultTask() {
    @get:Input abstract val gitCommit: Property<String>
    @get:Input abstract val gitBranch: Property<String>
    @get:Input abstract val gitTag: Property<String>
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        fun escapeXml(value: String) =
            value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
        val output = outputDirectory.file("values/git_info.xml").get().asFile
        output.parentFile.mkdirs()
        output.writeText(
            """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="build_git_hash" translatable="false">${escapeXml(gitCommit.get().take(8))}</string>
    <string name="build_git_branch" translatable="false">${escapeXml(gitBranch.get())}</string>
    <string name="build_git_tag" translatable="false">${escapeXml(gitTag.get())}</string>
</resources>
""",
        )
    }
}

abstract class VerifyPackagedModelsTask : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val apkFile: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val modelAssetsDirectory: DirectoryProperty

    @TaskAction
    fun verify() {
        fun crc32(file: File): Long {
            val checksum = CRC32()
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    checksum.update(buffer, 0, count)
                }
            }
            return checksum.value
        }

        val assetDirectory = modelAssetsDirectory.get().asFile
        val requiredAssets = assetDirectory.walkTopDown().filter(File::isFile).toList()
        check(requiredAssets.any { it.extension == "tflite" }) {
            "No .tflite model assets were found in $assetDirectory"
        }

        ZipFile(apkFile.get().asFile).use { apk ->
            val invalidAssets = requiredAssets.mapNotNull { asset ->
                val relativePath = asset.relativeTo(assetDirectory).invariantSeparatorsPath
                val packagedPath = "assets/ml/$relativePath"
                val entry = apk.getEntry(packagedPath)
                when {
                    entry == null -> "$packagedPath is missing"
                    entry.isDirectory -> "$packagedPath is not a file"
                    entry.size != asset.length() -> "$packagedPath has the wrong size"
                    entry.crc != crc32(asset) -> "$packagedPath does not match its source asset"
                    asset.extension == "tflite" && entry.method != ZipEntry.STORED ->
                        "$packagedPath is compressed and cannot be memory-mapped"
                    else -> null
                }
            }
            check(invalidAssets.isEmpty()) {
                "Release APK model verification failed:\n${invalidAssets.joinToString("\n") { "- $it" }}"
            }
        }
    }
}

plugins {
    id("com.android.application")
    id("com.mikepenz.aboutlibraries.plugin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("dev.detekt")
}

val signingPropertiesFile = rootProject.file("keystore.properties")
val signingProperties =
    Properties().apply {
        if (signingPropertiesFile.isFile) {
            signingPropertiesFile.inputStream().use(::load)
        }
    }

fun gitValue(vararg arguments: String, fallback: String): Provider<String> =
    providers
        .exec {
            commandLine("git", *arguments)
            isIgnoreExitValue = true
        }
        .standardOutput
        .asText
        .map { it.trim().ifEmpty { fallback } }

val gitCommitValue = gitValue("rev-parse", "HEAD", fallback = "unknown")
val gitBranchValue =
    gitValue("rev-parse", "--abbrev-ref", "HEAD", fallback = "unknown").map { if (it == "HEAD") "detached" else it }
val gitTagValue = gitValue("describe", "--tags", "--exact-match", "HEAD", fallback = "untagged")
val generateGitBuildInfo =
    tasks.register<GenerateGitBuildInfoTask>("generateGitBuildInfo") {
        description = "Generates branch, tag, and revision resources without recompiling Kotlin."
        gitCommit.set(gitCommitValue)
        gitBranch.set(gitBranchValue)
        gitTag.set(gitTagValue)
        outputDirectory.set(layout.buildDirectory.dir("generated/gitInfo/res"))
    }

val verifyReleaseModelAssets =
    tasks.register<VerifyPackagedModelsTask>("verifyReleaseModelAssets") {
        group = "verification"
        description = "Verifies that every model asset is present and intact in the release APK."
        dependsOn("packageRelease")
        apkFile.set(layout.buildDirectory.file("outputs/apk/release/TurboDoodle-release.apk"))
        modelAssetsDirectory.set(layout.projectDirectory.dir("src/main/assets/ml"))
    }

detekt {
    config.setFrom(file("config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
}

android {
    namespace = "com.turbodoodle.game"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.turbodoodle.game"
        minSdk = 31
        targetSdk = 37
        versionCode = 6
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signingPropertiesFile.isFile) {
            create("release") {
                storeFile = rootProject.file(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = false
    }

    androidResources.noCompress += "tflite"

    lint {
        abortOnError = true
        warningsAsErrors = true
        // These report newer upstream releases, not defects. With warningsAsErrors
        // they would fail an unchanged commit as soon as a dependency is released.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
    }
}

androidComponents {
    onVariants { variant ->
        val generateNotices =
            tasks.register<GenerateDependencyNoticesTask>(
                "generate${variant.name.replaceFirstChar { it.uppercase() }}DependencyNotices",
            ) {
                description = "Preserves license and NOTICE files from every packaged dependency."
                archives.from(configurations.named("${variant.name}RuntimeClasspath"))
                appLicense.set(rootProject.layout.projectDirectory.file("LICENSE"))
                outputDirectory.set(layout.buildDirectory.dir("generated/dependencyNotices/${variant.name}/assets"))
            }
        variant.sources.assets?.addGeneratedSourceDirectory(
            generateNotices,
            GenerateDependencyNoticesTask::outputDirectory,
        )
        variant.sources.res?.addGeneratedSourceDirectory(
            generateGitBuildInfo,
            GenerateGitBuildInfoTask::outputDirectory,
        )
        variant.outputs.forEach { output ->
            output.outputFileName.set("TurboDoodle-${variant.name}.apk")
        }
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

// Producing an APK is a quality-gated operation, even when assemble is invoked directly.
tasks.configureEach {
    if (name == "check" || name == "assembleDebug" || name == "assembleRelease") {
        dependsOn(rootProject.tasks.named("spotlessCheck"))
    }
    if (name == "check" || name == "detekt") {
        dependsOn(rootProject.tasks.named("checkSourceFileSize"))
    }
    if (name == "assembleDebug") {
        dependsOn(rootProject.tasks.named("checkSourceFileSize"), "detekt", "lintDebug")
    }
    if (name == "assembleRelease") {
        dependsOn(
            rootProject.tasks.named("checkSourceFileSize"),
            verifyReleaseModelAssets,
            "detekt",
            "lintRelease",
        )
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.navigation:navigation-compose:2.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.google.ai.edge.litert:litert:2.2.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")

    androidTestImplementation(platform("androidx.compose:compose-bom:2026.09.00"))
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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

abstract class SyncPrivacyPolicyTask : Exec() {
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty
}

abstract class GenerateDependencyNoticesTask : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val archives: ConfigurableFileCollection

    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val appLicense: RegularFileProperty

    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory = outputDirectory.get().asFile
        directory.deleteRecursively()
        val licenses = directory.resolve("licenses").apply { mkdirs() }
        appLicense.get().asFile.copyTo(licenses.resolve("KritzelGuess-MIT.txt"), overwrite = true)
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
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val archiveFile: RegularFileProperty
    @get:Input abstract val assetPrefix: Property<String>
    @get:Input abstract val requireUncompressed: Property<Boolean>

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
        check(requiredAssets.map { it.name }.containsAll(listOf("vision.onnx", "ids.txt", "text-vectors.bin"))) {
            "Missing ViTamin-S assets were found in $assetDirectory"
        }

        ZipFile(archiveFile.get().asFile).use { archive ->
            val invalidAssets = requiredAssets.mapNotNull { asset ->
                val relativePath = asset.relativeTo(assetDirectory).invariantSeparatorsPath
                val packagedPath = "${assetPrefix.get()}/$relativePath"
                val entry = archive.getEntry(packagedPath)
                when {
                    entry == null -> "$packagedPath is missing"
                    entry.isDirectory -> "$packagedPath is not a file"
                    entry.size != asset.length() -> "$packagedPath has the wrong size"
                    entry.crc != crc32(asset) -> "$packagedPath does not match its source asset"
                    requireUncompressed.get() && asset.extension == "onnx" && entry.method != ZipEntry.STORED ->
                        "$packagedPath is compressed and cannot be memory-mapped"
                    else -> null
                }
            }
            check(invalidAssets.isEmpty()) {
                "Release model verification failed:\n${invalidAssets.joinToString("\n") { "- $it" }}"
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

val isolatedGameTest = providers.gradleProperty("isolatedGameTest").orNull == "true"

if (isolatedGameTest) {
    layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("game-qa/KritzelGuess"))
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

val firstReleaseVersion = providers.gradleProperty("initialReleaseVersion").get()
val localVersionBase =
    gitValue("tag", "--merged", "HEAD", "--sort=-version:refname", "--list", "v*.*.*", fallback = "").map { tags ->
        tags
            .lineSequence()
            .firstOrNull { it.matches(Regex("""v(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)""")) }
            ?.removePrefix("v") ?: firstReleaseVersion
    }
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
        archiveFile.set(layout.buildDirectory.file("outputs/apk/release/KritzelGuess-release.apk"))
        assetPrefix.set("assets/ml")
        requireUncompressed.set(true)
        modelAssetsDirectory.set(layout.projectDirectory.dir("src/main/assets/ml"))
    }

val verifyReleaseBundleAssets =
    tasks.register<VerifyPackagedModelsTask>("verifyReleaseBundleAssets") {
        group = "verification"
        description = "Verifies that every model asset is present and intact in the Play bundle."
        dependsOn("signReleaseBundle")
        archiveFile.set(layout.buildDirectory.file("outputs/bundle/release/KritzelGuess-release.aab"))
        assetPrefix.set("base/assets/ml")
        // AAB ZIP compression is independent of the installed APK's noCompress settings.
        requireUncompressed.set(false)
        modelAssetsDirectory.set(layout.projectDirectory.dir("src/main/assets/ml"))
    }

val validateUploadSigning =
    tasks.register("validateUploadSigning") {
        group = "verification"
        description = "Prevents producing an unsigned Play upload bundle."
        doLast {
            check(signingPropertiesFile.isFile) {
                "Missing keystore.properties. Run python3 tools/create_upload_key.py for a new app, " +
                    "or configure your existing upload key using keystore.properties.example."
            }
            listOf("storeFile", "storePassword", "keyAlias", "keyPassword").forEach { name ->
                check(!signingProperties.getProperty(name).isNullOrBlank()) { "Missing signing property: $name" }
            }
            check(rootProject.file(signingProperties.getProperty("storeFile")).isFile) {
                "The configured upload keystore does not exist."
            }
        }
    }

detekt {
    config.setFrom(file("config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    allRules = true
    ignoreFailures = false
    failOnSeverity = dev.detekt.gradle.extensions.FailOnSeverity.Info
    source.setFrom(fileTree("src") { include("**/*.kt", "**/*.kts") })
    baseline.unsetConvention()
}

// AGP generates BuildConfig in Java; Detekt's Kotlin compilation classpath omits it.
tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    if (name in setOf("detektDebug", "detektRelease")) {
        val variantName = name.removePrefix("detekt")
        val javaCompile = tasks.named<JavaCompile>("compile${variantName}JavaWithJavac")
        // Detekt reads the linked resource symbols from the variant classpath.
        dependsOn("process${variantName}Resources")
        libraries.setFrom(javaCompile.map { it.classpath }, javaCompile.flatMap { it.destinationDirectory })
    }
}

android {
    sourceSets.named("androidTest") {
        assets.directories.add(rootProject.file("datasets/family-catalog/device-fixtures").absolutePath)
    }
    namespace = "de.koehlerspeyer.games.kritzelguess"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    buildToolsVersion = "37.0.0"
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "de.koehlerspeyer.games.kritzelguess"
        minSdk = 31
        targetSdk = 37
        versionCode =
            providers
                .gradleProperty("distributionVersionCode")
                .orElse(gitValue("rev-list", "--count", "HEAD", fallback = "1"))
                .get()
                .toInt()
                .also { require(it in 1..2_100_000_000) { "Android versionCode is outside the Play range." } }
        versionName =
            providers
                .gradleProperty("distributionVersionName")
                .orElse(
                    localVersionBase.map { base ->
                        base + providers.gradleProperty("nightlyNumber").map { "-nightly.$it" }.getOrElse("-dev")
                    },
                )
                .get()
        testInstrumentationRunner = "de.koehlerspeyer.games.kritzelguess.KritzelGuessTestRunner"
    }

    // Standalone downloads can contain only the native runtime for the device's CPU.
    splits {
        abi {
            isEnable = providers.gradleProperty("standaloneApks").orNull == "true"
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            isUniversalApk = true
        }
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
        debug {
            if (isolatedGameTest) {
                // Keep another locally signed QA installation intact when choosing a separate test package.
                applicationIdSuffix =
                    providers.gradleProperty("qaApplicationIdSuffix").orElse(".qa").get().also {
                        require(it.startsWith(".") && it.endsWith(".qa")) {
                            "qaApplicationIdSuffix must start with '.' and end with '.qa' for isolated-test safety."
                        }
                    }
            }
        }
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

    // Every language ships offline; the in-app picker never needs a Play language download.
    bundle { language { enableSplit = false } }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = false
    }

    androidResources.noCompress += "onnx"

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
        if (variant.buildType == "release" && !gradle.startParameter.isOffline) {
            val syncPolicy =
                tasks.register<SyncPrivacyPolicyTask>("syncReleasePrivacyPolicy") {
                    workingDir(rootDir)
                    outputDirectory.set(layout.buildDirectory.dir("generated/privacy/release/res"))
                    commandLine("python3", "tools/sync_privacy_policy.py")
                    argumentProviders.add { listOf("--output", outputDirectory.get().asFile.absolutePath) }
                    outputs.upToDateWhen { false } // The published policy can change between releases.
                }
            variant.sources.res?.addGeneratedSourceDirectory(syncPolicy, SyncPrivacyPolicyTask::outputDirectory)
        }
        if (variant.buildType == "release") {
            // Compress native libraries in direct APK downloads. Play controls delivery from the AAB.
            variant.packaging.jniLibs.useLegacyPackaging.set(true)
            variant.packaging.dex.useLegacyPackaging.set(true)
        }
        variant.outputs.forEach { output ->
            val abi = output.filters.singleOrNull()?.identifier
            val suffix = abi?.let { "-$it" }.orEmpty()
            output.outputFileName.set("KritzelGuess-${variant.name}$suffix.apk")
        }
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

// APKs and Play bundles use the same quality gates, even when invoked directly.
tasks.configureEach {
    if (
        name in
            setOf(
                "check",
                "assembleDebug",
                "assembleRelease",
                "bundleRelease",
            )
    ) {
        dependsOn(rootProject.tasks.named("spotlessCheck"))
    }
    if (name == "check" || name == "detekt") {
        dependsOn(rootProject.tasks.named("checkSourceFileSize"))
    }
    if (name == "check") {
        dependsOn("detektMain", "detektTest")
    }
    if (name == "assembleDebug") {
        dependsOn(rootProject.tasks.named("checkSourceFileSize"), "detekt", "detektDebug", "lintDebug")
    }
    if (name == "assembleRelease") {
        dependsOn(
            rootProject.tasks.named("checkSourceFileSize"),
            verifyReleaseModelAssets,
            "detekt",
            "detektRelease",
            "lintRelease",
        )
    }
    if (name == "signReleaseBundle") {
        dependsOn(validateUploadSigning)
    }
    if (name == "bundleRelease") {
        dependsOn(
            rootProject.tasks.named("checkSourceFileSize"),
            verifyReleaseBundleAssets,
            "detekt",
            "detektRelease",
            "lintRelease",
            "testDebugUnitTest",
        )
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
    implementation("com.google.android.gms:play-services-nearby:19.5.1")
    implementation("com.google.android.play:age-signals:0.0.6")
    constraints {
        implementation("androidx.fragment:fragment:1.9.1") {
            because("Play services requests Fragment 1.1.0, which is deprecated in Google Play.")
        }
    }

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")

    androidTestImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

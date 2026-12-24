// SPDX-License-Identifier: GPL-2.0-only
import com.android.build.api.artifact.SingleArtifact
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.cyclonedx)
}

val appVersion = "0.9-RC1"

// The release key is kept outside the project (DESIGN.md section 6). Without it, release builds are left unsigned.
val signing: Properties? = file(
    System.getenv("LAUNCHER_SIGNING")
        ?: "${System.getProperty("user.home")}/.config/clean-android-launcher/signing.properties",
).takeIf { it.isFile }?.let { settings ->
    Properties().apply {
        settings.inputStream().use(::load)
        setProperty("storeFile", settings.resolveSibling(getProperty("storeFile")).path)
    }
}

android {
    namespace = "uk.damiendye.launcher"
    compileSdk = 37

    defaultConfig {
        applicationId = "uk.damiendye.launcher"
        minSdk = 31 // Android 12: the last 6 years of releases (REQUIREMENTS.md N11).
        targetSdk = 36
        versionCode = 2 // One higher for every release, or Android refuses the update.
        versionName = appVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        signing?.let { key ->
            create("release") {
                storeFile = file(key.getProperty("storeFile"))
                storePassword = key.getProperty("storePassword")
                keyAlias = key.getProperty("keyAlias")
                keyPassword = key.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    packaging {
        // Only needed by Kotlin reflection, which is not used.
        resources.excludes += "kotlin/**"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Runtime libraries: the Kotlin standard library only (REQUIREMENTS.md N9).
dependencies {
    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}

/** Fails when the release APK is over the size budget (REQUIREMENTS.md N8). Run: ./gradlew sizeBudgetCheck */
abstract class SizeBudgetCheck : DefaultTask() {
    @get:InputDirectory
    abstract val apkFolder: DirectoryProperty

    @get:Input
    abstract val maxBytes: Property<Long>

    @TaskAction
    fun check() {
        val apks = apkFolder.get().asFile.walkTopDown().filter { it.extension == "apk" }.toList()
        if (apks.isEmpty()) throw GradleException("No release APK found in ${apkFolder.get()}")
        apks.forEach { apk ->
            val limit = maxBytes.get()
            if (apk.length() > limit) {
                throw GradleException("${apk.name} is ${apk.length()} bytes; the budget is $limit (N8)")
            }
            logger.lifecycle("${apk.name}: ${apk.length()} of $limit bytes")
        }
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val sizeCheck = tasks.register<SizeBudgetCheck>("sizeBudgetCheck") {
            apkFolder.set(variant.artifacts.get(SingleArtifact.APK))
            maxBytes.set(1024L * 1024L)
        }
        tasks.named("check") { dependsOn(sizeCheck) }
    }
}

// ---- Software bill of materials (REQUIREMENTS.md N21, DEPENDENCIES.md) ----

tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom") {
    includeConfigs.set(listOf("releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath", "debugAndroidTestRuntimeClasspath"))
    testConfigs.set(listOf("debugUnitTestRuntimeClasspath", "debugAndroidTestRuntimeClasspath"))
    projectType.set(org.cyclonedx.model.Component.Type.APPLICATION)
    componentGroup.set("uk.damiendye")
    componentName.set("clean-android-launcher")
    componentVersion.set(appVersion)
    includeBomSerialNumber.set(false)
    includeLicenseText.set(false)
}

/** Adds what Gradle cannot know about, and drops what changes on every run, so that the file can be compared. */
abstract class SbomTask : DefaultTask() {
    @get:InputFile
    abstract val generated: RegularFileProperty

    @get:InputFile
    abstract val extra: RegularFileProperty

    @Suppress("UNCHECKED_CAST")
    protected fun content(): String {
        val bom = JsonSlurper().parse(generated.get().asFile) as MutableMap<String, Any?>
        val metadata = bom["metadata"] as MutableMap<String, Any?>
        metadata.remove("timestamp")
        // The plugin writes this PC's git remote here, which differs from one clone to the next.
        val app = metadata["component"] as MutableMap<String, Any?>
        app["externalReferences"] =
            listOf(mapOf("type" to "vcs", "url" to "https://github.com/damo2929/Clean-Android-Launcher"))
        app["licenses"] = listOf(mapOf("license" to mapOf("id" to "GPL-2.0-only")))
        // "required" ships in the app. "excluded" is only used to test it.
        val libraries = (bom["components"] as List<Map<String, Any?>>).map { library ->
            val properties = library["properties"] as List<Map<String, Any?>>? ?: emptyList()
            val testOnly = properties.any { it["name"] == "cdx:maven:package:test" && it["value"] == "true" }
            library + ("scope" to if (testOnly) "excluded" else "required")
        }
        val components = libraries + JsonSlurper().parse(extra.get().asFile) as List<Map<String, Any?>>
        bom["components"] = components.sortedBy { it["bom-ref"].toString() }
        bom["dependencies"] = (bom["dependencies"] as List<Map<String, Any?>>).sortedBy { it["ref"].toString() }
        return JsonOutput.prettyPrint(JsonOutput.toJson(bom)) + "\n"
    }
}

abstract class UpdateSbom : SbomTask() {
    @get:OutputFile
    abstract val sbom: RegularFileProperty

    @TaskAction
    fun update() = sbom.get().asFile.writeText(content())
}

abstract class CheckSbom : SbomTask() {
    @get:InputFiles
    abstract val sbom: RegularFileProperty

    @TaskAction
    fun check() {
        val file = sbom.get().asFile
        if (!file.exists() || file.readText() != content()) {
            throw GradleException("${file.name} is out of date. Run ./gradlew updateSbom and update DEPENDENCIES.md.")
        }
    }
}

fun SbomTask.fromBuild() {
    val bom = tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom")
    generated.set(bom.flatMap { it.jsonOutput })
    extra.set(rootProject.layout.projectDirectory.file("gradle/sbom-extra.json"))
}

val sbomFile = rootProject.layout.projectDirectory.file("sbom.cdx.json")

tasks.register<UpdateSbom>("updateSbom") {
    description = "Rewrites sbom.cdx.json from the dependencies in use."
    fromBuild()
    sbom.set(sbomFile)
}

val checkSbom = tasks.register<CheckSbom>("checkSbom") {
    description = "Fails if sbom.cdx.json does not match the dependencies in use."
    mustRunAfter("updateSbom")
    fromBuild()
    sbom.set(sbomFile)
}
tasks.named("check") { dependsOn(checkSbom) }

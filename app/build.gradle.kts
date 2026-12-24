// SPDX-License-Identifier: GPL-2.0-only
import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "uk.damiendye.launcher"
    compileSdk = 37

    defaultConfig {
        applicationId = "uk.damiendye.launcher"
        minSdk = 31 // Android 12: the last 6 years of releases (REQUIREMENTS.md N11).
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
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

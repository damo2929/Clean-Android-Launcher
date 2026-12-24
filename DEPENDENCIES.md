# Third-party dependencies

Everything in this project that was made by someone else.

The machine-readable list is [`sbom.cdx.json`](sbom.cdx.json), a software bill of materials (SBOM) in the **CycloneDX 1.6** format. Tools such as Dependency-Track, Trivy and Grype can read it. It includes versions, licences, checksums and which library brings in which.

## In the app

| Component | Version | Licence | What it is |
|---|---|---|---|
| Material Design icons | – | Apache-2.0 | Shapes of seven small icons (arrows, resize and delete), copied into `res/drawable` |
| org.jetbrains.kotlin:kotlin-stdlib | 2.2.10 | Apache-2.0 | The Kotlin language's own library. The version comes with the Android Gradle Plugin |
| org.jetbrains:annotations | 13.0 | Apache-2.0 | Brought in by Kotlin's library. Notes for the compiler, removed from the finished app |

These are marked `required` in the SBOM. The app contains no other third-party code (REQUIREMENTS.md N9).

## Only used for testing

These are marked `excluded` in the SBOM. None of them is in the finished app.

| Component | Version | Licence | Why it is here |
|---|---|---|---|
| androidx.annotation:annotation | 1.7.0 | Apache-2.0 | Brought in by another |
| androidx.annotation:annotation-jvm | 1.7.0 | Apache-2.0 | Brought in by another |
| androidx.concurrent:concurrent-futures | 1.2.0 | Apache-2.0 | Brought in by another |
| androidx.concurrent:concurrent-futures-ktx | 1.2.0 | Apache-2.0 | Brought in by another |
| androidx.lifecycle:lifecycle-common | 2.3.1 | Apache-2.0 | Brought in by another |
| androidx.test.ext:junit | 1.3.0 | Apache-2.0 | Chosen by us |
| androidx.test.services:storage | 1.6.0 | Apache-2.0 | Brought in by another |
| androidx.test:core | 1.7.0 | Apache-2.0 | Chosen by us |
| androidx.test:monitor | 1.8.0 | Apache-2.0 | Brought in by another |
| androidx.test:runner | 1.7.0 | Apache-2.0 | Chosen by us |
| androidx.tracing:tracing | 1.1.0 | Apache-2.0 | Brought in by another |
| com.google.guava:listenablefuture | 1.0 | Apache-2.0 | Brought in by another |
| junit:junit | 4.13.2 | EPL-1.0 | Chosen by us |
| org.hamcrest:hamcrest-core | 1.3 | BSD-3-Clause | Brought in by another |
| org.jetbrains.kotlinx:kotlinx-coroutines-bom | 1.8.1 | Apache-2.0 | Brought in by another |
| org.jetbrains.kotlinx:kotlinx-coroutines-core | 1.8.1 | Apache-2.0 | Brought in by another |
| org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm | 1.8.1 | Apache-2.0 | Brought in by another |

## Only used for building

These run on the developer's PC. They are **not in the SBOM**, which covers the app and its tests.

| Tool | Version | Licence | Where the version is set |
|---|---|---|---|
| Gradle | 9.8.1 | Apache-2.0 | `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | 9.4.1 | Apache-2.0 | `gradle/libs.versions.toml` |
| CycloneDX Gradle Plugin | 3.6.1 | Apache-2.0 | `gradle/libs.versions.toml` |
| Foojay Toolchains Plugin | 1.0.0 | Apache-2.0 | `settings.gradle.kts` |
| JDK | 21 | GPL-2.0 with Classpath Exception | `app/build.gradle.kts` |
| Android SDK | 37 | Android SDK licence | `app/build.gradle.kts` |

## Keeping the list up to date

The SBOM is made by the build from what is really used, so it is never edited by hand.

| Command | What it does |
|---|---|
| `./gradlew updateSbom` | Rewrites `sbom.cdx.json` |
| `./gradlew checkSbom` | Fails if `sbom.cdx.json` is out of date. `./gradlew check` runs it too |

When a dependency changes:

1. Change its version in `gradle/libs.versions.toml`.
2. Run `./gradlew updateSbom`.
3. Update the tables above, and check that the licence is acceptable.
4. Commit them together.

Anything copied into the project instead of added through Gradle, like the icons, goes in `gradle/sbom-extra.json`.

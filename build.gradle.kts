import app.morphe.tasks.GenerateBootstrapConstantsTask
import com.mikepenz.aboutlibraries.plugin.DuplicateMode
import com.mikepenz.aboutlibraries.plugin.DuplicateRule
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import proguard.gradle.ProGuardTask

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose)
    alias(libs.plugins.about.libraries)
    // Shadow plugin is provided by buildSrc to enable the custom NoticeMergeTransformer.
    // Applied without a version here; the version is pinned in buildSrc/build.gradle.kts.
    id("com.gradleup.shadow")
    application
    `maven-publish`
    signing
}

group = "app.morphe"

kotlin {
    // Build with the JDK 21 toolchain, but emit Java 11 bytecode so the
    // launcher jar runs on the JDK 11 runtime available on Windows 7/8/8.1.
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
        freeCompilerArgs.add("-Xjdk-release=11")
    }
    sourceSets.main {
        kotlin.srcDir(layout.buildDirectory.dir("generated/source/bootstrap/main"))
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(11)
}

application {
    mainClass.set("app.morphe.MorpheLauncherKt")
}

repositories {
    mavenLocal()
    mavenCentral()
    google()
    maven {
        // A repository must be specified for some reason. "registry" is a dummy.
        url = uri("https://maven.pkg.github.com/MorpheApp/registry")
        credentials {
            username = project.findProperty("gpr.user") as String? ?: System.getenv("GITHUB_ACTOR")
            password = project.findProperty("gpr.key") as String? ?: System.getenv("GITHUB_TOKEN")
        }
    }
    // Obtain baksmali/smali from source builds - https://github.com/iBotPeaches/smali
    // Remove when official smali releases come out again.
    maven { url = uri("https://jitpack.io") }
}

// Skiko 0.150.2 is the last runtime whose Windows DLL imports only Windows 7-era APIs.
// Newer Skiko releases import GetSystemTimePreciseAsFileTime (Windows 8+) and
// DiscardVirtualMemory (Windows 8.1+), which prevents loading on Windows 7 and 8.
val skikoVersion = "0.150.2"
configurations.configureEach {
    // The multi-platform runtime bundle did not exist for Skiko 0.150.2. The app downloads
    // one platform runtime at startup and excludes bundled Skiko runtimes anyway.
    exclude(group = "org.jetbrains.skiko", module = "skiko-awt-runtime-all")
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.skiko") {
            useVersion(skikoVersion)
        }

    }
}

val skikoHostTarget: String? = run {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val arch = System.getProperty("os.arch").orEmpty().lowercase()
    val isArm64 = arch == "aarch64" || arch == "arm64"
    val isX64 = arch == "amd64" || arch == "x86_64"
    when {
        os.contains("mac") && isArm64 -> "macos-arm64"
        os.contains("mac") && isX64 -> "macos-x64"
        os.contains("linux") && isArm64 -> "linux-arm64"
        os.contains("linux") && isX64 -> "linux-x64"
        os.contains("windows") && isX64 -> "windows-x64"
        os.contains("windows") && isArm64 -> "windows-arm64"
        else -> null
    }
}

// Resolves Skiko and JNA at build time to calculate SHA-256 hashes for the app's startup bootstrap.
val bootstrapDependencies = configurations.create("bootstrapDependencies") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = true
    extendsFrom(configurations.implementation.get())
}

val composeSkikoVersion: String by lazy {
    bootstrapDependencies.incoming.resolutionResult.allComponents
        .mapNotNull { it.moduleVersion }
        .firstOrNull { it.group == "org.jetbrains.skiko" }
        ?.version
        ?: error("Could not resolve Skiko version from Compose dependencies")
}

// Compose only brings in skiko-awt-runtime-all, but the bootstrap downloads one runtime per platform.
val skikoPlatformRuntimes = configurations.create("skikoPlatformRuntimes") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    withDependencies {
        listOf("macos-x64", "macos-arm64", "linux-x64", "linux-arm64", "windows-x64", "windows-arm64").forEach { target ->
            add(project.dependencies.create("org.jetbrains.skiko:skiko-awt-runtime-$target:$composeSkikoVersion"))
        }
    }
}

dependencies {
    api(libs.morphe.patcher)
    implementation(libs.arsclib)
    implementation(libs.picocli)
    implementation(libs.bundles.compose.desktop)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.client.logging)
    implementation(libs.slf4j.nop)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.compose)
    implementation(libs.navigation.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.jna.core)
    implementation(libs.jna.platform)
    implementation(libs.oshi.core)
    implementation(libs.about.libraries.core)
    // Keep local runs/tests able to load the host rendering runtime; the packaged JAR excludes it
    // and BootstrapDownloader fetches the matching platform runtime into morphe-data/libs.
    skikoHostTarget?.let { runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-$it:$skikoVersion") }
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit.params)
}

aboutLibraries {
    collect {
        configPath = file("aboutlibraries")
    }
    library {
        duplicationMode = DuplicateMode.MERGE
        duplicationRule = DuplicateRule.EXACT
    }
}

tasks {
    val generateBootstrapConstants = register<GenerateBootstrapConstantsTask>("generateBootstrapConstants") {
        description = "Generates BootstrapConstants.kt containing Skiko and JNA runtime artifact hashes for OS platforms"
        artifactFiles.from(bootstrapDependencies, skikoPlatformRuntimes)
        skikoVersion.set(provider { composeSkikoVersion })
        jnaVersion.set(libs.versions.jna)
        oshiVersion.set(libs.versions.oshi)
        outputDir.set(layout.buildDirectory.dir("generated/source/bootstrap/main/app/morphe/engine"))
    }

    named("compileKotlin") {
        dependsOn(generateBootstrapConstants)
    }

    jar {
        manifest {
            attributes(
                "Implementation-Title" to project.name,
                "Implementation-Version" to project.version,
                "Enable-Native-Access" to "ALL-UNNAMED"
            )
        }
    }

    test {
        useJUnitPlatform()
        testLogging {
            events("FAILED")
        }
    }

    processResources {
        // Make sure the licenses are generated before the resources are processed
        dependsOn("exportLibraryDefinitions")
        from(layout.buildDirectory.file("generated/aboutLibraries/aboutlibraries.json"))

        // Inject project version into version.properties
        inputs.property("version", project.version)
        filesMatching("app/morphe/cli/version.properties") {
            expand(
                "projectVersion" to project.version,
            )
        }
        // Bundle root NOTICE and LICENSE into META-INF for license compliance
        from(listOf(rootProject.file("NOTICE"), rootProject.file("LICENSE"))) {
            into("META-INF")
        }
    }

    shadowJar {
        dependencies {
            exclude(dependency("org.jetbrains.skiko:skiko-awt-runtime-.*:.*"))
            exclude(dependency("org.jetbrains.skiko:skiko-awt:.*"))
            exclude(dependency("net.java.dev.jna:.*"))
            exclude(dependency("com.github.oshi:.*"))
        }

        exclude(
            "/prebuilt/linux/aapt",
            "/prebuilt/windows/aapt.exe",
            "/prebuilt/*/aapt_*",
            "META-INF/maven/**",
            "META-INF/*.SF",
            "META-INF/*.DSA",
            "META-INF/*.RSA",
        )

        // Default to EXCLUDE to prevent duplicate native lib bloat, but INCLUDE NOTICE and services for merging
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        filesMatching(listOf(
            "META-INF/NOTICE",
            "META-INF/NOTICE.txt",
            "META-INF/NOTICE.md",
            "META-INF/*.kotlin_module",
            "META-INF/services/*",
        )) {
            duplicatesStrategy = DuplicatesStrategy.INCLUDE
        }
        from(rootProject.file("NOTICE"), rootProject.file("LICENSE"))
        minimize {
            // Core patcher & bytecode manipulation
            // Any group: a local composite build of the patcher uses a different one than the published artifact
            exclude(dependency(".*:morphe-patcher:.*"))
            exclude(dependency("com.github.MorpheApp:ARSCLib"))
            exclude(dependency("org.bouncycastle:.*"))

            // Libraries using ServiceLoader (SPI) or reflection
            exclude(dependency("io.ktor:.*"))
            exclude(dependency("org.slf4j:.*"))
            exclude(dependency("com.squareup.okhttp3:.*"))
            exclude(dependency("io.insert-koin:.*"))
            exclude(dependency("org.jetbrains.kotlinx:kotlinx-coroutines-swing"))

        }

        mergeServiceFiles()

        // Merge dependency NOTICE files verbatim for Apache 2.0 attribution without ASF boilerplate
        transform(NoticeMergeTransformer::class.java)
    }

    distTar {
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }

    distZip {
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }

    publish {
        dependsOn("signShadowJar")
    }

    assemble {
        dependsOn("signShadowJar")
    }

    val minifyShadowJar = register<ProGuardTask>("minifyShadowJar") {
        description = "Minifies the shadow JAR using ProGuard rules"
        // Only run when explicitly requested via assemble or direct call
        enabled = gradle.startParameter.taskNames.any {
            it.contains("assemble") || it.contains("minify") || it.contains("publish") || it.contains("signShadowJar")
        }
        dependsOn(shadowJar)

        // Use the JAR produced by shadowJar as input
        val shadowJarFile = shadowJar.get().archiveFile.get().asFile
        // Use a temporary file for the ProGuard output
        val tempJarFile = file(shadowJarFile.absolutePath.replace(".jar", ".tmp.jar"))

        injars(shadowJarFile)
        outjars(tempJarFile)

        // Load the Proguard configuration
        configuration("proguard-rules.pro")

        // Include the Java runtime classes of the project's toolchain JDK, not the JVM running Gradle,
        // which can be a newer JDK (e.g. JDK 25 on ubuntu-latest) with a different class hierarchy.
        val javaHome = project.javaToolchains.launcherFor(project.java.toolchain).get().metadata.installationPath.asFile
        libraryjars("$javaHome/jmods")
        
        // Include all dependencies as library jars so Proguard can resolve hierarchies
        // for classes excluded from the fat JAR (like JNA and Skiko runtimes).
        libraryjars(configurations.runtimeClasspath.get().filter { it.exists() })

        // Report on what was removed
        printusage(layout.buildDirectory.file("proguard/usage.txt").get().asFile)
    }

    val overwriteShadowJar = register("overwriteShadowJar") {
        description = "Overwrites the shadow JAR with the ProGuard minified output"
        dependsOn(minifyShadowJar)
        val shadowJarFile = shadowJar.get().archiveFile.get().asFile
        val tempJarFile = file(shadowJarFile.absolutePath.replace(".jar", ".tmp.jar"))
        
        // Only run if minification actually happened
        onlyIf { minifyShadowJar.get().enabled && tempJarFile.exists() }
        
        doLast {
            tempJarFile.copyTo(shadowJarFile, overwrite = true)
            tempJarFile.delete()
        }
    }

    val signShadowJar = register("signShadowJar") {
        description = "Signs the shadow JAR with jarsigner when keystore.jks and credentials are present"
        dependsOn(overwriteShadowJar)

        val shadowJarFile = shadowJar.get().archiveFile.get().asFile
        val keystoreFile = rootProject.file("keystore.jks")
        val javaHome = project.javaToolchains.launcherFor(project.java.toolchain).get().metadata.installationPath.asFile

        onlyIf {
            shadowJarFile.exists() &&
                keystoreFile.exists() &&
                !System.getenv("KEYSTORE_PASSWORD").isNullOrBlank() &&
                !System.getenv("KEYSTORE_ENTRY_ALIAS").isNullOrBlank()
        }

        doLast {
            val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("windows")
            val jarsigner = File(javaHome, if (isWindows) "bin/jarsigner.exe" else "bin/jarsigner")
            require(jarsigner.isFile) { "jarsigner not found at ${jarsigner.absolutePath}" }

            val keyAlias = System.getenv("KEYSTORE_ENTRY_ALIAS")
            val signArgs = mutableListOf(
                jarsigner.absolutePath,
                "-keystore", keystoreFile.absolutePath,
                "-storepass:env", "KEYSTORE_PASSWORD",
                "-digestalg", "SHA-256",
            )
            if (!System.getenv("KEYSTORE_ENTRY_PASSWORD").isNullOrBlank()) {
                signArgs += listOf("-keypass:env", "KEYSTORE_ENTRY_PASSWORD")
            }
            signArgs += listOf(shadowJarFile.absolutePath, keyAlias)

            val signProcess = ProcessBuilder(signArgs).inheritIO().start()
            check(signProcess.waitFor() == 0) { "jarsigner failed to sign ${shadowJarFile.name}" }

            val verifyProcess = ProcessBuilder(jarsigner.absolutePath, "-verify", shadowJarFile.absolutePath)
                .inheritIO()
                .start()
            check(verifyProcess.waitFor() == 0) { "jarsigner verification failed for ${shadowJarFile.name}" }
        }
    }

    // Ensure all shadow-related tasks wait for minification & signing to finish before using the JAR.
    // This prevents "zip END header not found" errors caused by concurrent access.
    named("shadowDistZip") { dependsOn(signShadowJar) }
    named("shadowDistTar") { dependsOn(signShadowJar) }
    named("startShadowScripts") { dependsOn(signShadowJar) }

    withType<Test> {
        val testDataDir = layout.buildDirectory.dir("test-morphe-data").get().asFile
        testDataDir.mkdirs()
        environment("MORPHE_DATA_DIR", testDataDir.absolutePath)
    }
}

// Needed by gradle-semantic-release-plugin.
// Tracking: https://github.com/KengoTODA/gradle-semantic-release-plugin/issues/435

// The maven-publish is also necessary to make the signing plugin work.
publishing {
    repositories {
        mavenLocal()
    }

    publications {
        create<MavenPublication>("morphe-desktop-publication") {
            from(components["java"])
        }
    }
}

signing {
    useGpgCmd()

    sign(publishing.publications["morphe-desktop-publication"])
}

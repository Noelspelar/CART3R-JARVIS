plugins {
    java
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
    id("com.gradleup.shadow") version "8.3.5"
}

group = "com.cart3r"
version = "1.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

repositories {
    mavenCentral()
}

javafx {
    version = "21.0.5"
    modules = listOf("javafx.controls")
}

dependencies {
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.2")
    implementation("com.alphacephei:vosk:0.3.45")

    testImplementation(platform("org.junit:junit-bom:5.10.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass.set("com.cart3r.jarvis.Main")
    applicationDefaultJvmArgs = listOf("-Xmx512m")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}

// One self-contained jar: `gradlew shadowJar` -> build/libs/cart3r-jarvis.jar
tasks.shadowJar {
    archiveBaseName.set("cart3r-jarvis")
    archiveClassifier.set("")
    archiveVersion.set("")
    mergeServiceFiles()
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "module-info.class")
    manifest {
        attributes["Main-Class"] = "com.cart3r.jarvis.Main"
    }
}

// ---------------------------------------------------------------------------
// Windows packaging with jpackage (build on Windows; jpackage can't cross-compile)
//   gradlew packageExe        portable app:  build/dist/CART3R.JARVIS/CART3R.JARVIS.exe
//   gradlew packageInstaller  setup .exe (needs the WiX Toolset 3.x on PATH)
// ---------------------------------------------------------------------------
val appName = "CART3R.JARVIS"
val stagingDir = layout.buildDirectory.dir("jpackage-input")
val distDir = layout.buildDirectory.dir("dist")

val jdkHome = javaToolchains.launcherFor(java.toolchain).map { it.metadata.installationPath.asFile }

val stageJar by tasks.registering(Copy::class) {
    dependsOn(tasks.shadowJar)
    from(tasks.shadowJar.flatMap { it.archiveFile })
    into(stagingDir)
}

fun jpackageCommand(type: String, extra: List<String>): List<String> {
    val exe = if (System.getProperty("os.name").lowercase().contains("win")) "jpackage.exe" else "jpackage"
    return listOf(
        File(jdkHome.get(), "bin/$exe").absolutePath,
        "--type", type,
        "--name", appName,
        "--app-version", project.version.toString(),
        "--input", stagingDir.get().asFile.absolutePath,
        "--main-jar", "cart3r-jarvis.jar",
        "--main-class", "com.cart3r.jarvis.Main",
        "--dest", distDir.get().asFile.absolutePath,
        "--java-options", "-Xmx512m",
        "--add-modules",
        "java.base,java.desktop,java.logging,java.management,java.naming,java.net.http,jdk.management,jdk.unsupported"
    ) + extra
}

tasks.register<Exec>("packageExe") {
    group = "distribution"
    description = "Builds a portable Windows app (CART3R.JARVIS.exe) with its own Java runtime."
    dependsOn(stageJar)
    doFirst {
        delete(distDir)
        commandLine(jpackageCommand("app-image", emptyList()))
    }
    doLast {
        // Ship the Vosk speech model next to the exe if one sits in ./models
        if (file("models").isDirectory) {
            copy {
                from("models")
                into(distDir.get().dir("$appName/models"))
            }
        }
    }
}

tasks.register<Exec>("packageInstaller") {
    group = "distribution"
    description = "Builds a Windows setup installer (.exe). Requires the WiX Toolset."
    dependsOn(stageJar)
    doFirst {
        commandLine(
            jpackageCommand("exe", listOf("--win-shortcut", "--win-menu", "--win-dir-chooser"))
        )
    }
}

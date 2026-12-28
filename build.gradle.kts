plugins {
    id("java")
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = "net.ucucraft"
version = "0.9.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.1.build.90-beta")
    compileOnly(files("libs/bettermob-1.3.0.jar", "libs/bettermodel-3.10.0-paper.jar"))
    // Pirate ships. Optional on the server, needed to compile.
    compileOnly(files("libs/BlockShips-0.0.19-ucucraft.1.jar", "libs/defCoreLib-0.5.0.jar"))
    if (file("../ucucraft-weather").isDirectory) {
        compileOnly("net.ucucraft:ucucraft-weather:0.9.0")
    } else {
        compileOnly(files("libs/ucucraft-weather-0.9.0.jar"))
    }
    if (file("../ucucraft-natural-resources").isDirectory) {
        compileOnly("net.ucucraft:ucucraft-natural-resources:0.9.0")
    } else {
        compileOnly(files("libs/ucucraft-natural-resources-0.9.0.jar"))
    }
    if (file("../ucucraft-items").isDirectory) {
        compileOnly("net.ucucraft:ucucraft-items:0.9.0")
    } else {
        compileOnly(files("libs/ucucraft-items-0.9.0.jar"))
    }
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    // Vectors, for the ship and cannonball arithmetic.
    testImplementation("io.papermc.paper:paper-api:26.4.1.build.90-beta")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    if (file("../ucucraft-countries").isDirectory) {
        compileOnly("com.ucucraft:ucucraft-countries:0.9.0")
    } else {
        compileOnly(files("libs/ucucraft-countries-0.9.0.jar"))
    }
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

val seaPack = tasks.register<Exec>("seaPack") {
    inputs.files("tools/build_pack.py", "roster.txt")
    outputs.files(listOf("roster.tsv", "sea.yml", "BESTIARY.md").map { layout.buildDirectory.file("sea/$it") })
    commandLine("python3", "tools/build_pack.py")
}

// Drawing the models needs numpy and Pillow. Point ART_PYTHON at an interpreter that has them.
val artPython = providers.environmentVariable("ART_PYTHON").orElse("python3")
val seaModels = tasks.register<Exec>("seaModels") {
    inputs.files(fileTree("art") { include("*.py", "*.html") }, "tools/build_pack.py", "roster.txt")
    outputs.dir(layout.buildDirectory.dir("sea"))
    commandLine(artPython.get(), "art/build.py")
}

val verifyContent = tasks.register<Exec>("verifyContent") {
    commandLine(artPython.get(), "tools/test_content.py")
}

tasks {
    check { dependsOn(verifyContent) }
    test { useJUnitPlatform() }
    compileJava {
        options.encoding = "UTF-8"
    }

    processResources {
        dependsOn(seaPack)
        from(layout.buildDirectory.file("sea/roster.tsv"))
        inputs.property("version", project.version)
        filesMatching("paper-plugin.yml") {
            expand("version" to project.version)
        }
    }

    runServer {
        minecraftVersion("26.4.1")
    }
}

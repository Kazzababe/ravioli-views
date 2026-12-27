import io.papermc.paperweight.util.path
import kotlin.io.path.absolutePathString

plugins {
    `java-library`
    alias(libs.plugins.paperweight)
    alias(libs.plugins.shadow)
    `maven-publish`
}

val adapters by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    api(projects.core)

    adapters(projects.paper.v120)
    adapters(projects.paper.v121)

    paperweight.paperDevBundle(rootProject.libs.versions.paper.get())
}

tasks {
    assemble {
        dependsOn(reobfJar)
    }

    jar {
        archiveClassifier.set("plain")
    }

    reobfJar {
        outputJar.set(file("${layout.buildDirectory.path.absolutePathString()}/libs/${project.name}-${project.version}.jar"))
    }

    shadowJar {
        dependsOn(adapters)
        configurations = listOf(adapters)
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = "ravioli-views-paper"

            // Paperweight publishes a transformed jar, so this publication cannot use the
            // untransformed java component artifact directly.
            artifact(tasks.reobfJar) {
                classifier = ""
            }
            artifact(tasks.sourcesJar)
            artifact(tasks.javadocJar)

            pom.withXml {
                val dependencies = asNode().appendNode("dependencies")
                val core = dependencies.appendNode("dependency")

                core.appendNode("groupId", project.group.toString())
                core.appendNode("artifactId", "ravioli-views-core")
                core.appendNode("version", project.version.toString())
                core.appendNode("scope", "compile")
            }
        }
    }
}

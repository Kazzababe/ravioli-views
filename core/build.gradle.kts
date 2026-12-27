plugins {
    `java-library`
}

dependencies {
    api(projects.api)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = "ravioli-views-core"
            from(components["java"])
        }
    }
}

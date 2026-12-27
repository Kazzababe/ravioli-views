plugins {
    `java-library`
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = "ravioli-views-api"
            from(components["java"])
        }
    }
}

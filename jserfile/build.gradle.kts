plugins {
    id("me.champeau.astro4j.library")
    id("java-test-fixtures")
}

description = "A SER file decoding library"

dependencies {
    implementation(projects.utilities)
}

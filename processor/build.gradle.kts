plugins {
    kotlin("jvm")
    id("maven-publish")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    withSourcesJar()
}

kotlin {
    compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    sourceSets["main"].kotlin.srcDir("../cipher/kotlin")
    // The round trip test runs the runtime's decoder on the JVM.
    sourceSets["test"].kotlin.srcDir("../runtime/src/decoder/kotlin")
}

dependencies {
    implementation(project(":annotation"))
    implementation("com.google.devtools.ksp:symbol-processing-api:2.3.16")
    implementation("com.squareup:kotlinpoet:2.5.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation(kotlin("test-junit"))
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            artifactId = "stringobfuscator-processor"
        }
    }
}

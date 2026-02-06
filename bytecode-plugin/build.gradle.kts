plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
    id("maven-publish")
}

group = "com.github.Ealireza"
version = "0.0.3"

//repositories {
//    google()
//    mavenCentral()
//}

dependencies {
    implementation(kotlin("stdlib"))
    implementation("com.android.tools.build:gradle-api:8.2.2")
    implementation("org.ow2.asm:asm:9.6")
    implementation("org.ow2.asm:asm-commons:9.6")
    implementation("org.ow2.asm:asm-util:9.6")
}

gradlePlugin {
    plugins {
        create("stringEncrypt") {
            id = "com.obfuscate.string-encrypt"
            implementationClass = "com.obfuscate.plugin.StringEncryptPlugin"
            displayName = "String Encrypt Plugin"
            description = "Automatically encrypts string literals in bytecode"
        }
    }
}

publishing {
    publications {
        create<MavenPublication>("pluginMaven") {
            groupId = "com.github.Ealireza"
            artifactId = "stringobfuscator-plugin"
            version = "0.0.3"
        }
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(17)
}

plugins {
    `java-gradle-plugin`
}

group = "org.irkut"
version = "1.0.0"

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

gradlePlugin {
    plugins {
        create("irkutJvm") {
            id = "org.irkut.jvm"
            implementationClass = "irkut.gradle.IrkutPlugin"
            displayName = "Irkut JVM language integration"
            description = "Compiles Irkut sources before Java and packages both JVM outputs"
        }
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

plugins {
    `java-gradle-plugin`
}

group = "org.irkut"
version = "2.0.0"

java {
    toolchain.languageVersion = JavaLanguageVersion.of(27)
}

gradlePlugin {
    plugins {
        create("irkutJvm") {
            id = "org.irkut.jvm"
            implementationClass = "irkut.gradle.IrkutPlugin"
            displayName = "Irkut JVM 27 language integration"
            description = "Compiles Irkut sources before Java on JDK 27 and packages multi-artifact outputs"
        }
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 27
}

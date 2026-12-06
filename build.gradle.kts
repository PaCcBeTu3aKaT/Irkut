plugins {
    java
    application
}

group = "org.irkut"
version = "2.1.0"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(27)
    }
}

application {
    mainClass = "irkut.cli.Main"
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 27
}

tasks.jar {
    manifest {
        attributes("Main-Class" to application.mainClass.get(),
                   "Implementation-Title" to "Irkut",
                   "Implementation-Version" to project.version.toString())
    }
}

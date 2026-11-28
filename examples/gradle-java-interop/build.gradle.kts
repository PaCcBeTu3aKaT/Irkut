plugins {
    id("org.irkut.jvm")
}

group = "org.irkut.examples"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    irkutCompiler(files("../../dist/irkut-compiler.jar"))
    implementation(files("libs/example-java-api.jar"))
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

tasks.register<JavaExec>("runJavaClient") {
    group = "application"
    dependsOn("classes")
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "client.JavaClient"
}

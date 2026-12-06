plugins { java }
repositories { mavenCentral() }
java { toolchain { languageVersion = JavaLanguageVersion.of(27) } }
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.release = 27 }
val compiler = file("../../dist/irkut-compiler.jar")
val mode = providers.gradleProperty("irkutMode").orElse("opt")
val generated = layout.buildDirectory.dir(mode.map { "irkut/$it" })
val compileIrkut = tasks.register("compileIrkut") {
    inputs.file(compiler)
    inputs.file("kernels.irk")
    inputs.property("mode", mode)
    outputs.dir(generated)
    doLast {
        require(mode.get() in listOf("opt", "no-opt"))
        val out = generated.get().asFile
        delete(out)
        val javaExe = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(27) }.get().executablePath.asFile.absolutePath
        val args = mutableListOf(javaExe, "-Dfile.encoding=UTF-8", "-jar", compiler.absolutePath, "build", file("kernels.irk").absolutePath, "--output", out.absolutePath)
        if (mode.get() == "no-opt") args.add("--no-opt")
        val process = ProcessBuilder(args).inheritIO().start()
        check(process.waitFor() == 0) { "Irkut compilation failed" }
        val entry = out.walkTopDown().filter { it.isFile && it.name.startsWith("\$IrkutEntry\$") && it.extension == "class" }.single()
        out.resolve("irkut-entry.txt").writeText(entry.relativeTo(out).invariantSeparatorsPath.removeSuffix(".class").replace('/', '.'))
    }
}
val localJmh = providers.gradleProperty("jmhLibDir").orElse(providers.environmentVariable("IRKUT_JMH_LIB_DIR"))
dependencies {
    implementation(files(compiler))
    if (localJmh.isPresent) {
        val directory = file(localJmh.get())
        val core = directory.resolve("jmh-core-1.37.jar")
        val processor = directory.resolve("jmh-generator-annprocess-1.37.jar")
        val jopt = directory.resolve("jopt-simple-5.0.4.jar")
        val math = directory.resolve("commons-math3-3.6.1.jar")
        val missing = listOf(core, processor, jopt, math).filterNot { it.isFile }
        require(missing.isEmpty()) { "Missing local JMH dependencies: ${missing.joinToString()}" }
        implementation(files(core, jopt, math))
        annotationProcessor(files(processor, core, jopt, math))
    } else {
        implementation("org.openjdk.jmh:jmh-core:1.37")
        annotationProcessor("org.openjdk.jmh:jmh-generator-annprocess:1.37")
    }
}
val benchmarkClasspath = sourceSets.main.get().runtimeClasspath + files(generated)
tasks.register<JavaExec>("parity") {
    dependsOn(tasks.classes, compileIrkut)
    classpath = benchmarkClasspath
    mainClass.set("irkutbench.jmh.KernelSupport")
}
tasks.register<JavaExec>("jmh") {
    dependsOn(tasks.classes, compileIrkut)
    classpath = benchmarkClasspath
    mainClass.set("org.openjdk.jmh.Main")
    val smoke = providers.gradleProperty("jmhSmoke").map { it.toBoolean() }.orElse(false)
    val profile = providers.gradleProperty("jmhProfile").orElse("full")
    val result = layout.buildDirectory.file(mode.map { "results/jmh-$it.json" })
    doFirst {
        result.get().asFile.parentFile.mkdirs()
        args("irkutbench.jmh.Block2Bench.*", "-prof", "gc", "-rf", "json", "-rff", result.get().asFile.absolutePath, "-foe", "true")
        require(profile.get() in listOf("full", "short"))
        if (smoke.get()) args("-f", "1", "-wi", "1", "-i", "1", "-w", "100ms", "-r", "100ms", "-p", "size=1024")
        else if (profile.get() == "short") args("-f", "3", "-wi", "3", "-i", "5", "-w", "250ms", "-r", "250ms", "-jvmArgs", "-Xms256m -Xmx512m")
    }
}

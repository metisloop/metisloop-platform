plugins {
    base // Provides 'clean' and 'build' tasks
}

// --- Configuration ---
val pythonCmd = "python3.11"
val venvDir = file("venv")
val venvPython = venvDir.resolve("bin/python")
val venvPip = venvDir.resolve("bin/pip")

// --- Python Virtual Environment Setup ---
val setupPythonEnv by tasks.registering(Exec::class) {
    group = "python"
    description = "Sets up Python virtual environment"
    enabled = !venvDir.exists() // skip if venv already exists

    commandLine(pythonCmd, "-m", "venv", venvDir.absolutePath)

    doFirst { println("🐍 Creating virtual environment in $venvDir") }
}

// --- Install Python Requirements ---
val installRequirements by tasks.registering(Exec::class) {
    group = "python"
    description = "Install Python dependencies from requirements.txt"
    dependsOn(setupPythonEnv)

    commandLine(venvPip.absolutePath, "install", "-r", "requirements.txt")
}

// --- Generate Python gRPC Stubs for ALL protos ---
val generatePythonGrpc by tasks.registering(Exec::class) {
    group = "python"
    description = "Generate Python gRPC stubs for all protos"
    dependsOn(installRequirements)

    val protoDirs = listOf(
        projectDir.resolve("../api/src/main/proto").absoluteFile,          // browser-use
        projectDir.resolve("../../../shared/proto/src/main/proto").absoluteFile // shared
    )

    val outputDir = layout.buildDirectory.dir("generated/sources/proto/main/python")
    doFirst { outputDir.get().asFile.mkdirs() }

    // Collect proto files as *relative to their root include path*
    val protoFiles = protoDirs.flatMap { dir ->
        fileTree(dir) { include("**/*.proto") }.files.map { file ->
            dir.toPath().relativize(file.toPath()).toString() // relative path
        }.map { relPath -> dir.absolutePath + "/" + relPath } // reattach to correct base
    }

    val includes = protoDirs.map { "-I=$it" }

    commandLine(
        venvPython.absolutePath,
        "-m", "grpc_tools.protoc",
        *includes.toTypedArray(),
        "--python_out=${outputDir.get().asFile.absolutePath}",
        "--grpc_python_out=${outputDir.get().asFile.absolutePath}",
        *protoFiles.toTypedArray()
    )
}


// --- Copy Generated Stubs into src/main/python ---
val copyProtoPythonStubs by tasks.registering(Copy::class) {
    group = "python"
    description = "Copy generated Python stubs into src/main/python"
    dependsOn(generatePythonGrpc)

    val generatedStubs = file("build/generated/sources/proto/main/python")
    val outputDir = file("src/main/python")

    from(generatedStubs)
    into(outputDir)

    doFirst { outputDir.mkdirs() }

    doLast {
        // add __init__.py recursively
        outputDir.walkTopDown()
            .filter { it.isDirectory && it != outputDir }
            .forEach { dir ->
                val init = File(dir, "__init__.py")
                if (!init.exists()) init.writeText("")
            }
        println("✔ Copied stubs from browser-use and shared into src/main/python")
    }
}

// --- Hook Python tasks into build ---
tasks.named("build") {
    dependsOn(copyProtoPythonStubs, installRequirements)
}

// --- Run Python Main ---
val runMain by tasks.registering(Exec::class) {
    group = "application"
    description = "Run main.py"
    dependsOn(tasks.named("build"))

    commandLine(venvPython.absolutePath, "src/main/python/main.py")
}

// --- Run Python Tests ---
val pythonTest by tasks.registering(Exec::class) {
    group = "verification"
    description = "Run Python tests"
    dependsOn(installRequirements)

    commandLine(venvPython.absolutePath, "-m", "pytest", "src/main/python/tests")
}

// --- Clean Python Artifacts ---
val cleanPython by tasks.registering(Delete::class) {
    group = "build"
    description = "Clean Python artifacts"
    delete(venvDir)
    delete("build/generated")
    delete("src/main/python/metisloop") // wipe generated stubs
}

// --- Hook into standard clean ---
tasks.findByName("clean")?.dependsOn(cleanPython)

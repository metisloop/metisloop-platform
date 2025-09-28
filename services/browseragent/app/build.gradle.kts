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

    commandLine(pythonCmd, "-m", "venv", venvDir.absolutePath)

    // Check if setup is needed at execution time (not configuration time)
    onlyIf {
        val shouldRun = !venvDir.exists() || !venvPip.exists()
        if (!shouldRun) {
            println("✅ Python virtual environment already exists and is functional")
        }
        shouldRun
    }

    // Clean up broken venv if it exists but pip is missing
    doFirst {
        if (venvDir.exists() && !venvPip.exists()) {
            println("🧹 Cleaning up broken virtual environment")
            delete(venvDir)
        }
    }

    doFirst {
        if (!venvDir.exists()) {
            println("🐍 Creating virtual environment in $venvDir")
        } else {
            println("🐍 Recreating virtual environment in $venvDir (pip missing)")
        }
    }
}

// --- Validate Python Environment ---
val validatePythonEnv by tasks.registering {
    group = "python"
    description = "Validates that Python environment is functional"
    dependsOn(setupPythonEnv)

    doLast {
        if (!venvDir.exists()) {
            throw GradleException("Python virtual environment directory does not exist: $venvDir")
        }
        if (!venvPython.exists()) {
            throw GradleException("Python executable not found: $venvPython")
        }
        if (!venvPip.exists()) {
            throw GradleException("Pip executable not found: $venvPip")
        }
        println("✅ Python environment validated successfully")
    }
}

// --- Install Python Requirements ---
val installRequirements by tasks.registering(Exec::class) {
    group = "python"
    description = "Install Python dependencies from requirements.txt"
    dependsOn(validatePythonEnv)

    commandLine(venvPip.absolutePath, "install", "-r", "requirements.txt")

    // Ensure requirements.txt exists
    doFirst {
        if (!file("requirements.txt").exists()) {
            throw GradleException("requirements.txt not found in ${projectDir}")
        }
    }
}

// --- Generate Python gRPC Stubs for ALL protos ---
val generatePythonGrpc by tasks.registering(Exec::class) {
    group = "python"
    description = "Generate Python gRPC stubs for all protos"
    dependsOn(installRequirements)

    val protoDirs = listOf(
        projectDir.resolve("../api/src/main/proto").absoluteFile,          // browser-use
        projectDir.resolve("../../../shared/lib/src/main/proto").absoluteFile // shared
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


// --- Generate Database Stubs ---
val generateDbStubs by tasks.registering(GradleBuild::class) {
    group = "python"
    description = "Generate database stubs from browseragent db module"
    dir = projectDir.resolve("../db")
    tasks = listOf("generateDbStubs")
}

// --- Copy Database Stubs ---
val copyDbPythonStubs by tasks.registering(Copy::class) {
    group = "python"
    description = "Copy generated database stubs into src/main/python"
    dependsOn(generateDbStubs)

    val dbStubsDir = file("../db/build/generated/source/main/kotlin")
    val outputDir = file("src/main/python")

    from(dbStubsDir)
    into(outputDir)

    doFirst { outputDir.mkdirs() }

    doLast {
        println("✔ Copied database stubs into src/main/python")
    }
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

// --- Ensure Python Environment for Build ---
val ensurePythonEnv by tasks.registering {
    group = "python"
    description = "Ensures Python environment is ready for any operation"
    dependsOn(installRequirements)
}

// --- Hook Python tasks into build ---
tasks.named("build") {
    dependsOn(ensurePythonEnv, copyProtoPythonStubs, copyDbPythonStubs)
}

// Make sure any task that might be run directly has the environment ready
tasks.matching { it.name in listOf("generatePythonGrpc", "copyProtoPythonStubs", "copyDbPythonStubs", "runMain", "pythonTest") }.configureEach {
    dependsOn(ensurePythonEnv)
}

// --- Run Python Main ---
val runMain by tasks.registering(Exec::class) {
    group = "application"
    description = "Run main.py"
    // Dependencies handled by ensurePythonEnv through tasks.matching above

    commandLine(venvPython.absolutePath, "src/main/python/main.py")
}

// --- Run Python Tests ---
val pythonTest by tasks.registering(Exec::class) {
    group = "verification"
    description = "Run Python tests"
    // Dependencies handled by ensurePythonEnv through tasks.matching above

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

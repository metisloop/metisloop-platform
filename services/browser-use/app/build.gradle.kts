plugins {
    alias(libs.plugins.pythonPlugin)
}

pythonPlugin {
    pythonVersion = "3.11"
    installDir = file("venv")
    // Use a more stable conda version that works better with Ubuntu 24.04
    condaVersion = "py311_24.7.1-0"
    condaInstaller = "Miniconda3"
}

val setupPythonEnv by tasks.registering {
    group = "python"
    description = "Sets up Python virtual environment and installs dependencies"

    dependsOn(installRequirements)
}

val installRequirements by tasks.registering(com.pswidersk.gradle.python.VenvTask::class) {
    group = "python"
    description = "Install Python dependencies from requirements.txt"

    venvExec = "pip"
    args = listOf("install", "-r", "requirements.txt")
    workingDir = projectDir
}

val generatePythonGrpc by tasks.registering(com.pswidersk.gradle.python.VenvTask::class) {
    dependsOn(setupPythonEnv)

    val protoSrcs = listOf(
        "../api/src/main/proto",
        "../../../shared/proto/src/main/proto"
    )
    val protoFile = "../api/src/main/proto/metisloop/services/browseruse/api/agent_service.proto"
    val outputDir = layout.buildDirectory.dir("generated/sources/proto/main/python")

    doFirst {
        mkdir(outputDir.get().asFile)
    }

    val includes = protoSrcs.flatMap { listOf("-I=$it") }

    venvExec = "python"
    args = listOf(
        "-m", "grpc_tools.protoc",
        *includes.toTypedArray(),
        "--python_out=${outputDir.get().asFile.absolutePath}",
        "--grpc_python_out=${outputDir.get().asFile.absolutePath}",
        protoFile
    )
    workingDir = projectDir
}

val copyProtoPythonStubs by tasks.registering(Copy::class) {
    // generate stubs first
    dependsOn(":services:browser-use:api:generateProto")
    dependsOn(":shared:proto:generateProto")
    dependsOn(generatePythonGrpc)

    val outputDir = file("src/main/python")
    val browserApiStubs = file("../app/build/generated/sources/proto/main/python")
    val sharedApiStubs = file("../../../shared/proto/build/generated/sources/proto/main/python")

    from(browserApiStubs)
    from(sharedApiStubs)
    into(outputDir)

    doFirst {
        outputDir.mkdirs()
    }

    doLast {
        // drop __init__.py into every subdirectory except the root
        outputDir.walkTopDown()
            .filter { it.isDirectory && it != outputDir }
            .forEach { dir ->
                val init = File(dir, "__init__.py")
                if (!init.exists()) init.writeText("")
            }
        println("✔ Copied stubs; package root is src/main/python/com/…")
    }
}

val build by tasks.registering {
    group = "build"
    description = "Assembles the Python stubs and sets up the module."

    dependsOn(setupPythonEnv)
    dependsOn(copyProtoPythonStubs)
}

val pythonTest by tasks.registering(com.pswidersk.gradle.python.VenvTask::class) {
    group = "python"
    description = "Run Python tests"
    dependsOn(setupPythonEnv)

    venvExec = "python"
    args = listOf("-m", "pytest", "src/main/python/tests")
    workingDir = projectDir
}

val runMain by tasks.registering(com.pswidersk.gradle.python.VenvTask::class) {
    group = "application"
    description = "Run main.py using the virtual environment"
    dependsOn(setupPythonEnv, copyProtoPythonStubs)

    venvExec = "python"
    args = listOf("src/main/python/main.py")
    workingDir = projectDir
}

val clean by tasks.registering(Delete::class) {
    group = "build"
    description = "Cleans generated Python stubs and build artifacts"
    delete("src/main/python/metisloop")
    delete("build")
}

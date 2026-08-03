package com.sorenson.androidtest.testing

import java.io.File

/**
 * Access to the module's own Kotlin sources, so a couple of architectural rules can be asserted
 * rather than merely documented: `domain` never touches `R`, and the API key is never written into a
 * source file.
 */
object SourceTree {
    private const val PACKAGE_PATH = "src/main/java/com/sorenson/androidtest"

    /** Root of the `:app` module, resolved from wherever Gradle sets the test working directory. */
    private val moduleRoot: File by lazy {
        listOf(File("."), File("app"), File("../app"))
            .map { it.absoluteFile.normalize() }
            .firstOrNull { File(it, PACKAGE_PATH).isDirectory }
            ?: error("Could not locate the :app module from ${File(".").absolutePath}")
    }

    /**
     * Every `.kt` file under `src/main/java/com/sorenson/androidtest/[relativePackagePath]`.
     * Pass an empty string for the whole production source set.
     */
    fun mainSources(relativePackagePath: String = ""): List<File> {
        val root = File(moduleRoot, PACKAGE_PATH).resolve(relativePackagePath)
        require(root.isDirectory) { "No such source directory: ${root.absolutePath}" }
        return root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }
}

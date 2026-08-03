package com.sorenson.androidtest

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * AC-12: no Pexels API key may be committed anywhere in the repository.
 *
 * Spec 001's guard only scanned Kotlin files under `src/main`, which is why a key sat unnoticed in
 * `app/build.gradle.kts` for several commits. This one scans **every tracked file** — Gradle
 * scripts, docs and resources included — so the same gap cannot reopen somewhere else.
 *
 * The key travels through `local.properties` (gitignored) or the `PEXELS_API_KEY` environment
 * variable, and reaches the code only as `BuildConfig.PEXELS_API_KEY`.
 */
class ApiKeyNotCommittedTest {
    /**
     * Pexels keys are 56 characters of `[A-Za-z0-9]`. Matching the shape rather than a literal
     * means this test keeps working after the key is rotated — and means the test file itself does
     * not have to contain a key in order to look for one.
     */
    private val keyPattern = Regex("""\b[A-Za-z0-9]{50,64}\b""")

    /** Long alphanumeric runs that are legitimately not keys. */
    private val allowedPrefixes =
        listOf(
            "sha256",
            "sha512",
            "abcdefghijklmnopqrstuvwxyz",
        )

    private val repoRoot: File by lazy {
        generateSequence(File(".").absoluteFile.normalize()) { it.parentFile }
            .firstOrNull { File(it, ".git").exists() }
            ?: error("Could not locate the repository root")
    }

    private fun trackedFiles(): List<File> {
        val process =
            ProcessBuilder("git", "ls-files")
                .directory(repoRoot)
                .redirectErrorStream(true)
                .start()
        val paths = process.inputStream.bufferedReader().use { it.readLines() }
        process.waitFor()
        return paths.map { File(repoRoot, it) }.filter { it.isFile }
    }

    @Test
    fun `no tracked file contains anything shaped like a pexels api key`() {
        // Given every file git is tracking
        val tracked = trackedFiles()
        assertTrue("git ls-files returned nothing; the scan would pass vacuously", tracked.isNotEmpty())

        // When each text file is scanned for a 50-64 character alphanumeric run
        val offenders =
            tracked
                .filterNot { it.extension.lowercase() in BINARY_EXTENSIONS }
                // This test necessarily describes the pattern it looks for, so exclude itself.
                .filterNot { it.name == "ApiKeyNotCommittedTest.kt" }
                .mapNotNull { file ->
                    val hit =
                        runCatching { file.readText() }
                            .getOrNull()
                            ?.let { text ->
                                keyPattern.findAll(text).map(MatchResult::value).firstOrNull(::looksLikeAKey)
                            }
                    hit?.let { file.relativeTo(repoRoot).path to it }
                }

        // Then there are none: a key reaches the app only through BuildConfig
        assertTrue(
            "Possible API key committed in: ${offenders.map { it.first }}",
            offenders.isEmpty(),
        )
    }

    /** A run of hex, or of a single repeated character, is a checksum or padding rather than a key. */
    private fun looksLikeAKey(candidate: String): Boolean {
        if (allowedPrefixes.any { candidate.startsWith(it, ignoreCase = true) }) return false
        if (candidate.all { it.isDigit() }) return false
        if (candidate.matches(Regex("[0-9a-f]+"))) return false
        if (candidate.none { it.isDigit() }) return false
        return candidate.any { it.isUpperCase() } && candidate.any { it.isLowerCase() }
    }

    private companion object {
        val BINARY_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "jar", "apk", "keystore", "ttf", "otf")
    }
}

package com.sorenson.androidtest.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Body of a Pexels error response.
 *
 * Real 404 and 400 bodies are `{"status":404,"code":"Not Found"}` and
 * `{"status":400,"code":"No query param given"}` — **`message` is absent**, not empty. It therefore
 * has to be optional with a default, or every error response would fail to decode and the whole
 * error table would collapse into `Serialization`.
 */
@Serializable
data class PexelsErrorDto(
    val status: Int,
    val code: String,
    val message: String? = null,
)

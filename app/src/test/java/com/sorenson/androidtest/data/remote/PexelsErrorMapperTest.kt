package com.sorenson.androidtest.data.remote

import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.testing.Fixtures
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * The AC-11 failure table, one row at a time.
 *
 * HTTP outcomes are produced by a real request against [MockWebServer] so the `HttpException` under
 * test carries a genuine status line, body and headers — the 429 case in particular depends on the
 * `x-ratelimit-reset` response header actually being on the wire. Transport failures are handed to
 * the mapper directly, which AC-11 allows ("MockWebServer **or a stubbed call**"), because a DNS
 * failure cannot be staged through a loopback server.
 *
 * The Retrofit instance is assembled here rather than through `PexelsApi.create` on purpose: the
 * only production code under test in this file is [PexelsErrorMapper].
 */
class PexelsErrorMapperTest {
    private lateinit var server: MockWebServer
    private lateinit var api: PexelsApi

    private val mapper = PexelsErrorMapper()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(
                    Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()),
                ).build()
                .create(PexelsApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `AC-11 an unknown host maps to NoInternet`() {
        // Given the device cannot resolve the API host
        val failure = UnknownHostException("api.pexels.com")

        // When it is mapped
        val error = mapper.map(failure)

        // Then the user is told about connectivity, not about DNS
        assertEquals(VideoError.NoInternet, error)
    }

    @Test
    fun `AC-11 a refused connection maps to NoInternet`() {
        // Given the connection could not be established
        val failure = ConnectException("Failed to connect")

        // When it is mapped
        val error = mapper.map(failure)

        // Then it is the same actionable outcome as an unresolved host
        assertEquals(VideoError.NoInternet, error)
    }

    @Test
    fun `AC-11 a socket timeout maps to Timeout`() {
        // Given the request was accepted but no response arrived
        val failure = SocketTimeoutException("timeout")

        // When it is mapped
        val error = mapper.map(failure)

        // Then it is distinguished from a missing connection, since retrying makes sense
        assertEquals(VideoError.Timeout, error)
    }

    @Test
    fun `AC-11 HTTP 401 maps to Unauthorized`() {
        // Given the API rejects the key
        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(401).setBody("""{"error":"Unauthorized"}"""))

        // Then the key problem is surfaced as such
        assertEquals(VideoError.Unauthorized, error)
    }

    @Test
    fun `AC-11 HTTP 403 maps to Unauthorized as well`() {
        // Given the key is valid but not allowed to perform the call
        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(403).setBody("""{"error":"Forbidden"}"""))

        // Then it folds into the same variant: from the user's side the request was not authorised
        assertEquals(VideoError.Unauthorized, error)
    }

    @Test
    fun `AC-11 HTTP 404 with the real error body maps to NotFound`() {
        // Given the captured 404 body, which carries status and code but no message
        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(404).setBody(Fixtures.error404))

        // Then the absent message does not derail the mapping into Serialization
        assertEquals(VideoError.NotFound, error)
    }

    @Test
    fun `AC-11 HTTP 400 maps to BadRequest carrying the code of the error body`() {
        // Given the captured 400 body, whose code is "No query param given"
        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(400).setBody(Fixtures.error400))

        // Then the API's own code survives into the domain, so the message can be specific
        assertEquals(VideoError.BadRequest(code = "No query param given"), error)
    }

    @Test
    fun `AC-11 HTTP 429 maps to RateLimited carrying the x-ratelimit-reset header`() {
        // Given a throttled response that announces when the quota resets
        val response =
            MockResponse()
                .setResponseCode(429)
                .addHeader("x-ratelimit-limit", "25000")
                .addHeader("x-ratelimit-remaining", "0")
                .addHeader("x-ratelimit-reset", "1750000000")
                .setBody("")

        // When the failure is mapped
        val error = errorFor(response)

        // Then the reset instant is preserved for a future "try again in N minutes" message
        assertEquals(VideoError.RateLimited(resetEpochSeconds = 1_750_000_000L), error)
    }

    @Test
    fun `AC-11 HTTP 429 without the reset header maps to RateLimited with a null reset`() {
        // Given a throttled response with no quota metadata
        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(429).setBody(""))

        // Then the variant is still RateLimited; only the extra detail is missing
        assertEquals(VideoError.RateLimited(resetEpochSeconds = null), error)
    }

    @Test
    fun `AC-11 HTTP 429 with an unparseable reset header maps to RateLimited with a null reset`() {
        // Given a reset header that is not a number
        val response = MockResponse().setResponseCode(429).addHeader("x-ratelimit-reset", "soon").setBody("")

        // When the failure is mapped
        val error = errorFor(response)

        // Then the header is ignored rather than crashing the mapper
        assertEquals(VideoError.RateLimited(resetEpochSeconds = null), error)
    }

    @Test
    fun `AC-11 HTTP 500 maps to Server carrying the status code`() {
        // Given the API is broken
        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(500).setBody(""))

        // Then the code is kept for logs while the message stays generic
        assertEquals(VideoError.Server(httpCode = 500), error)
    }

    @Test
    fun `AC-11 HTTP 503 maps to Server carrying the status code`() {
        // Given the API is temporarily unavailable
        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(503).setBody(""))

        // Then the same variant is used, with its own code
        assertEquals(VideoError.Server(httpCode = 503), error)
    }

    @Test
    fun `AC-11 a truncated JSON body maps to Serialization`() {
        // Given a 200 response whose payload is cut off mid-object
        val truncated = Fixtures.popularPage1.take(120)

        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(200).setBody(truncated))

        // Then the decoding problem is reported as such, not as an unknown failure
        assertEquals(VideoError.Serialization, error)
    }

    @Test
    fun `AC-11 an unclassified status maps to Unknown with a description`() {
        // Given a status the table does not cover
        // When the failure is mapped
        val error = errorFor(MockResponse().setResponseCode(418).setBody(""))

        // Then nothing is lost: the variant is Unknown and it explains itself
        assertTrue("expected Unknown but was $error", error is VideoError.Unknown)
        assertNotNull((error as VideoError.Unknown).description)
    }

    @Test
    fun `AC-11 no exception ever escapes the mapper`() {
        // Given every failure exercised above, plus a bare exception with no message
        val failures =
            listOf(
                UnknownHostException("api.pexels.com"),
                SocketTimeoutException("timeout"),
                IllegalStateException(),
            )

        // When each is mapped
        val errors = failures.map { mapper.map(it) }

        // Then each produced a value instead of rethrowing
        assertEquals(failures.size, errors.size)
    }

    /**
     * Issues a real request against [server] and returns the mapped failure. `runBlocking` is
     * intentional here: nothing under test is a coroutine state machine, the call is just the cheapest
     * way to obtain a genuine `HttpException` with headers attached.
     */
    private fun errorFor(response: MockResponse): VideoError {
        server.enqueue(response)
        val thrown =
            runBlocking {
                runCatching { api.popular(page = 1, perPage = 20) }.exceptionOrNull()
            }
        assertNotNull("Expected the call to fail for $response", thrown)
        return mapper.map(thrown!!)
    }
}

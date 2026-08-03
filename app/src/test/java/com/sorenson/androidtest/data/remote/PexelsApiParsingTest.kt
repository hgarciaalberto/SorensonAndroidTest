package com.sorenson.androidtest.data.remote

import com.sorenson.androidtest.BuildConfig
import com.sorenson.androidtest.data.remote.dto.PexelsErrorDto
import com.sorenson.androidtest.data.remote.dto.VideoDto
import com.sorenson.androidtest.data.remote.mapper.toDomain
import com.sorenson.androidtest.domain.model.VideoQuality
import com.sorenson.androidtest.testing.Fixtures
import com.sorenson.androidtest.testing.SourceTree
import com.sorenson.androidtest.testing.TestVideos
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Parsing and authentication, exercised end to end against payloads captured from the **live**
 * Pexels API.
 *
 * The client comes from `PexelsApi.create`, not from a Retrofit instance assembled in the test: the
 * two configuration decisions under test — the lenient JSON of AC-12 and the `Authorization` header
 * of AC-13 — live in production code, so testing a locally configured client would prove nothing.
 */
class PexelsApiParsingTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `AC-12 the popular videos payload parses into the paginated wrapper`() {
        // Given the captured response of GET /v1/videos/popular
        server.enqueue(jsonResponse(Fixtures.popularPage1))

        // When it is requested
        val page = runBlocking { api().popular(page = 1, perPage = 2) }

        // Then the paging metadata and the videos list both survive
        assertEquals(1, page.page)
        assertEquals(2, page.perPage)
        assertEquals(8000, page.totalResults)
        assertEquals(2, page.videos.size)

        val firstVideo = page.videos[0]
        assertEquals(TestVideos.EUCALYPTUS_ID, firstVideo.id)
        assertEquals("Cup of  Couple", firstVideo.user.name)
        assertTrue(firstVideo.image.isNotBlank())
        assertEquals(5, firstVideo.videoFiles.size)
    }

    @Test
    fun `AC-12 the detail payload parses as a bare video object with no wrapper`() {
        // Given the captured response of GET /v1/videos/videos/6963395, which has no wrapper at all
        server.enqueue(jsonResponse(Fixtures.videoDetail))

        // When it is requested
        val video = runBlocking { api().video(TestVideos.EUCALYPTUS_ID) }

        // Then a single video is produced, with its source resolution and its renditions
        assertEquals(TestVideos.EUCALYPTUS_ID, video.id)
        assertEquals(1080, video.width)
        assertEquals(1920, video.height)
        assertEquals(7, video.duration)
        assertEquals(5, video.videoFiles.size)
        assertEquals("hd", video.videoFiles[1].quality)
    }

    @Test
    fun `AC-12 a payload with null full_res and avg_color and an empty tags list parses`() {
        // Given the captured detail payload, in which all three fields are exactly that
        server.enqueue(jsonResponse(Fixtures.videoDetail))

        // When it is requested
        val video = runBlocking { api().video(TestVideos.EUCALYPTUS_ID) }

        // Then the nullable fields arrive as null and the empty collection as empty
        assertNull(video.fullRes)
        assertNull(video.avgColor)
        assertTrue(video.tags.isEmpty())
    }

    @Test
    fun `AC-12 an unknown extra JSON field does not break deserialization`() {
        // Given the captured payload with a field the app does not model
        val withExtraField = Fixtures.videoDetail.replaceFirst("{", """{"unmodelled_future_field": 42,""")
        server.enqueue(jsonResponse(withExtraField))

        // When it is requested
        val video = runBlocking { api().video(TestVideos.EUCALYPTUS_ID) }

        // Then the client tolerates it, so a server-side addition cannot break the app
        assertEquals(TestVideos.EUCALYPTUS_ID, video.id)
    }

    @Test
    fun `AC-12 an error body that omits message parses with a null message`() {
        // Given the real 404 body, which carries status and code only
        val body = Fixtures.error404

        // When it is decoded
        val error = Json.decodeFromString<PexelsErrorDto>(body)

        // Then the absent field defaults instead of failing the whole decode
        assertEquals(404, error.status)
        assertEquals("Not Found", error.code)
        assertNull(error.message)
    }

    @Test
    fun `AC-12 the real 400 error body parses and keeps its code`() {
        // Given the real 400 body
        val body = Fixtures.error400

        // When it is decoded
        val error = Json.decodeFromString<PexelsErrorDto>(body)

        // Then the code is available for the BadRequest variant, and message is again absent
        assertEquals(400, error.status)
        assertEquals("No query param given", error.code)
        assertNull(error.message)
    }

    @Test
    fun `AC-12 a parsed video dto maps onto the domain model`() {
        // Given the captured detail payload, decoded into its DTO
        val dto = Json { ignoreUnknownKeys = true }.decodeFromString<VideoDto>(Fixtures.videoDetail)

        // When it is mapped to the domain
        val video = dto.toDomain()

        // Then the tolerances of the wire format are absorbed: no nullability leaks upwards
        assertEquals(TestVideos.EUCALYPTUS_ID, video.id)
        assertEquals(1080, video.width)
        assertEquals(1920, video.height)
        assertEquals(7, video.durationSeconds)
        assertEquals("Cup of  Couple", video.author.name)
        assertTrue(video.thumbnailUrl.isNotBlank())
        assertEquals(5, video.files.size)
        assertEquals(VideoQuality.SD, video.files[0].quality)
        assertEquals(VideoQuality.HD, video.files[1].quality)
    }

    @Test
    fun `AC-13 the popular request carries the Authorization header with the configured key`() {
        // Given a client built the way the DI module builds it
        server.enqueue(jsonResponse(Fixtures.popularPage1))

        // When any request is issued
        runBlocking { api().popular(page = 1, perPage = 2) }
        val recorded = server.takeRequest()

        // Then the key travels on every request, read from BuildConfig rather than from a literal
        assertEquals(BuildConfig.PEXELS_API_KEY, recorded.getHeader("Authorization"))
        assertEquals("/videos/popular?page=1&per_page=2", recorded.path)
    }

    @Test
    fun `AC-13 the detail request carries the header and hits the doubled videos segment`() {
        // Given the same client
        server.enqueue(jsonResponse(Fixtures.videoDetail))

        // When the detail endpoint is requested
        runBlocking { api().video(TestVideos.EUCALYPTUS_ID) }
        val recorded = server.takeRequest()

        // Then the header is present and the path keeps the doubled segment, which is the real one
        assertEquals(BuildConfig.PEXELS_API_KEY, recorded.getHeader("Authorization"))
        assertEquals("/videos/videos/${TestVideos.EUCALYPTUS_ID}", recorded.path)
    }

    @Test
    fun `AC-13 the api key is never written into a production source file`() {
        // Given every Kotlin file of the production source set
        val sources = SourceTree.mainSources()

        // When they are scanned for the key value
        val offenders = sources.filter { it.readText().contains(BuildConfig.PEXELS_API_KEY) }

        // Then none of them contains it: the only path to the key is BuildConfig, fed by
        // local.properties. The build script's documented fallback is out of this scan by design.
        assertTrue("API key hardcoded in: ${offenders.map { it.name }}", offenders.isEmpty())
    }

    @Test
    fun `AC-12 an id larger than Int MAX_VALUE parses, because Pexels ids overflow Int`() {
        // Given the captured search response, in which one author's id is 2148225362 — larger than
        // Int.MAX_VALUE (2147483647). Found by running the app: the request returned HTTP 200 and
        // the app still showed "the server sent something this app could not read", because the DTO
        // modelled ids as Int.
        server.enqueue(jsonResponse(Fixtures.searchOcean))

        // When the search endpoint is requested
        val page = runBlocking { api().search(query = "ocean", page = 1, perPage = 20) }

        // Then the whole page parses and the oversized id survives intact
        assertEquals(20, page.videos.size)
        val oversized = page.videos.map { it.user.id }.first { it > Int.MAX_VALUE.toLong() }
        assertEquals(2_148_225_362L, oversized)
    }

    private fun api(): PexelsApi =
        PexelsApi.create(
            baseUrl = server.url("/").toString(),
            apiKey = BuildConfig.PEXELS_API_KEY,
        )

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .addHeader("Content-Type", "application/json; charset=utf-8")
            .setBody(body)
}

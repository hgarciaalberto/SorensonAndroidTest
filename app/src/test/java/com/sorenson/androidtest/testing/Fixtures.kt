package com.sorenson.androidtest.testing

/**
 * Payloads captured from the **live** Pexels API and committed under `src/test/resources/fixtures`.
 *
 * Parsing against real bytes rather than against hand-written JSON is the point: if the published
 * contract drifts — a field disappears, a type changes — these tests fail instead of the app.
 */
object Fixtures {
    /** Paginated wrapper returned by `GET /v1/videos/popular`: two videos, 8000 total results. */
    val popularPage1: String get() = read("videos_popular_page1.json")

    /** Bare video object returned by `GET /v1/videos/videos/6963395` — no wrapper around it. */
    val videoDetail: String get() = read("video_detail.json")

    /**
     * Real `GET /v1/videos/search?query=ocean` response.
     *
     * Kept because it contains a `user.id` of **2148225362**, which is larger than `Int.MAX_VALUE`.
     * Parsing it into a DTO whose ids are `Int` fails, which is exactly the bug it guards against.
     */
    val searchOcean: String get() = read("videos_search_ocean.json")

    /** Real 404 body. Note it carries `status` and `code` only: there is no `message` field. */
    val error404: String get() = read("error_404.json")

    /** Real 400 body, `{"status":400,"code":"No query param given"}`. Also has no `message`. */
    val error400: String get() = read("error_400.json")

    private fun read(name: String): String =
        requireNotNull(Fixtures::class.java.getResourceAsStream("/fixtures/$name")) {
            "Missing fixture /fixtures/$name on the unit-test classpath"
        }.bufferedReader().use { it.readText() }
}

package com.sorenson.androidtest

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sorenson.androidtest.domain.model.Author
import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.model.VideoPage
import com.sorenson.androidtest.domain.model.VideoQuality
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.util.AppResult
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.core.context.unloadKoinModules
import org.koin.dsl.module

/**
 * The clauses of spec 001 that could only ever be verified on a rendered screen, and which the
 * `/validate` audit correctly flagged as untested: the row actually displays what it should, tapping
 * it navigates carrying the id, and the detail screen renders the metadata for that id.
 *
 * The repository is replaced with a fake through Koin, so the test is deterministic and does not
 * depend on the live Pexels API or on network conditions.
 */
@RunWith(AndroidJUnit4::class)
class CatalogNavigationTest {
    private val composeRule = createAndroidComposeRule<MainActivity>()

    /**
     * Koin must be overridden *before* [MainActivity] launches, otherwise the catalog ViewModel is
     * built against the real repository. A [RuleChain] guarantees that ordering; putting the
     * override in `@Before` would be too late.
     */
    private val koinOverrideRule =
        object : TestWatcher() {
            override fun starting(description: Description) {
                loadKoinModules(fakeRepositoryModule)
            }

            override fun finished(description: Description) {
                unloadKoinModules(fakeRepositoryModule)
            }
        }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(koinOverrideRule).around(composeRule)

    @Test
    fun theCatalogRendersWhatEachRowPromises() {
        // Given the catalog loaded with two known videos
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodesWithTextSafely(AUTHOR_ONE)
        }

        // Then the row shows author, duration and — added in spec 003 — resolution and rendition
        // count, rather than the two mostly-empty fields spec 001 rendered
        composeRule.onNodeWithText(AUTHOR_ONE).assertIsDisplayed()
        composeRule.onNodeWithText("0:07").assertIsDisplayed()
        composeRule.onNodeWithText("1080x1920").assertIsDisplayed()
        composeRule.onNodeWithText("9:16").assertIsDisplayed()
    }

    @Test
    fun tappingARowOpensTheDetailForThatVideo() {
        // Given the catalog is showing the second video
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodesWithTextSafely(AUTHOR_TWO)
        }

        // When that row is tapped
        composeRule.onNodeWithText(AUTHOR_TWO).performClick()
        composeRule.waitForIdle()

        // Then the detail screen for THAT video is shown: its own author and its own source
        // resolution, which proves the id travelled through the route
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.video_detail_title)).assertIsDisplayed()
        composeRule.onNodeWithText(AUTHOR_TWO).assertIsDisplayed()
        composeRule.onNodeWithText("2160x4096").assertIsDisplayed()
    }

    @Test
    fun theDetailScreenListsEverythingKnownAboutTheVideo() {
        // Given the detail screen of the first video
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodesWithTextSafely(AUTHOR_ONE)
        }
        composeRule.onNodeWithText(AUTHOR_ONE).performClick()
        composeRule.waitForIdle()

        // Then every metadata label of AC-15 is present. The list is deliberately longer than one
        // screen, so each label is scrolled to rather than assumed to be above the fold — asserting
        // without scrolling would only be testing the screen height of whichever device runs this.
        with(composeRule.activity) {
            listOf(
                R.string.detail_author,
                R.string.detail_author_url,
                R.string.detail_duration,
                R.string.detail_resolution,
                R.string.detail_aspect_ratio,
                R.string.detail_video_id,
                R.string.detail_renditions,
                R.string.detail_current_quality,
                R.string.detail_current_resolution,
            ).forEach { label ->
                composeRule
                    .onNodeWithText(getString(label))
                    .performScrollTo()
                    .assertIsDisplayed()
            }
        }
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val AUTHOR_ONE = "Cup of  Couple"
        const val AUTHOR_TWO = "cottonbro studio"

        fun videoFile(
            id: Long,
            quality: VideoQuality,
            width: Int,
            height: Int,
        ) = VideoFile(
            id = id,
            quality = quality,
            fileType = "video/mp4",
            width = width,
            height = height,
            link = "https://videos.pexels.com/video-files/$id.mp4",
            fps = 25.0,
            sizeBytes = 1_000_000,
        )

        val videoOne =
            Video(
                id = 6963395L,
                width = 1080,
                height = 1920,
                durationSeconds = 7,
                thumbnailUrl = "https://images.pexels.com/videos/6963395/thumbnail.jpeg",
                author = Author(3716105L, AUTHOR_ONE, "https://www.pexels.com/@cup-of-couple"),
                files = listOf(videoFile(1L, VideoQuality.HD, 1080, 1920), videoFile(2L, VideoQuality.SD, 540, 960)),
            )

        val videoTwo =
            Video(
                id = 5386411L,
                width = 2160,
                height = 4096,
                durationSeconds = 95,
                thumbnailUrl = "https://images.pexels.com/videos/5386411/thumbnail.jpeg",
                author = Author(1437723L, AUTHOR_TWO, "https://www.pexels.com/@cottonbro"),
                files = listOf(videoFile(3L, VideoQuality.HD, 1080, 2048)),
            )

        val fakeRepositoryModule =
            module {
                single<VideoRepository> {
                    object : VideoRepository {
                        override suspend fun popularVideos(
                            page: Int,
                            perPage: Int,
                        ): AppResult<VideoPage> =
                            AppResult.Success(
                                VideoPage(listOf(videoOne, videoTwo), page = page, totalResults = 2),
                            )

                        override suspend fun searchVideos(
                            query: String,
                            page: Int,
                            perPage: Int,
                        ): AppResult<VideoPage> =
                            AppResult.Success(
                                VideoPage(listOf(videoTwo), page = page, totalResults = 1),
                            )

                        override suspend fun video(id: Long): AppResult<Video> =
                            AppResult.Success(if (id == videoTwo.id) videoTwo else videoOne)
                    }
                }
            }
    }
}

/** `waitUntil` needs a boolean; this keeps the call sites readable. */
private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTextSafely(
    text: String,
): Boolean =
    onAllNodes(
        androidx.compose.ui.test
            .hasText(text),
    ).fetchSemanticsNodes().isNotEmpty()

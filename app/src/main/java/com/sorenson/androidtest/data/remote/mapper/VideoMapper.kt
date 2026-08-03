package com.sorenson.androidtest.data.remote.mapper

import com.sorenson.androidtest.data.remote.dto.VideoDto
import com.sorenson.androidtest.data.remote.dto.VideoFileDto
import com.sorenson.androidtest.data.remote.dto.VideoUserDto
import com.sorenson.androidtest.domain.model.Author
import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.model.VideoQuality

/**
 * DTO to domain translation.
 *
 * Absorbs the tolerances of the wire format — `null` optional fields, empty collections, unclassified
 * `quality` strings — so nothing above `data` has to deal with nullability that carries no meaning.
 */
fun VideoDto.toDomain(): Video =
    Video(
        id = id,
        width = width,
        height = height,
        durationSeconds = duration,
        thumbnailUrl = image,
        author = user.toDomain(),
        // Renditions with no usable link or no dimensions cannot be played or ranked, so they are
        // dropped here rather than being carried upwards as nullable fields nobody can act on.
        files = videoFiles.mapNotNull { it.toDomainOrNull() },
    )

private fun VideoUserDto.toDomain(): Author =
    Author(
        id = id,
        name = name,
        url = url.orEmpty(),
    )

private fun VideoFileDto.toDomainOrNull(): VideoFile? {
    val fileWidth = width ?: return null
    val fileHeight = height ?: return null
    if (link.isBlank()) return null
    return VideoFile(
        id = id,
        quality = VideoQuality.fromApiValue(quality),
        fileType = fileType.orEmpty(),
        width = fileWidth,
        height = fileHeight,
        link = link,
        // Parsed by the DTO since spec 001 and previously discarded; the detail screen shows them.
        fps = fps,
        sizeBytes = size,
    )
}

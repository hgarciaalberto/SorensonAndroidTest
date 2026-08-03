package com.sorenson.androidtest.data.remote.mapper

import com.sorenson.androidtest.data.remote.dto.VideoDto
import com.sorenson.androidtest.domain.model.Video

/**
 * DTO to domain translation.
 *
 * Absorbs the tolerances of the wire format — `null` optional fields, empty collections, unclassified
 * `quality` strings — so nothing above `data` has to deal with nullability that carries no meaning.
 */
fun VideoDto.toDomain(): Video = TODO("T5 — implemented in the /implement phase")

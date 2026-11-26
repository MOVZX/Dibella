package org.movzx.dibella.model

import androidx.compose.runtime.Immutable
import com.squareup.moshi.JsonClass
import org.movzx.dibella.model.GenerationMeta

@Immutable
@JsonClass(generateAdapter = true)
data class CivitaiImage(
    val id: Long,
    val url: String,
    val width: Int?,
    val height: Int?,
    val nsfw: Boolean?,
    val type: String? = "image",
    val baseModel: String? = null,
    val meta: GenerationMeta? = null,
)

@JsonClass(generateAdapter = true)
data class CivitaiApiResponse(val items: List<CivitaiImage>, val metadata: Metadata)

@JsonClass(generateAdapter = true) data class Metadata(val nextCursor: String?)

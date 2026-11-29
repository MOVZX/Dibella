package org.movzx.dibella.model

import androidx.compose.runtime.Immutable
import com.squareup.moshi.JsonClass

@Immutable
@JsonClass(generateAdapter = true)
data class CivitaiSearchResult(
    val id: Long,
    val url: String,
    val width: Int?,
    val height: Int?,
    val nsfwLevel: Int,
    val type: String?,
)

@JsonClass(generateAdapter = true)
data class SearchPayloadData(
    val items: List<CivitaiSearchResult> = emptyList(),
    val nextCursor: Int? = null,
    val correctedQuery: String? = null,
    val refused: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class SearchPayload(val json: SearchPayloadData)

private val EMPTY = SearchPayload(SearchPayloadData())

@JsonClass(generateAdapter = true)
data class SearchResponse(
    val result: SearchEnvelope? = null,
    val data: SearchPayload? = null,
) {
    /** Accepts both `{"data":{...}}` and the `{"result":{"data":{...}}}` envelope. */
    fun payload(): SearchPayloadData = (result?.data ?: data ?: EMPTY).json
}

@JsonClass(generateAdapter = true)
data class SearchEnvelope(val data: SearchPayload?)

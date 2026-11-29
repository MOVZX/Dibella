package org.movzx.dibella.data

import com.squareup.moshi.Moshi
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import org.movzx.dibella.api.CivitaiApi
import org.movzx.dibella.api.CivitaiSearchApi
import org.movzx.dibella.model.CivitaiApiResponse
import org.movzx.dibella.model.CivitaiSearchResult
import org.movzx.dibella.util.Logger

@Singleton
class SearchRepository
@Inject
constructor(
    private val civitaiSearchApi: CivitaiSearchApi,
    private val civitaiApi: CivitaiApi,
    private val moshi: Moshi,
) {
    /**
     * Text search through Civitai's semanticImageSearch tRPC procedure.
     *
     * The input is a JSON string in the `input` query parameter. Sort accepts only
     * `relevance` and `newest`. Pagination uses an integer cursor; the request that
     * starts a search sends no cursor.
     */
    suspend fun search(
        query: String,
        type: String,
        sort: String,
        baseModels: List<String> = emptyList(),
        limit: Int = 50,
        cursor: Int? = null,
    ): Pair<List<CivitaiSearchResult>, Int?> {
        val safeLimit = limit.coerceIn(1, 100)
        var attempt = 0

        while (attempt < 3) {
            try {
                val input = buildInput(query, type, sort, baseModels, safeLimit, cursor)

                Logger.d("Dibella_Search", "Search Request | $input")

                val payload = civitaiSearchApi.search(input).payload()
                val hits = payload.items.filter { it.url.isNotBlank() }

                Logger.d(
                    "Dibella_Search",
                    "Search Response | Hits: ${hits.size}, NextCursor: ${payload.nextCursor}",
                )

                return hits to payload.nextCursor
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e

                attempt++

                Logger.e("Dibella_Search", "Search Error (Attempt $attempt): ${e.message}")

                if (attempt < 3) delay(2000L * attempt)
            }
        }

        throw Exception("Failed to search after $attempt attempts")
    }

    /**
     * Video search on the v1 images endpoint.
     *
     * Civitai exposes no text search for video to an API key, so the phrase becomes a tag filter
     * and sorting maps to the v1 sort values. Pagination uses the opaque feed cursor.
     */
    suspend fun searchVideos(
        tagIds: String?,
        sort: String,
        nsfw: String,
        baseModels: List<String>,
        limit: Int,
        cursor: String?,
    ): Pair<List<CivitaiSearchResult>, String?> {
        var attempt = 0

        while (attempt < 3) {
            try {
                val requestTags =
                    listOfNotNull(tagIds, baseModels.joinToString(",").ifEmpty { null })
                        .takeIf { it.isNotEmpty() }

                val response: CivitaiApiResponse =
                    civitaiApi.getImages(
                        limit = limit.coerceIn(1, 200),
                        nsfw = nsfw,
                        sort = if (sort == "Newest") "Newest" else "Most Reactions",
                        period = "AllTime",
                        type = "video",
                        tags = tagIds,
                        baseModels = baseModels.joinToString(",").ifEmpty { null },
                        withMeta = false,
                        cursor = cursor?.takeIf { it.isNotBlank() },
                    )

                val hits =
                    response.items
                        .filter { it.url.isNotBlank() && it.type.equals("video", ignoreCase = true) }
                        .map {
                            CivitaiSearchResult(
                                id = it.id,
                                url = it.url,
                                width = it.width,
                                height = it.height,
                                nsfwLevel = if (it.nsfw == true) 2 else 1,
                                type = it.type,
                            )
                        }

                Logger.d(
                    "Dibella_Search",
                    "Video Search Response | Tags: ${tagIds ?: "-"}, Hits: ${hits.size}, " +
                        "NextCursor: ${response.metadata.nextCursor}",
                )

                return hits to response.metadata.nextCursor
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e

                attempt++

                Logger.e("Dibella_Search", "Video Search Error (Attempt $attempt): ${e.message}")

                if (attempt < 3) delay(2000L * attempt)
            }
        }

        throw Exception("Failed to search videos after $attempt attempts")
    }

    private fun buildInput(
        query: String,
        type: String,
        sort: String,
        baseModels: List<String>,
        limit: Int,
        cursor: Int?,
    ): String {
        val map = mutableMapOf<String, Any>()

        map["query"] = query
        map["limit"] = limit
        map["sort"] =
            when (sort) {
                "Newest" -> "newest"
                else -> "relevance"
            }

        when (type) {
            "image" -> map["types"] = listOf("image")
            "video" -> map["types"] = listOf("video")
        }

        if (baseModels.isNotEmpty()) map["baseModels"] = baseModels

        if (cursor != null && cursor > 0) map["cursor"] = cursor

        return moshi.adapter(Map::class.java).toJson(mapOf("json" to map))
    }
}

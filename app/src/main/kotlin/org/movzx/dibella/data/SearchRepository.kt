package org.movzx.dibella.data

import com.squareup.moshi.Moshi
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import org.movzx.dibella.api.CivitaiSearchApi
import org.movzx.dibella.model.CivitaiSearchResult
import org.movzx.dibella.util.Logger

@Singleton
class SearchRepository
@Inject
constructor(
    private val civitaiSearchApi: CivitaiSearchApi,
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
        limit: Int = 50,
        cursor: Int? = null,
    ): Pair<List<CivitaiSearchResult>, Int?> {
        val safeLimit = limit.coerceIn(1, 100)
        var attempt = 0

        while (attempt < 3) {
            try {
                val input = buildInput(query, type, sort, safeLimit, cursor)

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

    private fun buildInput(
        query: String,
        type: String,
        sort: String,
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

        if (cursor != null && cursor > 0) map["cursor"] = cursor

        return moshi.adapter(Map::class.java).toJson(mapOf("json" to map))
    }
}

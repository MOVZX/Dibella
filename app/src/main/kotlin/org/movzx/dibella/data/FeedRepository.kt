package org.movzx.dibella.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.movzx.dibella.api.CivitaiApi
import org.movzx.dibella.model.CivitaiImage
import org.movzx.dibella.model.FeedItemCache
import org.movzx.dibella.model.GenerationInfo
import org.movzx.dibella.util.Logger

@Singleton
class FeedRepository
@Inject
constructor(
    private val civitaiApi: CivitaiApi,
    private val feedCacheDao: FeedCacheDao,
    private val preferencesRepository: UserPreferencesRepository,
) {
    suspend fun getGenerationInfo(imageId: Long): GenerationInfo {
        val apiKey =
            preferencesRepository.apiKey.first().ifBlank {
                preferencesRepository.searchApiKey.first()
            }
        val authorization = "Bearer $apiKey"
        val nsfw = preferencesRepository.nsfw.first()

        val detail =
            try {
                civitaiApi.getImageById(imageId, true, nsfw, authorization).items.firstOrNull()
                    ?: civitaiApi.getImageByQuery(imageId, true, false, nsfw, authorization)
                        .items.firstOrNull()
            } catch (e: Exception) {
                Logger.e("Dibella_Meta", "Metadata fetch failed for $imageId: ${e.message}")
                return GenerationInfo(error = e.message ?: "Request failed")
            }

        if (detail == null) return GenerationInfo(error = "Image not found")

        val meta = detail.meta?.meta
            ?: return GenerationInfo(
                model = detail.baseModel,
                error = "No meta block for this image",
            )

        val modelNames = mutableListOf<String>()
        meta.model?.takeIf { it.isNotBlank() }?.let { modelNames.add(it) }

        meta.models?.filter { it.isNotBlank() }?.let { modelNames.addAll(it) }

        meta.resources?.forEach { resource ->
            val name = resource.name?.takeIf { it.isNotBlank() } ?: return@forEach

            modelNames.add(name)
        }

        meta.civitaiResources?.forEach { resource ->
            val versionId = resource.modelVersionId ?: return@forEach

            try {
                val version = civitaiApi.getModelVersion(versionId)
                val model = civitaiApi.getModel(version.modelId)
                val name = model.name?.takeIf { it.isNotBlank() } ?: return@forEach

                modelNames.add(name)
            } catch (e: Exception) {
                Logger.e("Dibella_Meta", "Model lookup failed for $versionId: ${e.message}")
            }
        }

        return GenerationInfo(
            model = modelNames.distinct().joinToString(", ").ifBlank { detail.baseModel },
            prompt = meta.prompt?.takeIf { it.isNotBlank() },
        )
    }

    suspend fun getCachedFeed(type: String): List<CivitaiImage> {
        return feedCacheDao.getFeed(type).map { it.toCivitaiImage() }
    }

    suspend fun clearCache(type: String) {
        feedCacheDao.clearFeed(type)
    }

    suspend fun fetchImages(
        type: String,
        nsfw: String,
        sort: String,
        period: String,
        tagIds: String?,
        baseModel: String?,
        limit: Int,
        cursor: String?,
        isNew: Boolean,
        startOrderIndex: Int = 0,
    ): Pair<List<CivitaiImage>, String?> {
        var attempt = 0
        var currentCursor = cursor

        while (attempt < 3) {
            try {
                Logger.d(
                    "Dibella_Net",
                    "API Request | Type: $type, Limit: $limit, Cursor: $currentCursor",
                )

                val apiCursor = currentCursor?.let {
                    val base = it.substringBefore("|")
                    "$base|bdx:{}"
                }

                val response =
                    civitaiApi.getImages(
                        limit = limit,
                        nsfw = nsfw,
                        sort = sort,
                        period = period,
                        type = type,
                        tags = tagIds,
                        baseModels = baseModel,
                        cursor = apiCursor,
                    )

                val items = response.items.distinctBy { it.id }
                val nextCursor = response.metadata.nextCursor

                val cacheItems = items.mapIndexed { index, image ->
                    FeedItemCache.fromCivitaiImage(image, type, startOrderIndex + index)
                }

                if (isNew) feedCacheDao.replaceFeed(type, cacheItems)
                else feedCacheDao.insertOrUpdateFeed(cacheItems)

                return items to nextCursor
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e

                attempt++

                Logger.e("Dibella_Net", "API Error (Attempt $attempt): ${e.message}")

                val newCursor = currentCursor?.let {
                    val base = it.substringBefore("|").toLongOrNull()?.let { n -> (n + 1).toString() }
                    base
                }

                if (newCursor != null) {
                    currentCursor = newCursor

                    Logger.d("Dibella_Cache", "Cursor recovery: incremented to $newCursor")
                }

                if (attempt < 3) delay((2000L * attempt).coerceAtMost(10000L))
            }
        }

        throw Exception("Failed to fetch images after $attempt attempts")
    }
}

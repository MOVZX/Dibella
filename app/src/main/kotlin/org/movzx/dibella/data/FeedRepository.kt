package org.movzx.dibella.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.movzx.dibella.api.CivitaiApi
import org.movzx.dibella.model.CivitaiImage
import org.movzx.dibella.model.FeedItemCache
import org.movzx.dibella.model.FavoriteMeta
import org.movzx.dibella.model.GenerationInfo
import org.movzx.dibella.model.GenerationMeta
import org.movzx.dibella.util.Logger

@Singleton
class FeedRepository
@Inject
constructor(
    private val civitaiApi: CivitaiApi,
    private val feedCacheDao: FeedCacheDao,
    private val favoriteMetaDao: FavoriteMetaDao,
    private val preferencesRepository: UserPreferencesRepository,
) {
    private val modelNameByModelId = java.util.concurrent.ConcurrentHashMap<Long, String>()
    private val modelNameByModelVersionId = java.util.concurrent.ConcurrentHashMap<Long, String>()

    /** `urn:air:sdxl:checkpoint:civitai:827184@2883731` menyimpan id model Civitai. */
    private val CIVITAI_URN = Regex("civitai:(\\d+)")

    suspend fun getGenerationInfo(imageId: Long): GenerationInfo {
        val apiKey =
            preferencesRepository.apiKey.first()
        val authorization = "Bearer $apiKey"

        // Param nsfw pada endpoint ini adalah ambang level, bukan sakelar. Level X saja yang
        // mengembalikan item Soft, Mature dan X, jadi metadata diminta dengan level paling longgar.
        val nsfw = "X"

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

        // Sebagian item tidak punya blok generasi di Civitai (terutama video), tapi modelnya sering tetap ada.
        val meta =
            detail.meta?.meta
                ?: return GenerationInfo(baseModel = detail.baseModel)

        val modelNames = LinkedHashSet<String>()

        meta.civitaiResources?.forEach { resource ->
            val versionId = resource.modelVersionId ?: return@forEach

            modelNameForVersion(versionId)?.let { modelNames.add(it) }
        }

        // `Model` kadang berisi URN Air, yang menyimpan id model Civitai.
        readableModelName(meta.Model)?.let { value ->
            val modelId = CIVITAI_URN.find(value)?.groupValues?.get(1)?.toLongOrNull()

            if (modelId != null) modelNameForModel(modelId)?.let { modelNames.add(it) }
            else modelNames.add(value)
        }

        meta.models?.filter { it.isNotBlank() }?.forEach { modelNames.add(it) }

        return GenerationInfo(
            model = modelNames.joinToString(", ").ifBlank { null },
            modelVersionId =
                meta.civitaiResources
                    ?.mapNotNull { resource -> resource.modelVersionId }
                    ?.firstOrNull(),
            resources = readableResourceNames(meta),
            baseModel = detail.baseModel,
            prompt = meta.prompt?.takeIf { it.isNotBlank() },
            negativePrompt = meta.negativePrompt?.takeIf { it.isNotBlank() },
            sampler = meta.sampler?.takeIf { it.isNotBlank() },
            steps = meta.steps,
            cfgScale = meta.cfgScale,
            seed = meta.seed,
            size = meta.Size?.takeIf { it.isNotBlank() },
        )
    }

    /** Sebagian uploader menulis string "None" di key `Model`. */
    private fun readableModelName(value: String?): String? =
        value?.takeIf { it.isNotBlank() && !it.equals("None", ignoreCase = true) }

    private fun readableResourceNames(meta: GenerationMeta?): String? =
        meta?.resources
            ?.mapNotNull { resource -> resource.name?.takeIf { name -> name.isNotBlank() } }
            ?.distinct()
            ?.joinToString(", ")
            ?.takeIf { it.isNotBlank() }

    /** Nama model Civitai dari id versi, dengan cache per id. */
    private suspend fun modelNameForVersion(modelVersionId: Long): String? {
        modelNameByModelVersionId[modelVersionId]?.let { return it }

        val modelId =
            try {
                civitaiApi.getModelVersion(modelVersionId).modelId
            } catch (e: Exception) {
                Logger.e(
                    "Dibella_Meta",
                    "Model version lookup failed for $modelVersionId: ${e.message}",
                )

                return null
            }

        val name = modelNameForModel(modelId) ?: return null

        modelNameByModelVersionId[modelVersionId] = name

        return name
    }

    private suspend fun modelNameForModel(modelId: Long): String? {
        modelNameByModelId[modelId]?.let { return it }

        return try {
            civitaiApi.getModel(modelId).name?.takeIf { it.isNotBlank() }?.also {
                modelNameByModelId[modelId] = it
            }
        } catch (e: Exception) {
            Logger.e("Dibella_Meta", "Model lookup failed for $modelId: ${e.message}")

            null
        }
    }

    /** Metadata tersimpan untuk satu item, atau null bila belum pernah diambil. */
    suspend fun storedGenerationInfo(imageId: Long): GenerationInfo? =
        favoriteMetaDao.get(imageId)?.toGenerationInfo()

    /** Ambil metadata dari server lalu simpan ke disk. Keselamatan tidak disimpan. */
    suspend fun refreshGenerationInfo(imageId: Long): GenerationInfo {
        val info = getGenerationInfo(imageId)

        if (info.error.isNullOrBlank()) saveGenerationInfo(imageId, info)

        return info
    }

    /** Isi nama model yang masih tertunda, lalu perbarui baris metadata. */
    suspend fun completeGenerationInfo(imageId: Long, info: GenerationInfo): GenerationInfo {
        val versionId = info.modelVersionId ?: return info

        if (!info.model.isNullOrBlank()) return info

        val name = modelNameForVersion(versionId) ?: return info
        val filled = info.copy(model = name)

        saveGenerationInfo(imageId, filled)

        return filled
    }

    /**
     * Isi metadata untuk favorit yang belum punya baris.
     *
     * Satu request memuat 40 id, jadi 1.000 favorit butuh puluhan request.
     */
    suspend fun fillFavoriteMetadata(limit: Int = 120): Int =
        withContext(Dispatchers.IO) {
            val ids = favoriteMetaDao.missingIds(limit)

            if (ids.isEmpty()) return@withContext 0

            var stored = 0

            ids.chunked(40).forEach { chunk ->
                try {
                    val response =
                        civitaiApi.getImagesByIds(
                            ids = chunk.joinToString(","),
                            withMeta = true,
                            nsfw = "X",
                            limit = chunk.size,
                        )

                    response.items.filter { it.id != 0L }.forEach { detail ->
                        val meta = detail.meta?.meta

                        favoriteMetaDao.save(
                            FavoriteMeta(
                                imageId = detail.id,
                                model = readableModelName(meta?.Model),
                                modelVersionId =
                                    meta?.civitaiResources
                                        ?.mapNotNull { it.modelVersionId }
                                        ?.firstOrNull(),
                                resources = readableResourceNames(meta),
                                baseModel = detail.baseModel,
                                prompt = meta?.prompt?.takeIf { it.isNotBlank() },
                                negativePrompt = meta?.negativePrompt?.takeIf { it.isNotBlank() },
                                sampler = meta?.sampler?.takeIf { it.isNotBlank() },
                                steps = meta?.steps,
                                cfgScale = meta?.cfgScale,
                                seed = meta?.seed,
                                size = meta?.Size?.takeIf { it.isNotBlank() },
                                fetchedAt = System.currentTimeMillis(),
                            )
                        )

                        stored++
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e

                    Logger.e("Dibella_Meta", "Metadata fill failed for ${chunk.size} ids: ${e.message}")
                }
            }

            Logger.d("Dibella_Meta", "Metadata fill: stored $stored rows from ${ids.size} ids")

            stored
        }

    private suspend fun saveGenerationInfo(imageId: Long, info: GenerationInfo) {
        favoriteMetaDao.save(
            FavoriteMeta(
                imageId = imageId,
                model = info.model,
                modelVersionId = info.modelVersionId,
                resources = info.resources,
                baseModel = info.baseModel,
                prompt = info.prompt,
                negativePrompt = info.negativePrompt,
                sampler = info.sampler,
                steps = info.steps,
                cfgScale = info.cfgScale,
                seed = info.seed,
                size = info.size,
                fetchedAt = System.currentTimeMillis(),
            )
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

                val response =
                    civitaiApi.getImages(
                        limit = limit,
                        nsfw = nsfw,
                        sort = sort,
                        period = period,
                        type = type,
                        tags = tagIds,
                        baseModels = baseModel,
                        withMeta = false,
                        cursor = currentCursor,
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

                val newCursor =
                    currentCursor?.toLongOrNull()?.let { n -> (n + 1).toString() }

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

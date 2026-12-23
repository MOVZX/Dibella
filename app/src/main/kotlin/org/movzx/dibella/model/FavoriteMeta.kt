package org.movzx.dibella.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Metadata generasi untuk satu favorit, tersimpan di disk.
 *
 * Panel Info membaca baris ini lebih dulu, jadi membuka item yang sama tidak selalu membuat
 * request baru. `modelVersionId` menyimpan tautan model yang belum diurai menjadi nama.
 */
@Entity(tableName = "favorite_meta")
data class FavoriteMeta(
    @PrimaryKey val imageId: Long,
    val model: String? = null,
    val modelVersionId: Long? = null,
    val resources: String? = null,
    val baseModel: String? = null,
    val prompt: String? = null,
    val negativePrompt: String? = null,
    val sampler: String? = null,
    val steps: Int? = null,
    val cfgScale: Float? = null,
    val seed: Long? = null,
    val size: String? = null,
    val fetchedAt: Long = 0L,
) {
    fun toGenerationInfo(): GenerationInfo =
        GenerationInfo(
            model = model,
            modelVersionId = modelVersionId,
            resources = resources,
            baseModel = baseModel,
            prompt = prompt,
            negativePrompt = negativePrompt,
            sampler = sampler,
            steps = steps,
            cfgScale = cfgScale,
            seed = seed,
            size = size,
        )
}

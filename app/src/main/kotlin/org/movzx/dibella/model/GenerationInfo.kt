package org.movzx.dibella.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import org.movzx.dibella.model.CivitaiImage

@JsonClass(generateAdapter = true)
data class ImageDetailResponse(val items: List<ImageDetail>)

@JsonClass(generateAdapter = true)
data class ImageDetail(
    val baseModel: String? = null,
    val meta: ImageMetaWrapper? = null,
)

@JsonClass(generateAdapter = true)
data class ImageMetaWrapper(val meta: GenerationMeta? = null)

@JsonClass(generateAdapter = true)
data class GenerationMeta(
    @field:Json(name = "Model") val model: String? = null,
    val modelVersionId: Long? = null,
    val models: List<String>? = null,
    val prompt: String? = null,
    val negativePrompt: String? = null,
    val resources: List<GenerationResource>? = null,
    @field:Json(name = "civitaiResources") val civitaiResources: List<CivitaiResource>? = null,
    val steps: Int? = null,
    val sampler: String? = null,
    val cfgScale: Float? = null,
    val seed: Long? = null,
)

@JsonClass(generateAdapter = true)
data class GenerationResource(
    val name: String? = null,
    val type: String? = null,
    val weight: Float? = null,
)

@JsonClass(generateAdapter = true)
data class CivitaiResource(
    val type: String? = null,
    val modelVersionId: Long? = null,
    val weight: Float? = null,
)

@JsonClass(generateAdapter = true)
data class ModelVersionInfo(val modelId: Long, val name: String? = null)

@JsonClass(generateAdapter = true)
data class ModelInfo(val name: String? = null, val type: String? = null)

data class GenerationInfo(
    val model: String? = null,
    val prompt: String? = null,
    val error: String? = null,
) {
    companion object {
        fun from(image: CivitaiImage): GenerationInfo {
            val meta = image.meta
            val modelNames = mutableListOf<String>()
            meta?.model?.takeIf { it.isNotBlank() }?.let { modelNames.add(it) }

            meta?.models?.filter { it.isNotBlank() }?.let { modelNames.addAll(it) }

            meta?.resources?.forEach { resource ->
                val name = resource.name?.takeIf { it.isNotBlank() } ?: return@forEach

                modelNames.add(name)
            }

            return GenerationInfo(
                model = modelNames.distinct().joinToString(", ").ifBlank { image.baseModel },
                prompt = meta?.prompt?.takeIf { it.isNotBlank() },
            )
        }
    }
}

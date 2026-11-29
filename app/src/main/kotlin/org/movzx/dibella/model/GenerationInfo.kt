package org.movzx.dibella.model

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

/**
 * Reads Civitai generation metadata.
 *
 * The key set is free-form: `Size`, `Version`, `hashes`, `workflow` and dozens of extension keys
 * appear per uploader. The generated adapter rejects an object whose keys are not declared, so
 * one such post empties the whole feed page. `withGenerateAdapter = false` uses the reflective
 * adapter, which skips unknown keys.
 *
 * Property names must match the JSON keys: the reflective adapter ignores @Json(name = ...).
 */
@JsonClass(generateAdapter = false)
data class GenerationMeta(
    val Model: String? = null,
    val modelVersionId: Long? = null,
    val models: List<String>? = null,
    val prompt: String? = null,
    val negativePrompt: String? = null,
    val resources: List<GenerationResource>? = null,
    val civitaiResources: List<CivitaiResource>? = null,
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
        /** Null when the item carries no generation data, so the caller fetches it online. */
        fun from(image: CivitaiImage): GenerationInfo? {
            val meta = image.meta
            val modelNames = mutableListOf<String>()
            meta?.Model?.takeIf { it.isNotBlank() }?.let { modelNames.add(it) }

            meta?.models?.filter { it.isNotBlank() }?.let { modelNames.addAll(it) }

            meta?.resources?.forEach { resource ->
                val name = resource.name?.takeIf { it.isNotBlank() } ?: return@forEach

                modelNames.add(name)
            }

            val model = modelNames.distinct().joinToString(", ").ifBlank { image.baseModel.orEmpty() }
            val prompt = meta?.prompt?.takeIf { it.isNotBlank() }

            if (model.isBlank() && prompt == null) return null

            return GenerationInfo(model = model, prompt = prompt)
        }
    }
}

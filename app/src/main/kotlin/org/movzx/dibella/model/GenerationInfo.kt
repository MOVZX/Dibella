package org.movzx.dibella.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ImageDetailResponse(val items: List<ImageDetail>)

@JsonClass(generateAdapter = true)
data class ImageDetail(
    val id: Long = 0,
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
    val Size: String? = null,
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
    /** Nama model dari Civitai, atau nilai `Model` dari metadata bila tidak ada tautan Civitai. */
    val model: String? = null,
    /** Tautan model yang belum diurai menjadi nama. */
    val modelVersionId: Long? = null,
    /** Nama berkas dari blok `resources`, dipisah koma. */
    val resources: String? = null,
    val baseModel: String? = null,
    val prompt: String? = null,
    val negativePrompt: String? = null,
    val sampler: String? = null,
    val steps: Int? = null,
    val cfgScale: Float? = null,
    val seed: Long? = null,
    val size: String? = null,
    val error: String? = null,
)

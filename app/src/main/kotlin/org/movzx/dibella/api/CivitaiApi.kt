package org.movzx.dibella.api

import org.movzx.dibella.model.CivitaiApiResponse
import org.movzx.dibella.model.ImageDetailResponse
import org.movzx.dibella.model.ModelInfo
import org.movzx.dibella.model.ModelVersionInfo
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface CivitaiApi {
    @GET("images")
    suspend fun getImages(
        @Query("limit") limit: Int = 200,
        @Query("nsfw") nsfw: String = "None",
        @Query("sort") sort: String = "Most Reactions",
        @Query("period") period: String = "AllTime",
        @Query("type") type: String = "image",
        @Query("tags") tags: String? = null,
        @Query("baseModels") baseModels: String? = null,
        @Query("withMeta") withMeta: Boolean = true,
        @Query("useIndex") useIndex: Boolean = true,
        @Query("cursor") cursor: String? = null,
    ): CivitaiApiResponse

    /**
     * Banyak id dalam satu request, untuk mengisi metadata favorit.
     *
     * Bentuk `meta` pada respons ini sama dengan [getImageById]: `{ id, meta: { ... } }`.
     */
    @GET("images")
    suspend fun getImagesByIds(
        @Query("ids") ids: String,
        @Query("withMeta") withMeta: Boolean = true,
        @Query("nsfw") nsfw: String = "X",
        @Query("limit") limit: Int = 40,
    ): ImageDetailResponse

    @GET("images")
    suspend fun getImageById(
        @Query("imageId") imageId: Long,
        @Query("withMeta") withMeta: Boolean = true,
        @Query("nsfw") nsfw: String = "None",
        @Header("Authorization") authorization: String,
    ): ImageDetailResponse

    @GET("images")
    suspend fun getImageByQuery(
        @Query("imageId") imageId: Long,
        @Query("withMeta") withMeta: Boolean = true,
        @Query("useIndex") useIndex: Boolean = false,
        @Query("nsfw") nsfw: String = "None",
        @Header("Authorization") authorization: String,
    ): ImageDetailResponse

    @GET("model-versions/{id}")
    suspend fun getModelVersion(@Path("id") id: Long): ModelVersionInfo

    @GET("models/{id}")
    suspend fun getModel(@Path("id") id: Long): ModelInfo
}

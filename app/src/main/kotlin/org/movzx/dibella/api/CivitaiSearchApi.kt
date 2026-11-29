package org.movzx.dibella.api

import org.movzx.dibella.model.SearchResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface CivitaiSearchApi {
    @GET("trpc/semanticImageSearch.search")
    suspend fun search(@Query("input") input: String): SearchResponse
}

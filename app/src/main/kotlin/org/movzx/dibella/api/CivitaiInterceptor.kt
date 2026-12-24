package org.movzx.dibella.api

import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Interceptor
import okhttp3.Response
import org.movzx.dibella.data.UserPreferencesRepository
import org.movzx.dibella.util.Logger

/**
 * Injects the client->backend API key as a Bearer token on every request and
 * logs it. The backend validates this key and injects the Civitai key itself
 * when it talks upstream.
 */
@Singleton
class CivitaiInterceptor @Inject constructor(private val repository: UserPreferencesRepository) :
    Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val apiKey = repository.interceptorSettings.value.apiKey
        var request = chain.request()

        if (apiKey.isNotBlank()) {
            request = request.newBuilder().header("Authorization", "Bearer $apiKey").build()
        }

        Logger.d("Dibella_Net", "Request: ${request.method} ${request.url}")

        val response = chain.proceed(request)

        Logger.d("Dibella_Net", "Response: ${response.code} ${response.message} for ${response.request.url}")

        return response
    }
}
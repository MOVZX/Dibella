package org.movzx.dibella.api

import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Interceptor
import okhttp3.Response
import org.movzx.dibella.data.UserPreferencesRepository
import org.movzx.dibella.util.Logger

@Singleton
class CivitaiInterceptor @Inject constructor(private val repository: UserPreferencesRepository) :
    Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val settings = repository.interceptorSettings.value
        val apiKey = settings.apiKey
        val nsfwLevel = settings.nsfw
        val original = chain.request()
        var request = original
        val host = request.url.host
        val path = request.url.encodedPath
        val isCivitai = host.contains("civitai.com") || host.contains("civitai.red")
        val isApi = isCivitai && path.contains("/api/")
        val hasExplicitAuth = original.header("Authorization") != null

        if (isApi && nsfwLevel != "None" && isApi && !hasExplicitAuth) {
            val currentUrl = request.url.toString()
            val rewrittenUrl = currentUrl.replace("civitai.com", "civitai.red")

            if (rewrittenUrl != currentUrl)
                request = request.newBuilder().url(rewrittenUrl).build()
        }

        val requestBuilder = request.newBuilder()
        if (isCivitai) {
            requestBuilder.header(
                "User-Agent",
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36",
            )

            if (isApi && apiKey.isNotBlank() && !hasExplicitAuth)
                requestBuilder.header("Authorization", "Bearer $apiKey")
        }

        request = requestBuilder.build()

        Logger.d("Dibella_Net", "Request: ${request.method} ${request.url}")

        val response = chain.proceed(request)

        Logger.d("Dibella_Net", "Response: ${response.code} ${response.message} for ${response.request.url}")

        return response
    }
}

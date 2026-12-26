package org.movzx.dibella.api

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import org.movzx.dibella.util.CivitaiUrlBuilder

/**
 * Rewrites every /api/ request to the backend base URL chosen in Settings,
 * so the Retrofit singletons follow the user's choice without being rebuilt.
 * Media URLs are built fresh from [CivitaiUrlBuilder.backendBaseUrl] and are
 * left untouched here.
 */
class BackendBaseUrlInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (!request.url.encodedPath.startsWith("/api/")) return chain.proceed(request)

        val base =
            runCatching { CivitaiUrlBuilder.backendBaseUrl.toHttpUrl() }.getOrNull()
                ?: return chain.proceed(request)

        val newUrl =
            request.url
                .newBuilder()
                .scheme(base.scheme)
                .host(base.host)
                .port(base.port)
                .build()

        return chain.proceed(request.newBuilder().url(newUrl).build())
    }
}
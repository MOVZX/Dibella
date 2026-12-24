package org.movzx.dibella.util

import android.content.Context
import coil3.request.crossfade
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath

class CacheSizedImageLoader(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
) : coil3.ImageLoader {
    companion object {
        const val DEFAULT_DISK_GB = 2
        const val DEFAULT_MEMORY_MB = 512
        private const val BYTES_PER_GB = 1024L * 1024L * 1024L
        private const val BYTES_PER_MB = 1024L * 1024L
    }

    @Volatile
    private var delegate: coil3.ImageLoader =
        buildLoader(
            DEFAULT_DISK_GB.toLong() * BYTES_PER_GB,
            DEFAULT_MEMORY_MB.toLong() * BYTES_PER_MB,
        )

    @Volatile
    private var currentDiskBytes: Long = DEFAULT_DISK_GB.toLong() * BYTES_PER_GB

    @Volatile
    private var currentMemoryBytes: Long = DEFAULT_MEMORY_MB.toLong() * BYTES_PER_MB

    @Synchronized
    fun setCacheLimits(diskGb: Int, memoryMb: Int) {
        val diskBytes = diskGb.coerceAtLeast(1).toLong() * BYTES_PER_GB
        val memoryBytes = memoryMb.coerceAtLeast(1).toLong() * BYTES_PER_MB

        if (diskBytes == currentDiskBytes && memoryBytes == currentMemoryBytes) return

        val old = delegate

        try {
            old.shutdown()
        } catch (_: Exception) {
        }

        delegate = buildLoader(diskBytes, memoryBytes)
        currentDiskBytes = diskBytes
        currentMemoryBytes = memoryBytes
    }

    private fun buildLoader(maxDiskBytes: Long, maxMemoryBytes: Long): coil3.ImageLoader =
        coil3.ImageLoader.Builder(context)
            .components {
                add(coil3.network.okhttp.OkHttpNetworkFetcherFactory(okHttpClient))
                add(coil3.video.VideoFrameDecoder.Factory())
            }
            .memoryCache {
                coil3.memory.MemoryCache.Builder()
                    .maxSizeBytes(maxMemoryBytes)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                coil3.disk.DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(maxDiskBytes)
                    .build()
            }
            .crossfade(true)
            .build()

    override val defaults get() = delegate.defaults

    override val components get() = delegate.components

    override val memoryCache get() = delegate.memoryCache

    override val diskCache get() = delegate.diskCache

    override fun enqueue(request: coil3.request.ImageRequest) = delegate.enqueue(request)

    override suspend fun execute(request: coil3.request.ImageRequest) =
        delegate.execute(request)

    override fun shutdown() = delegate.shutdown()

    override fun newBuilder() = delegate.newBuilder()
}

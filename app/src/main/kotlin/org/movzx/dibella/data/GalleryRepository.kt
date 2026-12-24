package org.movzx.dibella.data

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.os.Environment
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.source
import org.movzx.dibella.BuildConfig
import org.movzx.dibella.model.CivitaiImage
import org.movzx.dibella.util.CivitaiUrlBuilder
import org.movzx.dibella.util.DuplicateDetector
import org.movzx.dibella.util.FileUtils
import org.movzx.dibella.util.Logger

@Singleton
class GalleryRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val preferencesRepository: UserPreferencesRepository,
) {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val videoMetadataDispatcher = Dispatchers.IO.limitedParallelism(16)
    private val _downloadedIds = kotlinx.coroutines.flow.MutableStateFlow<Set<Long>>(emptySet())
    val downloadedIds: kotlinx.coroutines.flow.StateFlow<Set<Long>> = _downloadedIds.asStateFlow()
    private val refreshMutex = Mutex()
    private val downloadMutexes = java.util.concurrent.ConcurrentHashMap<Long, Mutex>()

    private fun getDownloadMutex(id: Long): Mutex {
        return downloadMutexes.getOrPut(id) { Mutex() }
    }

    suspend fun refreshDownloadedIds() {
        refreshMutex.withLock {
            val path = preferencesRepository.downloadPath.first()
            val rootDir = getDownloadDir(path)

            if (!rootDir.exists()) {
                _downloadedIds.value = emptySet()

                return@withLock
            }

            val files = rootDir.listFiles() ?: emptyArray()

            val ids =
                files
                    .filter { it.isFile && it.name.startsWith("Dibella_") }
                    .mapNotNull { file ->
                        file.nameWithoutExtension.removePrefix("Dibella_").toLongOrNull()
                    }
                    .toSet()

            Logger.d("Dibella_IO", "Refreshed Downloaded IDs: ${ids.size} found in ${rootDir.name}")

            _downloadedIds.value = ids
        }
    }

    suspend fun scanDirectory(path: String?): List<CivitaiImage> =
        withContext(videoMetadataDispatcher) {
            val rootDir = getDownloadDir(path)

            if (!rootDir.exists()) return@withContext emptyList()

            val files = rootDir.listFiles() ?: emptyArray()
            val ids = mutableSetOf<Long>()

            val mediaFiles = files.filter { file ->
                if (!file.isFile) return@filter false

                val ext = file.extension.lowercase()

                ext in FileUtils.VIDEO_EXTENSIONS || ext in FileUtils.IMAGE_EXTENSIONS
            }

            for (file in mediaFiles) {
                if (file.name.startsWith("Dibella_"))
                    file.nameWithoutExtension.removePrefix("Dibella_").toLongOrNull()?.let {
                        ids.add(it)
                    }
            }

            val list = coroutineScope {
                mediaFiles
                    .map { file ->
                        async {
                            val ext = file.extension.lowercase()
                            val isVideo = ext in FileUtils.VIDEO_EXTENSIONS

                            val id =
                                if (file.name.startsWith("Dibella_")) {
                                    file.nameWithoutExtension
                                        .removePrefix("Dibella_")
                                        .toLongOrNull() ?: file.absolutePath.hashCode().toLong()
                                } else {
                                    file.nameWithoutExtension.filter { it.isDigit() }.toLongOrNull()
                                        ?: file.absolutePath.hashCode().toLong()
                                }

                            val (w, h) =
                                if (isVideo) extractVideoDimensions(file)
                                else extractImageDimensions(file)

                            CivitaiImage(
                                id = id,
                                url = file.absolutePath,
                                width = w,
                                height = h,
                                nsfw = false,
                                type = if (isVideo) "video" else "image",
                                meta = null,
                            )
                        }
                    }
                    .awaitAll()
            }

            refreshMutex.withLock { _downloadedIds.value = ids }

            list.sortedByDescending { img -> File(img.url).lastModified() }
        }

    private fun extractImageDimensions(file: File): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }

        BitmapFactory.decodeFile(file.absolutePath, options)

        return options.outWidth to options.outHeight
    }

    private fun extractVideoDimensions(file: File): Pair<Int, Int> {
        val retriever = MediaMetadataRetriever()

        return try {
            retriever.setDataSource(file.absolutePath)

            val rotation =
                retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0

            val vidW =
                retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0

            val vidH =
                retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0

            if (rotation == 90 || rotation == 270) vidH to vidW else vidW to vidH
        } catch (e: Exception) {
            Logger.e("Dibella_Codec", "Error reading video meta: ${e.message}")

            0 to 0
        } finally {
            retriever.release()
        }
    }

    /**
     * Removes one downloaded file.
     *
     * A file that another app created, a restore from backup for example, belongs to that owner,
     * so the file system refuses the delete. MediaStore is asked next, and it can return a consent
     * intent that the caller must launch.
     */
    suspend fun deleteLocalFile(image: CivitaiImage): DeleteOutcome =
        withContext(Dispatchers.IO) {
            try {
                val file = File(image.url)

                if (file.exists() && file.delete()) {
                    Logger.d(
                        "Dibella_IO",
                        "[${image.id}] Delete local file: true (file system) | Path: ${image.url}",
                    )

                    MediaScannerConnection.scanFile(context, arrayOf(image.url), null, null)
                    _downloadedIds.update { it - image.id }

                    return@withContext DeleteOutcome.Deleted
                }

                val uri = mediaStoreUri(image.url)

                if (uri == null) {
                    Logger.e(
                        "Dibella_IO",
                        "[${image.id}] Delete local file: false, no MediaStore row for ${image.url}",
                    )

                    return@withContext DeleteOutcome.Failed
                }

                val removed = context.contentResolver.delete(uri, null, null)

                Logger.d(
                    "Dibella_IO",
                    "[${image.id}] Delete local file: $removed rows (MediaStore) | Path: ${image.url}",
                )

                if (removed > 0) _downloadedIds.update { it - image.id }

                if (removed > 0) DeleteOutcome.Deleted else DeleteOutcome.Failed
            } catch (e: RecoverableSecurityException) {
                Logger.d(
                    "Dibella_IO",
                    "[${image.id}] Delete needs user consent: ${e.message}",
                )

                DeleteOutcome.NeedsConsent(e.userAction.actionIntent.intentSender)
            } catch (e: Exception) {
                Logger.e("Dibella_IO", "[${image.id}] Delete Exception: ${e.message}")

                DeleteOutcome.Failed
            }
        }

    /** Baris MediaStore yang menyimpan path ini, gambar lebih dulu lalu video. */
    private fun mediaStoreUri(path: String): Uri? {
        val collections =
            listOf(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            )

        for (collection in collections) {
            context.contentResolver
                .query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DATA} = ?",
                    arrayOf(path),
                    null,
                )
                ?.use { cursor ->
                    if (cursor.moveToFirst()) return ContentUris.withAppendedId(collection, cursor.getLong(0))
                }
        }

        return null
    }

    suspend fun downloadImage(image: CivitaiImage, onProgress: (Float) -> Unit): Result<String> =
        withContext(Dispatchers.IO) {
            getDownloadMutex(image.id).withLock {
                val startTime = System.currentTimeMillis()
                val isVideo = image.type == "video"
                val urlsToTry = mutableListOf<String>()
                val expanded = CivitaiUrlBuilder.expandUrl(image.url, image.type)
                val uuid = CivitaiUrlBuilder.extractCivitaiUuid(expanded)

                if (isVideo) {
                    if (uuid != null) {
                        urlsToTry.add(
                            "${BuildConfig.BACKEND_BASE_URL}/xG1nkqKTMzGDvpLrqFT7WA/$uuid/original=true/$uuid.mp4"
                        )

                        urlsToTry.add(
                            "${BuildConfig.BACKEND_BASE_URL}/file/civitai-media-cache/$uuid/original"
                        )

                        urlsToTry.add(
                            "${BuildConfig.BACKEND_BASE_URL}/file/civitai-media-cache/$uuid/default"
                        )
                    } else {
                        urlsToTry.add(CivitaiUrlBuilder.getVideoOriginalUrl(expanded))
                    }
                } else {
                    urlsToTry.add(CivitaiUrlBuilder.getImageOriginalUrl(expanded))
                }

                if (!urlsToTry.contains(expanded)) urlsToTry.add(expanded)

                try {
                    val downloadDir = getDownloadDir(preferencesRepository.downloadPath.first())

                    if (!downloadDir.exists()) downloadDir.mkdirs()

                    var lastError: Exception? = null

                    for (url in urlsToTry) {
                        try {
                            val request = Request.Builder().url(url).build()

                            Logger.d("Dibella_Net", "[${image.id}] Download attempt | URL: $url")

                            val result: String? =
                                okHttpClient.newCall(request).execute().use { response ->
                                    if (!response.isSuccessful)
                                        throw Exception("HTTP ${response.code}")

                                    val body = response.body ?: throw Exception("Empty body")
                                    val source = body.source()

                                    val ext =
                                        FileUtils.detectExtension(
                                            contentType = response.header("Content-Type"),
                                            source = source,
                                            url = url,
                                        )

                                    val isActualVideo = FileUtils.VIDEO_EXTENSIONS.contains(ext)

                                    if (isVideo && !isActualVideo) {
                                        Logger.w(
                                            "Dibella_Net",
                                            "[${image.id}] Expected video but got $ext. Trying next fallback.",
                                        )

                                        return@use null
                                    }

                                    val file = File(downloadDir, "Dibella_${image.id}.$ext")
                                    val contentLength = body.contentLength()

                                    FileOutputStream(file).use { output ->
                                        val buffer = ByteArray(8192)
                                        var totalBytesRead = 0L
                                        var bytesRead: Int

                                        while (source.read(buffer).also { bytesRead = it } != -1) {
                                            output.write(buffer, 0, bytesRead)

                                            totalBytesRead += bytesRead

                                            if (contentLength > 0)
                                                onProgress(totalBytesRead.toFloat() / contentLength)
                                        }
                                    }

                                    MediaScannerConnection.scanFile(
                                        context,
                                        arrayOf(file.absolutePath),
                                        null,
                                        null,
                                    )
                                    _downloadedIds.update { it + image.id }

                                    Logger.d(
                                        "Dibella_IO",
                                        "[${image.id}] Download complete in ${System.currentTimeMillis() - startTime}ms | Path: $file",
                                    )

                                    file.absolutePath
                                }

                            if (result != null) return@withLock Result.success(result)
                        } catch (e: Exception) {
                            if (e is kotlinx.coroutines.CancellationException) throw e

                            lastError = e

                            Logger.e("Dibella_Net", "[${image.id}] Fallback Failed: ${e.message}")
                        }
                    }

                    Result.failure(lastError ?: Exception("All download fallbacks failed"))
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    Result.failure(e)
                }
            }
        }

    suspend fun findDuplicateGroups(): List<List<CivitaiImage>> =
        withContext(Dispatchers.IO) {
            val path = preferencesRepository.downloadPath.first()
            val rootDir = getDownloadDir(path)

            if (!rootDir.exists()) return@withContext emptyList()

            val files =
                rootDir.listFiles()?.filter {
                    it.isFile &&
                        (it.extension.lowercase() in
                            FileUtils.IMAGE_EXTENSIONS + FileUtils.VIDEO_EXTENSIONS)
                } ?: return@withContext emptyList()

            Logger.d("Dibella_IO", "Checking duplicates in ${rootDir.name} (${files.size} files)")

            DuplicateDetector.findDuplicateGroups(files, context)
        }

    suspend fun removeDuplicates(duplicateGroups: List<List<CivitaiImage>>): Int =
        withContext(Dispatchers.IO) {
            DuplicateDetector.removeDuplicateGroups(duplicateGroups, context) {
                refreshDownloadedIds()
            }
        }

    private fun getDownloadDir(path: String?): File {
        return path?.let { File(it) }
            ?: File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "Dibella",
            )
    }
}

/** Hasil penghapusan satu berkas lokal. */
sealed interface DeleteOutcome {
    data object Deleted : DeleteOutcome

    data class NeedsConsent(val sender: android.content.IntentSender) : DeleteOutcome

    data object Failed : DeleteOutcome
}

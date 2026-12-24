package org.movzx.dibella

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import org.movzx.dibella.data.FavoritesRepository
import org.movzx.dibella.util.Logger

@HiltAndroidApp
class DibellaApplication : Application(), SingletonImageLoader.Factory {
    @Inject lateinit var imageLoader: ImageLoader
    @Inject lateinit var favoritesRepository: FavoritesRepository

    private val lockReceiver = LockReceiver()

    override fun onCreate() {
        super.onCreate()
        registerReceiver(lockReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return imageLoader
    }

    override fun onTerminate() {
        super.onTerminate()

        try {
            favoritesRepository.close()

            Logger.d("Dibella_App", "FavoritesRepository closed")
        } catch (e: Exception) {
            Logger.e("Dibella_App", "Failed to close FavoritesRepository: ${e.message}")
        }
    }
}

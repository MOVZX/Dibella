package org.movzx.dibella.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.movzx.dibella.model.Bookmark
import org.movzx.dibella.model.FavoriteImage
import org.movzx.dibella.model.FavoriteMeta
import org.movzx.dibella.model.FeedItemCache

@Database(
    entities = [FavoriteImage::class, FeedItemCache::class, Bookmark::class, FavoriteMeta::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteImageDao(): FavoriteImageDao

    abstract fun favoriteMetaDao(): FavoriteMetaDao

    abstract fun feedCacheDao(): FeedCacheDao

    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        /**
         * Menambah tabel metadata favorit. Tabel lama tidak disentuh, jadi favorit, cache feed,
         * dan bookmark tetap ada.
         */
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `favorite_meta` (" +
                            "`imageId` INTEGER NOT NULL, " +
                            "`model` TEXT, " +
                            "`modelVersionId` INTEGER, " +
                            "`resources` TEXT, " +
                            "`baseModel` TEXT, " +
                            "`prompt` TEXT, " +
                            "`negativePrompt` TEXT, " +
                            "`sampler` TEXT, " +
                            "`steps` INTEGER, " +
                            "`cfgScale` REAL, " +
                            "`seed` INTEGER, " +
                            "`size` TEXT, " +
                            "`fetchedAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`imageId`)" +
                            ")"
                    )
                }
            }

        @Volatile private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE
                ?: synchronized(this) {
                    val instance =
                        Room.databaseBuilder(
                                context.applicationContext,
                                AppDatabase::class.java,
                                "dibella_database",
                            )
                            .addMigrations(MIGRATION_1_2)
                            .fallbackToDestructiveMigration(true)
                            .build()

                    INSTANCE = instance

                    instance
                }
        }
    }
}

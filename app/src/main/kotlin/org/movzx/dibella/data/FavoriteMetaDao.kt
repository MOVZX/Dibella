package org.movzx.dibella.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import org.movzx.dibella.model.FavoriteMeta

@Dao
interface FavoriteMetaDao {
    @Query("SELECT * FROM favorite_meta WHERE imageId = :imageId")
    suspend fun get(imageId: Long): FavoriteMeta?

    @Query("SELECT * FROM favorite_meta WHERE imageId = :imageId")
    fun getFlow(imageId: Long): Flow<FavoriteMeta?>

    @Upsert
    suspend fun save(row: FavoriteMeta)

    @Query("DELETE FROM favorite_meta WHERE imageId = :imageId")
    suspend fun delete(imageId: Long)

    /** Id favorit yang belum punya baris metadata. */
    @Query(
        "SELECT f.id FROM favorite_images f " +
            "LEFT JOIN favorite_meta m ON m.imageId = f.id " +
            "WHERE m.imageId IS NULL LIMIT :limit"
    )
    suspend fun missingIds(limit: Int): List<Long>

    @Query("SELECT COUNT(*) FROM favorite_meta")
    suspend fun count(): Int
}

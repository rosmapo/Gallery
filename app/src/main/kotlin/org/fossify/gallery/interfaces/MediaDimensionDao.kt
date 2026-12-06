package org.fossify.gallery.interfaces

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import org.fossify.gallery.models.MediaDimension

@Dao
interface MediaDimensionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(dimensions: List<MediaDimension>)

    @Query("SELECT * FROM media_dimensions WHERE full_path IN (:paths)")
    fun getDimensions(paths: List<String>): List<MediaDimension>

    @Query("DELETE FROM media_dimensions WHERE full_path = :path")
    fun deletePath(path: String)
}

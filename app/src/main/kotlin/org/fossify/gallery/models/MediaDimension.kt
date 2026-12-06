package org.fossify.gallery.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Cached display size (already rotated by EXIF / video rotation) of a media file, used by the justified layout.
 */
@Entity(tableName = "media_dimensions", indices = [Index(value = ["full_path"], unique = true)])
data class MediaDimension(
    @PrimaryKey(autoGenerate = true) var id: Long?,
    @ColumnInfo(name = "full_path") var path: String,
    @ColumnInfo(name = "last_modified") var modified: Long,
    @ColumnInfo(name = "width") var width: Int,
    @ColumnInfo(name = "height") var height: Int
)

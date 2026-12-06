package org.fossify.gallery.helpers

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.exifinterface.media.ExifInterface
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.databases.GalleryDatabase
import org.fossify.gallery.models.MediaDimension
import org.fossify.gallery.models.Medium
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Provides width / height ratios of media for the justified layout. Known ratios are served from memory,
 * the rest is read from the database or, if missing there, decoded from the files in a background thread.
 */
class MediaDimensionsLoader(context: Context) {
    private val appContext = context.applicationContext
    private val generation = AtomicInteger()

    /** Returns the width / height ratio of the medium or null if it is not known yet. */
    fun getRatio(medium: Medium): Double? = cache[medium.path]?.takeIf { it.modified == medium.modified }?.ratio

    /** Cancels any running [load] call. */
    fun cancel() {
        generation.incrementAndGet()
    }

    /**
     * Loads the missing ratios of [media] in a background thread, [onProgress] is called on that thread
     * after each batch with a flag saying whether everything is finished.
     */
    fun load(media: List<Medium>, onProgress: (isFinished: Boolean) -> Unit) {
        val currentGeneration = generation.incrementAndGet()
        val toCheck = media.filter { getRatio(it) == null }
        if (toCheck.isEmpty()) {
            return
        }

        ensureBackgroundThread {
            val dao = try {
                GalleryDatabase.getInstance(appContext).MediaDimensionDao()
            } catch (e: Exception) {
                null
            }

            val modifiedByPath = toCheck.associate { it.path to it.modified }
            var loadedFromDb = false
            try {
                toCheck.map { it.path }.chunked(DB_CHUNK_SIZE).forEach { paths ->
                    if (currentGeneration != generation.get()) return@ensureBackgroundThread
                    dao?.getDimensions(paths)?.forEach {
                        if (modifiedByPath[it.path] == it.modified && it.width > 0 && it.height > 0) {
                            cache[it.path] = CachedRatio(it.modified, it.width.toDouble() / it.height)
                            loadedFromDb = true
                        }
                    }
                }
            } catch (ignored: Exception) {
            }

            val missing = toCheck.filter { getRatio(it) == null }
            if (loadedFromDb || missing.isEmpty()) {
                onProgress(missing.isEmpty())
            }

            val pending = ArrayList<MediaDimension>()
            var lastNotify = System.currentTimeMillis()
            missing.forEachIndexed { index, medium ->
                if (currentGeneration != generation.get()) return@ensureBackgroundThread

                val (width, height) = readSize(medium) ?: (1 to 1)
                cache[medium.path] = CachedRatio(medium.modified, width.toDouble() / height)
                pending.add(MediaDimension(null, medium.path, medium.modified, width, height))

                val isLast = index == missing.lastIndex
                if (pending.size >= DB_CHUNK_SIZE || isLast) {
                    try {
                        dao?.insertAll(ArrayList(pending))
                    } catch (ignored: Exception) {
                    }
                    pending.clear()
                }

                val now = System.currentTimeMillis()
                if (isLast || now - lastNotify >= NOTIFY_INTERVAL_MS) {
                    lastNotify = now
                    onProgress(isLast)
                }
            }
        }
    }

    private fun readSize(medium: Medium): Pair<Int, Int>? {
        return try {
            val size = if (medium.isVideo()) readVideoSize(medium.path) else readImageSize(medium.path)
            size?.takeIf { it.first > 0 && it.second > 0 }
        } catch (e: Exception) {
            null
        }
    }

    private fun readImageSize(path: String): Pair<Int, Int>? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        var width = options.outWidth
        var height = options.outHeight
        if (width <= 0 || height <= 0) {
            return null
        }

        val orientation = try {
            ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        if (orientation in SWAPPING_ORIENTATIONS) {
            width = height.also { height = width }
        }

        return width to height
    }

    private fun readVideoSize(path: String): Pair<Int, Int>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
            var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                width = height.also { height = width }
            }

            width to height
        } finally {
            try {
                retriever.release()
            } catch (ignored: Exception) {
            }
        }
    }

    private class CachedRatio(val modified: Long, val ratio: Double)

    companion object {
        private const val DB_CHUNK_SIZE = 400
        private const val NOTIFY_INTERVAL_MS = 400L
        private val SWAPPING_ORIENTATIONS = setOf(
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_TRANSVERSE
        )

        private val cache = ConcurrentHashMap<String, CachedRatio>()
    }
}

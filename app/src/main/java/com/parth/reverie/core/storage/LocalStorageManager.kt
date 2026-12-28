package com.parth.reverie.core.storage

import android.content.Context
import java.io.File

/**
 * Abstraction for app-private local media storage (vision board images, thumbnails, voiceovers,
 * and local background music). Keeps file I/O isolated from ViewModels and UI composables.
 */
interface LocalStorageManager {
    fun getVisionMediaDir(): File
    fun getVisionThumbnailsDir(): File
    fun getAudioRecordingsDir(): File
    fun getBackgroundMusicDir(): File
    fun deleteFileIfExists(path: String?): Boolean
}

class AndroidLocalStorageManager(
    private val context: Context,
) : LocalStorageManager {
    override fun getVisionMediaDir(): File =
        File(context.filesDir, "vision_media").apply { mkdirs() }

    override fun getVisionThumbnailsDir(): File =
        File(context.filesDir, "vision_media/thumbs").apply { mkdirs() }

    override fun getAudioRecordingsDir(): File =
        File(context.filesDir, "audio_recordings").apply { mkdirs() }

    override fun getBackgroundMusicDir(): File =
        File(context.filesDir, "background_music").apply { mkdirs() }

    override fun deleteFileIfExists(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val file = File(path)
        return if (file.exists()) file.delete() else false
    }
}

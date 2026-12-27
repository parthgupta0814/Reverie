package com.reverie.app.core.storage

import android.content.Context
import java.io.File

/**
 * Abstraction for app-private local media storage (future vision board images and audio recordings).
 * Keeps file I/O isolated from ViewModels and UI composables.
 */
interface LocalStorageManager {
    fun getVisionMediaDir(): File
    fun getAudioRecordingsDir(): File
}

class AndroidLocalStorageManager(
    private val context: Context,
) : LocalStorageManager {
    override fun getVisionMediaDir(): File =
        File(context.filesDir, "vision_media").apply { mkdirs() }

    override fun getAudioRecordingsDir(): File =
        File(context.filesDir, "audio_recordings").apply { mkdirs() }
}

package com.example.util

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

object ImageStorageHelper {
    suspend fun persistPickedImage(context: Context, sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val avatarsDir = File(context.filesDir, "avatars").apply {
            if (!exists()) mkdirs()
        }
        val destFile = File(avatarsDir, "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Rasmni o'qib bo'lmadi")
        destFile.absolutePath
    }
}

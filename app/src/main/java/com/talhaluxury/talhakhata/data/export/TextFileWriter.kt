package com.talhaluxury.talhakhata.data.export

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TextFileWriter(private val resolver: ContentResolver) {
    suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot write this file")
        stream.use { it.write(text.toByteArray()) }
    }
}

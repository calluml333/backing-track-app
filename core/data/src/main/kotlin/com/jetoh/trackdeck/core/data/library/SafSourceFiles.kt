package com.jetoh.trackdeck.core.data.library

import android.content.Context
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.jetoh.trackdeck.core.domain.library.SourceFiles
import com.jetoh.trackdeck.core.domain.library.SourceInfo
import com.jetoh.trackdeck.core.domain.library.SourceRef
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.InputStream
import javax.inject.Inject

private const val UNNAMED = "audio"

/**
 * Files picked with the system picker (Storage Access Framework; LIB-1). Only the read permission the picker
 * grants is used: no storage permission, and no persisted access, because each track is copied (LIB-2).
 */
class SafSourceFiles
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : SourceFiles {
        // A provider that refuses or has gone away makes the file unreadable, never the app crash (AC-4).
        @Suppress("TooGenericExceptionCaught", "SwallowedException")
        override suspend fun describe(source: SourceRef): SourceInfo? =
            withContext(Dispatchers.IO) {
                val uri = source.value.toUri()
                try {
                    context.contentResolver
                        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                        ?.use { cursor ->
                            if (!cursor.moveToFirst()) return@use null
                            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                            val name = if (nameColumn < 0) null else cursor.getString(nameColumn)
                            val size =
                                if (sizeColumn < 0 ||
                                    cursor.isNull(sizeColumn)
                                ) {
                                    null
                                } else {
                                    cursor.getLong(sizeColumn)
                                }
                            SourceInfo(
                                displayName = name?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: UNNAMED,
                                sizeBytes = size?.takeIf { it >= 0 },
                            )
                        }
                } catch (failure: Exception) {
                    null
                }
            }

        /** Opens a picked file for the copy. Called on the store's background dispatcher. */
        fun open(source: SourceRef): InputStream =
            context.contentResolver.openInputStream(source.value.toUri())
                ?: throw FileNotFoundException("The provider returned no stream for this file")
    }

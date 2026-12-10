package com.jetoh.trackdeck.core.data.library

import android.content.Context
import android.os.storage.StorageManager
import com.jetoh.trackdeck.core.domain.library.StorageSpace
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Room to spare beyond the file itself, so an import never fills the device to the last byte. */
private const val MARGIN_BYTES = 10L * 1024 * 1024

/** Free space for private files, including space Android can free by clearing caches (spec 002, AC-7). */
class AndroidStorageSpace
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : StorageSpace {
        // If Android can't tell, the answer is "unknown": the copy itself will report a full disk (AC-7).
        @Suppress("SwallowedException")
        override suspend fun canFit(bytes: Long): Boolean? =
            withContext(Dispatchers.IO) {
                try {
                    val storage = context.getSystemService(StorageManager::class.java)
                    storage.getAllocatableBytes(storage.getUuidForPath(context.filesDir)) >= bytes + MARGIN_BYTES
                } catch (unknown: IOException) {
                    null
                }
            }
    }

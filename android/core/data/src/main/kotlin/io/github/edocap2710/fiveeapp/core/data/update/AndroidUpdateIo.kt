package io.github.edocap2710.fiveeapp.core.data.update

import android.content.Context
import android.os.storage.StorageManager
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.github.luben.zstd.ZstdInputStreamNoFinalizer
import io.github.edocap2710.fiveeapp.core.data.db.FiveeDatabase
import io.github.edocap2710.fiveeapp.core.data.db.InstalledDatabaseInfo
import io.github.edocap2710.fiveeapp.core.data.db.inspectDatabaseFile
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * [UpdateHttp] over [HttpURLConnection]: no extra dependency for two GETs a day. Redirects (GitHub
 * serves release assets from another https host) are followed; a non-2xx status is an [IOException].
 */
internal class HttpUrlConnectionUpdateHttp(
    private val userAgent: String,
) : UpdateHttp {
    override fun open(url: String): InputStream {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
        connection.readTimeout = READ_TIMEOUT_MILLIS
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", userAgent)
        connection.setRequestProperty("X-GitHub-Api-Version", GITHUB_API_VERSION)
        val status =
            try {
                connection.responseCode
            } catch (e: IOException) {
                connection.disconnect()
                throw e
            }
        if (status !in HTTP_SUCCESS) {
            connection.disconnect()
            throw IOException("HTTP $status for $url")
        }
        return object : FilterInputStream(connection.inputStream) {
            override fun close() {
                try {
                    super.close()
                } finally {
                    connection.disconnect()
                }
            }
        }
    }

    private companion object {
        val CONNECT_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(15).toInt()
        val READ_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(30).toInt()
        val HTTP_SUCCESS = 200..299
        const val GITHUB_API_VERSION = "2022-11-28"
    }
}

/**
 * Bytes the app can allocate on the volume of [directory], counting cached data the system would
 * clear for it ([StorageManager.getAllocatableBytes]); 0 when the volume is unknown.
 */
internal fun allocatableBytes(
    context: Context,
    directory: File,
): Long {
    val storage = context.getSystemService(StorageManager::class.java) ?: return 0
    return try {
        storage.getAllocatableBytes(storage.getUuidForPath(directory))
    } catch (_: IOException) {
        0
    }
}

/**
 * zstd through zstd-jni (the reference C library over JNI): a decoding error is a
 * [com.github.luben.zstd.ZstdIOException], which is an [IOException]. The no-finalizer stream is
 * closed explicitly by the caller.
 */
internal object ZstdDecompressor : Decompressor {
    override fun decompress(input: InputStream): InputStream =
        try {
            ZstdInputStreamNoFinalizer(input)
        } catch (e: RuntimeException) {
            throw IOException("zstd stream rejected", e)
        }
}

/**
 * Checks a downloaded database the way the app will open it: [inspectDatabaseFile] for
 * `PRAGMA user_version`/`meta`, and a throwaway Room instance on the file, which validates every
 * table against the entities on first use (the pipeline does not write `room_master_table`).
 */
internal class RoomDatabaseVerifier(
    private val context: Context,
) : DatabaseVerifier {
    override fun inspect(file: File): InstalledDatabaseInfo? = inspectDatabaseFile(file)

    override suspend fun passesRoomValidation(file: File): Boolean {
        val database =
            Room
                .databaseBuilder<FiveeDatabase>(context = context.applicationContext, name = file.absolutePath)
                .setDriver(BundledSQLiteDriver())
                // No WAL files left next to the staged file once it is closed.
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build()
        return try {
            database.metaDao().get("build_id") != null
        } catch (_: IllegalStateException) {
            false
        } catch (_: SQLiteException) {
            false
        } finally {
            database.close()
        }
    }
}

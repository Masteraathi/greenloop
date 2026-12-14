package com.greenloop.camera

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.security.MessageDigest

data class StrippedProofResult(
    val file: File,
    val sha256: String,
    val exifStripped: Boolean
)

/**
 * Strips GPS coordinates, device metadata, and timestamps from proof/post photos
 * on-device before any upload to Supabase Storage, and computes SHA-256 hash.
 */
object ExifStripper {

    private val tagsToClear = listOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_USER_COMMENT
    )

    fun stripAndHashFromUri(context: Context, uri: Uri): StrippedProofResult {
        val outFile = File(context.cacheDir, "proof_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output -> input.copyTo(output) }
        }
        val stripped = stripFileExif(outFile)
        val hash = sha256Hex(outFile.readBytes())
        return StrippedProofResult(file = outFile, sha256 = hash, exifStripped = stripped)
    }

    fun stripFileExif(file: File): Boolean {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            tagsToClear.forEach { tag -> exif.setAttribute(tag, null) }
            exif.saveAttributes()
            true
        }.getOrDefault(false)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

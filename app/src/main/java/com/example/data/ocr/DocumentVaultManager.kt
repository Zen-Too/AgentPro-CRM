package com.example.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class VaultSavedFile(
    val fileName: String,
    val mimeType: String,
    val localVaultPath: String,
    val sha256Checksum: String,
)

class DocumentVaultManager(private val appContext: Context) {

    fun createCameraCaptureFile(): File {
        val dir = File(appContext.cacheDir, "captures").apply { mkdirs() }
        return File(dir, "capture_${System.currentTimeMillis()}.jpg")
    }

    suspend fun copyUriToPrivateVault(
        userId: String,
        sourceUri: Uri,
        preferredMimeType: String? = null,
        displayNameHint: String? = null,
    ): VaultSavedFile = withContext(Dispatchers.IO) {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val vaultDir = File(appContext.filesDir, "vault/$safeUid").apply { mkdirs() }
        val mimeType = preferredMimeType
            ?: appContext.contentResolver.getType(sourceUri)
            ?: "application/octet-stream"
        val ext = when {
            mimeType.contains("pdf", ignoreCase = true) -> "pdf"
            mimeType.contains("png", ignoreCase = true) -> "png"
            else -> "jpg"
        }
        val docFileId = "doc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val fileName = (displayNameHint?.takeIf { it.isNotBlank() } ?: "$docFileId.$ext")
            .take(180)
        val destFile = File(vaultDir, "$docFileId.$ext")

        val digest = MessageDigest.getInstance("SHA-256")
        appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                val buffer = ByteArray(8192)
                var read = input.read(buffer)
                while (read != -1) {
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
        } ?: error("Unable to open selected file stream.")

        val checksum = digest.digest().joinToString("") { "%02x".format(it) }
        VaultSavedFile(
            fileName = fileName,
            mimeType = mimeType,
            localVaultPath = "vault/$safeUid/${destFile.name}",
            sha256Checksum = checksum,
        )
    }

    suspend fun loadPreviewBitmap(localVaultPath: String, mimeType: String): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = resolveVaultFile(localVaultPath) ?: return@withContext null
            try {
                if (mimeType.contains("pdf", ignoreCase = true)) {
                    renderPdfPageToBitmap(file, pageIndex = 0, maxWidth = 1400)
                } else {
                    decodeSampledBitmap(file, maxDimension = 1600)
                }
            } catch (_: Exception) {
                null
            }
        }

    fun resolveVaultFile(localVaultPath: String): File? {
        if (localVaultPath.isBlank()) return null
        val file = File(appContext.filesDir, localVaultPath)
        return if (file.exists() && file.canonicalPath.startsWith(appContext.filesDir.canonicalPath)) file else null
    }

    fun deleteUserVault(userId: String) {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val vaultDir = File(appContext.filesDir, "vault/$safeUid")
        if (vaultDir.exists()) {
            vaultDir.deleteRecursively()
        }
    }

    fun deleteSingleVaultFile(localVaultPath: String) {
        resolveVaultFile(localVaultPath)?.delete()
    }

    private fun renderPdfPageToBitmap(file: File, pageIndex: Int, maxWidth: Int): Bitmap? {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        fd.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount <= pageIndex) return null
                renderer.openPage(pageIndex).use { page ->
                    val scale = (maxWidth.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 3f)
                    val width = (page.width * scale).toInt().coerceAtLeast(1)
                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bitmap
                }
            }
        }
    }

    private fun decodeSampledBitmap(file: File, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }
}

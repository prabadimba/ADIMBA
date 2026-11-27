package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ProductImageHelper {

    suspend fun copyPickedImageToInternalStorage(context: Context, sourceUri: Uri): String? {
        return copyImageInternal(
            context = context,
            sourceUri = sourceUri,
            folderName = "product_images",
            filePrefix = "prod",
            maxDimension = 640
        )
    }

    suspend fun copyInvoiceImageToInternalStorage(context: Context, sourceUri: Uri): String? {
        return copyImageInternal(
            context = context,
            sourceUri = sourceUri,
            folderName = "purchase_invoices",
            filePrefix = "inv",
            maxDimension = 1280
        )
    }

    private suspend fun copyImageInternal(
        context: Context,
        sourceUri: Uri,
        folderName: String,
        filePrefix: String,
        maxDimension: Int
    ): String? {
        return withContext(Dispatchers.IO) {
            try {
                val imagesDir = File(context.filesDir, folderName).apply { mkdirs() }
                val destFile = File(imagesDir, "${filePrefix}_${UUID.randomUUID()}.jpg")

                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, boundsOptions)
                }

                val sampleSize = calculateInSampleSize(
                    srcWidth = boundsOptions.outWidth,
                    srcHeight = boundsOptions.outHeight,
                    reqSize = maxDimension
                )

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOptions)
                } ?: return@withContext null

                val scaled = scaleBitmapDown(decoded, maxDimension = maxDimension)
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                if (scaled !== decoded) {
                    scaled.recycle()
                }
                decoded.recycle()
                destFile.absolutePath
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun calculateInSampleSize(srcWidth: Int, srcHeight: Int, reqSize: Int): Int {
        var inSampleSize = 1
        if (srcWidth > reqSize || srcHeight > reqSize) {
            var halfW = srcWidth / 2
            var halfH = srcHeight / 2
            while (halfW / inSampleSize >= reqSize && halfH / inSampleSize >= reqSize) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleBitmapDown(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source

        val ratio = width.toFloat() / height.toFloat()
        val targetW: Int
        val targetH: Int
        if (ratio >= 1f) {
            targetW = maxDimension
            targetH = (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxDimension
            targetW = (maxDimension * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}

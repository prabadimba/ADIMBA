package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

fun saveCompressedImageFromUri(
    context: Context,
    sourceUri: Uri,
    prefix: String,
    maxDimension: Int = 960,
    quality: Int = 80,
): String {
    val imagesDir = File(context.filesDir, "images").apply {
        if (!exists()) mkdirs()
    }

    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(sourceUri)?.use { input ->
        BitmapFactory.decodeStream(input, null, boundsOpts)
    } ?: throw IllegalStateException("Gagal membaca file gambar")

    var inSample = 1
    val maxOrig = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
    if (maxOrig > maxDimension * 2) {
        while (maxOrig / (inSample * 2) >= maxDimension) {
            inSample *= 2
        }
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
    val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
        BitmapFactory.decodeStream(input, null, decodeOpts)
    } ?: throw IllegalStateException("Format gambar tidak didukung")

    val w = decoded.width
    val h = decoded.height
    val scaled = if (w > maxDimension || h > maxDimension) {
        val (targetW, targetH) = if (w >= h) {
            maxDimension to maxOf(1, ((h.toDouble() * maxDimension) / w).roundToInt())
        } else {
            maxOf(1, ((w.toDouble() * maxDimension) / h).roundToInt()) to maxDimension
        }
        Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
            if (it != decoded) decoded.recycle()
        }
    } else {
        decoded
    }

    val outFile = File(imagesDir, "${prefix}_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { fos ->
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, fos)
    }
    scaled.recycle()
    return outFile.absolutePath
}

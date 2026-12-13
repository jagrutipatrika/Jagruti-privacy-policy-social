package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream

sealed interface CropImageResult {
    data class Success(val bitmap: Bitmap) : CropImageResult
    data class Rejected(val reason: String) : CropImageResult
}

object ImageCodec {
    private val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    const val MAX_SOURCE_IMAGE_BYTES = 5L * 1024L * 1024L // 5 MB before compression
    const val DEFAULT_AVATAR_DIMENSION_PX = 400
    private const val MAX_CROP_SOURCE_DIMENSION = 1280

    fun validateProfileImageFormatAndSize(
        bytes: ByteArray,
        declaredMimeType: String? = null
    ): String? {
        if (bytes.isEmpty()) {
            return "Selected image data is empty."
        }
        if (bytes.size.toLong() > MAX_SOURCE_IMAGE_BYTES) {
            return "Image exceeds the 5 MB size limit. Please choose a JPEG, PNG, or WebP image under 5 MB."
        }
        if (!declaredMimeType.isNullOrBlank()) {
            val lower = declaredMimeType.trim().lowercase()
            if (lower !in ALLOWED_MIME_TYPES) {
                return "Unsupported image format ($lower). Please choose a JPEG, PNG, or WebP photo."
            }
        }
        if (!hasSupportedImageHeader(bytes)) {
            return "Unsupported image format. Only JPEG, PNG, and WebP images are permitted."
        }
        return null
    }

    private fun hasSupportedImageHeader(bytes: ByteArray): Boolean {
        if (bytes.size >= 3 &&
            (bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xFF) == 0xD8 &&
            (bytes[2].toInt() and 0xFF) == 0xFF
        ) {
            return true // JPEG
        }
        if (bytes.size >= 8 &&
            (bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1].toInt() == 0x50 &&
            bytes[2].toInt() == 0x4E &&
            bytes[3].toInt() == 0x47
        ) {
            return true // PNG
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return true // WebP
        }
        return false
    }

    fun decodeBitmapForCrop(context: Context, uri: Uri): CropImageResult {
        val resolverMime = context.contentResolver.getType(uri)?.lowercase()
        if (resolverMime != null && (resolverMime.startsWith("video/") || resolverMime == "image/gif")) {
            return CropImageResult.Rejected(
                "Please choose a static photo (JPEG, PNG, WebP). Videos and GIFs are not allowed."
            )
        }
        if (resolverMime != null && resolverMime !in ALLOWED_MIME_TYPES) {
            return CropImageResult.Rejected(
                "Please choose a static photo (JPEG, PNG, WebP). Videos and GIFs are not allowed."
            )
        }

        val declaredLength = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
        if (declaredLength > MAX_SOURCE_IMAGE_BYTES) {
            return CropImageResult.Rejected(
                "Selected image is larger than 5 MB. Please choose a JPEG, PNG, or WebP photo under 5 MB."
            )
        }

        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(16 * 1024)
                val out = ByteArrayOutputStream()
                var total = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_SOURCE_IMAGE_BYTES) {
                        return CropImageResult.Rejected(
                            "Selected image is larger than 5 MB. Please choose a JPEG, PNG, or WebP photo under 5 MB."
                        )
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return CropImageResult.Rejected("Could not read image bytes.")

            validateProfileImageFormatAndSize(rawBytes, resolverMime)?.let { err ->
                return CropImageResult.Rejected(err)
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            val detectedMime = (resolverMime ?: boundsOpts.outMimeType)?.lowercase()
            if (detectedMime == null || detectedMime !in ALLOWED_MIME_TYPES) {
                return CropImageResult.Rejected(
                    "Please choose a static photo (JPEG, PNG, WebP). Videos and GIFs are not allowed."
                )
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return CropImageResult.Rejected("Could not decode the selected image.")
            }

            val orientation = runCatching {
                rawBytes.inputStream().use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            var sampleSize = 1
            while (
                boundsOpts.outWidth / sampleSize > MAX_CROP_SOURCE_DIMENSION * 2 ||
                boundsOpts.outHeight / sampleSize > MAX_CROP_SOURCE_DIMENSION * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return CropImageResult.Rejected("Could not decode image bytes.")

            val oriented = applyExifOrientation(decoded, orientation)
            val scale = minOf(
                MAX_CROP_SOURCE_DIMENSION.toFloat() / oriented.width,
                MAX_CROP_SOURCE_DIMENSION.toFloat() / oriented.height,
                1f
            )
            val finalBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    oriented,
                    maxOf(1, (oriented.width * scale).toInt()),
                    maxOf(1, (oriented.height * scale).toInt()),
                    true
                ).also {
                    if (it !== oriented) oriented.recycle()
                }
            } else {
                oriented
            }
            CropImageResult.Success(finalBitmap)
        } catch (e: Exception) {
            CropImageResult.Rejected(e.localizedMessage ?: "Failed to open selected photo.")
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    /**
     * Renders a square compressed JPEG (default 400x400) matching the interactive crop viewport transform.
     * [offsetXFraction] and [offsetYFraction] are normalized to [-1f, 1f] of the max pan bounds.
     */
    fun renderCroppedAvatarJpeg(
        source: Bitmap,
        zoom: Float,
        offsetXFraction: Float,
        offsetYFraction: Float,
        outputSize: Int = DEFAULT_AVATAR_DIMENSION_PX,
        jpegQuality: Int = 84
    ): ByteArray {
        val safeZoom = zoom.coerceIn(1f, 4f)
        val safeNormX = offsetXFraction.coerceIn(-1f, 1f)
        val safeNormY = offsetYFraction.coerceIn(-1f, 1f)

        val bmpW = source.width.toFloat().coerceAtLeast(1f)
        val bmpH = source.height.toFloat().coerceAtLeast(1f)
        val baseScale = maxOf(outputSize / bmpW, outputSize / bmpH)
        val totalScale = baseScale * safeZoom
        val dispW = bmpW * totalScale
        val dispH = bmpH * totalScale

        val maxPanX = maxOf(0f, (dispW - outputSize) / 2f)
        val maxPanY = maxOf(0f, (dispH - outputSize) / 2f)
        val tx = (outputSize - dispW) / 2f + safeNormX * maxPanX
        val ty = (outputSize - dispH) / 2f + safeNormY * maxPanY

        val output = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val matrix = Matrix().apply {
            postScale(totalScale, totalScale)
            postTranslate(tx, ty)
        }
        canvas.drawBitmap(source, matrix, paint)

        val stream = ByteArrayOutputStream()
        output.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(50, 95), stream)
        output.recycle()
        return stream.toByteArray()
    }

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}

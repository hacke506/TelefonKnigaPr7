package com.example.telefonkniga

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.roundToInt

private const val AVATAR_SIZE = 320

internal fun readAvatar(resolver: ContentResolver, uri: Uri): ByteArray {
    val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val (width, height) = avatarDimensions(info.size.width, info.size.height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(width, height)
        }
    } else {
        decodeLegacyAvatar(resolver, uri)
    }

    return ByteArrayOutputStream().use { output ->
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)) {
            throw IOException("Could not encode contact avatar")
        }
        output.toByteArray()
    }
}

private fun decodeLegacyAvatar(resolver: ContentResolver, uri: Uri): Bitmap {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    if (options.outWidth <= 0 || options.outHeight <= 0) throw IOException("Invalid image")

    val (width, height) = avatarDimensions(options.outWidth, options.outHeight)
    options.inJustDecodeBounds = false
    options.inSampleSize = Integer.highestOneBit(
        minOf(options.outWidth / width, options.outHeight / height)
    )
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: throw IOException("Could not read image")
    val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
    val exif = try {
        resolver.openInputStream(uri)?.use(::ExifInterface)
    } catch (_: IOException) {
        null
    }
    val orientation = exif?.getAttributeInt(
        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
    )
    val transform = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                setScale(-1f, 1f)
                postRotate(270f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                setScale(-1f, 1f)
                postRotate(90f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
            else -> return scaled
        }
    }
    return Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, transform, true)
}

private fun avatarDimensions(width: Int, height: Int): Pair<Int, Int> {
    val scale = minOf(1.0, AVATAR_SIZE.toDouble() / maxOf(width, height))
    return (width * scale).roundToInt().coerceAtLeast(1) to
        (height * scale).roundToInt().coerceAtLeast(1)
}

internal fun ImageView.showContactAvatar(bitmap: Bitmap?) {
    if (bitmap == null) {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setImageResource(android.R.drawable.ic_menu_myplaces)
    } else {
        scaleType = ImageView.ScaleType.CENTER_CROP
        setImageBitmap(bitmap)
    }
}

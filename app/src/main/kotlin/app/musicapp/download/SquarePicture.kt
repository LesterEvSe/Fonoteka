package app.musicapp.download

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

private const val JPEG_QUALITY = 92

/** Cuts out the middle square. Returns null if the data is not a picture. */
internal fun cropToSquare(picture: ByteArray): ByteArray? {
    val wide = BitmapFactory.decodeByteArray(picture, 0, picture.size) ?: return null
    val side = minOf(wide.width, wide.height)
    val left = (wide.width - side) / 2
    val top = (wide.height - side) / 2
    val square = Bitmap.createBitmap(wide, left, top, side, side)

    val output = ByteArrayOutputStream()
    square.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)

    return output.toByteArray()
}

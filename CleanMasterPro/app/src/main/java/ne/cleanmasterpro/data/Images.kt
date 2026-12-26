package ne.cleanmasterpro.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import ne.cleanmasterpro.core.Similaires

object Images {
    /** Empreinte visuelle d'une photo, ou null si Android ne sait pas la décoder. */
    fun empreinte(chemin: String): Long? {
        val bornes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(chemin, bornes)
        if (bornes.outWidth <= 0 || bornes.outHeight <= 0) return null
        var reduction = 1
        while (minOf(bornes.outWidth, bornes.outHeight) / (reduction * 2) >= 32) reduction *= 2
        val image = BitmapFactory.decodeFile(chemin, BitmapFactory.Options().apply { inSampleSize = reduction })
            ?: return null
        val petite = Bitmap.createScaledBitmap(image, 9, 8, true)
        val pixels = IntArray(72)
        petite.getPixels(pixels, 0, 9, 0, 0, 9, 8)
        if (petite !== image) petite.recycle()
        image.recycle()
        return Similaires.empreinte(IntArray(72) {
            val p = pixels[it]
            (Color.red(p) * 299 + Color.green(p) * 587 + Color.blue(p) * 114) / 1000
        })
    }
}

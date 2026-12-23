package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.example.data.local.ServerProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reactive in-memory cache mapping (serverId:coverArtId) -> extracted vibrant/dominant accent Color.
 */
object CoverColorCache {
    private val cache = mutableStateMapOf<String, Color>()

    fun key(serverId: String?, coverArtId: String?): String? {
        if (coverArtId.isNullOrBlank()) return null
        return "${serverId.orEmpty()}:$coverArtId"
    }

    fun getOrNull(serverId: String?, coverArtId: String?): Color? {
        val k = key(serverId, coverArtId) ?: return null
        return cache[k]
    }

    fun put(serverId: String?, coverArtId: String?, color: Color) {
        val k = key(serverId, coverArtId) ?: return
        cache[k] = color
    }

    suspend fun extractAndStore(
        serverId: String?,
        coverArtId: String?,
        drawable: Drawable?
    ) {
        val k = key(serverId, coverArtId) ?: return
        if (cache.containsKey(k)) return
        val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: return
        val extracted = withContext(Dispatchers.Default) {
            extractDominantAccent(bitmap)
        } ?: return
        cache[k] = extracted
    }

    private fun extractDominantAccent(source: Bitmap): Color? {
        return runCatching {
            val safeBitmap = if (source.config == Bitmap.Config.HARDWARE) {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                source
            }
            val scaled = Bitmap.createScaledBitmap(safeBitmap, 24, 24, true)
            if (safeBitmap !== source) safeBitmap.recycle()

            val hsl = FloatArray(3)
            var bestScore = -1f
            var bestColorInt = 0
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L

            for (y in 0 until scaled.height) {
                for (x in 0 until scaled.width) {
                    val pixel = scaled.getPixel(x, y)
                    val a = android.graphics.Color.alpha(pixel)
                    if (a < 200) continue
                    val r = android.graphics.Color.red(pixel)
                    val g = android.graphics.Color.green(pixel)
                    val b = android.graphics.Color.blue(pixel)
                    rSum += r
                    gSum += g
                    bSum += b
                    count++

                    ColorUtils.RGBToHSL(r, g, b, hsl)
                    val sat = hsl[1]
                    val lum = hsl[2]
                    // Prefer rich, mid-luminance tones that look great as tint fills & icons
                    if (lum in 0.16f..0.82f) {
                        val lumWeight = 1f - kotlin.math.abs(lum - 0.50f) * 1.4f
                        val score = sat * 2.2f + lumWeight
                        if (score > bestScore) {
                            bestScore = score
                            bestColorInt = pixel
                        }
                    }
                }
            }
            scaled.recycle()

            val chosen = if (bestScore > 0.35f) {
                bestColorInt
            } else if (count > 0L) {
                android.graphics.Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
            } else {
                return null
            }

            // Gently normalize saturation & lightness so the color is always pleasant
            ColorUtils.colorToHSL(chosen, hsl)
            hsl[1] = hsl[1].coerceIn(0.28f, 0.78f)
            hsl[2] = hsl[2].coerceIn(0.36f, 0.62f)
            Color(ColorUtils.HSLToColor(hsl))
        }.getOrNull()
    }
}

@Composable
fun rememberCoverAccentColor(
    server: ServerProfileEntity?,
    coverArtId: String?
): Color {
    val cached = CoverColorCache.getOrNull(server?.id, coverArtId)
    val target = cached ?: resolveCoverAccentColor(coverArtId)
    val animated by animateColorAsState(targetValue = target, label = "cover_accent_color")
    return animated
}

/**
 * Adjusts a cover accent color for crisp icon/button legibility on light or dark backgrounds.
 */
fun Color.forThemeContrast(isDark: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(this.toArgb(), hsl)
    if (isDark) {
        hsl[1] = hsl[1].coerceIn(0.45f, 0.85f)
        hsl[2] = hsl[2].coerceIn(0.58f, 0.76f)
    } else {
        hsl[1] = hsl[1].coerceIn(0.35f, 0.78f)
        hsl[2] = hsl[2].coerceIn(0.34f, 0.50f)
    }
    return Color(ColorUtils.HSLToColor(hsl))
}

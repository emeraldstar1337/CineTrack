package io.github.cinetrack.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import io.github.cinetrack.ui.theme.favoriteColorsFor
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ShareCardPayload(
    val title: String,
    val year: Int?,
    val director: String?,
    val posterUrl: String?,
    val personalRating: Float?,
    val isFavorite: Boolean,
    val reviewText: String?,
    val watchedDateEpochDay: Long?,
    val tags: List<String>,
    val statusLabel: String?,
    val profileName: String?,
)

object ShareCardGenerator {

    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1440

    suspend fun createShareUri(
        context: Context,
        payload: ShareCardPayload,
        colorScheme: ColorScheme,
    ): Uri = withContext(Dispatchers.Default) {
        val appContext = context.applicationContext
        val posterBitmap = payload.posterUrl
            ?.takeIf { it.isNotBlank() }
            ?.let { loadPosterBitmap(appContext, it) }

        val bitmap = renderCardBitmap(
            payload = payload,
            posterBitmap = posterBitmap,
            colorScheme = colorScheme,
        )

        val dir = File(appContext.cacheDir, "shared_cards").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "cinetrack_card_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
        posterBitmap?.recycle()

        FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file,
        )
    }

    fun launchShareSheet(
        context: Context,
        imageUri: Uri,
        chooserTitle: String,
        caption: String,
    ) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    }

    private suspend fun loadPosterBitmap(context: Context, url: String): Bitmap? {
        val loader = SingletonImageLoader.get(context)
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(600, 900)
            .scale(Scale.FILL)
            .allowHardware(false)
            .build()
        val result = runCatching { loader.execute(request) }.getOrNull() as? SuccessResult ?: return null
        return runCatching {
            result.image.toBitmap(
                width = result.image.width.coerceIn(1, 640),
                height = result.image.height.coerceIn(1, 960),
                config = Bitmap.Config.ARGB_8888,
            )
        }.getOrNull()
    }

    internal fun renderCardBitmap(
        payload: ShareCardPayload,
        posterBitmap: Bitmap?,
        colorScheme: ColorScheme,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val surfaceColor = colorScheme.surface.toArgb()
        val surfaceLowColor = colorScheme.surfaceContainerLow.toArgb()
        val surfaceHighColor = colorScheme.surfaceContainerHigh.toArgb()
        val primaryColor = colorScheme.primary.toArgb()
        val primaryContainerColor = colorScheme.primaryContainer.toArgb()
        val onPrimaryContainerColor = colorScheme.onPrimaryContainer.toArgb()
        val onSurfaceColor = colorScheme.onSurface.toArgb()
        val onSurfaceVariantColor = colorScheme.onSurfaceVariant.toArgb()
        val outlineColor = colorScheme.outlineVariant.toArgb()

        // Smooth tonal background gradient anchored to the film's dynamic scheme
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                CARD_WIDTH.toFloat(),
                CARD_HEIGHT.toFloat(),
                intArrayOf(primaryContainerColor, surfaceLowColor, surfaceColor),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

        val marginX = 76f
        val topY = 82f

        // Poster frame
        val hasReview = !payload.reviewText.isNullOrBlank()
        val posterWidth = if (hasReview) 420f else 500f
        val posterHeight = posterWidth * 1.5f
        val posterLeft = (CARD_WIDTH - posterWidth) / 2f
        val posterRect = RectF(posterLeft, topY, posterLeft + posterWidth, topY + posterHeight)
        val posterRadius = 40f

        // Subtle shadow behind poster
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55000000
            setShadowLayer(36f, 0f, 18f, 0x66000000)
        }
        canvas.drawRoundRect(posterRect, posterRadius, posterRadius, shadowPaint)

        if (posterBitmap != null) {
            drawCenterCropRoundedBitmap(canvas, posterBitmap, posterRect, posterRadius)
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceHighColor }
            canvas.drawRoundRect(posterRect, posterRadius, posterRadius, fallbackPaint)
            val initialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = onPrimaryContainerColor
                textSize = 148f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val initial = payload.title.firstOrNull()?.uppercase() ?: "C"
            canvas.drawText(
                initial,
                posterRect.centerX(),
                posterRect.centerY() + 48f,
                initialPaint,
            )
        }

        // Crisp subtle border around poster
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = outlineColor
        }
        canvas.drawRoundRect(posterRect, posterRadius, posterRadius, framePaint)

        var cursorY = posterRect.bottom + 48f

        // Title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurfaceColor
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val contentWidth = (CARD_WIDTH - marginX * 2).toInt()
        val titleLayout = StaticLayout.Builder
            .obtain(payload.title, 0, payload.title.length, titlePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(marginX, cursorY)
        titleLayout.draw(canvas)
        canvas.restore()
        cursorY += titleLayout.height + 12f

        // Year & director subtitle
        val subtitleParts = buildList {
            payload.year?.let { add(it.toString()) }
            payload.director?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        if (subtitleParts.isNotEmpty()) {
            val subText = subtitleParts.joinToString("  •  ")
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = onSurfaceVariantColor
                textSize = 30f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val subLayout = StaticLayout.Builder
                .obtain(subText, 0, subText.length, subPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(1)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(marginX, cursorY)
            subLayout.draw(canvas)
            canvas.restore()
            cursorY += subLayout.height + 24f
        } else {
            cursorY += 14f
        }

        val isDark = colorScheme.surface.luminance() < 0.5f
        val starColor = colorScheme.tertiary.toArgb()
        val heartColor = favoriteColorsFor(isDark).iconTint.toArgb()

        // Rating stars + favorite heart row
        val rating = payload.personalRating
        if (rating != null || payload.isFavorite) {
            val starSize = 46f
            val starGap = 10f
            val starsWidth = if (rating != null) starSize * 5 + starGap * 4 else 0f
            val heartSize = if (payload.isFavorite) 44f else 0f
            val heartGap = if (rating != null && payload.isFavorite) 24f else 0f
            val rowWidth = starsWidth + heartGap + heartSize
            var x = (CARD_WIDTH - rowWidth) / 2f
            val centerY = cursorY + starSize / 2f

            if (rating != null) {
                for (index in 1..5) {
                    val fillFraction = (rating - (index - 1)).coerceIn(0f, 1f)
                    drawStar(
                        canvas = canvas,
                        cx = x + starSize / 2f,
                        cy = centerY,
                        outerRadius = starSize / 2f,
                        fillFraction = fillFraction,
                        filledColor = starColor,
                        emptyColor = outlineColor,
                    )
                    x += starSize + starGap
                }
                x += heartGap - starGap
            }

            if (payload.isFavorite) {
                drawHeart(
                    canvas = canvas,
                    cx = x + heartSize / 2f,
                    cy = centerY,
                    size = heartSize,
                    color = heartColor,
                )
            }

            cursorY += starSize + 28f
        }

        // Review container
        val review = payload.reviewText?.trim()?.takeIf { it.isNotEmpty() }
        val footerReservedY = CARD_HEIGHT - 126f
        if (review != null && cursorY + 130f < footerReservedY) {
            val maxBoxHeight = (footerReservedY - cursorY - 24f).coerceAtMost(300f)
            val boxRect = RectF(marginX, cursorY, CARD_WIDTH - marginX, cursorY + maxBoxHeight)
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceHighColor }
            canvas.drawRoundRect(boxRect, 34f, 34f, cardPaint)

            val reviewPadding = 32f
            val reviewPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = onSurfaceColor
                textSize = 31f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val quoteText = "“$review”"
            val maxLines = max(2, ((maxBoxHeight - reviewPadding * 2) / 42f).toInt())
            val reviewLayout = StaticLayout.Builder
                .obtain(quoteText, 0, quoteText.length, reviewPaint, (boxRect.width() - reviewPadding * 2).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(6f, 1f)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()

            val textTop = boxRect.top + (boxRect.height() - reviewLayout.height) / 2f
            canvas.save()
            canvas.translate(boxRect.left + reviewPadding, max(boxRect.top + reviewPadding, textTop))
            reviewLayout.draw(canvas)
            canvas.restore()
            cursorY = boxRect.bottom + 24f
        } else if (payload.tags.isNotEmpty() && cursorY + 60f < footerReservedY) {
            val tagsText = payload.tags.take(4).joinToString("  •  ") { "#$it" }
            val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
                textSize = 28f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val tagLayout = StaticLayout.Builder
                .obtain(tagsText, 0, tagsText.length, tagPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(1)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(marginX, cursorY)
            tagLayout.draw(canvas)
            canvas.restore()
        }

        // Divider + Footer (Date / profile on left, CineTrack wordmark on right)
        val dividerY = CARD_HEIGHT - 106f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = outlineColor
            strokeWidth = 2f
        }
        canvas.drawLine(marginX, dividerY, CARD_WIDTH - marginX, dividerY, dividerPaint)

        val dateText = payload.watchedDateEpochDay?.let { day ->
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(LocalDate.ofEpochDay(day))
        }
        val leftMeta = listOfNotNull(
            payload.profileName?.takeIf { it.isNotBlank() },
            dateText,
            payload.statusLabel?.takeIf { dateText == null },
        ).joinToString("  •  ")

        val footerLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurfaceVariantColor
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        if (leftMeta.isNotEmpty()) {
            canvas.drawText(leftMeta, marginX, dividerY + 56f, footerLeftPaint)
        }

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("CineTrack", CARD_WIDTH - marginX, dividerY + 56f, brandPaint)

        return bitmap
    }

    private fun drawCenterCropRoundedBitmap(
        canvas: Canvas,
        source: Bitmap,
        dest: RectF,
        cornerRadius: Float,
    ) {
        val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = max(dest.width() / source.width, dest.height() / source.height)
        val dx = dest.left + (dest.width() - source.width * scale) / 2f
        val dy = dest.top + (dest.height() - source.height * scale) / 2f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        shader.setLocalMatrix(matrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
        }
        canvas.drawRoundRect(dest, cornerRadius, cornerRadius, paint)
    }

    private fun drawStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerRadius: Float,
        fillFraction: Float,
        filledColor: Int,
        emptyColor: Int,
    ) {
        val innerRadius = outerRadius * 0.44f
        val path = Path()
        for (i in 0 until 10) {
            val angle = Math.toRadians((i * 36.0) - 90.0)
            val r = if (i % 2 == 0) outerRadius else innerRadius
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emptyColor
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, emptyPaint)

        if (fillFraction > 0f) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = filledColor
                style = Paint.Style.FILL
            }
            if (fillFraction >= 0.99f) {
                canvas.drawPath(path, fillPaint)
            } else {
                canvas.save()
                canvas.clipRect(
                    cx - outerRadius,
                    cy - outerRadius,
                    cx - outerRadius + (outerRadius * 2f * fillFraction),
                    cy + outerRadius,
                )
                canvas.drawPath(path, fillPaint)
                canvas.restore()
            }
        }
    }

    private fun drawHeart(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        color: Int,
    ) {
        val half = size / 2f
        val path = Path().apply {
            moveTo(cx, cy + half * 0.82f)
            cubicTo(
                cx - half * 1.15f,
                cy + half * 0.12f,
                cx - half * 1.05f,
                cy - half * 0.85f,
                cx,
                cy - half * 0.25f,
            )
            cubicTo(
                cx + half * 1.05f,
                cy - half * 0.85f,
                cx + half * 1.15f,
                cy + half * 0.12f,
                cx,
                cy + half * 0.82f,
            )
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, paint)
    }
}

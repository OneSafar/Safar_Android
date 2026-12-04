package com.safarparmar.app.ui.components.sharing

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.DrawableRes
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.safarparmar.app.R
import java.io.File
import java.io.IOException
import java.security.MessageDigest

internal data class SafarStory(
    val heading: String,
    val title: String,
    val subtitle: String,
    val detail: String,
    val footnote: String = "",
    @DrawableRes val artwork: Int,
    val dark: Boolean = false,
)

internal object SafarStoryImage {
    private const val WIDTH = 1080
    private const val HEIGHT = 1920
    private const val GUTTER = 100

    @Synchronized
    fun render(context: Context, story: SafarStory): File {
        val directory = File(context.cacheDir, "exports/stories").apply { mkdirs() }
        val stamp = MessageDigest.getInstance("SHA-256").digest(story.toString().toByteArray())
            .take(12).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val file = File(directory, "safar-story-$stamp.png")
        if (file.isFile && file.length() > 0) return file
        val expired = System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L
        directory.listFiles()?.filter { it.lastModified() < expired }?.forEach { it.delete() }

        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val temp = File.createTempFile("story-", ".tmp", directory)
        try {
            draw(context, Canvas(bitmap), story)
            temp.outputStream().use {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("PNG encoder failed")
            }
            if (!temp.renameTo(file)) throw IOException("Could not store story image")
        } finally {
            temp.delete()
            bitmap.recycle()
        }
        return file
    }

    private fun draw(context: Context, canvas: Canvas, story: SafarStory) {
        val foreground = Color.parseColor(if (story.dark) "#F8EDFF" else "#271543")
        val background = Color.parseColor(if (story.dark) "#32165C" else "#F5E8FD")
        val accent = Color.parseColor(if (story.dark) "#A9EACF" else "#512395")
        val decor = Color.parseColor(if (story.dark) "#4A2674" else "#EBD5F9")
        val bold = ResourcesCompat.getFont(context, R.font.poppins_bold) ?: Typeface.DEFAULT_BOLD
        val regular = ResourcesCompat.getFont(context, R.font.poppins_regular) ?: Typeface.DEFAULT
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(background)
        paint.color = decor
        canvas.drawCircle(1040f, 0f, 390f, paint)
        canvas.drawCircle(36f, 1930f, 530f, paint)
        val emblem = context.getDrawable(story.artwork)?.mutate()
        emblem?.setBounds(350, 1300, 730, 1680)
        emblem?.draw(canvas)

        fun text(value: String, top: Int, size: Int, color: Int, font: Typeface, maxHeight: Int): Int {
            if (value.isBlank()) return top
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                typeface = font
                textSize = size.toFloat()
            }
            fun layout() = StaticLayout.Builder.obtain(value, 0, value.length, textPaint, WIDTH - 2 * GUTTER)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
            var lines = layout()
            while (lines.height > maxHeight && textPaint.textSize > 18f) {
                textPaint.textSize -= 2
                lines = layout()
            }
            canvas.save()
            canvas.translate(GUTTER.toFloat(), top.toFloat())
            lines.draw(canvas)
            canvas.restore()
            return top + lines.height
        }

        text("SAFAR", 160, 47, foreground, bold, 64)
        val headingBottom = text(story.heading, 285, 49, foreground, bold, 125)
        paint.color = accent
        canvas.drawRoundRect(100f, headingBottom + 30f, 256f, headingBottom + 44f, 7f, 7f, paint)
        val titleBottom = text(story.title, headingBottom + 105, 123, foreground, bold, 250)
        val subtitleBottom = text(story.subtitle, titleBottom + 35, 55, foreground, bold, 205)
        val detailBottom = text(story.detail, subtitleBottom + 36, 43, accent, regular, 170)
        text(story.footnote, detailBottom + 18, 33, foreground, regular, 55)
        canvas.drawRoundRect(100f, 1724f, 980f, 1730f, 3f, 3f, paint)
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    fun saveToGallery(context: Context, file: File) {
        check(Build.VERSION.SDK_INT >= 29)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Safar")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Gallery unavailable")
        try {
            copyTo(context, file, uri)
            val published = resolver.update(uri, ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }, null, null)
            if (published == 0) throw IOException("Could not publish image")
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    fun copyTo(context: Context, file: File, uri: Uri) {
        val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException("Destination unavailable")
        stream.use { output -> file.inputStream().use { it.copyTo(output) } }
    }
}

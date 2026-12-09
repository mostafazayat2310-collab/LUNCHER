package com.oneui.launcher.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import com.oneui.launcher.model.LauncherSettings
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign

object SquircleIconHelper {

    fun renderIcon(
        context: Context,
        drawable: Drawable,
        shape: LauncherSettings.IconShape,
        sizePx: Int = (56 * context.resources.displayMetrics.density).toInt()
    ): Bitmap {
        val rawBitmap = drawableToBitmap(drawable, sizePx)
        if (shape == LauncherSettings.IconShape.ORIGINAL) return rawBitmap

        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = buildShapePath(sizePx.toFloat(), shape)

        canvas.drawPath(path, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(rawBitmap, 0f, 0f, paint)
        return output
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is AdaptiveIconDrawable) {
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val inset = (sizePx * -0.18f).toInt()
            drawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            drawable.draw(canvas)
            return bmp
        }
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bmp
    }

    private fun buildShapePath(size: Float, shape: LauncherSettings.IconShape): Path {
        val path = Path()
        when (shape) {
            LauncherSettings.IconShape.CIRCLE -> {
                path.addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW)
            }
            LauncherSettings.IconShape.ROUNDED_SQUARE -> {
                val r = size * 0.24f
                path.addRoundRect(RectF(0f, 0f, size, size), r, r, Path.Direction.CW)
            }
            LauncherSettings.IconShape.SQUIRCLE, LauncherSettings.IconShape.ORIGINAL -> {
                val half = size / 2f
                val n = 3.2
                val steps = 72
                for (i in 0..steps) {
                    val theta = (2.0 * Math.PI * i) / steps
                    val cosT = kotlin.math.cos(theta)
                    val sinT = kotlin.math.sin(theta)
                    val x = half + half * sign(cosT).toFloat() * abs(cosT).pow(2.0 / n).toFloat()
                    val y = half + half * sign(sinT).toFloat() * abs(sinT).pow(2.0 / n).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }
        return path
    }
}

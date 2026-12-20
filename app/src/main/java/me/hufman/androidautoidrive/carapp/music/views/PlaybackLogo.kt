package me.hufman.androidautoidrive.carapp.music.views

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils

/** Legacy Audioplayer has a 200 x 50 image slot in both layouts. */
internal class PlaybackLogo(val icon: Drawable, val label: String): Drawable() {
	private val paint by lazy {
		TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
			color = Color.WHITE
			isFakeBoldText = true
			textSize = 23f
		}
	}

	override fun draw(canvas: Canvas) {
		val original = icon.copyBounds()
		try {
			icon.setBounds(0, 1, 48, 49)
			icon.draw(canvas)
		} finally {
			icon.bounds = original
		}
		val text = TextUtils.ellipsize(label, paint, 144f, TextUtils.TruncateAt.END)
		canvas.drawText(text.toString(), 56f, 25f - (paint.ascent() + paint.descent()) / 2, paint)
	}

	override fun setAlpha(alpha: Int) { paint.alpha = alpha }
	override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
	override fun getOpacity() = PixelFormat.TRANSLUCENT
}

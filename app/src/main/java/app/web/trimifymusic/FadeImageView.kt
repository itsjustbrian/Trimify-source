package app.web.trimifymusic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.TransitionDrawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView

private const val FADE_DURATION = 350

class FadeImageView : AppCompatImageView {
    constructor(context: Context) : super(context)
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs)
    constructor(context: Context, attrs: AttributeSet, defStyle: Int) : super(context, attrs, defStyle)

    private var currentImage: Drawable? = null

    private fun setFadeImage(newImage: Bitmap?) {
        val drawable = newImage?.let { BitmapDrawable(resources, newImage) }
        setFadeImage(drawable)
    }

    private fun setFadeImage(newImage: Drawable?) {
        if (currentImage == null || newImage == null) {
            super.setImageDrawable(newImage)
        } else {
            val transitionDrawable = TransitionDrawable(arrayOf(
                    currentImage, newImage))
            transitionDrawable.isCrossFadeEnabled = true
            super.setImageDrawable(transitionDrawable)
            transitionDrawable.startTransition(FADE_DURATION)
        }
        currentImage = newImage
    }

    override fun setImageDrawable(drawable: Drawable?) {
        setFadeImage(drawable)
    }

    override fun setImageBitmap(bm: Bitmap?) {
        setFadeImage(bm)
    }
}
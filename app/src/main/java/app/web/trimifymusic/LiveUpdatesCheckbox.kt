package app.web.trimifymusic

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.widget.CompoundButton
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.AppCompatCheckBox
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.CompoundButtonCompat
import androidx.vectordrawable.graphics.drawable.Animatable2Compat
import androidx.vectordrawable.graphics.drawable.AnimatedVectorDrawableCompat
import androidx.vectordrawable.graphics.drawable.VectorDrawableCompat
import com.google.android.material.checkbox.MaterialCheckBox
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber

class LiveUpdatesCheckbox : MaterialCheckBox {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet) : super(ctx, attrs)

    private val blinkAnimation: AnimatedVectorDrawableCompat? =
            AnimatedVectorDrawableCompat.create(context, R.drawable.live_blinker)

    private val blinkAnimationOff: Drawable? =
            AppCompatResources.getDrawable(context, R.drawable.live_blinker_off)

    private val animationEndCallback = object : Animatable2Compat.AnimationCallback() {
        override fun onAnimationEnd(drawable: Drawable?) {
            this@LiveUpdatesCheckbox.post { blinkAnimation?.start() }
        }
    }

    init {
        blinkAnimation?.registerAnimationCallback(animationEndCallback)
        buttonDrawable = blinkAnimation
    }

    override fun setChecked(checked: Boolean) {
        if (isAttachedToWindow) renderCheckedState(checked)
        super.setChecked(checked)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        renderCheckedState(isChecked)
    }

    private fun renderCheckedState(checked: Boolean) {
        if (checked) {
            isEnabled = false
            buttonDrawable = blinkAnimation
            blinkAnimation?.start()
            setTextColor(Color.argb(255,255,255,255))
        } else {
            isEnabled = true
            buttonDrawable = blinkAnimationOff
            blinkAnimation?.stop()
            setTextColor(Color.argb(97,255,255,255)) // Disabled opacity
        }
    }
}
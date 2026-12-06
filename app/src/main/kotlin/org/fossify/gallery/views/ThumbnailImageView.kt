package org.fossify.gallery.views

import android.content.Context
import android.util.AttributeSet
import android.view.View.MeasureSpec
import androidx.appcompat.widget.AppCompatImageView

/**
 * Thumbnail that is square like MySquareImageView, unless [fixedHeight] is set (used by the justified layout).
 */
class ThumbnailImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    var isHorizontalScrolling = false

    var fixedHeight = 0
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        when {
            fixedHeight > 0 -> {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(fixedHeight, MeasureSpec.EXACTLY))
            }

            isHorizontalScrolling -> super.onMeasure(heightMeasureSpec, heightMeasureSpec)
            else -> super.onMeasure(widthMeasureSpec, widthMeasureSpec)
        }
    }
}

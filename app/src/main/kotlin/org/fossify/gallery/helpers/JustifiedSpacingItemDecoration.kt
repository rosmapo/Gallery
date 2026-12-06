package org.fossify.gallery.helpers

import android.graphics.Rect
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/**
 * Even spacing around every item of the justified layout. The horizontal part has to match the spacing
 * passed to [JustifiedRowsCalculator.calculate], which is `spacing / 2 * 2` per item.
 */
class JustifiedSpacingItemDecoration(private val spacing: Int) : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val half = spacing / 2
        outRect.set(half, half, half, half)
    }
}

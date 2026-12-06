package org.fossify.gallery.helpers

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure (Android independent) calculator of a "justified" gallery layout: every row is stretched
 * so its items fill the whole width, all items of a row share one height.
 *
 * The result is expressed as span sizes of a [androidx.recyclerview.widget.GridLayoutManager] with
 * [SPAN_COUNT] spans plus a pixel height for each item, so no custom LayoutManager is needed.
 */
object JustifiedRowsCalculator {
    const val SPAN_COUNT = 1000
    const val MIN_RATIO = 0.5
    const val MAX_RATIO = 3.0

    class Result(val spanSizes: IntArray, val heights: IntArray)

    /**
     * @param ratios width / height of each item, ignored for items where [isFullSpan] is true
     * @param isFullSpan true for items (section titles) that take the whole row
     * @param widthPx available width of the list
     * @param targetHeightPx desired row height
     * @param spacingPx horizontal space taken by each item (the sum of its left and right margin)
     */
    fun calculate(
        ratios: DoubleArray,
        isFullSpan: BooleanArray,
        widthPx: Int,
        targetHeightPx: Int,
        spacingPx: Int
    ): Result {
        val count = ratios.size
        val spans = IntArray(count) { SPAN_COUNT }
        val heights = IntArray(count)
        if (count == 0 || widthPx <= 0 || targetHeightPx <= 0) {
            return Result(spans, heights)
        }

        var start = 0
        while (start < count) {
            if (isFullSpan[start]) {
                start++
                continue
            }

            var end = start
            while (end < count && !isFullSpan[end]) {
                end++
            }

            layoutSection(ratios, start, end, widthPx, targetHeightPx, spacingPx, spans, heights)
            start = end
        }

        return Result(spans, heights)
    }

    private fun clampRatio(ratio: Double) = min(MAX_RATIO, max(MIN_RATIO, if (ratio.isNaN() || ratio <= 0) 1.0 else ratio))

    private fun rowHeight(ratioSum: Double, itemCount: Int, widthPx: Int, spacingPx: Int): Double {
        return (widthPx - itemCount * spacingPx).coerceAtLeast(1) / ratioSum
    }

    private fun layoutSection(
        ratios: DoubleArray,
        from: Int,
        to: Int,
        widthPx: Int,
        targetHeightPx: Int,
        spacingPx: Int,
        spans: IntArray,
        heights: IntArray
    ) {
        var rowStart = from
        while (rowStart < to) {
            var ratioSum = 0.0
            var rowEnd = rowStart
            while (rowEnd < to) {
                val nextSum = ratioSum + clampRatio(ratios[rowEnd])
                val count = rowEnd - rowStart + 1
                val heightWithItem = rowHeight(nextSum, count, widthPx, spacingPx)
                if (heightWithItem <= targetHeightPx) {
                    // the row is full, keep the last item only if that is closer to the wanted height
                    val keepItem = rowEnd == rowStart ||
                        abs(heightWithItem - targetHeightPx) <=
                        abs(rowHeight(ratioSum, count - 1, widthPx, spacingPx) - targetHeightPx)
                    if (keepItem) {
                        ratioSum = nextSum
                        rowEnd++
                    }
                    break
                }

                ratioSum = nextSum
                rowEnd++
            }

            val isLastRow = rowEnd >= to
            val itemCount = rowEnd - rowStart
            var height = rowHeight(ratioSum, itemCount, widthPx, spacingPx)
            val isIncompleteRow = isLastRow && height > targetHeightPx
            if (isIncompleteRow) {
                height = targetHeightPx.toDouble()
            }

            assignRow(ratios, rowStart, rowEnd, height, widthPx, spacingPx, !isIncompleteRow, spans, heights)
            rowStart = rowEnd
        }
    }

    private fun assignRow(
        ratios: DoubleArray,
        from: Int,
        to: Int,
        height: Double,
        widthPx: Int,
        spacingPx: Int,
        fillWholeRow: Boolean,
        spans: IntArray,
        heights: IntArray
    ) {
        val heightPx = max(1, height.roundToInt())
        var used = 0
        for (i in from until to) {
            val itemWidth = clampRatio(ratios[i]) * height + spacingPx
            var span = (itemWidth / widthPx * SPAN_COUNT).roundToInt().coerceAtLeast(1)
            if (i == to - 1 && fillWholeRow) {
                span = SPAN_COUNT - used
            }

            // never let a row exceed the total span count because of rounding
            span = min(span, SPAN_COUNT - used - (to - 1 - i)).coerceAtLeast(1)
            spans[i] = span
            heights[i] = heightPx
            used += span
        }
    }
}

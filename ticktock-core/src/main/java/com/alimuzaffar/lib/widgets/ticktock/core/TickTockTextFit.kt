package com.alimuzaffar.lib.widgets.ticktock.core

import androidx.annotation.RestrictTo
import kotlin.math.hypot

/**
 * Picks the text size that fits the text in the ring.
 *
 * The size is kept while the text changes but not its length, unless the text would get too wide.
 * Otherwise a countdown would change size with every digit in fonts with digits of unequal width.
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public class TickTockTextFit {
    private var length = 0
    private var diameter = 0f
    private var size = 0f

    /**
     * @param width of the text at a text size of 1
     * @param diameter of the circle to fit the text in
     */
    public fun fit(length: Int, width: Float, diameter: Float): Float {
        val largest = diameter.coerceAtLeast(0f) / hypot(width, DIGIT_HEIGHT)
        if (length != this.length || diameter != this.diameter || largest < size) {
            this.length = length
            this.diameter = diameter
            size = largest
        }
        return size
    }

    public companion object {
        /** Space between the ring and the text, in dp. */
        public const val PADDING: Float = 13f

        /** The size to measure text at. Small sizes are less exact because of rounding. */
        public const val MEASURING_SIZE: Float = 100f

        /** Height of digits and capitals at a text size of 1, about the same in most fonts. */
        private const val DIGIT_HEIGHT = 0.71f

        /** The distance from the middle of the ring down to the baseline of the text. */
        public fun baseline(textSize: Float): Float = textSize * DIGIT_HEIGHT / 2
    }
}

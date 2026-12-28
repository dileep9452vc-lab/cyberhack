package com.aiscreen.assistant.capture

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

class FrameComparator(
    private val sampleWidth: Int = 96,
    private val sampleHeight: Int = 96,
    private val pixelTolerance: Int = 12
) {
    private var previousLuma: IntArray? = null

    /**
     * Returns true if the frame differs from the last ACCEPTED frame by at least [thresholdPct].
     * Critically, previousLuma is only updated when accepted, preventing slow/animated transitions
     * between Q1 and Q2 from being silently swallowed.
     */
    fun hasSignificantChange(bitmap: Bitmap, thresholdPct: Float): Boolean {
        val scaled = Bitmap.createScaledBitmap(bitmap, sampleWidth, sampleHeight, false)
        val total = sampleWidth * sampleHeight
        val currentLuma = IntArray(total)
        val pixels = IntArray(total)
        scaled.getPixels(pixels, 0, sampleWidth, 0, 0, sampleWidth, sampleHeight)
        if (scaled !== bitmap) scaled.recycle()

        for (i in 0 until total) {
            val c = pixels[i]
            currentLuma[i] = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
        }

        val prev = previousLuma
        if (prev == null) {
            previousLuma = currentLuma
            return true
        }

        var changed = 0
        for (i in 0 until total) {
            if (abs(currentLuma[i] - prev[i]) > pixelTolerance) changed++
        }
        val diffPct = (changed * 100f) / total
        return if (diffPct >= thresholdPct) {
            previousLuma = currentLuma
            true
        } else {
            false
        }
    }

    fun markAccepted(bitmap: Bitmap) {
        val scaled = Bitmap.createScaledBitmap(bitmap, sampleWidth, sampleHeight, false)
        val total = sampleWidth * sampleHeight
        val currentLuma = IntArray(total)
        val pixels = IntArray(total)
        scaled.getPixels(pixels, 0, sampleWidth, 0, 0, sampleWidth, sampleHeight)
        if (scaled !== bitmap) scaled.recycle()
        for (i in 0 until total) {
            val c = pixels[i]
            currentLuma[i] = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
        }
        previousLuma = currentLuma
    }

    fun reset() {
        previousLuma = null
    }
}
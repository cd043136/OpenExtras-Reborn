package dev.cd.openextras_reborn.skyblock.hud.listener

import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import java.util.ArrayDeque

/**
 * A value gained over time (xp, items) and its rate per minute and per hour. After
 * [OerConfig.timeOutTime] seconds without a gain it starts over. Every update also pushes 40
 * formatted steps from the old rate to the new one into the sample queues (the last 160 kept).
 *
 * Ported from OpenExtras skyblock.hud.listener.RateTracker.
 */
abstract class RateTracker {
    protected val perHourSamples = ArrayDeque<String>()
    protected val perMinuteSamples = ArrayDeque<String>()
    protected var startTime = -1L
    protected var lastUpdateTime = -1L
    protected var startValue = 0.0
    protected var currentValue = 0.0
    protected var perMinute = 0.0
    protected var perHour = 0.0

    abstract val displayText: String

    open fun reset() {
        resetTimer()
        currentValue = 0.0
        perMinute = 0.0
        perHour = 0.0
    }

    protected fun resetTo(value: Double) {
        resetTimerTo(value)
        perMinute = 0.0
        perHour = 0.0
    }

    protected fun resetTimer() {
        startTime = System.currentTimeMillis()
        lastUpdateTime = startTime
        startValue = 0.0
    }

    protected fun resetTimerTo(value: Double) {
        startTime = System.currentTimeMillis()
        lastUpdateTime = startTime
        startValue = value
        currentValue = value
    }

    fun addGain(amount: Double) {
        if (startTime == -1L) resetTimer()
        val now = System.currentTimeMillis()
        if (timedOut(now)) reset()
        lastUpdateTime = now
        currentValue += amount
        interpolateRates(perMinute)
    }

    /** Follows a running total: a lower total starts over from it. */
    fun updateTotal(total: Double) {
        if (total == currentValue) {
            if (startValue == total) resetTo(total)
            return
        }
        if (total < currentValue) resetTo(total)
        if (startValue == 0.0) startValue = total
        val oldPerMinute = perMinute
        currentValue = total
        val now = System.currentTimeMillis()
        if (timedOut(now)) resetTo(total)
        lastUpdateTime = now
        interpolateRates(oldPerMinute)
    }

    private fun timedOut(now: Long) =
        OerConfig.timeOutTime != 0 && now - lastUpdateTime > OerConfig.timeOutTime * 1000L

    private fun interpolateRates(oldPerMinute: Double) {
        val change = computeRate() - oldPerMinute
        for (i in 0 until 40) {
            val rate = oldPerMinute + change * i / 40.0
            pushBounded(HudRenderable.NUMBER_FORMAT.format(rate), perMinuteSamples)
            pushBounded(HudRenderable.NUMBER_FORMAT.format(rate * 60.0), perHourSamples)
        }
    }

    protected val elapsedMillis: Long
        get() = maxOf(0L, lastUpdateTime - startTime)

    protected fun computeRate(): Double {
        val seconds = elapsedMillis / 1000L
        if (seconds == 0L) {
            perMinute = 0.0
            perHour = 0.0
            return 0.0
        }
        perMinute = 60.0 * gained / seconds
        perHour = perMinute * 60.0
        return perMinute
    }

    val isActive: Boolean
        get() = startTime != -1L && System.currentTimeMillis() - lastUpdateTime < OerConfig.timeOutTime * 1000L

    protected val elapsedText: String
        get() = if (startTime == -1L) "0s" else Utils.formatNumber((System.currentTimeMillis() - startTime) / 1000L)

    protected val gainedText: String
        get() = HudRenderable.NUMBER_FORMAT.format(gained)

    protected val gained: Double
        get() = maxOf(currentValue - startValue, 0.0)

    private companion object {
        fun pushBounded(text: String, samples: ArrayDeque<String>) {
            if (samples.size >= 160) samples.poll()
            samples.add(text)
        }
    }
}

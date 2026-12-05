package dev.cd.openextras_reborn.common.util

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource

/**
 * The three alert sounds OpenExtras shipped (`chime`, `warning`, `roll`), played with vanilla
 * sounds instead. Like OpenExtras's `PositionedSoundRecord.create(...)` calls they are
 * non-positional, in the master category, at full volume.
 *
 * All three live here so they can be retuned in one place.
 */
object OeSounds {
    /** Rare drops, burrow found, wither shield ready. */
    fun chime() = play(SoundEvents.NOTE_BLOCK_CHIME.value(), pitch = 1.4f)

    /** Warnings (low HUD values, chocolate factory alerts). */
    fun warning() {
        play(SoundEvents.NOTE_BLOCK_BASS.value(), pitch = 0.6f)
        later(3) { play(SoundEvents.NOTE_BLOCK_BASS.value(), pitch = 0.6f) }
    }

    /** The chocolate factory roll: a quick rising run of plings ending on a higher note. */
    fun roll() {
        for (i in 0 until ROLL_STEPS) {
            val pitch = 0.7f + i * (0.8f / (ROLL_STEPS - 1))
            later(i * 2) { play(SoundEvents.NOTE_BLOCK_PLING.value(), pitch, volume = 0.8f) }
        }
        later(ROLL_STEPS * 2 + 2) { play(SoundEvents.NOTE_BLOCK_PLING.value(), pitch = 2.0f) }
    }

    private const val ROLL_STEPS = 12

    /** Registers the tick hook that plays delayed notes. Call once from the entrypoint. */
    fun init() {
        ClientTickEvents.END_CLIENT_TICK.register {
            if (pending.isEmpty()) return@register
            val due = pending.filter { --it.ticks <= 0 }
            pending.removeAll(due)
            due.forEach { it.action() }
        }
    }

    private class Delayed(var ticks: Int, val action: () -> Unit)

    private val pending = ArrayList<Delayed>()

    private fun later(ticks: Int, action: () -> Unit) {
        if (ticks <= 0) action() else pending += Delayed(ticks, action)
    }

    private fun play(sound: SoundEvent, pitch: Float, volume: Float = 1.0f) {
        Minecraft.getInstance().soundManager.play(
            SimpleSoundInstance(
                sound.location(), SoundSource.MASTER, volume, pitch, SoundInstance.createUnseededRandom(),
                false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true,
            ),
        )
    }
}

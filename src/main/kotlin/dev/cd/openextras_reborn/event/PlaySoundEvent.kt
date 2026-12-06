package dev.cd.openextras_reborn.event

import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundSource

/**
 * A sound is about to play. [soundName] is the sound id's path, e.g. `block.note_block.pling`
 * (1.8.9 names such as `note.pling` changed; map them where they are compared). [volume] and
 * [pitch] are the values the sound was played with, as 1.8.9 gave them: the sound is not resolved
 * yet, and its getters would also apply the sound definition's random range.
 *
 * Ported from OpenExtras event.PlaySoundEvent.
 */
@Cancelable
class PlaySoundEvent(val sound: SoundInstance) : Event() {
    val soundName: String = sound.identifier.path
    val category: SoundSource? = sound.source
    val volume: Float = (sound as? AccessorAbstractSoundInstance)?.oerRawVolume ?: 1.0f
    val pitch: Float = (sound as? AccessorAbstractSoundInstance)?.oerRawPitch ?: 1.0f
}

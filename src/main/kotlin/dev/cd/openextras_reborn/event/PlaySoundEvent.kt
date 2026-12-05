package dev.cd.openextras_reborn.event

import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundSource

/**
 * A sound is about to play. [soundName] is the sound id's path, e.g. `block.note_block.pling`
 * (1.8.9 names such as `note.pling` changed; map them where they are compared).
 *
 * Ported from OpenExtras event.PlaySoundEvent.
 */
@Cancelable
class PlaySoundEvent(@JvmField val sound: SoundInstance) : Event() {
    @JvmField val soundName: String = sound.identifier.path
    @JvmField val category: SoundSource? = sound.source
}

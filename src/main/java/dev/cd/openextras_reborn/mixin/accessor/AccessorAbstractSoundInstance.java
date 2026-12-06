package dev.cd.openextras_reborn.mixin.accessor;

import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A sound's volume and pitch as sent, before the sound definition's random range is applied. */
@Mixin(AbstractSoundInstance.class)
public interface AccessorAbstractSoundInstance {
    @Accessor("volume")
    float getOerRawVolume();

    @Accessor("pitch")
    float getOerRawPitch();
}

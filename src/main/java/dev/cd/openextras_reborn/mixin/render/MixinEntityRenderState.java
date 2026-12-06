package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.common.render.OerEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The mod's own values on every entity render state (see [OerEntityRenderState]). */
@Mixin(EntityRenderState.class)
public abstract class MixinEntityRenderState implements OerEntityRenderState {
    @Unique
    private int oer$tint = -1;
    @Unique
    private float oer$itemScale = 1.0F;

    @Override
    public int getOerTint() {
        return this.oer$tint;
    }

    @Override
    public void setOerTint(int tint) {
        this.oer$tint = tint;
    }

    @Override
    public float getOerItemScale() {
        return this.oer$itemScale;
    }

    @Override
    public void setOerItemScale(float scale) {
        this.oer$itemScale = scale;
    }
}

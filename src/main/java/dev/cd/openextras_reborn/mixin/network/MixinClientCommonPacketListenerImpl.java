package dev.cd.openextras_reborn.mixin.network;

import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The arrow puzzle's click guard on packets sent. Ported from OpenExtras network.MixinNetHandlerPlayClient. */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class MixinClientCommonPacketListenerImpl {
    @Inject(method = "send", at = @At("HEAD"), cancellable = true)
    private void oer$onSend(Packet<?> packet, CallbackInfo ci) {
        if (FeatureHooks.onSendPacket(packet)) {
            ci.cancel();
        }
    }
}

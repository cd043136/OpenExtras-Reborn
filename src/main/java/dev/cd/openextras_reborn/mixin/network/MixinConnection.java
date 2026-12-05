package dev.cd.openextras_reborn.mixin.network;

import dev.cd.openextras_reborn.event.hooks.PacketEventHooks;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ported from OpenExtras network.MixinNetworkManager: packet events on the network thread. */
@Mixin(Connection.class)
public abstract class MixinConnection {
    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void oer$onPacketHead(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        if (PacketEventHooks.onPacketReadHead(packet)) {
            ci.cancel();
        }
    }

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("RETURN"))
    private void oer$onPacketPost(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        PacketEventHooks.onPacketReadPost(packet);
    }
}

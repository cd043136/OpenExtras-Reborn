package dev.cd.openextras_reborn.mixin.network;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Forge's ClientChatReceivedEvent for system messages (type 0) and the action bar (type 2). */
@Mixin(ClientPacketListener.class)
public abstract class MixinClientPacketListener {
    @WrapOperation(method = "handleSystemChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/chat/ChatListener;handleOverlay(Lnet/minecraft/network/chat/Component;)V"))
    private void oer$onOverlay(ChatListener listener, Component message, Operation<Void> original) {
        Component shown = GameEventHooks.onChatReceived((byte) 2, message);
        if (shown != null) {
            original.call(listener, shown);
        }
    }

    @WrapOperation(method = "handleSystemChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/chat/ChatListener;handleSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void oer$onSystemMessage(ChatListener listener, Component message, boolean remote, Operation<Void> original) {
        Component shown = GameEventHooks.onChatReceived((byte) 0, message);
        if (shown != null) {
            original.call(listener, shown, remote);
        }
    }
}

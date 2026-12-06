package dev.cd.openextras_reborn.mixin.accessor;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The drawn chat lines, for finding the line under the mouse. Ported from OpenExtras mixin.accessor.AccessorGuiNewChat. */
@Mixin(ChatComponent.class)
public interface AccessorChatComponent {
    @Accessor("trimmedMessages")
    List<GuiMessage.Line> getOerTrimmedMessages();

    @Accessor("chatScrollbarPos")
    int getOerChatScrollbarPos();
}

package dev.cd.openextras_reborn.mixin.accessor;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Adding widgets to a screen from outside it (the buttons and text boxes container screens get). */
@Mixin(Screen.class)
public interface AccessorScreen {
    @Invoker("addRenderableWidget")
    GuiEventListener invokeOerAddRenderableWidget(GuiEventListener widget);
}

package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.FontHooks;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Text changed as it is drawn (see [FontHooks]); from OpenExtras render.MixinFontRenderer. */
@Mixin(Font.class)
public abstract class MixinFont {
    @ModifyVariable(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"), argsOnly = true)
    private String oer$transformString(String text) {
        return FontHooks.transform(text);
    }

    @ModifyVariable(method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence oer$transformSequence(FormattedCharSequence text) {
        return FontHooks.transform(text);
    }
}

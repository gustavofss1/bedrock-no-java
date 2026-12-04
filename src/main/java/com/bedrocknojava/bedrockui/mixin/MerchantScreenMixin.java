package com.bedrocknojava.bedrockui.mixin;

import com.bedrocknojava.bedrockui.touch.TouchControls;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Villager: o título vai para a barra de cima (estilo Bedrock), então não desenha de novo no painel. */
@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin {
    @WrapOperation(method = "renderLabels",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I",
                    ordinal = 0))
    private int bedrockui$skipTitleWithLevel(GuiGraphics g, Font font, Component text, int x, int y, int color,
                                             boolean shadow, Operation<Integer> original) {
        return bedrockui$hideTitle() ? 0 : original.call(g, font, text, x, y, color, shadow);
    }

    @WrapOperation(method = "renderLabels",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I",
                    ordinal = 1))
    private int bedrockui$skipTitle(GuiGraphics g, Font font, Component text, int x, int y, int color,
                                    boolean shadow, Operation<Integer> original) {
        return bedrockui$hideTitle() ? 0 : original.call(g, font, text, x, y, color, shadow);
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean bedrockui$hideTitle() {
        MerchantScreen self = (MerchantScreen) (Object) this;
        return TouchControls.isEnabled() && self.getGuiTop() >= 22;
    }
}

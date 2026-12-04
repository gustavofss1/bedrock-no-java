package com.bedrocknojava.bedrockui.mixin;

import com.bedrocknojava.bedrockui.touch.TouchControls;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mesa de encantamento no toque: o primeiro toque numa opção só a seleciona (e mostra o que ela
 * dá, com moldura branca); o segundo toque na mesma opção encanta. No Java o clique já encantava
 * direto, sem dar para ver a dica no celular.
 */
@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin extends AbstractContainerScreen<EnchantmentMenu> {
    @Unique private static final long ARM_TIMEOUT_MS = 5000;
    @Unique private int bedrockui$armed = -1;
    @Unique private long bedrockui$armedAt;

    protected EnchantmentScreenMixin(EnchantmentMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Unique
    private int bedrockui$optionAt(double x, double y) {
        for (int k = 0; k < 3; k++) {
            double dx = x - (leftPos + 60);
            double dy = y - (topPos + 14 + 19 * k);
            if (dx >= 0 && dy >= 0 && dx < 108 && dy < 19) {
                return k;
            }
        }
        return -1;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void bedrockui$armFirst(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 0 || !TouchControls.isEnabled()) {
            return;
        }
        int k = bedrockui$optionAt(x, y);
        if (k < 0 || menu.costs[k] <= 0) {
            return;
        }
        long now = Util.getMillis();
        if (k != bedrockui$armed || now - bedrockui$armedAt > ARM_TIMEOUT_MS) {
            bedrockui$armed = k;
            bedrockui$armedAt = now;
            cir.setReturnValue(true);
            return;
        }
        bedrockui$armed = -1; // segundo toque: deixa o Java encantar
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void bedrockui$renderArmed(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int k = bedrockui$armed;
        if (k < 0 || !TouchControls.isEnabled() || menu.costs[k] <= 0
                || Util.getMillis() - bedrockui$armedAt > ARM_TIMEOUT_MS) {
            return;
        }
        int x = leftPos + 60;
        int y = topPos + 14 + 19 * k;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.renderOutline(x - 1, y - 1, 110, 21, 0xFFFFFFFF);
        g.renderOutline(x - 2, y - 2, 112, 23, 0xFFFFFFFF);
        Component hint = Component.translatable("bedrockui.hint.tapAgain");
        g.drawString(font, hint, leftPos + (imageWidth - font.width(hint)) / 2, topPos + imageHeight + 4, 0xFFFFFF55, true);
        g.pose().popPose();
    }
}

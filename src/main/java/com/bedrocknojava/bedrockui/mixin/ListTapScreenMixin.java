package com.bedrocknojava.bedrockui.mixin;

import com.bedrocknojava.bedrockui.screen.DeferredTap;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lapidador, tear e villager: telas com uma lista que rola arrastando o dedo.
 *
 * <p>No Java, o item da lista é escolhido assim que o dedo encosta, então começar a arrastar
 * em cima de uma receita já a escolhia. Aqui o toque fora dos slots fica guardado e só vale
 * quando o dedo sai sem ter arrastado (o resto fica em {@link AbstractContainerScreenMixin}).
 */
@Mixin({StonecutterScreen.class, LoomScreen.class, MerchantScreen.class})
public abstract class ListTapScreenMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void bedrockui$deferTap(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (((DeferredTap) this).bedrockui$deferTap(x, y, button)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void bedrockui$deferredDrag(double x, double y, int button, double dx, double dy,
            CallbackInfoReturnable<Boolean> cir) {
        if (((DeferredTap) this).bedrockui$deferredDrag(x, y, button, dy)) {
            cir.setReturnValue(true);
        }
    }
}

package com.bedrocknojava.bedrockui.mixin;

import com.bedrocknojava.bedrockui.touch.BuildMenuCompat;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Faz a tecla "segurada" pelo botão ⚒ parecer apertada para quem consulta o teclado direto. */
@Mixin(InputConstants.class)
public abstract class InputConstantsMixin {
    @Inject(method = "isKeyDown", at = @At("HEAD"), cancellable = true)
    private static void bedrockui$virtualKey(long window, int key, CallbackInfoReturnable<Boolean> cir) {
        if (BuildMenuCompat.isVirtuallyDown(key)) {
            cir.setReturnValue(true);
        }
    }
}

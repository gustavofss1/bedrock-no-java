package com.bedrocknojava.bedrockui.mixin;

import com.bedrocknojava.bedrockui.touch.TouchControls;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    /**
     * O vanilla só continua quebrando o bloco se o mouse estiver "preso" na janela.
     * No modo toque o cursor fica solto, então liberamos a quebra contínua mesmo assim.
     */
    @ModifyExpressionValue(
            method = "handleKeybinds",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;isMouseGrabbed()Z"))
    private boolean bedrockui$allowContinuousAttack(boolean grabbed) {
        return grabbed || TouchControls.isActive();
    }
}

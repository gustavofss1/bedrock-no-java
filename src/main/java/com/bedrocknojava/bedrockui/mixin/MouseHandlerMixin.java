package com.bedrocknojava.bedrockui.mixin;

import com.bedrocknojava.bedrockui.touch.BuildMenuCompat;
import com.bedrocknojava.bedrockui.touch.TouchControls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No modo toque o cursor nunca fica preso: cada toque chega como clique/arrasto do mouse
 * (é assim que PojavLauncher/Zalith e telas touch de PC entregam o toque ao Java)
 * e é tratado pelos controles do Bedrock em vez do vanilla.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
    private void bedrockui$keepCursorFree(CallbackInfo ci) {
        if (TouchControls.isEnabled()) {
            ci.cancel();
        }
    }

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void bedrockui$onPress(long window, int button, int action, int mods, CallbackInfo ci) {
        if (window != minecraft.getWindow().getWindow()) {
            return;
        }
        if (!TouchControls.isActive()) {
            // Menu de construção aberto pelo botão ⚒: ao soltar o dedo na opção, solta o "ALT".
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && action == GLFW.GLFW_RELEASE) {
                BuildMenuCompat.onScreenPointerUp(minecraft);
            }
            return;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            MouseHandler self = (MouseHandler) (Object) this;
            if (action == GLFW.GLFW_PRESS) {
                TouchControls.onPointerDown(self.xpos(), self.ypos());
            } else if (action == GLFW.GLFW_RELEASE) {
                TouchControls.onPointerUp(self.xpos(), self.ypos());
            }
        }
        ci.cancel();
    }

    @Inject(method = "onMove", at = @At("HEAD"))
    private void bedrockui$onMove(long window, double x, double y, CallbackInfo ci) {
        if (window == minecraft.getWindow().getWindow() && TouchControls.isActive()) {
            TouchControls.onPointerMove(x, y);
        }
    }

    /**
     * No mundo, ignora a "roda do mouse": com dois dedos se mexendo (andar + olhar), o launcher
     * entende um gesto de rolagem e a roda trocaria o item da hotbar sozinha. Nas telas
     * (inventário, menus) a rolagem continua funcionando.
     */
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void bedrockui$ignoreScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (TouchControls.isActive()) {
            ci.cancel();
        }
    }
}

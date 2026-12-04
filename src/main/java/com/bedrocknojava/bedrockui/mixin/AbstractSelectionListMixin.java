package com.bedrocknojava.bedrockui.mixin;

import com.bedrocknojava.bedrockui.touch.TouchControls;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Listas dos menus (mundos, servidores, opções, controles, pacotes…) roláveis arrastando o dedo.
 *
 * <p>O clique só acontece quando o dedo sai sem ter arrastado, para não apertar um botão sem querer
 * ao rolar. Arrastar na horizontal (ex.: um controle deslizante dentro da lista) funciona normal.
 */
@Mixin(AbstractSelectionList.class)
public abstract class AbstractSelectionListMixin {
    @Unique private static final double SLOP = 6.0;

    @Shadow protected abstract int getScrollbarPosition();

    @Shadow public abstract double getScrollAmount();

    @Shadow public abstract void setScrollAmount(double amount);

    @Shadow public abstract boolean isMouseOver(double x, double y);

    @Unique private boolean bedrockui$pending;
    @Unique private boolean bedrockui$scrolling;
    @Unique private boolean bedrockui$forwarding;
    @Unique private boolean bedrockui$replaying;
    @Unique private double bedrockui$startX, bedrockui$startY, bedrockui$startScroll;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void bedrockui$press(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (bedrockui$replaying || button != 0 || !TouchControls.isEnabled()
                || !isMouseOver(x, y) || x >= getScrollbarPosition()) {
            return;
        }
        bedrockui$pending = true;
        bedrockui$scrolling = false;
        bedrockui$forwarding = false;
        bedrockui$startX = x;
        bedrockui$startY = y;
        bedrockui$startScroll = getScrollAmount();
        cir.setReturnValue(true);
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void bedrockui$drag(double x, double y, int button, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if (!bedrockui$pending || button != 0 || bedrockui$forwarding) {
            return;
        }
        if (!bedrockui$scrolling) {
            double mx = Math.abs(x - bedrockui$startX);
            double my = Math.abs(y - bedrockui$startY);
            if (my > SLOP && my >= mx) {
                bedrockui$scrolling = true;
            } else if (mx > SLOP) {
                // Arrasto na horizontal: entrega o toque para o item (controles deslizantes).
                bedrockui$forwarding = true;
                bedrockui$replayClick();
                return;
            } else {
                cir.setReturnValue(true);
                return;
            }
        }
        setScrollAmount(bedrockui$startScroll - (y - bedrockui$startY));
        cir.setReturnValue(true);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void bedrockui$release(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (!bedrockui$pending || button != 0) {
            return;
        }
        bedrockui$pending = false;
        if (bedrockui$scrolling) {
            bedrockui$scrolling = false;
            cir.setReturnValue(true);
            return;
        }
        if (!bedrockui$forwarding) {
            // Foi só um toque: clica agora e deixa o "soltar" seguir normal.
            bedrockui$replayClick();
        }
        bedrockui$forwarding = false;
    }

    @Unique
    private void bedrockui$replayClick() {
        bedrockui$replaying = true;
        try {
            ((GuiEventListener) this).mouseClicked(bedrockui$startX, bedrockui$startY, 0);
        } finally {
            bedrockui$replaying = false;
        }
    }
}

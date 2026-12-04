package com.bedrocknojava.bedrockui.mixin;

import com.bedrocknojava.bedrockui.screen.BedrockCraftingPanel;
import com.bedrocknojava.bedrockui.screen.BedrockStyle;
import com.bedrocknojava.bedrockui.screen.DeferredTap;
import com.bedrocknojava.bedrockui.touch.TouchControls;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Inventário, bancada, baú, fornalha… no jeito do Bedrock (modo toque):
 *
 * <ul>
 *   <li>Toque num item para selecionar; toque em outro slot para colocar lá.
 *       Se o slot tiver outro item, os dois trocam de lugar.</li>
 *   <li>Toque de novo no item selecionado (ou fora dos slots) para desmarcar.</li>
 *   <li>Toque duplo num item = mover na hora para o outro lado (o shift+clique do Java).
 *       No resultado da bancada, fabrica tudo de uma vez.</li>
 *   <li>Segurar o dedo num monte = pegar a metade.</li>
 *   <li>Botão X no canto superior direito para fechar.</li>
 * </ul>
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin extends Screen implements DeferredTap {
    @Unique private static final long DOUBLE_TAP_MS = 300;
    @Unique private static final long HOLD_TO_SPLIT_MS = 450;
    @Unique private static final int CLOSE_SIZE = 12;
    @Unique private static final double SCROLL_STEP = 16;

    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int titleLabelY;
    @Shadow @Final protected AbstractContainerMenu menu;

    @Shadow @Nullable protected abstract Slot findSlot(double x, double y);

    @Shadow protected abstract void slotClicked(Slot slot, int slotId, int button, ClickType type);

    /** Slot de onde veio o item selecionado (o que está "na mão"). */
    @Unique @Nullable private Slot bedrockui$origin;
    @Unique @Nullable private Slot bedrockui$lastTapSlot;
    @Unique private long bedrockui$lastTapTime;
    /** O toque atual foi tratado aqui: ignora o arrastar/soltar do vanilla. */
    @Unique private boolean bedrockui$consumed;
    @Unique private boolean bedrockui$pickedThisPress;
    @Unique private long bedrockui$pressTime;
    /** Arrasto acumulado fora dos slots, convertido em "roda do mouse" (villager, lapidador, tear…). */
    @Unique private double bedrockui$dragScroll;
    /** Toque fora dos slots guardado até o dedo sair (lapidador, tear, villager). */
    @Unique private boolean bedrockui$deferred;
    @Unique private boolean bedrockui$deferMoved;
    @Unique private boolean bedrockui$replaying;
    @Unique private double bedrockui$deferX;
    @Unique private double bedrockui$deferY;

    protected AbstractContainerScreenMixin(Component title) {
        super(title);
    }

    // ----------------------------------------------------------------- toque

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void bedrockui$closeButton(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button == 0 && TouchControls.isEnabled() && bedrockui$overClose(x, y)) {
            bedrockui$consumed = true;
            this.onClose();
            cir.setReturnValue(true);
            return;
        }
        if (button == 0 && bedrockui$overTrade(x, y)) {
            bedrockui$consumed = true;
            bedrockui$trade();
            cir.setReturnValue(true);
            return;
        }
        BedrockCraftingPanel panel = BedrockCraftingPanel.get(this);
        if (button == 0 && panel != null && panel.press(x, y)) {
            bedrockui$consumed = false;
            cir.setReturnValue(true);
        }
    }

    /** Depois dos botões/livro de receitas e antes da lógica de clique do Java. */
    @Inject(method = "mouseClicked",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;findSlot(DD)Lnet/minecraft/world/inventory/Slot;"),
            cancellable = true)
    private void bedrockui$onTap(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        bedrockui$consumed = false;
        bedrockui$pickedThisPress = false;
        if (button != 0 || !TouchControls.isEnabled()) {
            return;
        }
        Slot slot = findSlot(x, y);
        long now = Util.getMillis();
        bedrockui$pressTime = now;

        if (slot == null) {
            // Fora dos slots: desmarca e deixa o Java seguir (abas do criativo, rolagem etc.).
            if (!menu.getCarried().isEmpty()) {
                bedrockui$deselect();
            }
            bedrockui$lastTapSlot = null;
            return;
        }

        boolean doubleTap = slot == bedrockui$lastTapSlot && now - bedrockui$lastTapTime < DOUBLE_TAP_MS;
        if (doubleTap) {
            bedrockui$quickMove(slot);
            bedrockui$lastTapSlot = null;
        } else {
            bedrockui$singleTap(slot);
            bedrockui$lastTapSlot = slot;
            bedrockui$lastTapTime = now;
        }
        bedrockui$consumed = true;
        cir.setReturnValue(true);
    }

    /** Com a busca de receitas ativa, o teclado escreve nela (e "E" não fecha o inventário). */
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void bedrockui$searchKeys(int key, int scan, int mods, CallbackInfoReturnable<Boolean> cir) {
        BedrockCraftingPanel panel = BedrockCraftingPanel.get(this);
        if (panel != null && panel.keyPressed(key, scan, mods)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void bedrockui$onDrag(double x, double y, int button, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        BedrockCraftingPanel panel = BedrockCraftingPanel.get(this);
        if (button == 0 && panel != null && panel.drag(x, y)) {
            cir.setReturnValue(true);
            return;
        }
        // Arrastar o dedo numa lista (trocas do villager, receitas do lapidador, padrões do tear)
        // rola a lista, como a roda do mouse.
        if (button == 0 && !bedrockui$consumed && TouchControls.isEnabled() && menu.getCarried().isEmpty()) {
            bedrockui$dragScroll += dy;
            while (Math.abs(bedrockui$dragScroll) >= SCROLL_STEP) {
                double step = Math.signum(bedrockui$dragScroll);
                bedrockui$dragScroll -= step * SCROLL_STEP;
                this.mouseScrolled(x, y, 0, step);
            }
            cir.setReturnValue(true);
            return;
        }
        if (bedrockui$consumed && button == 0) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void bedrockui$onRelease(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        bedrockui$dragScroll = 0;
        if (bedrockui$deferred && button == 0) {
            bedrockui$deferred = false;
            if (bedrockui$deferMoved) {
                // Foi só rolagem: não escolhe nada.
                cir.setReturnValue(true);
                return;
            }
            // Foi um toque: agora sim o Java trata o clique, no ponto onde o dedo encostou.
            bedrockui$replaying = true;
            try {
                this.mouseClicked(bedrockui$deferX, bedrockui$deferY, 0);
            } finally {
                bedrockui$replaying = false;
            }
        }
        BedrockCraftingPanel panel = BedrockCraftingPanel.get(this);
        if (button == 0 && panel != null && panel.release(x, y)) {
            cir.setReturnValue(true);
            return;
        }
        if (!bedrockui$consumed || button != 0) {
            return;
        }
        bedrockui$consumed = false;
        // Segurou o dedo num monte: fica só com a metade, a outra metade volta pro slot.
        Slot origin = bedrockui$origin;
        if (bedrockui$pickedThisPress && origin != null && findSlot(x, y) == origin
                && Util.getMillis() - bedrockui$pressTime >= HOLD_TO_SPLIT_MS
                && menu.getCarried().getCount() > 1 && bedrockui$canReturn(origin)) {
            bedrockui$click(origin, 0, ClickType.PICKUP);
            bedrockui$click(origin, 1, ClickType.PICKUP);
            bedrockui$lastTapSlot = null;
        }
        bedrockui$pickedThisPress = false;
        cir.setReturnValue(true);
    }

    @Override
    public boolean bedrockui$deferTap(double x, double y, int button) {
        if (bedrockui$replaying || button != 0 || !TouchControls.isEnabled() || findSlot(x, y) != null) {
            return false;
        }
        bedrockui$deferred = true;
        bedrockui$deferMoved = false;
        bedrockui$deferX = x;
        bedrockui$deferY = y;
        bedrockui$dragScroll = 0;
        return true;
    }

    @Override
    public boolean bedrockui$deferredDrag(double x, double y, int button, double dy) {
        if (!bedrockui$deferred || button != 0) {
            return false;
        }
        if (!bedrockui$deferMoved && Math.hypot(x - bedrockui$deferX, y - bedrockui$deferY) > 4) {
            bedrockui$deferMoved = true;
        }
        if (bedrockui$deferMoved) {
            bedrockui$dragScroll += dy;
            while (Math.abs(bedrockui$dragScroll) >= SCROLL_STEP) {
                double step = Math.signum(bedrockui$dragScroll);
                bedrockui$dragScroll -= step * SCROLL_STEP;
                this.mouseScrolled(x, y, 0, step);
            }
        }
        return true;
    }

    @Unique
    private void bedrockui$singleTap(Slot slot) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) {
            if (slot.hasItem()) {
                bedrockui$click(slot, 0, ClickType.PICKUP);
                bedrockui$origin = slot;
                bedrockui$pickedThisPress = !menu.getCarried().isEmpty();
            }
            return;
        }

        if (slot == bedrockui$origin && bedrockui$canReturn(slot)) {
            // Tocou de novo no item selecionado: desmarca.
            bedrockui$click(slot, 0, ClickType.PICKUP);
            bedrockui$origin = null;
            return;
        }

        // Coloca / junta / troca. No resultado da bancada, fabrica mais um.
        bedrockui$click(slot, 0, ClickType.PICKUP);
        ItemStack left = menu.getCarried();
        Slot origin = bedrockui$origin;
        if (left.isEmpty()) {
            bedrockui$origin = null;
        } else if (origin != null && origin != slot && !origin.hasItem() && origin.mayPlace(left)) {
            // Troca de lugar (ou sobra de um monte cheio): o que ficou na mão vai pro slot de origem.
            bedrockui$click(origin, 0, ClickType.PICKUP);
            bedrockui$origin = menu.getCarried().isEmpty() ? null : origin;
        }
    }

    /** Toque duplo: o shift+clique do Java. */
    @Unique
    private void bedrockui$quickMove(Slot slot) {
        // O primeiro toque pegou o item na mão; devolve antes de mover.
        if (!menu.getCarried().isEmpty() && slot == bedrockui$origin && bedrockui$canReturn(slot)) {
            bedrockui$click(slot, 0, ClickType.PICKUP);
        }
        bedrockui$click(slot, 0, ClickType.QUICK_MOVE);
        if (!menu.getCarried().isEmpty()) {
            // Ex.: resultado da bancada, que não aceita o item de volta.
            bedrockui$stowCarried();
        }
        bedrockui$origin = null;
    }

    /** Larga o item da mão: volta para a origem, ou para o inventário do jogador. */
    @Unique
    private void bedrockui$deselect() {
        Slot origin = bedrockui$origin;
        if (origin != null && bedrockui$canReturn(origin)) {
            bedrockui$click(origin, 0, ClickType.PICKUP);
        }
        if (!menu.getCarried().isEmpty()) {
            bedrockui$stowCarried();
        }
        bedrockui$origin = null;
    }

    /** Guarda o item da mão no inventário do jogador (primeiro nos montes iguais, depois nos vazios). */
    @Unique
    private void bedrockui$stowCarried() {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        Inventory inv = minecraft.player.getInventory();
        for (int pass = 0; pass < 2 && !menu.getCarried().isEmpty(); pass++) {
            for (Slot s : menu.slots) {
                ItemStack carried = menu.getCarried();
                if (carried.isEmpty()) {
                    return;
                }
                if (s.container != inv || !s.isActive() || !s.mayPlace(carried)) {
                    continue;
                }
                // Só o inventário principal e a hotbar (não armadura nem escudo).
                if (s.getContainerSlot() >= Inventory.INVENTORY_SIZE) {
                    continue;
                }
                ItemStack in = s.getItem();
                boolean fits = pass == 0
                        ? !in.isEmpty() && ItemStack.isSameItemSameComponents(in, carried) && in.getCount() < s.getMaxStackSize(in)
                        : in.isEmpty();
                if (fits) {
                    bedrockui$click(s, 0, ClickType.PICKUP);
                }
            }
        }
    }

    @Unique
    private boolean bedrockui$canReturn(Slot slot) {
        ItemStack carried = menu.getCarried();
        return slot.mayPlace(carried)
                && (!slot.hasItem() || ItemStack.isSameItemSameComponents(slot.getItem(), carried));
    }

    @Unique
    private void bedrockui$click(Slot slot, int button, ClickType type) {
        slotClicked(slot, slot.index, button, type);
    }

    // ----------------------------------------------------------------- desenho

    /** Barra de título e painel de receitas do layout Bedrock, antes do fundo da tela. */
    @Inject(method = "renderBackground",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private void bedrockui$renderPanelBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        BedrockCraftingPanel panel = BedrockCraftingPanel.get(this);
        if (panel != null) {
            panel.renderBackground(g);
        } else if (bedrockui$hasHeader()) {
            int hy = topPos - BedrockCraftingPanel.HEADER_H - 2;
            BedrockStyle.panel(g, leftPos, hy, imageWidth, BedrockCraftingPanel.HEADER_H);
            Component t = BedrockStyle.headerTitle((AbstractContainerScreen<?>) (Object) this);
            g.drawString(font, t, leftPos + (imageWidth - font.width(t)) / 2, hy + 5, 0xFF3F3F3F, false);
            titleLabelY = -10000; // o título vai para a barra (o villager trata o dele à parte)
        }
    }

    // ----------------------------------------------------------------- villager: botão Trocar

    @Unique private static final int TRADE_W = 48;
    @Unique private static final int TRADE_H = 15;
    @Unique private long bedrockui$lastTradeTap;

    @Unique
    private boolean bedrockui$isMerchant() {
        return TouchControls.isEnabled() && (Object) this instanceof MerchantScreen;
    }

    @Unique
    private boolean bedrockui$overTrade(double x, double y) {
        if (!bedrockui$isMerchant()) {
            return false;
        }
        int bx = leftPos + 198;
        int by = topPos + 58;
        return x >= bx - 2 && x < bx + TRADE_W + 2 && y >= by - 2 && y < by + TRADE_H + 2;
    }

    /** Toque = troca uma vez (vai pro inventário); toque duplo = troca tudo o que der. */
    @Unique
    private void bedrockui$trade() {
        Slot result = menu.getSlot(2);
        long now = Util.getMillis();
        boolean doubleTap = now - bedrockui$lastTradeTap < DOUBLE_TAP_MS;
        bedrockui$lastTradeTap = doubleTap ? 0 : now;
        if (!menu.getCarried().isEmpty()) {
            bedrockui$deselect();
        }
        if (doubleTap) {
            bedrockui$click(result, 0, ClickType.QUICK_MOVE);
        } else if (result.hasItem()) {
            bedrockui$click(result, 0, ClickType.PICKUP);
            bedrockui$stowCarried();
        }
        bedrockui$origin = null;
    }

    /** Bigorna, encantamento e villager ganham a barra de título do Bedrock (se couber). */
    @Unique
    private boolean bedrockui$hasHeader() {
        Object self = this;
        return TouchControls.isEnabled()
                && (self instanceof AnvilScreen || self instanceof EnchantmentScreen || self instanceof MerchantScreen)
                && topPos >= BedrockCraftingPanel.HEADER_H + 4;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void bedrockui$render(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!TouchControls.isEnabled()) {
            return;
        }
        BedrockCraftingPanel panel = BedrockCraftingPanel.get(this);
        if (panel != null) {
            panel.render(g, mouseX, mouseY);
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);

        // Moldura branca no slot de onde veio o item selecionado, como no Bedrock.
        Slot origin = bedrockui$origin;
        if (origin != null && !menu.getCarried().isEmpty() && menu.slots.contains(origin)) {
            int sx = leftPos + origin.x - 1;
            int sy = topPos + origin.y - 1;
            g.renderOutline(sx - 1, sy - 1, 20, 20, 0xFFFFFFFF);
            g.renderOutline(sx, sy, 18, 18, 0xFFFFFFFF);
        } else if (menu.getCarried().isEmpty()) {
            bedrockui$origin = null;
        }

        // Villager: botão verde "Trocar".
        if (bedrockui$isMerchant()) {
            BedrockStyle.actionButton(g, font, leftPos + 198, topPos + 58, TRADE_W, TRADE_H,
                    Component.translatable("bedrockui.button.trade"), menu.getSlot(2).hasItem());
        }

        // Botão X para fechar.
        int x0 = bedrockui$closeX();
        int y0 = bedrockui$closeY();
        BedrockStyle.button(g, x0, y0, CLOSE_SIZE, CLOSE_SIZE, false);
        String label = "x";
        g.drawString(font, label, x0 + (CLOSE_SIZE - font.width(label)) / 2 + 1, y0 + 1, 0xFF3A3A3A, false);
        g.pose().popPose();
    }

    @Unique
    private int bedrockui$closeX() {
        BedrockCraftingPanel panel = BedrockCraftingPanel.get(this);
        if (panel != null) {
            return panel.closeX(CLOSE_SIZE);
        }
        if (bedrockui$hasHeader()) {
            return leftPos + imageWidth - CLOSE_SIZE - 3;
        }
        return leftPos + imageWidth - CLOSE_SIZE - 3;
    }

    @Unique
    private int bedrockui$closeY() {
        BedrockCraftingPanel panel = BedrockCraftingPanel.get(this);
        if (panel != null) {
            return panel.closeY(CLOSE_SIZE);
        }
        if (bedrockui$hasHeader()) {
            return topPos - BedrockCraftingPanel.HEADER_H - 2 + (BedrockCraftingPanel.HEADER_H - CLOSE_SIZE) / 2;
        }
        return topPos + 3;
    }

    /** A área de toque do X é um pouco maior que o desenho, para o dedo. */
    @Unique
    private boolean bedrockui$overClose(double x, double y) {
        int x0 = bedrockui$closeX() - 3;
        int y0 = bedrockui$closeY() - 3;
        return x >= x0 && x < x0 + CLOSE_SIZE + 6 && y >= y0 && y < y0 + CLOSE_SIZE + 6;
    }
}

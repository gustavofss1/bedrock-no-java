package com.bedrocknojava.bedrockui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;

/** Desenho das peças de interface (painéis, abas, slots) no estilo do Bedrock. */
public final class BedrockStyle {
    public static final int BG = 0xFFC6C6C6;
    public static final int SLOT_EMPTY = 0xFF8B8B8B;
    public static final int SLOT_OK = 0xFF8B8B8B;
    public static final int SLOT_MISSING = 0xFFB35C5C;

    private BedrockStyle() {}

    /** Painel claro com borda preta e chanfro (claro em cima/esquerda, escuro embaixo/direita). */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BG);
        g.fill(x + 1, y + 1, x + w - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, 0xFFFFFFFF);
        g.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + w - 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, BG);
    }

    /** Aba lateral; a selecionada fica clara e a outra, mais escura. */
    public static void tab(GuiGraphics g, int x, int y, int w, int h, boolean selected) {
        int body = selected ? BG : 0xFF9A9A9A;
        g.fill(x + 1, y, x + w, y + h, 0xFF000000);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + w, y + h - 1, body);
        g.fill(x + 1, y + 1, x + w, y + 2, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 2, y + h - 1, 0xFFFFFFFF);
        if (!selected) {
            g.fill(x + 2, y + h - 2, x + w, y + h - 1, 0xFF555555);
        }
    }

    /** Slot 18x18 afundado, como os do inventário. */
    public static void slot(GuiGraphics g, int x, int y, int inner) {
        g.fill(x, y, x + 18, y + 18, 0xFF373737);
        g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 17, y + 17, inner);
    }

    /** Botão quadrado claro (usado no X de fechar). */
    public static void button(GuiGraphics g, int x, int y, int w, int h, boolean pressed) {
        g.fill(x, y, x + w, y + h, 0xFF1E1E1E);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, pressed ? 0xFFA0A0A0 : 0xFFD0D0D0);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF7A7A7A);
    }

    /** Título da barra: o da tela; no villager, com o nível (Novato, Aprendiz…). */
    public static Component headerTitle(AbstractContainerScreen<?> screen) {
        if (screen instanceof MerchantScreen m) {
            int level = m.getMenu().getTraderLevel();
            if (level > 0 && level <= 5 && m.getMenu().showProgressBar()) {
                return Component.translatable("merchant.title", screen.getTitle(),
                        Component.translatable("merchant.level." + level));
            }
        }
        return screen.getTitle();
    }

    /** Botão verde de ação (estilo Bedrock), com texto centralizado. */
    public static void actionButton(GuiGraphics g, net.minecraft.client.gui.Font font, int x, int y, int w, int h,
                                    Component text, boolean enabled) {
        g.fill(x, y, x + w, y + h, 0xFF1E1E1E);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, enabled ? 0xFF3C8527 : 0xFF6B6B6B);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, enabled ? 0xFF6CC349 : 0xFF8B8B8B);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, enabled ? 0xFF1D4D13 : 0xFF4A4A4A);
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, enabled ? 0xFFFFFFFF : 0xFFB0B0B0, true);
    }
}

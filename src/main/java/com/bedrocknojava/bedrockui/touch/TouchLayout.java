package com.bedrocknojava.bedrockui.touch;

import com.bedrocknojava.bedrockui.BedrockUIConfig;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;

/** Calcula onde cada botão fica, em coordenadas da GUI (já com a escala da interface aplicada). */
final class TouchLayout {
    record Rect(float x, float y, float w, float h) {
        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private static final float BASE_SIZE = 20f;
    private static final float MARGIN = 8f;
    private static final int HOTBAR_WIDTH = 182;
    private static final int HOTBAR_HEIGHT = 22;

    private final Map<TouchButton, Rect> rects = new EnumMap<>(TouchButton.class);
    private int screenW;
    private int screenH;

    void update(Minecraft mc, boolean showDiagonals) {
        boolean flying = mc.player != null && mc.player.getAbilities().flying;
        rects.clear();
        screenW = mc.getWindow().getGuiScaledWidth();
        screenH = mc.getWindow().getGuiScaledHeight();
        float s = BASE_SIZE * (float) BedrockUIConfig.get(BedrockUIConfig.BUTTON_SCALE);

        // Direcional (canto inferior esquerdo): grade 3x3, centro = agachar.
        float left = MARGIN;
        float top = screenH - MARGIN - 3 * s;
        rects.put(TouchButton.UP, new Rect(left + s, top, s, s));
        rects.put(TouchButton.LEFT, new Rect(left, top + s, s, s));
        rects.put(TouchButton.SNEAK, new Rect(left + s, top + s, s, s));
        rects.put(TouchButton.RIGHT, new Rect(left + 2 * s, top + s, s, s));
        rects.put(TouchButton.DOWN, new Rect(left + s, top + 2 * s, s, s));
        if (showDiagonals) {
            rects.put(TouchButton.UP_LEFT, new Rect(left, top, s, s));
            rects.put(TouchButton.UP_RIGHT, new Rect(left + 2 * s, top, s, s));
        }

        // Pular (canto inferior direito), um pouco maior.
        float jump = s * 1.4f;
        float jumpX = screenW - MARGIN - jump;
        float jumpY = screenH - MARGIN - jump - s * 0.6f;
        float topOfRight = jumpY;
        if (flying) {
            // Voando: no lugar do pular, um botão de subir e outro de descer (como no Bedrock).
            float upY = jumpY - jump * 0.5f - 1;
            rects.put(TouchButton.FLY_UP, new Rect(jumpX, upY, jump, jump));
            rects.put(TouchButton.FLY_DOWN, new Rect(jumpX, jumpY + jump * 0.5f + 1, jump, jump));
            topOfRight = upY;
        } else {
            rects.put(TouchButton.JUMP, new Rect(jumpX, jumpY, jump, jump));
        }

        // Menu de construção (só com Effortless Building/Structure): acima do pular.
        if (BuildMenuCompat.available()) {
            rects.put(TouchButton.BUILD, new Rect(jumpX + (jump - s) / 2, topOfRight - s - 6, s, s));
        }

        // "•••" logo à direita da hotbar, como no Bedrock.
        float hotbarRight = screenW / 2f + HOTBAR_WIDTH / 2f;
        rects.put(TouchButton.INVENTORY, new Rect(hotbarRight + 2, screenH - HOTBAR_HEIGHT, 20, HOTBAR_HEIGHT));
        // Largar item: do outro lado da hotbar.
        float hotbarLeft = screenW / 2f - HOTBAR_WIDTH / 2f;
        rects.put(TouchButton.DROP, new Rect(hotbarLeft - 22, screenH - HOTBAR_HEIGHT, 20, HOTBAR_HEIGHT));

        // Chat e pausa no topo, à direita.
        float small = s * 0.9f;
        rects.put(TouchButton.PAUSE, new Rect(screenW - MARGIN - small, MARGIN, small, small));
        rects.put(TouchButton.CHAT, new Rect(screenW - MARGIN - 2 * small - 4, MARGIN, small, small));
        rects.put(TouchButton.CAMERA, new Rect(screenW - MARGIN - 3 * small - 8, MARGIN, small, small));
    }

    Rect rect(TouchButton button) {
        return rects.get(button);
    }

    TouchButton hit(double x, double y) {
        for (Map.Entry<TouchButton, Rect> e : rects.entrySet()) {
            if (e.getValue().contains(x, y)) {
                return e.getKey();
            }
        }
        return null;
    }

    /** Slot da hotbar (0..8) sob o ponto, ou -1. */
    int hotbarSlotAt(double x, double y) {
        double hotbarLeft = screenW / 2.0 - HOTBAR_WIDTH / 2.0;
        if (y < screenH - HOTBAR_HEIGHT || y >= screenH || x < hotbarLeft || x >= hotbarLeft + HOTBAR_WIDTH) {
            return -1;
        }
        int slot = (int) ((x - hotbarLeft - 1) / 20);
        return Math.max(0, Math.min(8, slot));
    }
}

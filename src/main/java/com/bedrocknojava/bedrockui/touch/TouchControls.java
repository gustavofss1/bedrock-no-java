package com.bedrocknojava.bedrockui.touch;

import com.bedrocknojava.bedrockui.BedrockUIConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Controles de toque no estilo do Bedrock (celular).
 *
 * <ul>
 *   <li>Direcional no canto inferior esquerdo (deslize o dedo entre as setas; o centro agacha).</li>
 *   <li>Diagonais para frente aparecem enquanto anda para frente, como no Bedrock.</li>
 *   <li>Botão de pular no canto inferior direito (toque duplo no criativo = voar).</li>
 *   <li>Arrastar na tela = olhar em volta; toque rápido = usar/colocar; segurar parado = quebrar/atacar.</li>
 *   <li>Toque na hotbar troca o slot; o botão "•••" abre o inventário.</li>
 *   <li>Chat e pausa no canto superior direito.</li>
 *   <li>Botão ⚒ (com Effortless Building/Structure): abre o menu de construção, como segurar ALT.</li>
 * </ul>
 */
public final class TouchControls {
    /** Distância (em pixels da tela) que o dedo precisa andar para virar "arrastar para olhar". */
    private static final double DRAG_THRESHOLD_PX = 12.0;
    /** Toques mais longos que isso, sem arrastar, não contam como "usar". */
    private static final long TAP_MAX_MS = 250;

    private static final TouchLayout LAYOUT = new TouchLayout();

    // Estado do dedo
    private static boolean pointerDown;
    private static TouchButton activeButton;
    private static boolean worldTouch;
    private static boolean dragging;
    private static boolean attacking;
    private static long downTimeMs;
    private static double startX, startY, lastX, lastY;

    // Estado para desligar o modo toque em tempo real
    private static boolean wasEnabled;

    private TouchControls() {}

    // ------------------------------------------------------------------ estado

    /** O modo toque está ligado nas configurações. */
    public static boolean isEnabled() {
        return BedrockUIConfig.touchEnabled();
    }

    /** O modo toque está ligado e o jogador está no mundo, sem nenhuma tela aberta. */
    public static boolean isActive() {
        Minecraft mc = Minecraft.getInstance();
        return isEnabled() && mc.player != null && mc.level != null && mc.screen == null && mc.getOverlay() == null;
    }

    // ------------------------------------------------------------------ entrada

    public static void onPointerDown(double rawX, double rawY) {
        Minecraft mc = Minecraft.getInstance();
        releaseAll(mc);
        pointerDown = true;
        startX = lastX = rawX;
        startY = lastY = rawY;
        downTimeMs = System.currentTimeMillis();

        double gx = toGuiX(mc, rawX);
        double gy = toGuiY(mc, rawY);
        LAYOUT.update(mc, isMovingForward(mc));

        TouchButton button = LAYOUT.hit(gx, gy);
        if (button != null) {
            activeButton = button;
            press(mc, button);
            return;
        }

        int slot = LAYOUT.hotbarSlotAt(gx, gy);
        if (slot >= 0) {
            mc.player.getInventory().selected = slot;
            return;
        }

        worldTouch = true;
    }

    public static void onPointerMove(double rawX, double rawY) {
        Minecraft mc = Minecraft.getInstance();
        double dx = rawX - lastX;
        double dy = rawY - lastY;
        lastX = rawX;
        lastY = rawY;
        if (!pointerDown) {
            return;
        }

        if (activeButton != null && activeButton.isDpad()) {
            // Deslizar o dedo entre as setas troca a direção, como no Bedrock.
            LAYOUT.update(mc, isMovingForward(mc));
            TouchButton under = LAYOUT.hit(toGuiX(mc, rawX), toGuiY(mc, rawY));
            if (under != null && under != activeButton && under.isDpad()) {
                release(mc, activeButton);
                activeButton = under;
                press(mc, under);
            }
            return;
        }

        if (worldTouch) {
            if (!dragging && Math.hypot(rawX - startX, rawY - startY) > DRAG_THRESHOLD_PX) {
                dragging = true;
            }
            if (dragging || attacking) {
                turnCamera(mc, dx, dy);
            }
        }
    }

    public static void onPointerUp(double rawX, double rawY) {
        Minecraft mc = Minecraft.getInstance();
        if (worldTouch && !dragging && !attacking
                && System.currentTimeMillis() - downTimeMs <= TAP_MAX_MS) {
            click(mc.options.keyUse);
        }
        releaseAll(mc);
    }

    // ------------------------------------------------------------------ tick

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean enabled = isEnabled();

        // Desligou o modo toque nas configurações: devolve o cursor ao jogo.
        if (wasEnabled && !enabled && mc.screen == null && mc.player != null) {
            mc.mouseHandler.grabMouse();
        }
        // Ligou: solta o cursor para os toques chegarem nos botões.
        if (!wasEnabled && enabled && mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.releaseMouse();
        }
        wasEnabled = enabled;
        BuildMenuCompat.tick(mc);

        if (!isActive()) {
            if (pointerDown) {
                releaseAll(mc);
            }
            return;
        }

        // Segurar o dedo parado no mundo = quebrar/atacar.
        if (worldTouch && !dragging && !attacking
                && System.currentTimeMillis() - downTimeMs >= BedrockUIConfig.get(BedrockUIConfig.HOLD_TO_BREAK_MS)) {
            attacking = true;
            mc.options.keyAttack.setDown(true);
            click(mc.options.keyAttack);
        }
    }

    // ------------------------------------------------------------------ ações

    private static void press(Minecraft mc, TouchButton button) {
        switch (button) {
            case UP -> mc.options.keyUp.setDown(true);
            case DOWN -> mc.options.keyDown.setDown(true);
            case LEFT -> mc.options.keyLeft.setDown(true);
            case RIGHT -> mc.options.keyRight.setDown(true);
            case UP_LEFT -> {
                mc.options.keyUp.setDown(true);
                mc.options.keyLeft.setDown(true);
            }
            case UP_RIGHT -> {
                mc.options.keyUp.setDown(true);
                mc.options.keyRight.setDown(true);
            }
            case JUMP -> mc.options.keyJump.setDown(true);
            case SNEAK -> toggleSneak(mc);
            case INVENTORY -> click(mc.options.keyInventory);
            case CHAT -> click(mc.options.keyChat);
            case PAUSE -> mc.pauseGame(false);
            case BUILD -> BuildMenuCompat.toggle(mc);
        }
    }

    private static void release(Minecraft mc, TouchButton button) {
        switch (button) {
            case UP -> mc.options.keyUp.setDown(false);
            case DOWN -> mc.options.keyDown.setDown(false);
            case LEFT -> mc.options.keyLeft.setDown(false);
            case RIGHT -> mc.options.keyRight.setDown(false);
            case UP_LEFT -> {
                mc.options.keyUp.setDown(false);
                mc.options.keyLeft.setDown(false);
            }
            case UP_RIGHT -> {
                mc.options.keyUp.setDown(false);
                mc.options.keyRight.setDown(false);
            }
            case JUMP -> mc.options.keyJump.setDown(false);
            default -> {
                // Botões de toque único não têm nada para soltar.
            }
        }
    }

    private static void releaseAll(Minecraft mc) {
        if (activeButton != null) {
            release(mc, activeButton);
        }
        if (attacking) {
            mc.options.keyAttack.setDown(false);
        }
        activeButton = null;
        pointerDown = false;
        worldTouch = false;
        dragging = false;
        attacking = false;
    }

    /** No Bedrock o botão do meio do direcional liga/desliga o agachar. */
    private static void toggleSneak(Minecraft mc) {
        KeyMapping shift = mc.options.keyShift;
        if (mc.options.toggleCrouch().get()) {
            // ToggleKeyMapping inverte sozinho a cada setDown(true).
            shift.setDown(true);
        } else {
            shift.setDown(!shift.isDown());
        }
    }

    private static void click(KeyMapping key) {
        KeyMappingClicks.click(key);
    }

    /** Mesma curva de sensibilidade do mouse vanilla, aplicada ao arrasto do dedo. */
    private static void turnCamera(Minecraft mc, double dx, double dy) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        double s = mc.options.sensitivity().get() * 0.6 + 0.2;
        double factor = s * s * s * 8.0 * BedrockUIConfig.get(BedrockUIConfig.LOOK_SENSITIVITY);
        int invert = mc.options.invertYMouse().get() ? -1 : 1;
        player.turn(dx * factor, dy * factor * invert);
    }

    private static boolean isMovingForward(Minecraft mc) {
        return activeButton == TouchButton.UP
                || activeButton == TouchButton.UP_LEFT
                || activeButton == TouchButton.UP_RIGHT;
    }

    // ------------------------------------------------------------------ desenho

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!isActive() || mc.options.hideGui) {
            return;
        }
        LAYOUT.update(mc, isMovingForward(mc));

        float opacity = (float) BedrockUIConfig.get(BedrockUIConfig.BUTTON_OPACITY);
        Font font = mc.font;
        for (TouchButton button : TouchButton.values()) {
            TouchLayout.Rect r = LAYOUT.rect(button);
            if (r == null) {
                continue;
            }
            boolean pressed = button == activeButton
                    || (button == TouchButton.SNEAK && mc.options.keyShift.isDown())
                    || (button == TouchButton.BUILD && BuildMenuCompat.isHeld());
            drawButton(graphics, font, r, button.label, pressed, opacity);
        }
    }

    private static void drawButton(GuiGraphics g, Font font, TouchLayout.Rect r, String label,
                                   boolean pressed, float opacity) {
        int alpha = Mth.clamp((int) (opacity * 255), 0, 255);
        int bg = (alpha << 24) | (pressed ? 0x8A8A8A : 0x2B2B2B);
        int border = (alpha << 24) | (pressed ? 0xFFFFFF : 0x6E6E6E);
        int x0 = Math.round(r.x());
        int y0 = Math.round(r.y());
        int x1 = Math.round(r.x() + r.w());
        int y1 = Math.round(r.y() + r.h());

        g.fill(x0, y0, x1, y1, bg);
        g.renderOutline(x0, y0, x1 - x0, y1 - y0, border);

        int textColor = (Math.max(alpha, 0xB0) << 24) | 0xFFFFFF;
        float textScale = Math.max(1.0f, Math.min(r.w(), r.h()) / 20.0f);
        g.pose().pushPose();
        g.pose().translate(r.x() + r.w() / 2.0f, r.y() + r.h() / 2.0f, 0);
        g.pose().scale(textScale, textScale, 1);
        g.drawString(font, label, -font.width(label) / 2, -font.lineHeight / 2 + 1, textColor, true);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ util

    private static double toGuiX(Minecraft mc, double rawX) {
        return rawX * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
    }

    private static double toGuiY(Minecraft mc, double rawY) {
        return rawY * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
    }
}

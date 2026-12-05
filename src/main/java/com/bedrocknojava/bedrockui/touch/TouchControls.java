package com.bedrocknojava.bedrockui.touch;

import com.bedrocknojava.bedrockui.BedrockUI;
import com.bedrocknojava.bedrockui.BedrockUIConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * Controles de toque no estilo do Bedrock (celular), com vários dedos ao mesmo tempo.
 *
 * <ul>
 *   <li>Direcional no canto inferior esquerdo (deslize o dedo entre as setas; o centro agacha).</li>
 *   <li>Diagonais para frente aparecem enquanto anda para frente, como no Bedrock.</li>
 *   <li>Botão de pular no canto inferior direito (toque duplo no criativo = voar).</li>
 *   <li>Arrastar na tela = olhar em volta; toque rápido = usar/colocar; segurar parado = quebrar/atacar.</li>
 *   <li>Toque na hotbar troca o slot; o botão "•••" abre o inventário.</li>
 *   <li>Chat e pausa no canto superior direito.</li>
 *   <li>Voando no criativo: botões de subir e descer no lugar do pular.</li>
 *   <li>Largar item (à esquerda da hotbar): toque = um, segurar = o monte todo.</li>
 *   <li>Olho no topo: troca a câmera (primeira/terceira pessoa).</li>
 *   <li>Botão de martelo (com Effortless Building/Structure): abre o menu de construção, como segurar ALT.</li>
 * </ul>
 *
 * <p>Os toques chegam de dois jeitos: como mouse (um dedo só, qualquer launcher) ou, nos launchers
 * compatíveis com o TouchController, como vários dedos de verdade ({@link LauncherTouchProxy}).
 * Com multitoque dá para andar com um dedo e olhar/pular/quebrar com outro.
 */
public final class TouchControls {
    /** Distância (em pixels da tela) que o dedo precisa andar para virar "arrastar para olhar". */
    private static final double DRAG_THRESHOLD_PX = 12.0;
    /** Toques mais longos que isso, sem arrastar, não contam como "usar". */
    private static final long TAP_MAX_MS = 250;
    /** Id do "dedo" que vem como mouse. */
    private static final int MOUSE_POINTER = -1;

    private static final TouchLayout LAYOUT = new TouchLayout();

    /** Um dedo na tela. */
    private static final class Pointer {
        TouchButton button;
        boolean world;
        boolean dragging;
        boolean attacking;
        /** Segurando para usar o item (comer, beber, puxar o arco, escudo…). */
        boolean using;
        /** Botão de segurar que já fez sua ação (ex.: largar o monte todo). */
        boolean holdDone;
        long downTimeMs;
        double startX, startY, lastX, lastY;
    }

    private static final Map<Integer, Pointer> POINTERS = new LinkedHashMap<>();

    // Teclas que nós mesmos apertamos (para não brigar com o teclado de verdade).
    private static boolean upHeld, downHeld, leftHeld, rightHeld, jumpHeld, attackHeld, flyDownHeld, useHeld;
    /**
     * Ticks em que o pulo continua apertado mesmo depois de soltar o dedo: um toque rápido
     * (menor que um tick) precisa ser "visto" pelo jogo, senão o toque duplo para voar não funciona.
     */
    private static int jumpMinTicks;
    /** Segurar o botão de largar por esse tempo larga o monte todo. */
    private static final long DROP_STACK_MS = 500;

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

    // ------------------------------------------------------------------ entrada pelo mouse (um dedo)

    public static void onPointerDown(double rawX, double rawY) {
        if (LauncherTouchProxy.isConnected()) {
            return; // o launcher já manda os dedos de verdade
        }
        down(MOUSE_POINTER, rawX, rawY);
    }

    public static void onPointerMove(double rawX, double rawY) {
        if (!LauncherTouchProxy.isConnected()) {
            move(MOUSE_POINTER, rawX, rawY);
        }
    }

    public static void onPointerUp(double rawX, double rawY) {
        if (!LauncherTouchProxy.isConnected()) {
            up(MOUSE_POINTER);
        }
    }

    // ------------------------------------------------------------------ entrada pelo launcher (multitoque)

    /** A cada quadro, aplica os toques que chegaram do launcher. */
    public static void onRenderFrame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        boolean active = isActive();
        LauncherTouchProxy.Event e;
        while ((e = LauncherTouchProxy.poll()) != null) {
            if (!active) {
                // Com uma tela aberta, quem cuida do toque é a própria tela (via mouse).
                if (!POINTERS.isEmpty()) {
                    releaseAll(mc);
                }
                continue;
            }
            switch (e.type()) {
                case LauncherTouchProxy.Event.MOVE -> {
                    double x = e.x() * mc.getWindow().getScreenWidth();
                    double y = e.y() * mc.getWindow().getScreenHeight();
                    if (POINTERS.containsKey(e.index())) {
                        move(e.index(), x, y);
                    } else {
                        down(e.index(), x, y);
                    }
                }
                case LauncherTouchProxy.Event.UP -> up(e.index());
                default -> releaseAll(mc);
            }
        }
    }

    // ------------------------------------------------------------------ lógica dos dedos

    private static void down(int id, double rawX, double rawY) {
        Minecraft mc = Minecraft.getInstance();
        if (POINTERS.containsKey(id)) {
            up(id);
        }
        Pointer p = new Pointer();
        p.startX = p.lastX = rawX;
        p.startY = p.lastY = rawY;
        p.downTimeMs = System.currentTimeMillis();
        POINTERS.put(id, p);

        double gx = toGuiX(mc, rawX);
        double gy = toGuiY(mc, rawY);
        LAYOUT.update(mc, isMovingForward());

        TouchButton button = LAYOUT.hit(gx, gy);
        if (button != null) {
            p.button = button;
            if (button == TouchButton.JUMP || button == TouchButton.FLY_UP) {
                jumpMinTicks = 2;
            }
            pressOnce(mc, button);
            applyHeldKeys(mc);
            return;
        }

        int slot = LAYOUT.hotbarSlotAt(gx, gy);
        if (slot >= 0) {
            mc.player.getInventory().selected = slot;
            return;
        }

        p.world = true;
    }

    private static void move(int id, double rawX, double rawY) {
        Minecraft mc = Minecraft.getInstance();
        Pointer p = POINTERS.get(id);
        if (p == null) {
            return;
        }
        double dx = rawX - p.lastX;
        double dy = rawY - p.lastY;
        p.lastX = rawX;
        p.lastY = rawY;

        if (p.button != null && p.button.isDpad()) {
            // Deslizar o dedo entre as setas troca a direção, como no Bedrock.
            LAYOUT.update(mc, isMovingForward());
            TouchButton under = LAYOUT.hit(toGuiX(mc, rawX), toGuiY(mc, rawY));
            if (under != null && under != p.button && under.isDpad()) {
                p.button = under;
                applyHeldKeys(mc);
            }
            return;
        }

        if (p.world) {
            if (!p.dragging && Math.hypot(rawX - p.startX, rawY - p.startY) > DRAG_THRESHOLD_PX) {
                p.dragging = true;
            }
            if (p.dragging || p.attacking || p.using) {
                turnCamera(mc, dx, dy);
            }
        }
    }

    private static void up(int id) {
        Minecraft mc = Minecraft.getInstance();
        Pointer p = POINTERS.remove(id);
        if (p == null) {
            return;
        }
        if (p.world && !p.dragging && !p.attacking && !p.using
                && System.currentTimeMillis() - p.downTimeMs <= TAP_MAX_MS) {
            click(mc.options.keyUse);
        }
        if (p.button == TouchButton.DROP && !p.holdDone) {
            click(mc.options.keyDrop); // toque rápido: larga um
        }
        applyHeldKeys(mc);
    }

    private static void releaseAll(Minecraft mc) {
        POINTERS.clear();
        applyHeldKeys(mc);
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
        if (jumpMinTicks > 0 && --jumpMinTicks == 0) {
            applyHeldKeys(mc);
        }

        if (!isActive()) {
            if (!POINTERS.isEmpty() || upHeld || downHeld || leftHeld || rightHeld || jumpHeld || attackHeld || flyDownHeld || useHeld) {
                releaseAll(mc);
            }
            return;
        }

        // Segurar o dedo parado no mundo = quebrar/atacar.
        long now = System.currentTimeMillis();
        int holdMs = BedrockUIConfig.get(BedrockUIConfig.HOLD_TO_BREAK_MS);
        for (Pointer p : POINTERS.values()) {
            if (p.button == TouchButton.DROP && !p.holdDone && now - p.downTimeMs >= DROP_STACK_MS) {
                p.holdDone = true;
                if (!mc.player.isSpectator() && mc.player.drop(true)) {
                    mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                }
            }
            if (p.world && !p.dragging && !p.attacking && !p.using && now - p.downTimeMs >= holdMs) {
                if (holdsUsableItem(mc.player)) {
                    // Comida, poção, arco, escudo…: segurar usa o item (como no Bedrock).
                    p.using = true;
                } else {
                    p.attacking = true;
                    click(mc.options.keyAttack);
                }
                applyHeldKeys(mc);
            }
        }
    }

    // ------------------------------------------------------------------ ações

    /** Botões de um toque só (no momento em que o dedo encosta). */
    private static void pressOnce(Minecraft mc, TouchButton button) {
        switch (button) {
            case SNEAK -> toggleSneak(mc);
            case INVENTORY -> click(mc.options.keyInventory);
            case CHAT -> click(mc.options.keyChat);
            case PAUSE -> mc.pauseGame(false);
            case BUILD -> BuildMenuCompat.toggle(mc);
            case CAMERA -> click(mc.options.keyTogglePerspective);
            default -> {
                // Os de segurar são tratados em applyHeldKeys.
            }
        }
    }

    /** Recalcula as teclas seguradas a partir de todos os dedos na tela. */
    private static void applyHeldKeys(Minecraft mc) {
        boolean up = false, down = false, left = false, right = false, jump = false, attack = false, flyDown = false;
        boolean use = false;
        for (Pointer p : POINTERS.values()) {
            if (p.attacking) {
                attack = true;
            }
            if (p.using) {
                use = true;
            }
            if (p.button == null) {
                continue;
            }
            switch (p.button) {
                case UP -> up = true;
                case DOWN -> down = true;
                case LEFT -> left = true;
                case RIGHT -> right = true;
                case UP_LEFT -> {
                    up = true;
                    left = true;
                }
                case UP_RIGHT -> {
                    up = true;
                    right = true;
                }
                case JUMP, FLY_UP -> jump = true;
                case FLY_DOWN -> flyDown = true;
                default -> {
                }
            }
        }
        jump |= jumpMinTicks > 0;
        upHeld = set(mc.options.keyUp, upHeld, up);
        downHeld = set(mc.options.keyDown, downHeld, down);
        leftHeld = set(mc.options.keyLeft, leftHeld, left);
        rightHeld = set(mc.options.keyRight, rightHeld, right);
        jumpHeld = set(mc.options.keyJump, jumpHeld, jump);
        attackHeld = set(mc.options.keyAttack, attackHeld, attack);
        flyDownHeld = set(mc.options.keyShift, flyDownHeld, flyDown);
        useHeld = set(mc.options.keyUse, useHeld, use);
    }

    /**
     * O item na mão é "de segurar para usar": comida (se der para comer agora), poção, arco,
     * besta, escudo, tridente, luneta, chifre, pincel… Na mão secundária só conta com a principal vazia.
     */
    private static boolean holdsUsableItem(LocalPlayer player) {
        net.minecraft.world.item.ItemStack main = player.getMainHandItem();
        if (!main.isEmpty()) {
            return isUsable(player, main);
        }
        return isUsable(player, player.getOffhandItem());
    }

    private static boolean isUsable(LocalPlayer player, net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty() || stack.getUseAnimation() == net.minecraft.world.item.UseAnim.NONE) {
            return false;
        }
        net.minecraft.world.food.FoodProperties food = stack.get(net.minecraft.core.component.DataComponents.FOOD);
        // Com a fome cheia não dá para comer: aí segurar volta a quebrar/atacar.
        return food == null || player.canEat(food.canAlwaysEat());
    }

    private static boolean set(KeyMapping key, boolean was, boolean now) {
        if (was != now) {
            key.setDown(now);
        }
        return now;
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

    private static boolean isMovingForward() {
        for (Pointer p : POINTERS.values()) {
            if (p.button == TouchButton.UP || p.button == TouchButton.UP_LEFT || p.button == TouchButton.UP_RIGHT) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPressed(TouchButton button) {
        for (Pointer p : POINTERS.values()) {
            if (p.button == button) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ desenho

    private static final ResourceLocation ICONS = BedrockUI.id("textures/gui/touch_icons.png");
    private static final int ICON_CELL = 32;

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!isActive() || mc.options.hideGui) {
            return;
        }
        LAYOUT.update(mc, isMovingForward());

        float opacity = (float) BedrockUIConfig.get(BedrockUIConfig.BUTTON_OPACITY);
        for (TouchButton button : TouchButton.values()) {
            TouchLayout.Rect r = LAYOUT.rect(button);
            if (r == null) {
                continue;
            }
            boolean pressed = isPressed(button)
                    || (button == TouchButton.SNEAK && mc.options.keyShift.isDown() && !flyDownHeld)
                    || (button == TouchButton.BUILD && BuildMenuCompat.isHeld());
            drawButton(graphics, r, button, pressed, opacity);
        }
    }

    private static void drawButton(GuiGraphics g, TouchLayout.Rect r, TouchButton button,
                                   boolean pressed, float opacity) {
        int alpha = Mth.clamp((int) (opacity * 255), 0, 255);
        int x0 = Math.round(r.x());
        int y0 = Math.round(r.y());
        int x1 = Math.round(r.x() + r.w());
        int y1 = Math.round(r.y() + r.h());

        // Fundo cinza translúcido com cantos "arredondados" (sem o pixel do canto).
        int bg = (Math.min(255, (int) (alpha * 0.8f)) << 24) | (pressed ? 0x9A9A9A : 0x3A3A3A);
        int edge = (alpha << 24) | (pressed ? 0xFFFFFF : 0x8C8C8C);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, bg);
        g.fill(x0 + 1, y0, x1 - 1, y0 + 1, edge);
        g.fill(x0 + 1, y1 - 1, x1 - 1, y1, edge);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, edge);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, edge);

        // Ícone.
        int size = Math.round(Math.min(r.w(), r.h()) * 0.8f);
        int ix = Math.round(r.x() + (r.w() - size) / 2f);
        int iy = Math.round(r.y() + (r.h() - size) / 2f);
        int idx = button.ordinal();
        RenderSystem.enableBlend();
        g.setColor(1f, 1f, 1f, Math.max(opacity, 0.7f));
        g.blit(ICONS, ix, iy, size, size, (idx % 8) * ICON_CELL, (idx / 8) * ICON_CELL,
                ICON_CELL, ICON_CELL, ICON_CELL * 8, ICON_CELL * 2);
        g.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    // ------------------------------------------------------------------ util

    private static double toGuiX(Minecraft mc, double rawX) {
        return rawX * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
    }

    private static double toGuiY(Minecraft mc, double rawY) {
        return rawY * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
    }
}

package com.bedrocknojava.bedrockui.touch;

import com.bedrocknojava.bedrockui.BedrockUIConfig;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Compatibilidade com mods de construção que abrem um menu radial enquanto uma tecla fica
 * segurada (Effortless Building, Effortless Structure e forks: "segure ALT").
 *
 * <p>No celular não existe tecla Alt, então o botão ⚒ funciona como um interruptor: um toque
 * "segura" a tecla (o menu abre), você toca na opção desejada e, ao soltar o dedo, a tecla é
 * solta e o menu fecha. Tocar no ⚒ de novo também solta a tecla.
 *
 * <p>A tecla segurada é simulada de duas formas, para funcionar qualquer que seja o jeito que o
 * outro mod lê o teclado: um evento de tecla de verdade (KeyMapping + evento do NeoForge) e
 * {@code InputConstants.isKeyDown} respondendo "sim" (ver {@code InputConstantsMixin}).
 */
public final class BuildMenuCompat {
    private static boolean searched;
    private static KeyMapping mapping;

    private static InputConstants.Key heldKey;
    private static KeyMapping heldMapping;
    private static boolean sawScreen;

    private BuildMenuCompat() {}

    /** O botão ⚒ deve aparecer? */
    public static boolean available() {
        return switch (BedrockUIConfig.buildButton()) {
            case NEVER -> false;
            case ALWAYS -> true;
            case AUTO -> findMapping() != null;
        };
    }

    public static boolean isHeld() {
        return heldKey != null;
    }

    /** {@code InputConstants.isKeyDown} deve responder "sim" para essa tecla? */
    public static boolean isVirtuallyDown(int keyCode) {
        return heldKey != null && heldKey.getType() == InputConstants.Type.KEYSYM && heldKey.getValue() == keyCode;
    }

    public static void toggle(Minecraft mc) {
        if (isHeld()) {
            release(mc);
        } else {
            press(mc);
        }
    }

    private static void press(Minecraft mc) {
        KeyMapping found = findMapping();
        InputConstants.Key key = found != null && !found.isUnbound() ? found.getKey() : null;
        if (key == null) {
            key = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LEFT_ALT);
        }
        heldKey = key;
        heldMapping = found;
        sawScreen = false;

        if (key.getType() == InputConstants.Type.KEYSYM) {
            mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key.getValue(), 0, GLFW.GLFW_PRESS, modsFor(key));
        } else if (found != null) {
            // Ligado a um botão do mouse: aciona só o KeyMapping.
            found.setDown(true);
            KeyMappingClicks.click(found);
        }
    }

    public static void release(Minecraft mc) {
        InputConstants.Key key = heldKey;
        KeyMapping found = heldMapping;
        heldKey = null;
        heldMapping = null;
        sawScreen = false;
        if (key == null) {
            return;
        }
        if (key.getType() == InputConstants.Type.KEYSYM) {
            mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key.getValue(), 0, GLFW.GLFW_RELEASE, 0);
        } else if (found != null) {
            found.setDown(false);
        }
    }

    /** Chamado a cada tick: solta a tecla quando o menu do outro mod fecha sozinho. */
    static void tick(Minecraft mc) {
        if (!isHeld()) {
            return;
        }
        if (mc.player == null || !TouchControls.isEnabled()) {
            release(mc);
        } else if (mc.screen != null) {
            sawScreen = true;
        } else if (sawScreen) {
            release(mc);
        }
    }

    /** Um toque (clique) terminou dentro de uma tela: depois que a tela tratar o clique, solta a tecla. */
    public static void onScreenPointerUp(Minecraft mc) {
        if (isHeld() && mc.screen != null) {
            mc.tell(() -> release(mc));
        }
    }

    private static int modsFor(InputConstants.Key key) {
        return switch (key.getValue()) {
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> GLFW.GLFW_MOD_ALT;
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> GLFW.GLFW_MOD_CONTROL;
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> GLFW.GLFW_MOD_SHIFT;
            default -> 0;
        };
    }

    /** Procura a tecla do menu de construção entre os controles registrados pelos mods. */
    private static KeyMapping findMapping() {
        Minecraft mc = Minecraft.getInstance();
        if (searched || mc.options == null) {
            return mapping;
        }
        searched = true;
        KeyMapping best = null;
        int bestScore = 0;
        for (KeyMapping km : mc.options.keyMappings) {
            String name = km.getName().toLowerCase(Locale.ROOT);
            String all = name + " " + km.getCategory().toLowerCase(Locale.ROOT);
            if (!all.contains("effortless")) {
                continue;
            }
            int score = 1;
            if (name.contains("radial") || name.contains("menu")) {
                score += 4;
            }
            if (name.contains("mode")) {
                score += 2;
            }
            if (km.getDefaultKey().getValue() == GLFW.GLFW_KEY_LEFT_ALT) {
                score += 3;
            }
            if (score > bestScore) {
                best = km;
                bestScore = score;
            }
        }
        mapping = best;
        return mapping;
    }
}

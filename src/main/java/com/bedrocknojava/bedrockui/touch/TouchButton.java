package com.bedrocknojava.bedrockui.touch;

/** Botões da interface de toque. A ordem é a mesma dos ícones em textures/gui/touch_icons.png. */
public enum TouchButton {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    UP_LEFT,
    UP_RIGHT,
    SNEAK,
    JUMP,
    INVENTORY,
    CHAT,
    PAUSE,
    /** Menu de construção (Effortless Building/Structure), o mesmo que segurar ALT. */
    BUILD,
    /** Largar o item da mão (toque = um, segurar = o monte todo). */
    DROP,
    /** Subir voando (criativo). */
    FLY_UP,
    /** Descer voando (criativo). */
    FLY_DOWN,
    /** Trocar a câmera: primeira pessoa, terceira por trás, terceira pela frente. */
    CAMERA;

    boolean isDpad() {
        return switch (this) {
            case UP, DOWN, LEFT, RIGHT, UP_LEFT, UP_RIGHT -> true;
            default -> false;
        };
    }
}

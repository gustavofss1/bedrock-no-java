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
    BUILD;

    boolean isDpad() {
        return switch (this) {
            case UP, DOWN, LEFT, RIGHT, UP_LEFT, UP_RIGHT -> true;
            default -> false;
        };
    }
}

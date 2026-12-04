package com.bedrocknojava.bedrockui.touch;

/** Botões da interface de toque. */
public enum TouchButton {
    UP("▲"),
    DOWN("▼"),
    LEFT("◀"),
    RIGHT("▶"),
    UP_LEFT("◤"),
    UP_RIGHT("◥"),
    SNEAK("●"),
    JUMP("⬆"),
    INVENTORY("•••"),
    CHAT("≡"),
    PAUSE("II");

    final String label;

    TouchButton(String label) {
        this.label = label;
    }

    boolean isDpad() {
        return switch (this) {
            case UP, DOWN, LEFT, RIGHT, UP_LEFT, UP_RIGHT -> true;
            default -> false;
        };
    }
}

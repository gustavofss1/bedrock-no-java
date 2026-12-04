package com.bedrocknojava.bedrockui;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Configurações do cliente (config/bedrockui-client.toml e menu Mods > Bedrock UI > Config). */
public final class BedrockUIConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.DoubleValue BUTTON_SCALE;
    public static final ModConfigSpec.DoubleValue BUTTON_OPACITY;
    public static final ModConfigSpec.DoubleValue LOOK_SENSITIVITY;
    public static final ModConfigSpec.IntValue HOLD_TO_BREAK_MS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.translation("bedrockui.configuration.touch").push("touch");
        ENABLED = b.comment("Mostra os botões de toque e usa o toque para olhar/quebrar/colocar.")
                .translation("bedrockui.configuration.enabled")
                .define("enabled", true);
        BUTTON_SCALE = b.comment("Tamanho dos botões na tela.")
                .translation("bedrockui.configuration.buttonScale")
                .defineInRange("buttonScale", 1.0, 0.5, 2.5);
        BUTTON_OPACITY = b.comment("Opacidade dos botões (0 = invisível, 1 = opaco).")
                .translation("bedrockui.configuration.buttonOpacity")
                .defineInRange("buttonOpacity", 0.6, 0.1, 1.0);
        LOOK_SENSITIVITY = b.comment("Multiplicador da sensibilidade ao arrastar para olhar.")
                .translation("bedrockui.configuration.lookSensitivity")
                .defineInRange("lookSensitivity", 1.0, 0.1, 5.0);
        HOLD_TO_BREAK_MS = b.comment("Quanto tempo segurar o dedo parado para começar a quebrar.")
                .translation("bedrockui.configuration.holdToBreakMs")
                .defineInRange("holdToBreakMs", 300, 100, 1500);
        b.pop();
        SPEC = b.build();
    }

    private BedrockUIConfig() {}

    public static boolean touchEnabled() {
        return SPEC.isLoaded() ? ENABLED.get() : true;
    }

    public static double get(ModConfigSpec.DoubleValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static int get(ModConfigSpec.IntValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }
}

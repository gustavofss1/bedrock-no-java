package com.bedrocknojava.bedrockui.touch;

import com.bedrocknojava.bedrockui.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;

/** Simula um "aperto" de tecla (o mesmo que o jogo conta ao apertar uma tecla de verdade). */
final class KeyMappingClicks {
    private KeyMappingClicks() {}

    static void click(KeyMapping key) {
        KeyMappingAccessor accessor = (KeyMappingAccessor) key;
        accessor.bedrockui$setClickCount(accessor.bedrockui$getClickCount() + 1);
    }
}

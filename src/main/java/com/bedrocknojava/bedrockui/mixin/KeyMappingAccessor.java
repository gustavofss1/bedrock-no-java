package com.bedrocknojava.bedrockui.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Permite "apertar" uma tecla uma vez (ex.: usar item, abrir inventário) a partir do toque. */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    @Accessor("clickCount")
    int bedrockui$getClickCount();

    @Accessor("clickCount")
    void bedrockui$setClickCount(int count);
}

package com.bedrocknojava.bedrockui;

import com.bedrocknojava.bedrockui.screen.BedrockCraftingPanel;
import com.bedrocknojava.bedrockui.touch.LauncherTouchProxy;
import com.bedrocknojava.bedrockui.touch.TouchControls;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Ponto de entrada do mod. Só carrega no cliente. */
@Mod(value = BedrockUI.MOD_ID, dist = Dist.CLIENT)
public final class BedrockUI {
    public static final String MOD_ID = "bedrockui";

    public BedrockUI(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, BedrockUIConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modBus.addListener(BedrockUI::registerGuiLayers);
        NeoForge.EVENT_BUS.addListener(TouchControls::onClientTick);
        NeoForge.EVENT_BUS.addListener(TouchControls::onRenderFrame);
        LauncherTouchProxy.start();
        NeoForge.EVENT_BUS.addListener(BedrockCraftingPanel::onScreenInit);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(id("touch_controls"), TouchControls::render);
    }
}

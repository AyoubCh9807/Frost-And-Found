package com.example.examplemod;

import net.minecraft.client.Minecraft;

public final class SnowGlobeClient {
    private SnowGlobeClient() {}

    public static void openScreen(SnowGlobeBlockEntity globe) {
        Minecraft.getInstance().gui.setScreen(
                new SnowGlobeScreen(globe.getBlockPos(), globe.getSettings())
        );
    }
}
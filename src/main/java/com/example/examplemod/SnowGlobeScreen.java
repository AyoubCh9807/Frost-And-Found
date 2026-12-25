package com.example.examplemod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class SnowGlobeScreen extends Screen {
    private final BlockPos pos;

    public SnowGlobeScreen(BlockPos pos) {
        super(Component.literal("Snow Globe"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().gui.setScreen(new SnowGlobeScreen(pos));
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Record"), b -> send(true))
                .bounds(width / 2 - 50, height / 2 - 24, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("View"), b -> send(false))
                .bounds(width / 2 - 50, height / 2 + 4, 100, 20).build());
    }

    private void send(boolean record) {
        ClientPacketDistributor.sendToServer(new SnowGlobeAction(pos, record));
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
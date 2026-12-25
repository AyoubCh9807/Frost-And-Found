package com.example.examplemod;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public class SnowGlobeClientSync {
    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(SnowGlobeFramesSync.TYPE, (sync, context) -> {
            if (context.player().level().getBlockEntity(sync.pos())
                    instanceof SnowGlobeBlockEntity globe) {
                globe.setFramesFromClient(sync.frames());
            }
        });

        event.register(SnowGlobeSettingsSync.TYPE, (sync, context) -> {
            if (context.player().level().getBlockEntity(sync.pos())
                    instanceof SnowGlobeBlockEntity globe) {
                globe.setSettingsFromClient(sync.settings());
            }
        });
    }
}
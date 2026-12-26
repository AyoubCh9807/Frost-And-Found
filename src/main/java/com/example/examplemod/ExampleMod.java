package com.example.examplemod;

import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(ExampleMod.MODID)
public class ExampleMod {
    public static final String MODID = "examplemod";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final DeferredBlock<SnowGlobeBlock> SNOW_GLOBE = BLOCKS.registerBlock("snow_globe",
            SnowGlobeBlock::new, properties -> properties.strength(3.0f, 6.0f).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> SNOW_GLOBE_ITEM = ITEMS.registerSimpleBlockItem("snow_globe",
            SNOW_GLOBE);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister
            .create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final Supplier<BlockEntityType<SnowGlobeBlockEntity>> SNOW_GLOBE_ENTITY = BLOCK_ENTITIES.register(
            "snow_globe",
            () -> new BlockEntityType<>(SnowGlobeBlockEntity::new, SNOW_GLOBE.get()));

    public ExampleMod(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);

        modEventBus.addListener(this::addCreative);
        modEventBus.addListener(Recorder::registerPayloads);
        NeoForge.EVENT_BUS.addListener(Recorder::tick);
        NeoForge.EVENT_BUS.addListener(Recorder::protectGhost);
        NeoForge.EVENT_BUS.addListener(Recorder::onPlace);
        NeoForge.EVENT_BUS.addListener(Recorder::onBreak);
        NeoForge.EVENT_BUS.addListener(Recorder::protectGhostItems);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(SNOW_GLOBE_ITEM);
        }
    }
}
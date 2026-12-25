package com.example.examplemod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public record BlockAction(int tick, BlockPos offset, BlockState state, boolean placed) {
    public static final Codec<BlockAction> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("tick").forGetter(BlockAction::tick),
            BlockPos.CODEC.fieldOf("offset").forGetter(BlockAction::offset),
            BlockState.CODEC.fieldOf("state").forGetter(BlockAction::state),
            Codec.BOOL.fieldOf("placed").forGetter(BlockAction::placed)).apply(i, BlockAction::new));
}
package com.example.examplemod;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public record SnowGlobeGhostSync(BlockPos globe, List<BlockPos> blocks,
        List<BlockState> states, int color) implements CustomPacketPayload {
    public static final Type<SnowGlobeGhostSync> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ExampleMod.MODID, "ghosts"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SnowGlobeGhostSync> CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SnowGlobeGhostSync::globe,
                    BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), SnowGlobeGhostSync::blocks,
                    ByteBufCodecs.<BlockState>idMapper(Block::stateById, Block::getId)
                            .apply(ByteBufCodecs.list()),
                    SnowGlobeGhostSync::states,
                    ByteBufCodecs.INT, SnowGlobeGhostSync::color,
                    SnowGlobeGhostSync::new);

    @Override
    public Type<SnowGlobeGhostSync> type() {
        return TYPE;
    }
}
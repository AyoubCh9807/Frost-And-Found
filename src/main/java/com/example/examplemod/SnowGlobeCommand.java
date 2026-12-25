package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SnowGlobeCommand(BlockPos pos, boolean clear) implements CustomPacketPayload {
    public static final Type<SnowGlobeCommand> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ExampleMod.MODID, "command"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SnowGlobeCommand> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SnowGlobeCommand::pos,
            ByteBufCodecs.BOOL, SnowGlobeCommand::clear,
            SnowGlobeCommand::new);

    @Override
    public Type<SnowGlobeCommand> type() {
        return TYPE;
    }
}
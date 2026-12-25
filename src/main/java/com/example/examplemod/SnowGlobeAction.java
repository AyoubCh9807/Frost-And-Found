package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SnowGlobeAction(BlockPos pos, boolean record) implements CustomPacketPayload {
    public static final Type<SnowGlobeAction> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ExampleMod.MODID, "action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SnowGlobeAction> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, SnowGlobeAction::pos, ByteBufCodecs.BOOL, SnowGlobeAction::record, SnowGlobeAction::new);

        @Override
        public Type<SnowGlobeAction> type() {
            return TYPE;
        }  

    }

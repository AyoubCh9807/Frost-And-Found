package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SnowGlobeStatus(BlockPos pos, Kind kind) implements CustomPacketPayload {
    public enum Kind {
        RED_3,
        YELLOW_2,
        GREEN_1,
        STARTED,
        SAVED
    }

    public static final Type<SnowGlobeStatus> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ExampleMod.MODID, "status"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Kind> KIND_CODEC = new StreamCodec<>() {
        @Override
        public Kind decode(RegistryFriendlyByteBuf buf) {
            int ordinal = buf.readVarInt();
            Kind[] values = Kind.values();
            return values[Math.floorMod(ordinal, values.length)];
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, Kind value) {
            buf.writeVarInt(value.ordinal());
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, SnowGlobeStatus> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SnowGlobeStatus::pos,
            KIND_CODEC, SnowGlobeStatus::kind,
            SnowGlobeStatus::new
    );

    @Override
    public Type<SnowGlobeStatus> type() {
        return TYPE;
    }
}
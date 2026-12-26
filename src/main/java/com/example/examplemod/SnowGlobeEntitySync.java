package com.example.examplemod;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SnowGlobeEntitySync(BlockPos globe, List<EntityShot> entities,
        int color) implements CustomPacketPayload {
    public static final Type<SnowGlobeEntitySync> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ExampleMod.MODID, "ghost_entities"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SnowGlobeEntitySync> CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SnowGlobeEntitySync::globe,
                    ByteBufCodecs.fromCodecWithRegistries(EntityShot.CODEC.listOf()),
                    SnowGlobeEntitySync::entities,
                    ByteBufCodecs.INT, SnowGlobeEntitySync::color,
                    SnowGlobeEntitySync::new);

    @Override
    public Type<SnowGlobeEntitySync> type() {
        return TYPE;
    }
}
package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SnowGlobeSettingsSync(BlockPos pos, SnowGlobeSettings settings) implements CustomPacketPayload {
    public static final Type<SnowGlobeSettingsSync> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ExampleMod.MODID, "settings_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SnowGlobeSettingsSync> CODEC = new StreamCodec<>() {
        @Override
        public SnowGlobeSettingsSync decode(RegistryFriendlyByteBuf buf) {
            BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
            SnowGlobeSettings settings = new SnowGlobeSettings(
                    buf.readUtf(64),
                    buf.readLong(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readUtf(32),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readInt(),
                    buf.readFloat(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean()
            ).clamped();
            return new SnowGlobeSettingsSync(pos, settings);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, SnowGlobeSettingsSync value) {
            SnowGlobeSettings s = value.settings().clamped();
            BlockPos.STREAM_CODEC.encode(buf, value.pos());
            buf.writeUtf(s.recordingName(), 64);
            buf.writeLong(s.recordedAtEpochMs());
            buf.writeDouble(s.widthBlocks());
            buf.writeDouble(s.heightBlocks());
            buf.writeUtf(s.playbackMode(), 32);
            buf.writeFloat(s.speed());
            buf.writeVarInt(s.startOffsetTicks());
            buf.writeBoolean(s.mirror());
            buf.writeInt(s.tintRgb());
            buf.writeFloat(s.opacity());
            buf.writeBoolean(s.showPlayer());
            buf.writeBoolean(s.showBlocks());
            buf.writeBoolean(s.showLookVector());
            buf.writeBoolean(s.locked());
        }
    };

    @Override
    public Type<SnowGlobeSettingsSync> type() {
        return TYPE;
    }
}
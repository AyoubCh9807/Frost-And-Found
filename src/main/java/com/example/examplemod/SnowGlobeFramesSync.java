package com.example.examplemod;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public record SnowGlobeFramesSync(BlockPos pos, List<Frame> frames) implements CustomPacketPayload {
    public static final Type<SnowGlobeFramesSync> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ExampleMod.MODID, "frames_sync"));

    private static final StreamCodec<FriendlyByteBuf, Vec3> VEC3_CODEC = new StreamCodec<>() {
        @Override
        public Vec3 decode(FriendlyByteBuf buf) {
            return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        }

        @Override
        public void encode(FriendlyByteBuf buf, Vec3 vec) {
            buf.writeDouble(vec.x);
            buf.writeDouble(vec.y);
            buf.writeDouble(vec.z);
        }
    };

    private static final StreamCodec<FriendlyByteBuf, Frame> FRAME_CODEC = StreamCodec.composite(
            VEC3_CODEC, Frame::pos,
            ByteBufCodecs.FLOAT, Frame::yaw,
            ByteBufCodecs.FLOAT, Frame::pitch,
            ByteBufCodecs.BOOL, Frame::crouching,
            Frame::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, SnowGlobeFramesSync> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SnowGlobeFramesSync::pos,
            FRAME_CODEC.apply(ByteBufCodecs.list()), SnowGlobeFramesSync::frames,
            SnowGlobeFramesSync::new);

    @Override
    public Type<SnowGlobeFramesSync> type() {
        return TYPE;
    }

    public static void sendToTracking(SnowGlobeBlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level))
            return;
        PacketDistributor.sendToPlayersTrackingChunk(
                level,
                ChunkPos.containing(be.getBlockPos()),
                new SnowGlobeFramesSync(be.getBlockPos(), List.copyOf(be.getFrames())));
    }
}
package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public record SnowGlobePlayerSync(BlockPos globe, Vec3 pos, float yaw, float pitch,
        boolean crouching, int swing, ItemStack mainHand, ItemStack offHand,
        int color) implements CustomPacketPayload {
    public static final Type<SnowGlobePlayerSync> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ExampleMod.MODID, "ghost_player"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SnowGlobePlayerSync> CODEC =
            StreamCodec.of(SnowGlobePlayerSync::write, SnowGlobePlayerSync::read);

    private static void write(RegistryFriendlyByteBuf buf, SnowGlobePlayerSync p) {
        BlockPos.STREAM_CODEC.encode(buf, p.globe);
        buf.writeDouble(p.pos.x);
        buf.writeDouble(p.pos.y);
        buf.writeDouble(p.pos.z);
        buf.writeFloat(p.yaw);
        buf.writeFloat(p.pitch);
        buf.writeBoolean(p.crouching);
        buf.writeInt(p.swing);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.mainHand);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.offHand);
        buf.writeInt(p.color);
    }

    private static SnowGlobePlayerSync read(RegistryFriendlyByteBuf buf) {
        return new SnowGlobePlayerSync(
                BlockPos.STREAM_CODEC.decode(buf),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readInt(),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                buf.readInt());
    }

    @Override
    public Type<SnowGlobePlayerSync> type() {
        return TYPE;
    }
}
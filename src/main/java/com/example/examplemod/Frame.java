package com.example.examplemod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.Vec3;

public record Frame(Vec3 pos, float yaw, float pitch, boolean crouching) {
    public static final Codec<Frame> CODEC = RecordCodecBuilder.create(i -> i.group(
            Vec3.CODEC.fieldOf("pos").forGetter(Frame::pos),
            Codec.FLOAT.fieldOf("yaw").forGetter(Frame::yaw),
            Codec.FLOAT.fieldOf("pitch").forGetter(Frame::pitch),
            Codec.BOOL.fieldOf("crouching").forGetter(Frame::crouching)
    ).apply(i, Frame::new));
}
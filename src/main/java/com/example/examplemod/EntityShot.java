package com.example.examplemod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public record EntityShot(int id, String type, Vec3 pos, float yaw, float pitch,
        int extra, String variant, ItemStack item) {
    public static final Codec<EntityShot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(EntityShot::id),
            Codec.STRING.fieldOf("type").forGetter(EntityShot::type),
            Vec3.CODEC.fieldOf("pos").forGetter(EntityShot::pos),
            Codec.FLOAT.fieldOf("yaw").forGetter(EntityShot::yaw),
            Codec.FLOAT.fieldOf("pitch").forGetter(EntityShot::pitch),
            Codec.INT.fieldOf("extra").forGetter(EntityShot::extra),
            Codec.STRING.fieldOf("variant").forGetter(EntityShot::variant),
            ItemStack.OPTIONAL_CODEC.fieldOf("item").forGetter(EntityShot::item))
            .apply(instance, EntityShot::new));
}
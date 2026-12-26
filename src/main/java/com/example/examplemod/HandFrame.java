package com.example.examplemod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

public record HandFrame(ItemStack mainHand, ItemStack offHand, int swingTime) {
    public static final Codec<HandFrame> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("main").forGetter(HandFrame::mainHand),
            ItemStack.OPTIONAL_CODEC.fieldOf("off").forGetter(HandFrame::offHand),
            Codec.INT.fieldOf("swing").forGetter(HandFrame::swingTime)).apply(instance, HandFrame::new));
}
package com.example.examplemod;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class SnowGlobeBlockEntity extends BlockEntity {
    private List<Frame> frames = List.of();

    public SnowGlobeBlockEntity(BlockPos pos, BlockState state) {
        super(ExampleMod.SNOW_GLOBE_ENTITY.get(), pos, state);
    }

    public List<Frame> getFrames() {
        return frames;
    }

    public void setFrames(List<Frame> newFrames) {
        frames = List.copyOf(newFrames);
        setChanged(); // we tell the game that this needs saving
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("frames", Frame.CODEC.listOf(), frames);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        frames = input.read("frames", Frame.CODEC.listOf()).orElse(List.of());
    }
}
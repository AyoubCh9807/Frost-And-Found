package com.example.examplemod;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class SnowGlobeBlockEntity extends BlockEntity {
    private List<Frame> frames = List.of();
    private UUID owner;
    private List<HandFrame> hands = List.of();
    private List<List<EntityShot>> entities = List.of();

    public SnowGlobeBlockEntity(BlockPos pos, BlockState state) {
        super(ExampleMod.SNOW_GLOBE_ENTITY.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            Recorder.watch(this);
        }
    }

    public void setOwner(UUID newOwner) {
        owner = newOwner;
        setChanged();
    }

    public boolean isOwner(Player player) {
        return owner != null && owner.equals(player.getUUID());
    }

    public boolean isLocked() {
        return owner != null && settings.locked();
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveWithoutMetadata(level.registryAccess());
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public List<List<EntityShot>> getEntities() {
        return entities;
    }

    public void setEntities(List<List<EntityShot>> newEntities) {
        entities = List.copyOf(newEntities);
        setChanged();
    }

    public List<HandFrame> getHands() {
        return hands;
    }

    public void setHands(List<HandFrame> newHands) {
        hands = List.copyOf(newHands);
        setChanged();
    }

    public List<Frame> getFrames() {
        return frames;
    }

    public void setFrames(List<Frame> newFrames) {
        frames = List.copyOf(newFrames);
        setChanged();
        if (level != null && !level.isClientSide()) {
            SnowGlobeFramesSync.sendToTracking(this);
        }
    }

    public void setFramesFromClient(List<Frame> newFrames) {
        frames = List.copyOf(newFrames);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("frames", Frame.CODEC.listOf(), frames);
        output.putString("GlobeName", settings.recordingName());
        output.putLong("GlobeTimestamp", settings.recordedAtEpochMs());
        output.putDouble("GlobeWidth", settings.widthBlocks());
        output.putDouble("GlobeHeight", settings.heightBlocks());
        output.putString("GlobePlaybackMode", settings.playbackMode());
        output.putFloat("GlobeSpeed", settings.speed());
        output.putInt("GlobeOffset", settings.startOffsetTicks());
        output.putBoolean("GlobeMirror", settings.mirror());
        output.putInt("GlobeTint", settings.tintRgb());
        output.putFloat("GlobeOpacity", settings.opacity());
        output.putBoolean("GlobeShowPlayer", settings.showPlayer());
        output.putBoolean("GlobeShowBlocks", settings.showBlocks());
        output.putBoolean("GlobeShowLook", settings.showLookVector());
        output.putBoolean("GlobeLocked", settings.locked());
        output.store("actions", BlockAction.CODEC.listOf(), actions);
        output.storeNullable("GlobeOwner", UUIDUtil.CODEC, owner);
        output.store("hands", HandFrame.CODEC.listOf(), hands);
        output.store("entities", EntityShot.CODEC.listOf().listOf(), entities);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        frames = input.read("frames", Frame.CODEC.listOf()).orElse(List.of());

        SnowGlobeSettings d = SnowGlobeSettings.defaults();
        settings = new SnowGlobeSettings(
                input.getStringOr("GlobeName", d.recordingName()),
                input.getLongOr("GlobeTimestamp", d.recordedAtEpochMs()),
                input.getDoubleOr("GlobeWidth", d.widthBlocks()),
                input.getDoubleOr("GlobeHeight", d.heightBlocks()),
                input.getStringOr("GlobePlaybackMode", d.playbackMode()),
                input.getFloatOr("GlobeSpeed", d.speed()),
                input.getIntOr("GlobeOffset", d.startOffsetTicks()),
                input.getBooleanOr("GlobeMirror", d.mirror()),
                input.getIntOr("GlobeTint", d.tintRgb()),
                input.getFloatOr("GlobeOpacity", d.opacity()),
                input.getBooleanOr("GlobeShowPlayer", d.showPlayer()),
                input.getBooleanOr("GlobeShowBlocks", d.showBlocks()),
                input.getBooleanOr("GlobeShowLook", d.showLookVector()),
                input.getBooleanOr("GlobeLocked", d.locked())).clamped();
        actions = input.read("actions", BlockAction.CODEC.listOf()).orElse(List.of());
        owner = input.read("GlobeOwner", UUIDUtil.CODEC).orElse(null);
        hands = input.read("hands", HandFrame.CODEC.listOf()).orElse(List.of());
        entities = input.read("entities", EntityShot.CODEC.listOf().listOf()).orElse(List.of());
    }

    private SnowGlobeSettings settings = SnowGlobeSettings.defaults();

    public SnowGlobeSettings getSettings() {
        return settings;
    }

    public void setSettings(SnowGlobeSettings next) {
        this.settings = (next == null ? SnowGlobeSettings.defaults() : next).clamped();
        setChanged();
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingChunk(
                    serverLevel,
                    serverLevel.getChunkAt(worldPosition).getPos(),
                    new SnowGlobeSettingsSync(worldPosition, this.settings));
        }
    }

    public void setSettingsFromClient(SnowGlobeSettings next) {
        this.settings = (next == null ? SnowGlobeSettings.defaults() : next).clamped();
    }

    public void stampRecordedNow() {
        stampRecorded(System.currentTimeMillis());
    }

    public void clearRecordedStamp() {
        stampRecorded(0L);
    }

    private void stampRecorded(long time) {
        SnowGlobeSettings cur = this.settings;
        setSettings(new SnowGlobeSettings(
                cur.recordingName(),
                time,
                cur.widthBlocks(),
                cur.heightBlocks(),
                cur.playbackMode(),
                cur.speed(),
                cur.startOffsetTicks(),
                cur.mirror(),
                cur.tintRgb(),
                cur.opacity(),
                cur.showPlayer(),
                cur.showBlocks(),
                cur.showLookVector(),
                cur.locked()));
    }

    private List<BlockAction> actions = List.of();

    public List<BlockAction> getActions() {
        return actions;
    }

    public void setActions(List<BlockAction> newActions) {
        actions = List.copyOf(newActions);
        setChanged();
    }
}
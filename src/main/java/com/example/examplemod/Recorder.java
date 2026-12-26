package com.example.examplemod;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public class Recorder {
    private static final List<Session> ACTIVE = new ArrayList<>();
    private static final Vec3 OUTSIDE = new Vec3(0, -10000, 0);
    private static final Map<SnowGlobeBlockEntity, Boolean> GLOBES = new HashMap<>();
    private static final Map<GlobalPos, Integer> PREVIEWS = new HashMap<>();

    private static class Session {
        ServerPlayer player;
        GlobalPos globe;
        List<Frame> frames;
        List<BlockAction> actions;
        List<HandFrame> hands;
        Map<BlockPos, BlockState> liquids;
        int swing = -1;
        boolean recording;
        int tick;
        ArmorStand ghost;
        int halfWidth;
        int halfHeight;
        int tint;
        int fill; // tint plus opacity, for ghost blocks
        boolean showPlayer;
        boolean showBlocks;
        boolean showLook;
        boolean outside;
        String mode;
        float speed;
        float time;
        int direction = 1;
        int last = -1;
        int clock;
        boolean done;
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");

        registrar.playToServer(SnowGlobeAction.TYPE, SnowGlobeAction.CODEC,
                (action, context) -> start((ServerPlayer) context.player(), action));

        registrar.playToServer(SnowGlobeUpdateSettings.TYPE, SnowGlobeUpdateSettings.CODEC,
                (update, context) -> updateSettings((ServerPlayer) context.player(), update));

        registrar.playToServer(SnowGlobeCommand.TYPE, SnowGlobeCommand.CODEC,
                (command, context) -> command((ServerPlayer) context.player(), command));

        registrar.playToClient(SnowGlobeFramesSync.TYPE, SnowGlobeFramesSync.CODEC);
        registrar.playToClient(SnowGlobeSettingsSync.TYPE, SnowGlobeSettingsSync.CODEC);
        registrar.playToClient(SnowGlobeGhostSync.TYPE, SnowGlobeGhostSync.CODEC);
    }

    private static void updateSettings(ServerPlayer player, SnowGlobeUpdateSettings update) {
        if (!player.blockPosition().closerThan(update.pos(), 8)) return;
        if (!(player.level().getBlockEntity(update.pos())
                instanceof SnowGlobeBlockEntity globe)) return;

        SnowGlobeSettings next = update.settings();

        if (!globe.isOwner(player)) {
            if (globe.isLocked()) {
                if (!next.equals(globe.getSettings())) {
                    player.sendSystemMessage(Component.literal("This globe is locked."));
                }
                PacketDistributor.sendToPlayer(player,
                        new SnowGlobeSettingsSync(update.pos(), globe.getSettings()));
                return;
            }
            if (next.locked()) {
                player.sendSystemMessage(Component.literal("Only the player who placed this globe can lock it."));
                next = unlocked(next);
            }
        }
        globe.setSettings(next);
    }

    private static SnowGlobeSettings unlocked(SnowGlobeSettings s) {
        return new SnowGlobeSettings(
                s.recordingName(), s.recordedAtEpochMs(), s.widthBlocks(), s.heightBlocks(),
                s.playbackMode(), s.speed(), s.startOffsetTicks(), s.mirror(), s.tintRgb(),
                s.opacity(), s.showPlayer(), s.showBlocks(), s.showLookVector(), false);
    }

    private static void command(ServerPlayer player, SnowGlobeCommand command) {
        if (!player.blockPosition().closerThan(command.pos(), 8)) return;
        if (!(player.level().getBlockEntity(command.pos())
                instanceof SnowGlobeBlockEntity globe)) return;

        GlobalPos target = GlobalPos.of(player.level().dimension(), command.pos());

        if (command.action() == SnowGlobeCommand.PREVIEW) {
            PREVIEWS.put(target, 200);
            return;
        }

        if (command.action() == SnowGlobeCommand.CLEAR) {
            if (globe.isLocked()) {
                player.sendSystemMessage(Component.literal("This globe is locked."));
                return;
            }

            ACTIVE.removeIf(s -> {
                if (!s.globe.equals(target)) return false;
                removeGhost(s);
                return true;
            });
            globe.setFrames(List.of());
            globe.setActions(List.of());
            globe.setHands(List.of());
            globe.clearRecordedStamp();
            player.sendSystemMessage(Component.literal("Recording cleared."));
            return;
        }

        PREVIEWS.remove(target);

        for (Session s : ACTIVE) {
            if (s.globe.equals(target) && (!s.recording || s.player == player)) {
                s.done = true;
            }
        }
    }

    private static void start(ServerPlayer player, SnowGlobeAction action) {
        if (!player.blockPosition().closerThan(action.pos(), 8)) return;
        if (!(player.level().getBlockEntity(action.pos())
                instanceof SnowGlobeBlockEntity globe)) return;

        if (action.record() && globe.isLocked()) {
            player.sendSystemMessage(Component.literal("This globe is locked."));
            return;
        }

        GlobalPos target = GlobalPos.of(player.level().dimension(), action.pos());

        ACTIVE.removeIf(other -> {
            boolean redstoneHere = other.player == null && other.globe.equals(target);
            if (other.player != player && !redstoneHere) return false;
            removeGhost(other);
            return true;
        });

        Session s = new Session();
        s.player = player;
        s.globe = target;
        s.recording = action.record();
        configure(s, globe);

        if (s.recording) {
            s.frames = new ArrayList<>();
            s.actions = new ArrayList<>();
            s.hands = new ArrayList<>();
            s.tick = -60;
            player.sendSystemMessage(Component.literal("3").withColor(0xFF4444));
            playSound((ServerLevel) player.level(), Vec3.atCenterOf(action.pos()),
                    SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 0.8f);
        } else {
            if (globe.getSettings().playbackMode().equals("OFF")) {
                player.sendSystemMessage(Component.literal("Playback is off."));
                return;
            }
            if (globe.getFrames().isEmpty()) {
                player.sendSystemMessage(Component.literal("Nothing recorded yet."));
                return;
            }
            preparePlayback(s, globe);
            playSound((ServerLevel) player.level(), Vec3.atCenterOf(action.pos()),
                    SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
        }

        ACTIVE.add(s);
    }

    private static void configure(Session s, SnowGlobeBlockEntity globe) {
        s.halfWidth = (int) (globe.getSettings().widthBlocks() / 2);
        s.halfHeight = (int) (globe.getSettings().heightBlocks() / 2);
        s.tint = globe.getSettings().tintRgb();
        s.showPlayer = globe.getSettings().showPlayer();
        s.showBlocks = globe.getSettings().showBlocks();
        s.showLook = globe.getSettings().showLookVector();

        int alpha = (int) (globe.getSettings().opacity() * 255);
        s.fill = (alpha << 24) | (s.tint & 0xFFFFFF);
    }

    private static void preparePlayback(Session s, SnowGlobeBlockEntity globe) {
        s.mode = globe.getSettings().playbackMode();
        s.speed = globe.getSettings().speed();
        s.frames = globe.getFrames();
        s.actions = globe.getActions();
        s.hands = globe.getHands();

        if (globe.getSettings().mirror()) {
            s.frames = s.frames.stream().map(f -> new Frame(
                    new Vec3(-f.pos().x, f.pos().y, f.pos().z),
                    -f.yaw(), f.pitch(), f.crouching())).toList();
            s.actions = s.actions.stream().map(a -> new BlockAction(
                    a.tick(),
                    new BlockPos(-a.offset().getX(), a.offset().getY(), a.offset().getZ()),
                    a.state().mirror(Mirror.FRONT_BACK),
                    a.placed())).toList();
        }
    }

    public static void watch(SnowGlobeBlockEntity globe) {
        GLOBES.putIfAbsent(globe, false);
    }

    private static void checkRedstone(MinecraftServer server) {
        for (SnowGlobeBlockEntity globe : List.copyOf(GLOBES.keySet())) {
            if (globe.isRemoved() || !(globe.getLevel() instanceof ServerLevel level)
                    || level.getServer() != server) {
                GLOBES.remove(globe);
                continue;
            }
            if (!level.isLoaded(globe.getBlockPos())) continue;

            boolean powered = level.hasNeighborSignal(globe.getBlockPos());
            if (powered == GLOBES.get(globe)) continue;
            GLOBES.put(globe, powered);

            GlobalPos target = GlobalPos.of(level.dimension(), globe.getBlockPos());
            if (powered) {
                startFromRedstone(level, globe, target);
            } else {
                for (Session s : ACTIVE) {
                    if (s.player == null && s.globe.equals(target) && !s.mode.equals("ONCE")) {
                        s.done = true;
                    }
                }
            }
        }
    }

    private static void startFromRedstone(ServerLevel level, SnowGlobeBlockEntity globe, GlobalPos target) {
        if (globe.getSettings().playbackMode().equals("OFF") || globe.getFrames().isEmpty()) return;
        if (ACTIVE.stream().anyMatch(s -> s.recording && s.globe.equals(target))) return;

        ACTIVE.removeIf(s -> {
            if (!s.globe.equals(target)) return false;
            removeGhost(s);
            return true;
        });

        Session s = new Session();
        s.globe = target;
        configure(s, globe);
        preparePlayback(s, globe);
        playSound(level, Vec3.atCenterOf(target.pos()), SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
        ACTIVE.add(s);
    }

    private static void drawPreviews(MinecraftServer server) {
        PREVIEWS.entrySet().removeIf(preview -> {
            GlobalPos target = preview.getKey();
            ServerLevel level = server.getLevel(target.dimension());
            if (level == null || !level.isLoaded(target.pos())
                    || !(level.getBlockEntity(target.pos()) instanceof SnowGlobeBlockEntity globe)) {
                return true;
            }

            int ticksLeft = preview.getValue();
            if (ticksLeft % 10 == 0) {
                AreaOutline.draw(level, target.pos(),
                        (int) (globe.getSettings().widthBlocks() / 2),
                        (int) (globe.getSettings().heightBlocks() / 2),
                        globe.getSettings().tintRgb());
            }
            preview.setValue(ticksLeft - 1);
            return ticksLeft <= 1;
        });
    }

    private static void removeGhost(Session s) {
        if (s.ghost != null) s.ghost.discard();
    }

    private static void playSound(ServerLevel level, Vec3 pos,
            net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    public static void tick(ServerTickEvent.Post event) {
        checkRedstone(event.getServer());
        drawPreviews(event.getServer());

        ACTIVE.removeIf(s -> {
            if (s.player != null && s.player.hasDisconnected()) {
                removeGhost(s);
                return true;
            }
            Vec3 origin = Vec3.atBottomCenterOf(s.globe.pos());
            Vec3 center = Vec3.atCenterOf(s.globe.pos());
            ServerLevel level = event.getServer().getLevel(s.globe.dimension());

            if (s.recording) {
                if (level != null && s.tick % 10 == 0) {
                    AreaOutline.draw(level, s.globe.pos(), s.halfWidth, s.halfHeight, s.tint);
                }

                if (s.done && s.frames.isEmpty()) {
                    s.player.sendSystemMessage(Component.literal("Recording cancelled."));
                    return true;
                }

                if (level != null && s.tick < 0 && s.tick % 20 == 0) {
                    int remaining = (-s.tick) / 20;
                    if (remaining == 2) {
                        s.player.sendSystemMessage(Component.literal("2").withColor(0xFFCC00));
                        playSound(level, center, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.0f);
                    } else if (remaining == 1) {
                        s.player.sendSystemMessage(Component.literal("1").withColor(0x44FF66));
                        playSound(level, center, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.25f);
                    }
                    level.sendParticles(ParticleTypes.SNOWFLAKE,
                            center.x, center.y + 0.5, center.z, 12, 0.35, 0.35, 0.35, 0.01);
                }

                if (s.tick == 0) {
                    s.player.sendSystemMessage(Component.literal("RECORDING (10s)").withColor(0x33DDFF));
                    if (level != null) {
                        playSound(level, center, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.9f, 1.4f);
                        level.sendParticles(ParticleTypes.END_ROD,
                                center.x, center.y + 0.6, center.z, 18, 0.4, 0.4, 0.4, 0.02);
                    }
                }

                if (s.tick >= 0) {
                    Vec3 rel = s.player.position().subtract(origin);
                    boolean outside = Math.abs(rel.x) > s.halfWidth + 0.5
                            || Math.abs(rel.z) > s.halfWidth + 0.5
                            || rel.y < -s.halfHeight
                            || rel.y >= s.halfHeight + 1;
                    if (outside != s.outside) {
                        s.outside = outside;
                        s.player.sendSystemMessage(outside
                                ? Component.literal("Outside the globe's area!").withColor(0xFF4444)
                                : Component.literal("Back inside.").withColor(0x33DDFF));
                    }

                    s.frames.add(new Frame(
                            outside ? OUTSIDE : rel,
                            s.player.getYHeadRot(),
                            s.player.getXRot(),
                            s.player.isCrouching()));
                    s.swing = s.player.isSwinging() ? (s.swing + 1) % 6 : -1;
                    s.hands.add(new HandFrame(
                            outside ? ItemStack.EMPTY : s.player.getMainHandItem().copy(),
                            outside ? ItemStack.EMPTY : s.player.getOffhandItem().copy(),
                            s.swing));

                    if (level != null && s.tick % 5 == 0) {
                        Vec3 pp = s.player.position();
                        level.sendParticles(ParticleTypes.SNOWFLAKE,
                                pp.x, pp.y + 1.0, pp.z, 3, 0.25, 0.5, 0.25, 0.0);
                    }
                }
                // buckets and flowing liquids don't fire place events, so look for changes
                if (level != null && s.tick >= 0 && s.tick % 2 == 0) {
                    recordLiquids(level, s);
                }
                if (++s.tick < 200 && !s.done) return false;

                if (level != null && level.getBlockEntity(s.globe.pos())
                        instanceof SnowGlobeBlockEntity globe) {
                    if (globe.isLocked()) {
                        s.player.sendSystemMessage(Component.literal("Globe was locked, recording not saved."));
                        return true;
                    }
                    globe.setFrames(s.frames);
                    globe.setActions(s.actions);
                    globe.setHands(s.hands);
                    globe.stampRecordedNow();
                    playSound(level, center, SoundEvents.PLAYER_LEVELUP, 0.7f, 1.5f);
                    level.sendParticles(ParticleTypes.SNOWFLAKE,
                            center.x, center.y + 0.6, center.z, 25, 0.5, 0.5, 0.5, 0.03);
                    s.player.sendSystemMessage(Component.literal("HOLOGRAM SAVED").withColor(0x66AAFF));
                }
                return true;
            }

            if (level == null || s.done || !level.isLoaded(s.globe.pos())
                    || !(level.getBlockEntity(s.globe.pos()) instanceof SnowGlobeBlockEntity)) {
                if (level != null) {
                    playSound(level, center, net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
                            net.minecraft.resources.Identifier.withDefaultNamespace("block.glass.break")), 0.4f, 1.6f);
                }
                removeGhost(s);
                return true;
            }

            if (s.clock % 10 == 0) {
                AreaOutline.draw(level, s.globe.pos(), s.halfWidth, s.halfHeight, s.tint);
            }

            s.tick = (int) s.time;
            Frame f = s.frames.get(s.tick);
            Frame next = s.frames.get(Math.min(s.tick + 1, s.frames.size() - 1));

            if (f.pos().y <= OUTSIDE.y) {
                removeGhost(s);
                s.ghost = null;
            } else {
                Vec3 to = next.pos().y <= OUTSIDE.y ? f.pos() : next.pos();
                Vec3 p = origin.add(f.pos().lerp(to, s.time - s.tick));

                if (s.showPlayer) {
                    if (s.ghost == null) {
                        s.ghost = new ArmorStand(level, p.x, p.y, p.z) {
                            @Override
                            public boolean isIgnoringBlockTriggers() {
                                return true;
                            }

                            @Override
                            public boolean shouldBeSaved() {
                                return false;
                            }

                            @Override
                            public boolean hurtServer(ServerLevel world, DamageSource source, float amount) {
                                return false;
                            }
                        };
                        s.ghost.setNoGravity(true);
                        s.ghost.setShowArms(true);
                        s.ghost.setGlowingTag(true);
                        s.ghost.setSilent(true);
                        level.addFreshEntity(s.ghost);
                        level.sendParticles(ParticleTypes.END_ROD,
                                p.x, p.y + 1.0, p.z, 20, 0.35, 0.7, 0.35, 0.02);
                    }
                    s.ghost.snapTo(p.x, p.y, p.z, f.yaw(), 0);
                    s.ghost.setHeadPose(new Rotations(f.pitch(), 0, 0));
                    if (s.tick < s.hands.size()) {
                        applyHands(s.ghost, s.hands.get(s.tick));
                    }

                    if (s.clock % 4 == 0) {
                        level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + 1, p.z,
                                5, 0.3, 0.6, 0.3, 0);
                        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.2, p.z,
                                1, 0.15, 0.1, 0.15, 0.0);
                    }
                }

                if (s.showLook && s.clock % 2 == 0) {
                    drawLook(level, p, f, s.tint);
                }
            }

            if (s.showBlocks) {
                replayBlocks(level, s);
            }
            advance(s);
            return false;
        });
    }

    private static void applyHands(ArmorStand ghost, HandFrame hands) {
        if (!ItemStack.matches(ghost.getItemBySlot(EquipmentSlot.MAINHAND), hands.mainHand())) {
            ghost.setItemSlot(EquipmentSlot.MAINHAND, hands.mainHand().copy());
        }
        if (!ItemStack.matches(ghost.getItemBySlot(EquipmentSlot.OFFHAND), hands.offHand())) {
            ghost.setItemSlot(EquipmentSlot.OFFHAND, hands.offHand().copy());
        }

        float lift = 0;
        if (hands.swingTime() >= 0) {
            lift = (float) Math.sin(Math.min(1.0, (hands.swingTime() + 1) / 6.0) * Math.PI) * 90;
        }
        ghost.setRightArmPose(new Rotations(-15 - lift, 0, 10));
    }

    private static void drawLook(ServerLevel level, Vec3 feet, Frame f, int tint) {
        Vec3 eye = feet.add(0, f.crouching() ? 1.27 : 1.62, 0);
        Vec3 direction = Vec3.directionFromRotation(f.pitch(), f.yaw());
        DustParticleOptions dot = new DustParticleOptions(tint & 0xFFFFFF, 0.5f);

        for (double distance = 0.5; distance <= 3.0; distance += 0.25) {
            Vec3 point = eye.add(direction.scale(distance));
            level.sendParticles(dot, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }

    private static void advance(Session s) {
        int end = s.frames.size() - 1;
        float next = s.time + s.speed * s.direction;
        s.last = s.tick;
        s.clock++;

        if (next > end) {
            if (s.tick < end) {
                next = end;
            } else if (s.mode.equals("LOOP")) {
                next = 0;
                s.last = -1;
            } else if (s.mode.equals("PING_PONG")) {
                next = Math.max(0, end - s.speed);
                s.direction = -1;
            } else {
                s.done = true;
            }
        } else if (next < 0) {
            if (s.tick > 0) {
                next = 0;
            } else {
                next = Math.min(end, s.speed);
                s.direction = 1;
            }
        }
        s.time = next;
    }

    // show block changes without touching the actual world
    private static void replayBlocks(ServerLevel level, Session s) {
        Map<BlockPos, BlockState> ghosts = new LinkedHashMap<>();
        Set<BlockPos> seen = new HashSet<>();

        for (BlockAction a : s.actions) {
            BlockPos at = s.globe.pos().offset(a.offset());
            boolean first = seen.add(at);

            if (a.tick() > s.tick) { // didnt happened yet
                if (first && !a.placed()) ghosts.put(at, a.state());
                continue;
            }

            if (a.placed()) {
                ghosts.put(at, a.state());
                continue;
            }

            ghosts.remove(at);
            if (s.direction > 0 && a.tick() > s.last && !(a.state().getBlock() instanceof LiquidBlock)) {
                double x = at.getX() + 0.5, y = at.getY() + 0.5, z = at.getZ() + 0.5;
                level.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, a.state()),
                        x, y, z, 30, 0.25, 0.25, 0.25, 0);
                playSound(level, new Vec3(x, y, z), net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
                        net.minecraft.resources.Identifier.withDefaultNamespace("block.snow.break")), 0.5f, 1.2f);
            }
        }

        // tell nearby clients which ghost blocks to draw
        if (s.clock % 2 == 0) {
            PacketDistributor.sendToPlayersNear(level, null,
                    s.globe.pos().getX(), s.globe.pos().getY(), s.globe.pos().getZ(), 64,
                    new SnowGlobeGhostSync(s.globe.pos(), List.copyOf(ghosts.keySet()),
                            List.copyOf(ghosts.values()), s.fill));
        }
    }

    private static void recordLiquids(ServerLevel level, Session s) {
        BlockPos globe = s.globe.pos();
        Map<BlockPos, BlockState> now = new HashMap<>();

        for (BlockPos pos : BlockPos.betweenClosed(
                globe.offset(-s.halfWidth, -s.halfHeight, -s.halfWidth),
                globe.offset(s.halfWidth, s.halfHeight, s.halfWidth))) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LiquidBlock) {
                now.put(pos.immutable(), state);
            }
        }

        if (s.liquids != null) {
            now.forEach((pos, state) -> {
                if (!state.equals(s.liquids.get(pos))) record(s, pos, state, true);
            });
            s.liquids.forEach((pos, old) -> {
                if (now.containsKey(pos)) return;
                BlockState current = level.getBlockState(pos);
                if (current.isAir()) record(s, pos, old, false);
                else record(s, pos, current, true);
            });
        }
        s.liquids = now;
    }

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getLevel().getBlockEntity(event.getPos())
                instanceof SnowGlobeBlockEntity globe) {
            globe.setOwner(player.getUUID());
        }

        for (Session s : ACTIVE) {
            if (s.player == event.getEntity()) {
                record(s, event.getPos(), event.getPlacedBlock(), true);
            }
        }
    }

    public static void onBreak(BreakBlockEvent event) {
        if (event.getLevel().getBlockEntity(event.getPos()) instanceof SnowGlobeBlockEntity globe
                && globe.isLocked() && !globe.isOwner(event.getPlayer())) {
            event.setCanceled(true);
            return;
        }

        for (Session s : ACTIVE) {
            if (s.player == event.getPlayer()) {
                record(s, event.getPos(), event.getState(), false);
            }
        }
    }

    private static void record(Session s, BlockPos pos, BlockState state, boolean placed) {
        if (!s.recording || s.tick < 0) return;
        BlockPos offset = pos.subtract(s.globe.pos());
        if (Math.abs(offset.getX()) > s.halfWidth
                || Math.abs(offset.getY()) > s.halfHeight
                || Math.abs(offset.getZ()) > s.halfWidth) return;
        s.actions.add(new BlockAction(s.tick, offset, state, placed));
    }

    public static void protectGhostItems(PlayerInteractEvent.EntityInteract event) {
        for (Session s : ACTIVE) {
            if (s.ghost != null && s.ghost == event.getTarget()) {
                event.setCanceled(true);
                return;
            }
        }
    }

    public static void protectGhost(AttackEntityEvent event) {
        for (Session s : ACTIVE) {
            if (s.ghost != null && s.ghost == event.getTarget()) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
package com.example.examplemod;

import java.util.*;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public class Recorder {
    private static final List<Session> ACTIVE = new ArrayList<>();

    private static class Session {
        ServerPlayer player;
        GlobalPos globe;
        List<Frame> frames;
        boolean recording;
        int tick;
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(SnowGlobeAction.TYPE, SnowGlobeAction.CODEC,
                (action, context) -> start((ServerPlayer) context.player(), action));
        event.registrar("1").playToClient(
                SnowGlobeFramesSync.TYPE,
                SnowGlobeFramesSync.CODEC,
                (payload, context) -> {
                    if (context.player().level().getBlockEntity(payload.pos()) instanceof SnowGlobeBlockEntity globe) {
                        globe.setFramesFromClient(payload.frames());
                    }
                });
        event.registrar("1").playToClient(
                SnowGlobeStatus.TYPE,
                SnowGlobeStatus.CODEC,
                (payload, context) -> handleClientStatus(context.player(), payload));
        event.registrar("1").playToClient(
                SnowGlobeSettingsSync.TYPE,
                SnowGlobeSettingsSync.CODEC,
                (payload, context) -> {
                    if (context.player().level().getBlockEntity(payload.pos()) instanceof SnowGlobeBlockEntity globe) {
                        globe.setSettingsFromClient(payload.settings());
                    }
                });
            event.registrar("1").playToServer(
                SnowGlobeUpdateSettings.TYPE,
                SnowGlobeUpdateSettings.CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof net.minecraft.server.level.ServerPlayer player)) return;
                    if (!player.blockPosition().closerThan(payload.pos(), 8)) return;
                    if (player.level().getBlockEntity(payload.pos()) instanceof SnowGlobeBlockEntity globe) {
                        SnowGlobeSettings current = globe.getSettings();
                        SnowGlobeSettings incoming = payload.settings().clamped();
                        // we keep the server timestamp authoritative
                        globe.setSettings(new SnowGlobeSettings(
                                incoming.recordingName(),
                                current.recordedAtEpochMs(),
                                incoming.widthBlocks(),
                                incoming.heightBlocks(),
                                incoming.playbackMode(),
                                incoming.speed(),
                                incoming.startOffsetTicks(),
                                incoming.mirror(),
                                incoming.tintRgb(),
                                incoming.opacity(),
                                incoming.showPlayer(),
                                incoming.showBlocks(),
                                incoming.showLookVector(),
                                incoming.locked()
                        ));
                    }
                });
    }

    private static void start(ServerPlayer player, SnowGlobeAction action) {
        if (!player.blockPosition().closerThan(action.pos(), 8))
            return;
        // get the data stored on this particular globe
        if (!(player.level().getBlockEntity(action.pos()) instanceof SnowGlobeBlockEntity globe))
            return;

        Session s = new Session();
        s.player = player;
        s.globe = GlobalPos.of(player.level().dimension(), action.pos());
        s.recording = action.record();

        if (s.recording) {
            s.frames = new ArrayList<>();
            s.tick = -60; // 3s countdown
            player.sendSystemMessage(Component.literal("Recording in 3 seconds..."));
        } else {
            s.frames = globe.getFrames();
            if (s.frames.isEmpty()) {
                player.sendSystemMessage(Component.literal("Nothing recorded yet."));
                return;
            }
        }
        ACTIVE.removeIf(other -> other.player == player);
        ACTIVE.add(s);
    }

    public static void tick(ServerTickEvent.Post event) {
        ACTIVE.removeIf(s -> {
            if (s.player.hasDisconnected())
                return true;
            Vec3 origin = Vec3.atBottomCenterOf(s.globe.pos());

            if (s.recording) {
                switch (s.tick) {
                    case -60 -> PacketDistributor.sendToPlayer(s.player,
                            new SnowGlobeStatus(s.globe.pos(), SnowGlobeStatus.Kind.RED_3));
                    case -40 -> PacketDistributor.sendToPlayer(s.player,
                            new SnowGlobeStatus(s.globe.pos(), SnowGlobeStatus.Kind.YELLOW_2));
                    case -20 -> PacketDistributor.sendToPlayer(s.player,
                            new SnowGlobeStatus(s.globe.pos(), SnowGlobeStatus.Kind.GREEN_1));
                    case 0 -> {
                        PacketDistributor.sendToPlayer(s.player,
                                new SnowGlobeStatus(s.globe.pos(), SnowGlobeStatus.Kind.STARTED));
                        if (s.player.level() instanceof ServerLevel level) {
                            Vec3 c = Vec3.atCenterOf(s.globe.pos());
                            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 0.5, c.z, 24, 0.4, 0.4, 0.4, 0.05);
                        }
                    }
                    default -> {
                    }
                }
                if (s.tick >= 0)
                    s.frames.add(new Frame(
                            s.player.position().subtract(origin),
                            s.player.getYHeadRot(),
                            s.player.getXRot(),
                            s.player.isCrouching()));

                if (++s.tick < 200)
                    return false;

                // save onto the globe if its still there
                ServerLevel world = event.getServer().getLevel(s.globe.dimension());
                if (world != null && world.getBlockEntity(s.globe.pos()) instanceof SnowGlobeBlockEntity globe) {
                    globe.setFrames(s.frames);
                    globe.stampRecordedNow();
                    PacketDistributor.sendToPlayer(s.player,
                            new SnowGlobeStatus(s.globe.pos(), SnowGlobeStatus.Kind.SAVED));
                    Vec3 c = Vec3.atCenterOf(s.globe.pos());
                    world.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 0.6, c.z, 35, 0.5, 0.5, 0.5, 0.04);
                }
                return true;
            }

            ServerLevel level = event.getServer().getLevel(s.globe.dimension());
            if (level == null || s.tick >= s.frames.size())
                return true;
            if (s.tick % 2 == 0) {
                Frame f = s.frames.get(s.tick);
                Vec3 p = origin.add(f.pos());
                double height = f.crouching() ? 1.4 : 1.8;

                // body
                for (double y = 0.1; y < height; y += 0.3) {
                    level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + y, p.z,
                            2, 0.1, 0.05, 0.1, 0);
                }

                // glowing dot in front of the face to show where the player looked
                Vec3 look = Vec3.directionFromRotation(f.pitch(), f.yaw());
                Vec3 nose = p.add(0, height - 0.2, 0).add(look.scale(0.5));
                level.sendParticles(ParticleTypes.END_ROD, nose.x, nose.y, nose.z,
                        1, 0, 0, 0, 0);
            }
            s.tick++;
            return false;
        });
    }

    private static void handleClientStatus(net.minecraft.world.entity.player.Player player, SnowGlobeStatus payload) {
        // and no this is not ai, I had to copy these symbols by sending them from my phone in a message app
        Component msg = switch (payload.kind()) {
            case RED_3 -> Component.literal("● 3").withColor(0xFF4444);
            case YELLOW_2 -> Component.literal("● 2").withColor(0xFFCC00);
            case GREEN_1 -> Component.literal("● 1").withColor(0x44FF66);
            case STARTED -> Component.literal("▶ RECORDING (10s)").withColor(0x33DDFF);
            case SAVED -> Component.literal("✔ HOLOGRAM SAVED").withColor(0x66AAFF);
        };
        player.sendSystemMessage(msg);

        float pitch = switch (payload.kind()) {
            case RED_3 -> 0.7f;
            case YELLOW_2 -> 0.95f;
            case GREEN_1 -> 1.25f;
            case STARTED -> 1.5f;
            case SAVED -> 1.8f;
        };
        Object rawSound = switch (payload.kind()) {
            case STARTED -> net.minecraft.sounds.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
            case SAVED -> net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP;
            default -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING;
        };
        player.playSound(resolveSound(rawSound), 0.8f, pitch);
    }

    private static net.minecraft.sounds.SoundEvent resolveSound(Object sound) {
        if (sound instanceof net.minecraft.core.Holder<?> holder
                && holder.value() instanceof net.minecraft.sounds.SoundEvent se) {
            return se;
        }
        return (net.minecraft.sounds.SoundEvent) sound;
    }
}
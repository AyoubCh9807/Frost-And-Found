package com.example.examplemod;

import java.util.*;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public class Recorder {
    private static final List<Session> ACTIVE = new ArrayList<>();

    private static class Session {
        ServerPlayer player;
        GlobalPos globe;
        List<Vec3> frames;
        boolean recording;
        int tick;
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(SnowGlobeAction.TYPE, SnowGlobeAction.CODEC,
                (action, context) -> start((ServerPlayer) context.player(), action));
    }

    private static void start(ServerPlayer player, SnowGlobeAction action) {
        if (!player.blockPosition().closerThan(action.pos(), 8)) return;
        // get the data stored on this particular globe
        if (!(player.level().getBlockEntity(action.pos())
                instanceof SnowGlobeBlockEntity globe)) return;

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
            if (s.player.hasDisconnected()) return true;
            Vec3 origin = Vec3.atBottomCenterOf(s.globe.pos());

            if (s.recording) {
                if (s.tick == 0) s.player.sendSystemMessage(Component.literal("Recording!"));
                if (s.tick >= 0) s.frames.add(s.player.position().subtract(origin));
                if (++s.tick < 200) return false;

                // save onto the globe if its still there
                ServerLevel world = event.getServer().getLevel(s.globe.dimension());
                if (world != null && world.getBlockEntity(s.globe.pos())
                        instanceof SnowGlobeBlockEntity globe) {
                    globe.setFrames(s.frames);
                    s.player.sendSystemMessage(Component.literal("Saved."));
                }
                return true;
            }

            ServerLevel level = event.getServer().getLevel(s.globe.dimension());
            if (level == null || s.tick >= s.frames.size()) return true;
            if (s.tick % 2 == 0) {
                Vec3 p = origin.add(s.frames.get(s.tick));
                for (double y = 0.1; y < 1.9; y += 0.3) {
                    level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + y, p.z,
                            2, 0.1, 0.05, 0.1, 0);
                }
            }
            s.tick++;
            return false;
        });
    }
}
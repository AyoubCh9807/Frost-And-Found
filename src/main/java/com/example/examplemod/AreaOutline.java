package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public class AreaOutline {
    private static final DustParticleOptions FROST = new DustParticleOptions(0xFFFFFF, 1.0f);

    public static void draw(ServerLevel level, BlockPos pos, int halfWidth, int halfHeight, int tint) {
        DustParticleOptions edge = new DustParticleOptions(tint & 0xFFFFFF, 1.2f);
        double minX = pos.getX() - halfWidth;
        double maxX = pos.getX() + halfWidth + 1;
        double minY = pos.getY() - halfHeight;
        double maxY = pos.getY() + halfHeight + 1;
        double minZ = pos.getZ() - halfWidth;
        double maxZ = pos.getZ() + halfWidth + 1;
        double ground = pos.getY() + 0.1;

        for (double y : new double[] { minY, ground, maxY }) {
            line(level, edge, new Vec3(minX, y, minZ), new Vec3(maxX, y, minZ));
            line(level, edge, new Vec3(minX, y, maxZ), new Vec3(maxX, y, maxZ));
            line(level, edge, new Vec3(minX, y, minZ), new Vec3(minX, y, maxZ));
            line(level, edge, new Vec3(maxX, y, minZ), new Vec3(maxX, y, maxZ));
        }

        for (double x : new double[] { minX, maxX }) {
            for (double z : new double[] { minZ, maxZ }) {
                line(level, edge, new Vec3(x, minY, z), new Vec3(x, maxY, z));
                spike(level, edge, x, ground, z);
            }
        }
    }

    private static void line(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to) {
        int steps = (int) Math.max(1, Math.min(40, Math.ceil(from.distanceTo(to))));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.lerp(to, (double) i / steps);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    private static void spike(ServerLevel level, ParticleOptions edge, double x, double y, double z) {
        for (int layer = 0; layer < 8; layer++) {
            double height = y + layer * 0.4;
            double radius = 0.5 * (1 - layer / 8.0);
            for (int side = 0; side < 4; side++) {
                double angle = side * Math.PI / 2 + layer * 0.4;
                level.sendParticles(layer < 5 ? edge : FROST,
                        x + Math.cos(angle) * radius, height, z + Math.sin(angle) * radius,
                        1, 0, 0, 0, 0);
            }
        }
        level.sendParticles(ParticleTypes.SNOWFLAKE, x, y + 3.4, z, 2, 0.2, 0.2, 0.2, 0);
    }
}
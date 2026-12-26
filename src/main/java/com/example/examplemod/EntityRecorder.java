package com.example.examplemod;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class EntityRecorder {
    public static List<EntityShot> capture(ServerLevel level, BlockPos globe, int halfWidth, int halfHeight) {
        AABB area = new AABB(
                globe.getX() - halfWidth, globe.getY() - halfHeight, globe.getZ() - halfWidth,
                globe.getX() + halfWidth + 1, globe.getY() + halfHeight + 1, globe.getZ() + halfWidth + 1);
        Vec3 origin = Vec3.atBottomCenterOf(globe);
        List<EntityShot> shots = new ArrayList<>();

        for (Entity e : level.getEntitiesOfClass(Entity.class, area)) {
            float yaw = e.getYRot();
            int extra = 0;
            String variant = "";
            ItemStack item = ItemStack.EMPTY;

            if (e instanceof ItemFrame frame) {
                extra = frame.getDirection().get3DDataValue() * 8 + frame.getRotation();
                item = frame.getItem().copy();
            } else if (e instanceof Painting painting) {
                var art = painting.getVariant().value();
                yaw = painting.getDirection().toYRot();
                extra = art.width() * 100 + art.height();
                variant = art.assetId().getPath();
            } else if (e instanceof ItemEntity dropped) {
                item = dropped.getItem().copy();
            } else if (!(e instanceof PrimedTnt || e instanceof AbstractMinecart
                    || e instanceof AbstractBoat || e instanceof AbstractArrow)) {
                continue; // players, mobs and everything else
            }

            shots.add(new EntityShot(e.getId(), EntityType.getKey(e.getType()).getPath(),
                    e.position().subtract(origin), yaw, e.getXRot(), extra, variant, item));
        }
        return shots;
    }

    // drops entities that just sat there the whole time
    public static List<List<EntityShot>> changedOnly(List<List<EntityShot>> frames) {
        if (frames.isEmpty()) return frames;

        Map<Integer, EntityShot> first = new HashMap<>();
        frames.get(0).forEach(shot -> first.put(shot.id(), shot));
        Set<Integer> changed = new HashSet<>();

        for (List<EntityShot> frame : frames) {
            Set<Integer> here = new HashSet<>();
            for (EntityShot shot : frame) {
                here.add(shot.id());
                EntityShot old = first.get(shot.id());
                if (old == null || old.extra() != shot.extra()
                        || old.pos().distanceToSqr(shot.pos()) > 0.01
                        || !ItemStack.matches(old.item(), shot.item())) {
                    changed.add(shot.id());
                }
            }
            for (Integer id : first.keySet()) {
                if (!here.contains(id)) changed.add(id);
            }
        }

        return frames.stream()
                .map(frame -> frame.stream().filter(shot -> changed.contains(shot.id())).toList())
                .toList();
    }

    public static List<EntityShot> mirror(List<EntityShot> frame) {
        return frame.stream().map(e -> {
            int extra = e.extra();
            if (e.type().endsWith("item_frame")) {
                int side = extra / 8; // 4 should be west and 5 is east
                if (side >= 4) extra = (9 - side) * 8 + extra % 8;
            }
            return new EntityShot(e.id(), e.type(), new Vec3(-e.pos().x, e.pos().y, e.pos().z),
                    -e.yaw(), e.pitch(), extra, e.variant(), e.item());
        }).toList();
    }
}
package com.example.examplemod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public class GhostEntityRenderer {
    private record Ghosts(Map<Integer, EntityShot> before, SnowGlobeEntitySync now, long time) {}

    private static final Map<BlockPos, Ghosts> SHOWN = new HashMap<>();
    private static final int FULL_BRIGHT = 0xF000F0;

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(SnowGlobeEntitySync.TYPE, (data, context) -> {
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            Map<Integer, EntityShot> before = new HashMap<>();
            Ghosts old = SHOWN.get(data.globe());
            if (old != null) old.now().entities().forEach(e -> before.put(e.id(), e));
            SHOWN.put(data.globe(), new Ghosts(before, data, level.getGameTime()));
        });
    }

    @SubscribeEvent
    public static void draw(SubmitCustomGeometryEvent event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) {
            SHOWN.clear();
            return;
        }
        SHOWN.values().removeIf(g -> Math.abs(level.getGameTime() - g.time()) > 2);

        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();

        for (var entry : SHOWN.entrySet()) {
            Ghosts g = entry.getValue();
            BlockPos globe = entry.getKey();
            int c = g.now().color();
            int color = ARGB.color(ARGB.alpha(c), (ARGB.red(c) + 255) / 2,
                    (ARGB.green(c) + 255) / 2, (ARGB.blue(c) + 255) / 2);

            for (EntityShot e : g.now().entities()) {
                EntityShot old = g.before().getOrDefault(e.id(), e);
                var at = old.pos().lerp(e.pos(), partial);

                pose.pushPose();
                // positions are relative to the middle of the globe floor
                pose.translate(globe.getX() + 0.5 + at.x - camera.x,
                        globe.getY() + at.y - camera.y,
                        globe.getZ() + 0.5 + at.z - camera.z);
                drawEntity(event, pose, e, color);
                pose.popPose();
            }
        }
    }

    private static void drawEntity(SubmitCustomGeometryEvent event, PoseStack pose,
            EntityShot e, int color) {
        String type = e.type();

        if (type.equals("tnt")) {
            pose.translate(-0.5, 0, -0.5);
            drawBlock(event, pose, Blocks.TNT.defaultBlockState(), color);
        } else if (type.equals("painting")) {
            drawPainting(event, pose, e, color);
        } else if (type.endsWith("item_frame")) {
            drawFrame(event, pose, e, color);
        } else if (type.equals("item")) {
            drawDropped(event, pose, e.item(), color);
        } else if (type.endsWith("minecart")) {
            pose.translate(0, 0.375, 0);
            rotateY(pose, 180 - e.yaw());
            pose.scale(-1, -1, 1);
            drawModel(event, pose, ModelLayers.MINECART, color,
                    texture("entity/minecart/minecart", "entity/minecart"));
        } else if (type.contains("boat") || type.contains("raft")) {
            pose.translate(0, 0.375, 0);
            rotateY(pose, 180 - e.yaw());
            pose.scale(-1, -1, 1);
            rotateY(pose, 90);
            String wood = type.replace("_chest_boat", "").replace("_boat", "");
            String folder = type.contains("chest") ? "entity/chest_boat/" : "entity/boat/";
            drawModel(event, pose, ModelLayers.OAK_BOAT, color,
                    texture(folder + wood, folder + "oak"));
        } else {
            rotateY(pose, e.yaw() - 90);
            pose.mulPose(new Matrix4f().rotationZ(e.pitch() * Mth.DEG_TO_RAD));
            drawModel(event, pose, ModelLayers.ARROW, color,
                    texture("entity/projectiles/arrow", "entity/arrow"));
        }
    }

    private static void rotateY(PoseStack pose, float degrees) {
        pose.mulPose(new Matrix4f().rotationY(degrees * Mth.DEG_TO_RAD));
    }

    private static Identifier texture(String path, String fallback) {
        Identifier id = Identifier.withDefaultNamespace("textures/" + path + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(id).isPresent()) return id;
        return Identifier.withDefaultNamespace("textures/" + fallback + ".png");
    }

    private static void drawModel(SubmitCustomGeometryEvent event, PoseStack pose,
            ModelLayerLocation layer, int color, Identifier skin) {
        ModelPart part = Minecraft.getInstance().getEntityModels().bakeLayer(layer);
        event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(skin),
                (matrix, buffer) -> {
                    PoseStack stack = new PoseStack();
                    stack.last().set(matrix);
                    part.render(stack, buffer, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
                });
    }

    private static void drawBlock(SubmitCustomGeometryEvent event, PoseStack pose,
            BlockState state, int color) {
        var mc = Minecraft.getInstance();
        List<BlockStateModelPart> parts = new ArrayList<>();
        mc.getModelManager().getBlockStateModelSet().get(state)
                .collectParts(mc.level, BlockPos.ZERO, state, RandomSource.create(42L), parts);
        List<BakedQuad> quads = new ArrayList<>();
        for (BlockStateModelPart part : parts) {
            for (Direction side : Direction.values()) {
                quads.addAll(part.getQuads(side));
            }
            quads.addAll(part.getQuads(null));
        }

        event.getSubmitNodeCollector().submitCustomGeometry(pose,
                RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS),
                (matrix, buffer) -> {
                    QuadInstance paint = new QuadInstance();
                    paint.setColor(color);
                    paint.setLightCoords(FULL_BRIGHT);
                    paint.setOverlayCoords(OverlayTexture.NO_OVERLAY);
                    for (BakedQuad quad : quads) {
                        buffer.putBakedQuad(matrix, quad, paint);
                    }
                });
    }

    private static void drawPainting(SubmitCustomGeometryEvent event, PoseStack pose,
            EntityShot e, int color) {
        float w = (e.extra() / 100) / 2f;
        float h = (e.extra() % 100) / 2f;
        rotateY(pose, -e.yaw());

        event.getSubmitNodeCollector().submitCustomGeometry(pose,
                RenderTypes.entityTranslucent(texture("painting/" + e.variant(), "painting/kebab")),
                (matrix, buffer) -> face(buffer, matrix, color, Direction.SOUTH,
                        new float[][] {{-w, h, 0.035f}, {-w, -h, 0.035f}, {w, -h, 0.035f}, {w, h, 0.035f}}));
    }

    private static void drawFrame(SubmitCustomGeometryEvent event, PoseStack pose,
            EntityShot e, int color) {
        Direction facing = Direction.from3DDataValue(e.extra() / 8);
        if (facing == Direction.UP) {
            pose.mulPose(new Matrix4f().rotationX(-90 * Mth.DEG_TO_RAD));
        } else if (facing == Direction.DOWN) {
            pose.mulPose(new Matrix4f().rotationX(90 * Mth.DEG_TO_RAD));
        } else {
            rotateY(pose, -facing.toYRot());
        }

        String back = e.type().startsWith("glow") ? "block/glow_item_frame" : "block/item_frame";
        box(event, pose, texture(back, "block/item_frame"), color, -5, -5, -0.5f, 5, 5, 0);
        Identifier wood = texture("block/birch_planks", "block/oak_planks");
        box(event, pose, wood, color, -6, -6, -0.5f, -5, 6, 0.5f);
        box(event, pose, wood, color, 5, -6, -0.5f, 6, 6, 0.5f);
        box(event, pose, wood, color, -5, -6, -0.5f, 5, -5, 0.5f);
        box(event, pose, wood, color, -5, 5, -0.5f, 5, 6, 0.5f);

        if (!e.item().isEmpty()) {
            pose.translate(0, 0, 0.03f);
            pose.mulPose(new Matrix4f().rotationZ((e.extra() % 8) * 45 * Mth.DEG_TO_RAD));
            pose.scale(0.5f, 0.5f, 0.5f);
            solidItem(event, pose, e.item(), ItemDisplayContext.FIXED);
        }
    }

    private static void drawDropped(SubmitCustomGeometryEvent event, PoseStack pose,
            ItemStack item, int color) {
        if (item.isEmpty()) return;

        if (item.getItem() instanceof BlockItem blockItem) {
            pose.pushPose();
            pose.scale(0.25f, 0.25f, 0.25f);
            pose.translate(-0.5, 0.4, -0.5);
            drawBlock(event, pose, blockItem.getBlock().defaultBlockState(), color);
            pose.popPose();
            return;
        }

        Identifier key = BuiltInRegistries.ITEM.getKey(item.getItem());
        Identifier flat = Identifier.fromNamespaceAndPath(key.getNamespace(),
                "textures/item/" + key.getPath() + ".png");

        // face the camera
        rotateY(pose, -Minecraft.getInstance().player.getYRot() + 180);
        pose.translate(0, 0.25, 0);

        if (Minecraft.getInstance().getResourceManager().getResource(flat).isEmpty()) {
            pose.scale(0.5f, 0.5f, 0.5f);
            solidItem(event, pose, item, ItemDisplayContext.FIXED);
            return;
        }
        event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(flat),
                (matrix, buffer) -> face(buffer, matrix, color, Direction.SOUTH, new float[][] {
                        {-0.25f, 0.25f, 0}, {-0.25f, -0.25f, 0}, {0.25f, -0.25f, 0}, {0.25f, 0.25f, 0}}));
    }

    private static void solidItem(SubmitCustomGeometryEvent event, PoseStack pose,
            ItemStack item, ItemDisplayContext context) {
        var mc = Minecraft.getInstance();
        ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, item, context, mc.level, null, 0);
        state.submit(pose, event.getSubmitNodeCollector(), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }

    // a box that is measured in pixels
    private static void box(SubmitCustomGeometryEvent event, PoseStack pose, Identifier skin, int color,
            float x0, float y0, float z0, float x1, float y1, float z1) {
        float a = x0 / 16, b = y0 / 16, c = z0 / 16, d = x1 / 16, f = y1 / 16, g = z1 / 16;

        event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(skin),
                (matrix, buffer) -> {
                    face(buffer, matrix, color, Direction.DOWN, new float[][] {{a, b, c}, {d, b, c}, {d, b, g}, {a, b, g}});
                    face(buffer, matrix, color, Direction.UP, new float[][] {{a, f, c}, {a, f, g}, {d, f, g}, {d, f, c}});
                    face(buffer, matrix, color, Direction.NORTH, new float[][] {{d, f, c}, {d, b, c}, {a, b, c}, {a, f, c}});
                    face(buffer, matrix, color, Direction.SOUTH, new float[][] {{a, f, g}, {a, b, g}, {d, b, g}, {d, f, g}});
                    face(buffer, matrix, color, Direction.WEST, new float[][] {{a, f, c}, {a, b, c}, {a, b, g}, {a, f, g}});
                    face(buffer, matrix, color, Direction.EAST, new float[][] {{d, f, g}, {d, b, g}, {d, b, c}, {d, f, c}});
                });
    }

    private static void face(VertexConsumer buffer, PoseStack.Pose matrix, int color,
            Direction side, float[][] corners) {
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int i = 0; i < 4; i++) {
            buffer.addVertex(matrix, corners[i][0], corners[i][1], corners[i][2])
                    .setColor(color)
                    .setUv(uv[i][0], uv[i][1])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(FULL_BRIGHT)
                    .setNormal(matrix, side.getStepX(), side.getStepY(), side.getStepZ());
        }
    }
}
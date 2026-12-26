package com.example.examplemod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public class GhostRenderer {
    private record Ghosts(SnowGlobeGhostSync data, long expires) {}

    private static final Map<BlockPos, Ghosts> SHOWN = new HashMap<>();
    private static final int FULL_BRIGHT = 0xF000F0;

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(SnowGlobeGhostSync.TYPE, (data, context) -> {
            var level = Minecraft.getInstance().level;
            if (level != null) {
                SHOWN.put(data.globe(), new Ghosts(data, level.getGameTime() + 8));
            }
        });
    }

    @SubscribeEvent
    public static void draw(SubmitCustomGeometryEvent event) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            SHOWN.clear();
            return;
        }
        SHOWN.values().removeIf(g -> level.getGameTime() > g.expires());

        var camera = event.getLevelRenderState().cameraRenderState.pos;
        var models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        var blockColors = Minecraft.getInstance().getBlockColors();
        PoseStack pose = event.getPoseStack();

        for (Ghosts g : SHOWN.values()) {
            // blend the globe's tint halfway to white so textures stay readable
            int color = g.data().color();
            int tint = ARGB.color(ARGB.alpha(color),
                    (ARGB.red(color) + 255) / 2,
                    (ARGB.green(color) + 255) / 2,
                    (ARGB.blue(color) + 255) / 2);

            for (int i = 0; i < g.data().blocks().size(); i++) {
                BlockPos pos = g.data().blocks().get(i);
                var state = g.data().states().get(i);

                // liquids have no block model so we draw them separately
                if (state.getBlock() instanceof LiquidBlock) {
                    drawLiquid(event, g.data(), pos, state, tint);
                    continue;
                }

                // gather the faces for the model of this block
                List<BlockStateModelPart> parts = new ArrayList<>();
                models.get(state).collectParts(level, pos, state, RandomSource.create(42L), parts);
                List<BakedQuad> quads = new ArrayList<>();
                for (BlockStateModelPart part : parts) {
                    for (Direction side : Direction.values()) {
                        quads.addAll(part.getQuads(side));
                    }
                    quads.addAll(part.getQuads(null));
                }

                // grass, leaves and so on get their colour from the biome
                var sources = blockColors.getTintSources(state);
                int[] biome = new int[sources.size()];
                for (int t = 0; t < biome.length; t++) {
                    biome[t] = sources.get(t).colorInWorld(state, level, pos);
                }

                pose.pushPose();
                // positions are drawn relatively to the camera
                pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
                // a little bigger, so it doesn't glitch against a real block
                pose.translate(-0.0025, -0.0025, -0.0025);
                pose.scale(1.005f, 1.005f, 1.005f);

                        // also as long as this works I DONT CARE IF ITS DEPRECATED
                event.getSubmitNodeCollector().submitCustomGeometry(pose,
                        RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS),
                        (matrix, buffer) -> {
                            QuadInstance paint = new QuadInstance();
                            paint.setLightCoords(FULL_BRIGHT);
                            paint.setOverlayCoords(OverlayTexture.NO_OVERLAY);

                            for (BakedQuad quad : quads) {
                                int index = quad.materialInfo().tintIndex();
                                int faceColor = tint;
                                if (index >= 0 && index < biome.length) {
                                    faceColor = ARGB.multiply(tint, ARGB.opaque(biome[index]));
                                }
                                paint.setColor(faceColor);
                                buffer.putBakedQuad(matrix, quad, paint);
                            }
                        });
                pose.popPose();
            }
        }
    }

    private static void drawLiquid(SubmitCustomGeometryEvent event, SnowGlobeGhostSync data,
            BlockPos pos, BlockState state, int tint) {
        var level = Minecraft.getInstance().level;
        var fluid = state.getFluidState();
        var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid);
        var sprite = model.stillMaterial().sprite();

        // water is coloured by the biome
        int color = tint;
        if (model.tintSource() != null) {
            color = ARGB.multiply(tint,
                    ARGB.opaque(model.tintSource().colorInWorld(state, level, pos)));
        }
        int faceColor = color;

        // don't draw faces between two ghost cells of the same liquid
        List<Direction> sides = new ArrayList<>();
        for (Direction side : Direction.values()) {
            int other = data.blocks().indexOf(pos.relative(side));
            if (other < 0 || data.states().get(other).getBlock() != state.getBlock()) {
                sides.add(side);
            }
        }

        // surface height, should be full if there is more of that liquid on top
        float h = sides.contains(Direction.UP) ? fluid.getOwnHeight() : 1f;

        var camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        // a little bigger, so it doesn't glitch against real liquid
        pose.translate(-0.002, -0.002, -0.002);
        pose.scale(1.004f, 1.004f, 1.004f);

        event.getSubmitNodeCollector().submitCustomGeometry(pose,
                RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS),
                (matrix, buffer) -> {
                    float u0 = sprite.getU0(), u1 = sprite.getU1();
                    float v0 = sprite.getV0(), v1 = sprite.getV1();

                    for (Direction side : sides) {
                        // the four corners of this face, as in x, y, z
                        float[][] c = switch (side) {
                            case DOWN -> new float[][] {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}};
                            case UP -> new float[][] {{0, h, 0}, {0, h, 1}, {1, h, 1}, {1, h, 0}};
                            case NORTH -> new float[][] {{1, h, 0}, {1, 0, 0}, {0, 0, 0}, {0, h, 0}};
                            case SOUTH -> new float[][] {{0, h, 1}, {0, 0, 1}, {1, 0, 1}, {1, h, 1}};
                            case WEST -> new float[][] {{0, h, 0}, {0, 0, 0}, {0, 0, 1}, {0, h, 1}};
                            case EAST -> new float[][] {{1, h, 1}, {1, 0, 1}, {1, 0, 0}, {1, h, 0}};
                        };
                        float[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};

                        for (int i = 0; i < 4; i++) {
                            buffer.addVertex(matrix, c[i][0], c[i][1], c[i][2])
                                    .setColor(faceColor)
                                    .setUv(uv[i][0], uv[i][1])
                                    .setOverlay(OverlayTexture.NO_OVERLAY)
                                    .setLight(FULL_BRIGHT)
                                    .setNormal(matrix, side.getStepX(), side.getStepY(), side.getStepZ());
                        }
                    }
                });
        pose.popPose();
    }
}
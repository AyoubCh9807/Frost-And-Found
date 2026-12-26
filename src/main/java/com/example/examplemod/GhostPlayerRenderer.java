package com.example.examplemod;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public class GhostPlayerRenderer {
    private record Ghost(SnowGlobePlayerSync before, SnowGlobePlayerSync now, long time) {}

    private static final Map<BlockPos, Ghost> SHOWN = new HashMap<>();
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final Identifier STEVE =
            Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");
    private static PlayerModel model;

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(SnowGlobePlayerSync.TYPE, (data, context) -> {
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            Ghost old = SHOWN.get(data.globe());
            boolean close = old != null && old.now().pos().distanceToSqr(data.pos()) < 4;
            SHOWN.put(data.globe(), new Ghost(close ? old.now() : data, data, level.getGameTime()));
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
        if (model == null) {
            model = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        }

        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();

        for (Ghost g : SHOWN.values()) {
            SnowGlobePlayerSync data = g.now();
            var at = g.before().pos().lerp(data.pos(), partial);
            float yaw = Mth.rotLerp(partial, g.before().yaw(), data.yaw());
            int color = ARGB.color(ARGB.alpha(data.color()),
                    (ARGB.red(data.color()) + 255) / 2,
                    (ARGB.green(data.color()) + 255) / 2,
                    (ARGB.blue(data.color()) + 255) / 2);

            pose.pushPose();
            pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
pose.mulPose(new Matrix4f().rotationY((180 - yaw) * Mth.DEG_TO_RAD));
            // this seemed to work so
            pose.scale(-0.9375f, -0.9375f, 0.9375f);
            pose.translate(0, -1.501f, 0);

            event.getSubmitNodeCollector().submitCustomGeometry(pose,
                    RenderTypes.entityTranslucent(STEVE),
                    (matrix, buffer) -> {
                        position(data);
                        PoseStack stack = new PoseStack();
                        stack.last().set(matrix);
                        model.root().render(stack, buffer, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
                    });

            position(data);
            drawItem(pose, event.getSubmitNodeCollector(), data.mainHand(), false);
            drawItem(pose, event.getSubmitNodeCollector(), data.offHand(), true);
            pose.popPose();
        }
    }

    private static void position(SnowGlobePlayerSync data) {
        model.resetPose();
        model.head.xRot = data.pitch() * Mth.DEG_TO_RAD;

        float lift = 0;
        if (data.swing() >= 0) {
            lift = Mth.sin((float) (Math.min(1.0, (data.swing() + 1) / 6.0) * Math.PI)) * 90;
        }
        float held = data.mainHand().isEmpty() ? 0 : 18;
        model.rightArm.xRot = -(held + lift) * Mth.DEG_TO_RAD;
        model.leftArm.xRot = data.offHand().isEmpty() ? 0 : -18 * Mth.DEG_TO_RAD;

        if (data.crouching()) {
            model.body.xRot = 0.5f;
            model.rightArm.xRot += 0.4f;
            model.leftArm.xRot += 0.4f;
            model.head.y += 4.2f;
            model.body.y += 3.2f;
            model.rightArm.y += 3.2f;
            model.leftArm.y += 3.2f;
            model.rightLeg.z += 4;
            model.leftLeg.z += 4;
        }
    }

    private static void drawItem(PoseStack pose, SubmitNodeCollector collector,
            ItemStack item, boolean left) {
        if (item.isEmpty()) return;
        var mc = Minecraft.getInstance();
        ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, item,
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                        : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                mc.level, null, 0);

        pose.pushPose();
        (left ? model.leftArm : model.rightArm).translateAndRotate(pose);
pose.mulPose(new Matrix4f().rotationX(-90 * Mth.DEG_TO_RAD));
pose.mulPose(new Matrix4f().rotationY(180 * Mth.DEG_TO_RAD));
        pose.translate((left ? -1 : 1) / 16f, 0.125f, -0.625f);
        state.submit(pose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
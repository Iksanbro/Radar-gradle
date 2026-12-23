package com.radar.bathhouse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.radar.bathhouse.climate.Thermometer;
import com.radar.bathhouse.network.ReadingPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** What the hand thermometer has read stays on the block for a few seconds, so that one can compare several of them. */
final class ReadingLabels {
    private static final int LIFE = 100;
    private static final int FADE = 15;
    private static final int MOST = 6;
    private static final double FAR = 24.0;
    private static final float SCALE = 0.02F;
    private static final List<Label> LABELS = new ArrayList<>();

    private record Label(ReadingPayload reading, Vec3 at, Component text, int color, long start) {
    }

    private ReadingLabels() {
    }

    static void show(ReadingPayload reading) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        LABELS.removeIf(label -> label.reading().pos().equals(reading.pos()));
        if (LABELS.size() >= MOST) {
            LABELS.removeFirst();
        }
        Direction side = reading.side();
        Vec3 at = Vec3.atCenterOf(reading.pos()).add(side.getStepX() * 0.62, side.getStepY() * 0.62 + (side.getAxis().isHorizontal() ? 0.2 : 0.1), side.getStepZ() * 0.62);
        LABELS.add(new Label(reading, at, Component.translatable("bathhouse.thermometer.degrees", reading.temperature()),
                Thermometer.Feel.of(reading.temperature()).color(), level.getGameTime()));
    }

    static void render(RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LABELS.isEmpty()) {
            return;
        }
        if (level == null) {
            LABELS.clear();
            return;
        }
        long now = level.getGameTime();
        LABELS.removeIf(label -> now - label.start() >= LIFE || now < label.start());
        Vec3 eye = event.getCamera().getPosition();
        Font font = Minecraft.getInstance().font;
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack pose = new PoseStack();
        for (Label label : LABELS) {
            if (label.at().distanceToSqr(eye) > FAR * FAR) {
                continue;
            }
            float age = now - label.start() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
            float visible = Mth.clamp(Math.min(age / 3.0F, (LIFE - age) / FADE), 0.0F, 1.0F);
            int alpha = Mth.ceil(visible * 255.0F);
            if (alpha < 8) {
                continue; // the font takes a tiny alpha for "opaque"
            }
            pose.pushPose();
            pose.translate(label.at().x - eye.x, label.at().y - eye.y + Math.min(1.0F, age / 6.0F) * 0.06F, label.at().z - eye.z);
            pose.mulPose(event.getCamera().rotation());
            pose.scale(SCALE, -SCALE, SCALE);
            int width = font.width(label.text()) - 1;
            float left = -width / 2.0F;
            // the plate first and by itself: nothing tells which of the two lies in front when one looks through walls
            VertexConsumer plate = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
            quad(plate, pose, left - 3.0F, -7.0F, left + width + 3.0F, 6.0F, FastColor.ARGB32.color((int) (visible * 170.0F), 0x14100E));
            quad(plate, pose, left - 3.0F, 6.0F, left + width + 3.0F, 7.0F, FastColor.ARGB32.color(alpha, label.color()));
            buffers.endBatch();
            font.drawInBatch(label.text(), left, -4.0F, FastColor.ARGB32.color(alpha, label.color()), false,
                    pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
            buffers.endBatch();
            pose.popPose();
        }
    }

    private static void quad(VertexConsumer buffer, PoseStack pose, float x0, float y0, float x1, float y1, int color) {
        for (float[] at : new float[][]{{x0, y0}, {x0, y1}, {x1, y1}, {x1, y0}}) {
            buffer.addVertex(pose.last(), at[0], at[1], 0.0F).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        }
    }
}

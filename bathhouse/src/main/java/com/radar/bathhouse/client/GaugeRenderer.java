package com.radar.bathhouse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.GaugeReading;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The scales and needles of the gauge, the numbers on its plates and the red lamp that warns of fumes. The rest is the block's model. */
final class GaugeRenderer implements BlockEntityRenderer<BathGaugeBlockEntity> {
    private static final RenderType PLAIN = RenderType.entitySolid(ResourceLocation.withDefaultNamespace("textures/misc/white.png"));
    /** Centres of the two dials and of the plates below them, in pixels of the block; see bath_gauge() in tools/gen_models.py. */
    private static final float[] DIAL_X = {4.25F, 11.75F};
    private static final float DIAL_Y = 10.5F;
    private static final float PLATE_Y = 4.2F;
    /** Heights above the wall, in pixels. */
    private static final float DIAL_Z = 1.3F;
    private static final float PLATE_Z = 1.3F;
    private static final float[] FULL_SCALE = {120.0F, 100.0F};
    private static final String[] UNITS = {"°", "%"};
    private static final int[] INKS = {0xFF7A1710, 0xFF17406F};
    private static final int[] NEEDLES = {0xFFC02A1E, 0xFF2B62B0};
    private static final int HUB = 0xFF3A3532;
    private static final int MARK = 0xFF55504C;
    /** Needles go from here clockwise to the same angle on the other side. */
    private static final float START = -135.0F;
    private static final float TEXT_SCALE = 0.27F;
    /** One can read the gauge in a dark bath. */
    private static final int LEAST_LIGHT = 9;
    private static final int BLINK_TICKS = 10;
    /** What is printed on the two dials. */
    private static final List<List<Mark>> SCALES = List.of(
            scale(FULL_SCALE[0], BathType::minTemperature, BathType::maxTemperature), scale(FULL_SCALE[1], BathType::minHumidity, BathType::maxHumidity));

    private final Font font;

    /** A flat piece of a scale: four corners, x and y in turn. */
    private record Mark(float[] corners, int color) {
    }

    GaugeRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(BathGaugeBlockEntity gauge, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = gauge.getBlockState().getValue(BathGaugeBlock.FACING);
        GaugeReading reading = gauge.reading();
        int light = LightTexture.pack(Math.max(LightTexture.block(packedLight), LEAST_LIGHT), LightTexture.sky(packedLight));

        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5F, -0.5F, -0.5F);
        pose.scale(1 / 16.0F, 1 / 16.0F, 1 / 16.0F); // from here on: pixels, x to the right, y up, z away from the wall

        for (int i = 0; i < 2; i++) {
            float share = Mth.clamp(gauge.needle(i, partialTick) / FULL_SCALE[i], -0.02F, 1.02F);
            pose.pushPose();
            pose.translate(DIAL_X[i], DIAL_Y, DIAL_Z);
            VertexConsumer buffer = buffers.getBuffer(PLAIN);
            for (Mark mark : SCALES.get(i)) {
                float[] at = mark.corners();
                float z = mark.color() == MARK ? 0.07F : 0.04F;
                quad(pose.last(), buffer, mark.color(), light, 0, 0, 1, at[0], at[1], z, at[2], at[3], z, at[4], at[5], z, at[6], at[7], z);
            }
            pose.mulPose(Axis.ZP.rotationDegrees(-angle(share)));
            box(pose.last(), buffer, -0.2F, -0.8F, 0.1F, 0.2F, 2.15F, 0.35F, NEEDLES[i], light);
            box(pose.last(), buffer, -0.4F, -0.4F, 0.0F, 0.4F, 0.4F, 0.55F, HUB, light);
            pose.popPose();
        }

        if (reading.monoxide() >= GaugeReading.FUMES / 2) {
            boolean on = !reading.fumes() || gauge.getLevel() == null || gauge.getLevel().getGameTime() / BLINK_TICKS % 2 == 0;
            box(pose.last(), buffers.getBuffer(PLAIN), 7.1F, 12.9F, 1.0F, 8.9F, 14.7F, 1.95F,
                    !reading.fumes() ? 0xFFE8A531 : on ? 0xFFFF3B25 : 0xFF6E1A14, on ? LightTexture.FULL_BRIGHT : light);
        }

        for (int i = 0; i < 2; i++) {
            String text = (i == 0 ? reading.temperature() : reading.humidity()) + UNITS[i];
            pose.pushPose();
            pose.translate(DIAL_X[i], PLATE_Y, PLATE_Z + 0.05F);
            pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
            font.drawInBatch(text, -(font.width(text) - 1) / 2.0F, -3.5F, INKS[i], false, pose.last().pose(), buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, light);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Where a share of the full scale is on a dial: degrees clockwise from the top. */
    private static float angle(float share) {
        return START - 2.0F * START * share;
    }

    /** The range of every kind of bath in its own colour, the same on both dials, and a mark for every twenty degrees or percent. */
    private static List<Mark> scale(float full, ToIntFunction<BathType> min, ToIntFunction<BathType> max) {
        List<Mark> marks = new ArrayList<>();
        for (BathType type : BathType.values()) {
            float from = angle(min.applyAsInt(type) / full);
            float to = angle(max.applyAsInt(type) / full);
            int steps = Math.max(1, Math.round((to - from) / 9.0F));
            int color = switch (type) {
                case MIST -> 0xFF35AFC4;
                case STEAM -> 0xFFEBAA32;
                case EMBER -> 0xFFCC3B2C;
            };
            for (int i = 0; i < steps; i++) {
                marks.add(arc(Mth.lerp((float) i / steps, from, to), Mth.lerp((i + 1.0F) / steps, from, to), 1.7F, 2.5F, color));
            }
        }
        for (float at = 0.0F; at <= full; at += 20.0F) {
            marks.add(arc(angle(at / full) - 3.0F, angle(at / full) + 3.0F, 2.0F, 2.55F, MARK));
        }
        return marks;
    }

    private static Mark arc(float from, float to, float inner, float outer, int color) {
        float x0 = Mth.sin(from * Mth.DEG_TO_RAD);
        float y0 = Mth.cos(from * Mth.DEG_TO_RAD);
        float x1 = Mth.sin(to * Mth.DEG_TO_RAD);
        float y1 = Mth.cos(to * Mth.DEG_TO_RAD);
        return new Mark(new float[]{x0 * inner, y0 * inner, x1 * inner, y1 * inner, x1 * outer, y1 * outer, x0 * outer, y0 * outer}, color);
    }

    /** A box of one colour, open towards the wall. */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
        quad(pose, buffer, color, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(pose, buffer, color, light, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        quad(pose, buffer, color, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(pose, buffer, color, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        quad(pose, buffer, color, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, int light, float nx, float ny, float nz, float... corners) {
        for (int i = 0; i < 12; i += 3) {
            buffer.addVertex(pose, corners[i], corners[i + 1], corners[i + 2])
                    .setColor(color)
                    .setUv(i == 0 || i == 9 ? 0 : 1, i < 6 ? 1 : 0)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
        }
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}

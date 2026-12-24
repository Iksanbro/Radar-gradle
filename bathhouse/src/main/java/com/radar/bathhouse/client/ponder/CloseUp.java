package com.radar.bathhouse.client.ponder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.radar.bathhouse.board.BathBoardBlock;
import com.radar.bathhouse.board.BathBoardBlockEntity;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.AnimatedOverlayElementBase;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * The board of a scene once more, from the front and large enough to read, in the free space to the left of the scene. Where the
 * window is small, it stands in front of the bare end of the wall there.
 */
final class CloseUp extends AnimatedOverlayElementBase {
    private static final float FADE_PER_TICK = 0.125F;
    private static final int MARGIN = 14;
    /** How far a scene of scale 1 reaches to the left of the middle, and how much of that is nothing but wall. */
    private static final float SCENE = 107.0F;
    private static final float BARE_WALL = 38.0F;
    private static final int NARROWEST = 60;
    private static final int WIDEST = 170;
    /** Its middle, as a share of the height of the screen, but always below Ponder's own button there. */
    private static final float HEIGHT = 0.42F;
    private static final int BUTTON = 108;
    /** In front of everything in the scene. */
    private static final float DEPTH = 500.0F;

    private final BlockPos pos;
    private final float scale;

    /** @param scale that of the scene */
    CloseUp(BlockPos pos, float scale) {
        this.pos = pos;
        this.scale = scale;
    }

    @Override
    public void tick(PonderScene scene) {
        setFade(Math.min(1.0F, fade.getValue() + FADE_PER_TICK));
    }

    @Override
    public void render(PonderScene scene, PonderUI screen, GuiGraphics graphics, float partialTicks, float fade) {
        if (fade <= 0.0F || !(scene.getWorld().getBlockEntity(pos) instanceof BathBoardBlockEntity board)) {
            return;
        }
        float free = screen.width / 2.0F - SCENE * scale - MARGIN;
        float width = Mth.clamp(free + BARE_WALL * scale, NARROWEST, WIDEST);
        float x = MARGIN + Math.max(free, width) / 2.0F;
        float y = Math.max(screen.height * HEIGHT, BUTTON + width / 4.0F);
        float grown = 1.0F - (1.0F - fade) * (1.0F - fade);
        float block = width / 2.0F * grown;
        Direction facing = board.getBlockState().getValue(BathBoardBlock.FACING);
        Direction right = facing.getCounterClockWise();

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, DEPTH);
        pose.scale(block, -block, block);
        pose.mulPose(Axis.YP.rotationDegrees(facing.toYRot()));
        // The middle of both halves comes to where the pose is now.
        pose.translate(-0.5F - right.getStepX() * 0.5F, -0.5F, -0.5F - right.getStepZ() * 0.5F);
        graphics.flush();
        half(scene, pos, pose, graphics);
        pose.pushPose();
        pose.translate(right.getStepX(), 0.0F, right.getStepZ());
        half(scene, pos.relative(right), pose, graphics);
        pose.popPose();
        BlockEntityRenderer<BathBoardBlockEntity> writing = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(board);
        if (writing != null) {
            writing.render(board, partialTicks, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        graphics.flush();
        pose.popPose();
    }

    private static void half(PonderScene scene, BlockPos pos, PoseStack pose, GuiGraphics graphics) {
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(scene.getWorld().getBlockState(pos), pose, graphics.bufferSource(),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }
}

package com.radar.bathhouse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.radar.bathhouse.clue.Clue;
import com.radar.bathhouse.network.CluesPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What there is to say about a bath, seen by whoever has just tapped the gauge: the blocks in question shimmer in the
 * colour of the remark, and the remark hangs over them on a string.
 * <p>Labels have the same size on the screen wherever they hang, and make room for each other and for the instrument: the
 * layout is done in the plane one block in front of the eye, x to the right and y up.</p>
 */
final class ClueLabels {
    private static final int LIFE = 260;
    private static final int FADE = 20;
    /** The next label comes up so many ticks after the one before it. */
    private static final int STAGGER = 3;
    private static final double FAR = 24.0;
    /** How large the letters are, compared with those of the interface. */
    private static final double SIZE = 0.6;
    private static final int TEXT_WIDTH = 126;
    private static final int LINE = 10;
    private static final int SIGN = 11;
    private static final int PADDING = 4;
    /** The string between a label and its block, the space between two labels and the one to the edge of the screen, in pixels of the font. */
    private static final float STRING = 7.0F;
    private static final float SPACE = 3.0F;
    private static final float MARGIN = 6.0F;
    /** An instrument that takes up more of the screen than this may be covered. */
    private static final float HUGE = 0.45F;
    private static final int PLATE = 0x17110D;
    private static final int INK = 0xF6EFE2;
    /** Outlines stand this far off the blocks. */
    private static final float OFF = 0.006F;
    private static final float EDGE = 0.045F;

    private static final List<Label> LABELS = new ArrayList<>();
    private static BlockPos origin = BlockPos.ZERO;
    private static long lastFrame;

    /** Part of the screen. */
    private record Area(float left, float bottom, float right, float top) {
        private boolean overlaps(float left, float bottom, float right, float top) {
            return left < this.right && this.left < right && bottom < this.top && this.bottom < top;
        }
    }

    private static final class Label {
        private final Clue clue;
        private final List<FormattedCharSequence> lines;
        private final int width;
        private final int height;
        private final long start;
        /** Where its lower left corner is, seen from the place it hangs at; NaN: nowhere yet. */
        private float x = Float.NaN;
        private float y;
        /** The place it hangs at, in this frame. */
        private boolean seen;
        private float atX;
        private float atY;

        private Label(Clue clue, Font font, long start) {
            this.clue = clue;
            this.lines = font.split(clue.text(), TEXT_WIDTH);
            this.width = SIGN + lines.stream().mapToInt(font::width).max().orElse(0) + 2 * PADDING;
            this.height = lines.size() * LINE + 2 * PADDING - 2;
            this.start = start;
        }

        private float visible(float now) {
            float age = now - start;
            return seen ? Mth.clamp(Math.min(age / 5.0F, (LIFE - age) / FADE), 0.0F, 1.0F) : 0.0F;
        }
    }

    private ClueLabels() {
    }

    static void show(CluesPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Map<BlockPos, Label> before = new HashMap<>();
        LABELS.forEach(label -> before.putIfAbsent(label.clue.pos(), label));
        boolean again = !LABELS.isEmpty() && origin.equals(payload.origin());
        LABELS.clear();
        origin = payload.origin();
        long now = minecraft.level.getGameTime();
        for (int i = 0; i < payload.clues().size(); i++) {
            Label label = new Label(payload.clues().get(i), minecraft.font, again ? now - FADE : now + (long) i * STAGGER);
            Label old = before.remove(label.clue.pos());
            if (old != null) {
                label.x = old.x;
                label.y = old.y;
            }
            LABELS.add(label);
        }
    }

    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LABELS.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            LABELS.clear();
            return;
        }
        Vec3 eye = event.getCamera().getPosition();
        long time = level.getGameTime();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        LABELS.removeIf(label -> time - label.start >= LIFE || label.clue.pos().distToCenterSqr(eye) > FAR * FAR);
        if (LABELS.isEmpty() || minecraft.options.hideGui) {
            return;
        }
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        outlines(level, eye, buffers, time, partialTick);

        Matrix4f projection = event.getProjectionMatrix();
        float dot = 2.0F / (projection.m11() * minecraft.getWindow().getHeight()); // of the screen
        float pixel = dot * Math.max(1, Mth.ceil(minecraft.getWindow().getGuiScale() * SIZE)); // of the font
        lay(level, event.getCamera(), 1.0F / projection.m00() - MARGIN * pixel, 1.0F / projection.m11() - MARGIN * pixel, pixel);

        PoseStack pose = new PoseStack();
        pose.mulPose(event.getCamera().rotation());
        pose.translate(0.0F, 0.0F, -1.0F);
        pose.scale(pixel, -pixel, pixel); // from here on: pixels of the font, y down, the middle of the screen at 0, 0
        VertexConsumer plate = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        Set<BlockPos> hung = new HashSet<>();
        for (Label label : LABELS) {
            float visible = label.visible(time + partialTick);
            if (visible > 0.0F && hung.add(label.clue.pos())) { // the others at this block stand upon the first one
                string(plate, pose, label, pixel, FastColor.ARGB32.color((int) (visible * 230.0F), label.clue.tone().color()));
            }
        }
        for (Label label : LABELS) {
            float visible = label.visible(time + partialTick);
            if (visible > 0.04F) { // the font takes a tiny alpha for "opaque"
                draw(minecraft.font, buffers, pose, label, Math.round((label.atX + label.x) / dot) * dot / pixel,
                        -Math.round((label.atY + label.y) / dot) * dot / pixel - label.height, visible);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the layout

    /** Finds a place for every label, the most important first; none of them hides another. */
    private static void lay(ClientLevel level, Camera camera, float edgeX, float edgeY, float pixel) {
        long now = Util.getMillis();
        float ease = 1.0F - (float) Math.exp(-Math.min(200, now - lastFrame) / 90.0);
        lastFrame = now;
        Quaternionf turn = camera.rotation().conjugate(new Quaternionf());
        List<Area> taken = new ArrayList<>();
        Area instrument = area(box(level, origin), camera.getPosition(), turn);
        if (instrument != null && instrument.top - instrument.bottom < 2.0F * edgeY * HUGE) {
            taken.add(instrument);
        }
        for (Label label : LABELS) {
            Area block = area(box(level, label.clue.pos()), camera.getPosition(), turn);
            label.seen = block != null && block.overlaps(-edgeX, -edgeY, edgeX, edgeY);
            if (!label.seen) {
                label.x = Float.NaN;
                continue;
            }
            float width = label.width * pixel;
            float height = label.height * pixel;
            float middle = (Math.max(block.left, -edgeX) + Math.min(block.right, edgeX)) / 2.0F;
            float left = Mth.clamp(middle - width / 2.0F, -edgeX, Math.max(-edgeX, edgeX - width));
            float above = free(taken, left, Math.min(block.top, edgeY) + STRING * pixel, width, height, SPACE * pixel, true);
            float below = free(taken, left, Math.max(block.bottom, -edgeY) - STRING * pixel - height, width, height, SPACE * pixel, false);
            boolean up = above + height <= edgeY || below < -edgeY;
            float bottom = Math.min(up ? above : below, edgeY - height);

            label.atX = middle;
            label.atY = up ? Math.min(block.top, edgeY) : Math.max(block.bottom, -edgeY);
            float x = left - label.atX;
            float y = bottom - label.atY;
            if (Float.isNaN(label.x)) {
                label.x = x;
                label.y = y;
            } else {
                label.x += (x - label.x) * ease;
                label.y += (y - label.y) * ease;
            }
            taken.add(new Area(left, bottom, left + width, bottom + height));
        }
    }

    /** Where one sees a box; null if part of it is behind the eye. */
    @Nullable
    private static Area area(AABB box, Vec3 eye, Quaternionf turn) {
        float left = Float.MAX_VALUE;
        float bottom = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float top = -Float.MAX_VALUE;
        Vector3f corner = new Vector3f();
        for (int i = 0; i < 8; i++) {
            corner.set((float) ((i & 1) == 0 ? box.minX - eye.x : box.maxX - eye.x), (float) ((i & 2) == 0 ? box.minY - eye.y : box.maxY - eye.y),
                    (float) ((i & 4) == 0 ? box.minZ - eye.z : box.maxZ - eye.z)).rotate(turn);
            if (corner.z > -0.1F) {
                return null;
            }
            left = Math.min(left, corner.x / -corner.z);
            right = Math.max(right, corner.x / -corner.z);
            bottom = Math.min(bottom, corner.y / -corner.z);
            top = Math.max(top, corner.y / -corner.z);
        }
        return new Area(left, bottom, right, top);
    }

    /** The nearest free height, going up or down from where the label would like to be. */
    private static float free(List<Area> taken, float left, float bottom, float width, float height, float space, boolean up) {
        boolean moved = true;
        for (int i = 0; moved && i < 32; i++) {
            moved = false;
            for (Area other : taken) {
                if (other.overlaps(left - space, bottom - space * 0.99F, left + width + space, bottom + height + space * 0.99F)) {
                    bottom = up ? other.top + space : other.bottom - height - space;
                    moved = true;
                }
            }
        }
        return bottom;
    }

    // ------------------------------------------------------------------------------------------------ labels

    private static void draw(Font font, MultiBufferSource.BufferSource buffers, PoseStack pose, Label label, float left, float top, float visible) {
        int tone = label.clue.tone().color();
        // The plate first and by itself: nothing tells which of the two lies in front when one looks through walls.
        VertexConsumer plate = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        quad(plate, pose, left, top, left + label.width, top + label.height, FastColor.ARGB32.color((int) (visible * 212.0F), PLATE));
        quad(plate, pose, left, top, left + 1.0F, top + label.height, FastColor.ARGB32.color((int) (visible * 255.0F), tone));
        buffers.endBatch();

        int alpha = Math.max(8, Mth.ceil(visible * 255.0F));
        write(font, buffers, pose, label.clue.sign().component().getVisualOrderText(), left + PADDING, top + PADDING - 1.0F, FastColor.ARGB32.color(alpha, tone));
        int ink = FastColor.ARGB32.color(alpha, label == LABELS.getFirst() ? tone : INK);
        for (int i = 0; i < label.lines.size(); i++) {
            write(font, buffers, pose, label.lines.get(i), left + PADDING + SIGN, top + PADDING + i * LINE, ink);
        }
        buffers.endBatch();
    }

    private static void write(Font font, MultiBufferSource buffers, PoseStack pose, FormattedCharSequence text, float x, float y, int color) {
        font.drawInBatch(text, x, y, color, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
    }

    /** From the block to its label, with a knot at the block. */
    private static void string(VertexConsumer buffer, PoseStack pose, Label label, float pixel, int color) {
        float x0 = label.atX / pixel;
        float y0 = -label.atY / pixel;
        float left = x0 + label.x / pixel;
        float bottom = y0 - label.y / pixel;
        float x1 = Mth.clamp(x0, left + 3.0F, left + label.width - 3.0F);
        float y1 = label.y >= 0.0F ? bottom : bottom - label.height;
        quad(buffer, pose, x0 - 1.5F, y0 - 1.5F, x0 + 1.5F, y0 + 1.5F, color);
        float length = Mth.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
        if (length < 0.5F) {
            return;
        }
        float sideX = (y0 - y1) / length * 0.5F;
        float sideY = (x1 - x0) / length * 0.5F;
        vertex(buffer, pose, x0 - sideX, y0 - sideY, color);
        vertex(buffer, pose, x0 + sideX, y0 + sideY, color);
        vertex(buffer, pose, x1 + sideX, y1 + sideY, color);
        vertex(buffer, pose, x1 - sideX, y1 - sideY, color);
    }

    private static void quad(VertexConsumer buffer, PoseStack pose, float x0, float y0, float x1, float y1, int color) {
        vertex(buffer, pose, x0, y0, color);
        vertex(buffer, pose, x0, y1, color);
        vertex(buffer, pose, x1, y1, color);
        vertex(buffer, pose, x1, y0, color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack pose, float x, float y, int color) {
        buffer.addVertex(pose.last(), x, y, 0.0F).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }

    // ------------------------------------------------------------------------------------------------ outlines

    /** What one sees of a block; where there is none, the place for one. */
    private static AABB box(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getShape(level, pos);
        return (state.canBeReplaced() || shape.isEmpty() ? new AABB(BlockPos.ZERO) : shape.bounds()).move(pos);
    }

    private static boolean isWhole(AABB box) {
        return box.getXsize() > 0.999 && box.getYsize() > 0.999 && box.getZsize() > 0.999;
    }

    /** Every block in the colour of the most urgent remark about it; the instrument itself gets only a frame, so that one can read it. */
    private static void outlines(ClientLevel level, Vec3 eye, MultiBufferSource.BufferSource buffers, long time, float partialTick) {
        VertexConsumer glow = buffers.getBuffer(RenderType.debugQuads());
        PoseStack pose = new PoseStack();
        pose.translate(-eye.x, -eye.y, -eye.z);
        float pulse = 0.5F + 0.5F * Mth.sin((time % 40 + partialTick) / 40.0F * Mth.TWO_PI);
        Set<BlockPos> done = new HashSet<>();
        for (int i = 1; i <= LABELS.size(); i++) {
            Label label = LABELS.get(i % LABELS.size()); // the one about the bath as a whole comes last
            float age = time + partialTick - label.start;
            float visible = Mth.clamp(Math.min(age / 5.0F, (LIFE - age) / FADE), 0.0F, 1.0F);
            List<BlockPos> blocks = label.clue.blocks().stream().filter(done::add).toList();
            if (visible > 0.0F && !blocks.isEmpty()) {
                outline(level, pose, glow, blocks, label.clue.tone().color(), visible, pulse);
            }
        }
        buffers.endBatch(RenderType.debugQuads());
    }

    /** Several whole blocks side by side look like one piece. */
    private static void outline(ClientLevel level, PoseStack pose, VertexConsumer buffer, List<BlockPos> blocks, int color, float visible, float pulse) {
        Set<BlockPos> whole = new HashSet<>();
        for (BlockPos pos : blocks) {
            if (isWhole(box(level, pos))) {
                whole.add(pos);
            }
        }
        int edge = FastColor.ARGB32.color((int) (visible * (170.0F + 60.0F * pulse)), color);
        for (BlockPos pos : blocks) {
            AABB box = box(level, pos).inflate(OFF);
            boolean merges = whole.contains(pos);
            int fill = pos.equals(origin) ? 0 : FastColor.ARGB32.color((int) (visible * (38.0F + 26.0F * pulse)), color);
            for (Direction face : Direction.values()) {
                if (merges && whole.contains(pos.relative(face))) {
                    continue;
                }
                face(pose, buffer, box, face, fill, edge, side -> merges && whole.contains(pos.relative(side)) && !whole.contains(pos.relative(side).relative(face)));
            }
        }
    }

    /** One side of a box, with a brighter line along those of its edges where the surface ends. */
    private static void face(PoseStack pose, VertexConsumer buffer, AABB box, Direction face, int fill, int edge, Predicate<Direction> goesOn) {
        Direction right = face.getAxis().isVertical() ? Direction.EAST : face.getClockWise();
        Direction up = face.getAxis().isVertical() ? Direction.SOUTH : Direction.UP;
        if (fill != 0) {
            patch(pose, buffer, box, face, right, up, 0, 0, 1, 1, fill);
        }
        float x = EDGE / (float) size(box, right);
        float y = EDGE / (float) size(box, up);
        if (!goesOn.test(right.getOpposite())) {
            patch(pose, buffer, box, face, right, up, 0, 0, x, 1, edge);
        }
        if (!goesOn.test(right)) {
            patch(pose, buffer, box, face, right, up, 1 - x, 0, 1, 1, edge);
        }
        if (!goesOn.test(up.getOpposite())) {
            patch(pose, buffer, box, face, right, up, 0, 0, 1, y, edge);
        }
        if (!goesOn.test(up)) {
            patch(pose, buffer, box, face, right, up, 0, 1 - y, 1, 1, edge);
        }
    }

    private static double size(AABB box, Direction along) {
        return Math.max(0.05, box.max(along.getAxis()) - box.min(along.getAxis()));
    }

    /** Part of a side of a box; the shares go from 0 to 1, to the right and up. */
    private static void patch(PoseStack pose, VertexConsumer buffer, AABB box, Direction face, Direction right, Direction up,
                              float x0, float y0, float x1, float y1, int color) {
        for (float[] at : new float[][]{{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}}) {
            double[] point = new double[3];
            point[face.getAxis().ordinal()] = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(face.getAxis()) : box.min(face.getAxis());
            point[right.getAxis().ordinal()] = along(box, right, at[0]);
            point[up.getAxis().ordinal()] = along(box, up, at[1]);
            buffer.addVertex(pose.last(), (float) point[0], (float) point[1], (float) point[2]).setColor(color);
        }
    }

    private static double along(AABB box, Direction way, float share) {
        double min = box.min(way.getAxis());
        double max = box.max(way.getAxis());
        return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? Mth.lerp(share, min, max) : Mth.lerp(share, max, min);
    }
}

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
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What there is to say about a bath, seen by whoever has just tapped the gauge: the blocks in question shimmer in the
 * colour of the remark, and the remark hangs over them on a string.
 * <p>Labels have the same size on the screen wherever they hang, and make room for each other: the layout is done in the
 * plane one block in front of the eye, x to the right and y up.</p>
 */
final class ClueLabels {
    private static final int LIFE = 260;
    private static final int FADE = 20;
    /** The next label comes up so many ticks after the one before it. */
    private static final int STAGGER = 3;
    private static final double FAR = 24.0;
    /** One pixel of the font at a distance of one block. */
    private static final float PIXEL = 0.0027F;
    private static final int TEXT_WIDTH = 126;
    private static final int LINE = 10;
    private static final int SIGN = 11;
    private static final int PADDING = 4;
    /** The string between a label and its block, and the space between two labels, in pixels. */
    private static final float STRING = 10.0F;
    private static final float SPACE = 3.0F;
    private static final int PLATE = 0x17110D;
    private static final int INK = 0xF6EFE2;
    /** Outlines stand this far off the blocks. */
    private static final float OFF = 0.006F;
    private static final float EDGE = 0.045F;

    private static final List<Label> LABELS = new ArrayList<>();
    private static long lastFrame;

    private static final class Label {
        private final Clue clue;
        private final List<FormattedCharSequence> lines;
        private final int width;
        private final int height;
        private final long start;
        /** Where it stands relative to its place; NaN: nowhere yet. */
        private float x = Float.NaN;
        private float y;

        // the layout of this frame
        private Vec3 place = Vec3.ZERO;
        private float distance;
        private float left;
        private float bottom;
        private float atX;
        private float atY;

        private Label(Clue clue, Font font, long start) {
            this.clue = clue;
            this.lines = font.split(clue.text(), TEXT_WIDTH);
            this.width = SIGN + lines.stream().mapToInt(font::width).max().orElse(0) + 2 * PADDING;
            this.height = lines.size() * LINE + 2 * PADDING - 2;
            this.start = start;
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
        boolean again = !LABELS.isEmpty();
        LABELS.clear();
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
        float now = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        long time = level.getGameTime();
        LABELS.removeIf(label -> time - label.start >= LIFE || label.clue.pos().distToCenterSqr(eye) > FAR * FAR);
        if (LABELS.isEmpty() || minecraft.options.hideGui) {
            return;
        }
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer glow = buffers.getBuffer(RenderType.debugQuads());
        PoseStack pose = new PoseStack();
        pose.translate(-eye.x, -eye.y, -eye.z);
        for (Label label : LABELS) {
            float visible = visible(label, time + now - label.start);
            if (visible > 0.0F) {
                outline(level, pose, glow, label.clue, visible, (time % 40 + now) / 40.0F);
            }
        }
        buffers.endBatch(RenderType.debugQuads());

        lay(level, event.getCamera(), event.getProjectionMatrix());
        for (Label label : LABELS) {
            float visible = visible(label, time + now - label.start);
            if (label.distance > 0.0F && visible > 0.04F) { // the font takes a tiny alpha for "opaque"
                draw(minecraft.font, buffers, event.getCamera(), eye, label, visible);
            }
        }
    }

    private static float visible(Label label, float age) {
        return Mth.clamp(Math.min(age / 5.0F, (LIFE - age) / FADE), 0.0F, 1.0F);
    }

    // ------------------------------------------------------------------------------------------------ the layout

    /** Finds a place for every label, the most important first; none of them hides another. */
    private static void lay(ClientLevel level, Camera camera, Matrix4f projection) {
        long now = Util.getMillis();
        float ease = 1.0F - (float) Math.exp(-Math.min(200, now - lastFrame) / 90.0);
        lastFrame = now;
        float edgeX = 1.0F / projection.m00() - 6.0F * PIXEL;
        float edgeY = 1.0F / projection.m11() - 6.0F * PIXEL;
        Quaternionf turn = camera.rotation().conjugate(new Quaternionf());
        Vec3 eye = camera.getPosition();
        List<Label> placed = new ArrayList<>();
        for (Label label : LABELS) {
            Vec3 middle = box(level, label.clue.pos()).getCenter();
            Vec3 towards = eye.subtract(middle);
            label.place = middle.add(towards.normalize().scale(Math.min(0.55, towards.length() * 0.4)));
            Vector3f seen = label.place.subtract(eye).toVector3f().rotate(turn);
            label.distance = -seen.z;
            if (label.distance < 0.25F) {
                label.distance = 0.0F; // behind the eye
                continue;
            }
            float atX = seen.x / label.distance;
            float atY = seen.y / label.distance;
            if (Math.abs(atX) > edgeX * 1.3F || Math.abs(atY) > edgeY * 1.3F) {
                label.distance = 0.0F;
                label.x = Float.NaN;
                continue;
            }
            float width = label.width * PIXEL;
            float height = label.height * PIXEL;
            float left = Mth.clamp(atX - width / 2.0F, -edgeX, Math.max(-edgeX, edgeX - width));
            float bottom = Mth.clamp(atY + STRING * PIXEL, -edgeY, Math.max(-edgeY, edgeY - height));
            float up = free(placed, left, bottom, width, height, true);
            float down = free(placed, left, bottom, width, height, false);
            boolean upFits = up + height <= edgeY;
            bottom = upFits && (up - bottom <= bottom - down || down < -edgeY) ? up : down >= -edgeY ? down : up;

            float x = left - atX;
            float y = bottom - atY;
            if (Float.isNaN(label.x)) {
                label.x = x;
                label.y = y;
            } else {
                label.x += (x - label.x) * ease;
                label.y += (y - label.y) * ease;
            }
            label.atX = atX;
            label.atY = atY;
            label.left = left;
            label.bottom = bottom;
            placed.add(label);
        }
    }

    /** The nearest free place above or below. */
    private static float free(List<Label> placed, float left, float bottom, float width, float height, boolean up) {
        boolean moved = true;
        for (int i = 0; moved && i < 32; i++) {
            moved = false;
            for (Label other : placed) {
                float otherHeight = other.height * PIXEL;
                if (left < other.left + other.width * PIXEL + SPACE * PIXEL && other.left < left + width + SPACE * PIXEL
                        && bottom < other.bottom + otherHeight + SPACE * PIXEL * 0.99F && other.bottom < bottom + height + SPACE * PIXEL * 0.99F) {
                    bottom = up ? other.bottom + otherHeight + SPACE * PIXEL : other.bottom - height - SPACE * PIXEL;
                    moved = true;
                }
            }
        }
        return bottom;
    }

    // ------------------------------------------------------------------------------------------------ labels

    private static void draw(Font font, MultiBufferSource.BufferSource buffers, Camera camera, Vec3 eye, Label label, float visible) {
        PoseStack pose = new PoseStack();
        pose.translate(label.place.x - eye.x, label.place.y - eye.y, label.place.z - eye.z);
        pose.mulPose(camera.rotation());
        float pixel = PIXEL * label.distance;
        pose.scale(pixel, -pixel, pixel); // from here on: pixels of the font, y down, the block in question at 0, 0

        int tone = label.clue.tone().color();
        float left = label.x / PIXEL;
        float top = -label.y / PIXEL - label.height;
        float right = left + label.width;
        float bottom = top + label.height;
        // The plate first and by itself: nothing tells which of the two lies in front when one looks through walls.
        VertexConsumer plate = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        string(plate, pose, Mth.clamp(0.0F, left + 3.0F, right - 3.0F), top > 0.0F ? top : bottom, FastColor.ARGB32.color((int) (visible * 200.0F), tone));
        quad(plate, pose, -1.5F, -1.5F, 1.5F, 1.5F, FastColor.ARGB32.color((int) (visible * 255.0F), tone));
        quad(plate, pose, left, top, right, bottom, FastColor.ARGB32.color((int) (visible * 205.0F), PLATE));
        quad(plate, pose, left, top, left + 1.5F, bottom, FastColor.ARGB32.color((int) (visible * 255.0F), tone));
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

    /** From the block to its label. */
    private static void string(VertexConsumer buffer, PoseStack pose, float x, float y, int color) {
        float length = Mth.sqrt(x * x + y * y);
        if (length < 0.5F) {
            return;
        }
        float sideX = -y / length * 0.5F;
        float sideY = x / length * 0.5F;
        vertex(buffer, pose, -sideX, -sideY, color);
        vertex(buffer, pose, sideX, sideY, color);
        vertex(buffer, pose, x + sideX, y + sideY, color);
        vertex(buffer, pose, x - sideX, y - sideY, color);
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

    /** The blocks shimmer in the colour of the remark; several whole ones side by side look like one piece. */
    private static void outline(ClientLevel level, PoseStack pose, VertexConsumer buffer, Clue clue, float visible, float beat) {
        Set<BlockPos> whole = new HashSet<>();
        for (BlockPos pos : clue.blocks()) {
            if (isWhole(box(level, pos))) {
                whole.add(pos);
            }
        }
        float pulse = 0.5F + 0.5F * Mth.sin(beat * Mth.TWO_PI);
        int fill = FastColor.ARGB32.color((int) (visible * (38.0F + 26.0F * pulse)), clue.tone().color());
        int edge = FastColor.ARGB32.color((int) (visible * (170.0F + 60.0F * pulse)), clue.tone().color());
        for (BlockPos pos : clue.blocks()) {
            AABB box = box(level, pos).inflate(OFF);
            boolean merges = whole.contains(pos);
            for (Direction face : Direction.values()) {
                if (merges && whole.contains(pos.relative(face))) {
                    continue;
                }
                face(pose, buffer, box, face, fill, edge, side -> merges && whole.contains(pos.relative(side)) && !whole.contains(pos.relative(side).relative(face)));
            }
        }
    }

    /** One side of a box, with a brighter line along those of its edges where the surface ends. */
    private static void face(PoseStack pose, VertexConsumer buffer, AABB box, Direction face, int fill, int edge, java.util.function.Predicate<Direction> goesOn) {
        Direction right = face.getAxis().isVertical() ? Direction.EAST : face.getClockWise();
        Direction up = face.getAxis().isVertical() ? Direction.SOUTH : Direction.UP;
        patch(pose, buffer, box, face, right, up, 0, 0, 1, 1, fill);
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

    /** For tests and pictures: what is on show. */
    static List<Component> texts() {
        return LABELS.stream().map(label -> label.clue.text()).toList();
    }
}

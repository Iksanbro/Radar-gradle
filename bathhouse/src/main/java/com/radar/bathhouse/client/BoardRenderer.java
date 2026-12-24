package com.radar.bathhouse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.radar.bathhouse.board.BathBoardBlock;
import com.radar.bathhouse.board.BathBoardBlockEntity;
import com.radar.bathhouse.board.BoardPage;
import com.radar.bathhouse.clue.Pictogram;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * The writing on a bath board: a title, rows with something at both edges, and at the foot a dot for every page between two
 * arrows. A new page is written out letter by letter. The slate and its frame are the block's model.
 */
final class BoardRenderer implements BlockEntityRenderer<BathBoardBlockEntity> {
    /** The slate, in pixels of the block, from the lower left corner of the left half on; see bath_board() in tools/gen_models.py. */
    private static final float LEFT = 1.8F;
    private static final float RIGHT = 30.2F;
    private static final float TOP = 14.4F;
    private static final float BOTTOM = 4.0F;
    private static final float FOOT = 3.3F;
    /** Above the wall. */
    private static final float DEPTH = 0.86F;
    /** Height of the title with the line below it. */
    private static final float TITLE = 2.1F;
    private static final float TITLE_SCALE = 0.17F;
    /** The size of the letters is the largest one with which everything finds room. */
    private static final float LARGEST = 0.165F;
    private static final float SMALLEST = 0.095F;
    private static final float STEP = 0.005F;
    private static final float ROW = 9.6F;
    /** Between what stands at the left and at the right edge. */
    private static final int GAP = 6;
    /** The further rows of a sentence begin below its first word, not below the picture before it. */
    private static final int INDENT = 13;
    private static final int LETTERS_PER_TICK = 11;
    private static final int CHALK = 0xFFF0EDE4;
    private static final int FAINT = 0xFF8C9190;
    private static final int DOTS = 0xFF6B7272;
    private static final int LEAST_LIGHT = 7;
    private static final int VIEW_DISTANCE = 32;

    private final Font font;
    private final Map<BathBoardBlockEntity, Layout> layouts = new WeakHashMap<>();

    private record Row(FormattedCharSequence left, FormattedCharSequence right, int leftWidth, int rightWidth, int indent) {
    }

    private record Layout(BoardPage page, Language language, FormattedCharSequence title, List<Row> rows, float scale) {
    }

    BoardRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(BathBoardBlockEntity board) {
        Direction facing = board.getBlockState().getValue(BathBoardBlock.FACING);
        return AABB.encapsulatingFullBlocks(board.getBlockPos(), board.getBlockPos().relative(facing.getCounterClockWise()));
    }

    @Override
    public void render(BathBoardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        BoardPage page = board.page();
        if (page.isBlank()) {
            return;
        }
        Layout layout = layouts.get(board);
        if (layout == null || layout.page != page || layout.language != Language.getInstance()) {
            layout = lay(page);
            layouts.put(board, layout);
        }
        int light = LightTexture.pack(Math.max(LightTexture.block(packedLight), LEAST_LIGHT), LightTexture.sky(packedLight));

        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-board.getBlockState().getValue(BathBoardBlock.FACING).toYRot()));
        pose.translate(-0.5F, -0.5F, -0.5F);
        pose.scale(1 / 16.0F, 1 / 16.0F, 1 / 16.0F); // from here on: pixels, x to the right, y up, z away from the wall
        write(layout, (int) Math.min(100_000.0F, board.age(partialTick) * LETTERS_PER_TICK), pose, buffers, light);
        foot(page, pose, buffers.getBuffer(GaugeRenderer.PLAIN), light);
        pose.popPose();
    }

    // ------------------------------------------------------------------------------------------------ the layout

    private Layout lay(BoardPage page) {
        float scale = LARGEST;
        List<Row> rows = rows(page, scale);
        while (scale > SMALLEST && !fits(rows, scale)) {
            scale -= STEP;
            rows = rows(page, scale);
        }
        int most = (int) ((TOP - TITLE - BOTTOM) / (ROW * scale) + 0.01F);
        return new Layout(page, Language.getInstance(), page.title().getVisualOrderText(), rows.size() > most ? List.copyOf(rows.subList(0, most)) : rows, scale);
    }

    private static boolean fits(List<Row> rows, float scale) {
        float width = (RIGHT - LEFT) / scale;
        return rows.size() * ROW * scale <= TOP - TITLE - BOTTOM
                && rows.stream().allMatch(row -> row.indent + row.leftWidth + (row.rightWidth == 0 ? 0 : GAP + row.rightWidth) <= width);
    }

    private List<Row> rows(BoardPage page, float scale) {
        List<Row> rows = new ArrayList<>();
        for (BoardPage.Line line : page.lines()) {
            if (line.isSentence()) {
                int indent = beginsWithPicture(line.left()) ? INDENT : 0;
                List<FormattedCharSequence> parts = font.split(line.left(), (int) ((RIGHT - LEFT) / scale) - indent);
                for (int i = 0; i < parts.size(); i++) {
                    rows.add(new Row(parts.get(i), FormattedCharSequence.EMPTY, font.width(parts.get(i)), 0, i == 0 ? 0 : indent));
                }
            } else {
                FormattedCharSequence left = line.left().getVisualOrderText();
                FormattedCharSequence right = line.right().getVisualOrderText();
                rows.add(new Row(left, right, font.width(left), font.width(right), 0));
            }
        }
        return rows;
    }

    private static boolean beginsWithPicture(Component text) {
        return !text.getSiblings().isEmpty() && text.getSiblings().getFirst().getStyle().getFont().equals(Pictogram.FONT);
    }

    // ------------------------------------------------------------------------------------------------ chalk

    /** @param letters as many have been written so far */
    private void write(Layout layout, int letters, PoseStack pose, MultiBufferSource buffers, int light) {
        float titleWidth = font.width(layout.title) * TITLE_SCALE;
        float squeeze = Math.min(1.0F, (RIGHT - LEFT) / titleWidth);
        float middle = (LEFT + RIGHT) / 2.0F;
        text(limit(layout.title, letters), middle - titleWidth * squeeze / 2.0F, TOP, TITLE_SCALE * squeeze, TITLE_SCALE, CHALK, pose, buffers, light);
        letters -= length(layout.title);
        if (letters > 0) {
            float half = titleWidth * squeeze / 2.0F + 1.0F;
            GaugeRenderer.box(pose.last(), buffers.getBuffer(GaugeRenderer.PLAIN), middle - half, TOP - 1.62F, DEPTH - 0.05F, middle + half, TOP - 1.5F, DEPTH, FAINT, light);
        }

        float scale = layout.scale;
        float width = (RIGHT - LEFT) / scale;
        float y = TOP - TITLE;
        for (Row row : layout.rows) {
            if (letters <= 0) {
                return;
            }
            float full = row.indent + row.leftWidth + (row.rightWidth == 0 ? 0 : GAP + row.rightWidth);
            float narrow = scale * Math.min(1.0F, width / full);
            text(limit(row.left, letters), LEFT + row.indent * narrow, y, narrow, scale, CHALK, pose, buffers, light);
            letters -= length(row.left);
            if (row.rightWidth > 0 && letters > 0) {
                text(limit(row.right, letters), RIGHT - row.rightWidth * narrow, y, narrow, scale, CHALK, pose, buffers, light);
                letters -= length(row.right);
                dots(row, width, y, scale, pose, buffers, light);
            }
            y -= ROW * scale;
        }
    }

    /** They lead the eye from the left edge to the right one, and stand below each other in all rows. */
    private void dots(Row row, float width, float y, float scale, PoseStack pose, MultiBufferSource buffers, int light) {
        int step = font.width(" .");
        int from = Mth.ceil((row.leftWidth + 2.0F) / step);
        int to = Mth.floor((width - row.rightWidth - 3.0F) / step);
        if (to > from && row.leftWidth > step) {
            text(Component.literal(" .".repeat(to - from)).getVisualOrderText(), LEFT + from * step * scale, y, scale, scale, DOTS, pose, buffers, light);
        }
    }

    private void text(FormattedCharSequence text, float x, float y, float scaleX, float scaleY, int color, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(x, y, DEPTH);
        pose.scale(scaleX, -scaleY, scaleY);
        font.drawInBatch(text, 0.0F, 0.0F, color, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }

    /** A dot for every page; the arrows say that one can turn them. */
    private static void foot(BoardPage page, PoseStack pose, VertexConsumer buffer, int light) {
        if (page.count() < 2) {
            return;
        }
        float step = 1.3F;
        float x = (LEFT + RIGHT) / 2.0F - (page.count() - 1) * step / 2.0F;
        for (int i = 0; i < page.count(); i++) {
            float half = i == page.number() ? 0.36F : 0.2F;
            GaugeRenderer.box(pose.last(), buffer, x - half, FOOT - half, DEPTH - 0.05F, x + half, FOOT + half, DEPTH, i == page.number() ? CHALK : FAINT, light);
            x += step;
        }
        for (int side = -1; side <= 1; side += 2) {
            float tip = side < 0 ? LEFT : RIGHT;
            float base = tip - side * 1.1F;
            float up = 0.75F;
            if (side > 0) {
                GaugeRenderer.quad(pose.last(), buffer, FAINT, light, 0, 0, 1, base, FOOT - up, DEPTH, tip, FOOT, DEPTH, tip, FOOT, DEPTH, base, FOOT + up, DEPTH);
            } else {
                GaugeRenderer.quad(pose.last(), buffer, FAINT, light, 0, 0, 1, base, FOOT + up, DEPTH, tip, FOOT, DEPTH, tip, FOOT, DEPTH, base, FOOT - up, DEPTH);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ letters

    private static int length(FormattedCharSequence text) {
        int[] count = {0};
        text.accept((index, style, letter) -> {
            count[0]++;
            return true;
        });
        return count[0];
    }

    /** The first letters of a text. */
    private static FormattedCharSequence limit(FormattedCharSequence text, int letters) {
        return sink -> {
            int[] left = {letters};
            return text.accept((index, style, letter) -> left[0]-- > 0 && sink.accept(index, style, letter));
        };
    }
}

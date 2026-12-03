package dev.aeroschematics.nbt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Rope segment positions are world coordinates: a copy built elsewhere must get them where the copy is. */
class RopePointsTest {
    private static final double EPS = 1e-9;

    private static ListTag xyz(double x, double y, double z) {
        ListTag list = new ListTag();
        list.add(DoubleTag.valueOf(x));
        list.add(DoubleTag.valueOf(y));
        list.add(DoubleTag.valueOf(z));
        return list;
    }

    /** A rope connector owning a rope whose start is at plot block {@code start}, with world points. */
    private static CompoundTag owner(BlockPos start, double[]... points) {
        CompoundTag attachment = new CompoundTag();
        attachment.putString("point", "START");
        attachment.put("blockAttachment", NbtUtils.writeBlockPos(start));
        attachment.putString("subLevelID", "4ffdf26b-02c3-44cf-b257-076ec8888e09");
        ListTag attachments = new ListTag();
        attachments.add(attachment);
        ListTag list = new ListTag();
        for (double[] p : points) {
            list.add(xyz(p[0], p[1], p[2]));
        }
        CompoundTag strand = new CompoundTag();
        strand.putString("uuid", "e891c412-9328-4920-92f4-16401648d043");
        strand.put("attachments", attachments);
        strand.put("points", list);
        strand.putDouble("extension_goal", 0);
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "simulated:rope_connector");
        tag.putBoolean("OwnStrand", true);
        tag.put("Strand", strand);
        return tag;
    }

    private static Vector3d point(CompoundTag tag, int index) {
        ListTag p = tag.getCompound("Strand").getList("points", ListTag.TAG_LIST).getList(index);
        return new Vector3d(p.getDouble(0), p.getDouble(1), p.getDouble(2));
    }

    private static void assertNear(Vector3d expected, Vector3d actual) {
        assertTrue(expected.distance(actual) < EPS, "expected " + expected + " but was " + actual);
    }

    @Test
    void copyElsewhereGetsItsRopeWhereTheCopyIs() {
        // Original: plot position p is at world (p - plotOrigin) rotated 90 degrees about y, plus 100/64/-40.
        Quaterniond rotation = new Quaterniond().rotateY(Math.PI / 2);
        Vector3d originalPos = new Vector3d(100, 64, -40);
        Vector3d plotOrigin = new Vector3d(20_000_000, 128, 20_000_000);
        Vector3d plotA = new Vector3d(plotOrigin).add(3.5, 1.5, 2.3125);
        Vector3d plotB = new Vector3d(plotOrigin).add(5.5, 1.2, 2.3125); // sagging middle
        Vector3d worldA = rotation.transform(new Vector3d(plotA).sub(plotOrigin)).add(originalPos);
        Vector3d worldB = rotation.transform(new Vector3d(plotB).sub(plotOrigin)).add(originalPos);
        CompoundTag tag = owner(new BlockPos(20_000_003, 129, 20_000_002), new double[]{worldA.x, worldA.y, worldA.z}, new double[]{worldB.x, worldB.y, worldB.z});

        // Saving: back into the original's plot.
        Quaterniond inverse = new Quaterniond(rotation).invert();
        RopePoints.toPlot(tag, p -> inverse.transform(p.sub(originalPos)).add(plotOrigin));
        assertNear(plotA, point(tag, 0));
        assertNear(plotB, point(tag, 1));
        assertTrue(tag.getCompound("Strand").getBoolean(RopePoints.PLOT_POINTS));
        RopePoints.toPlot(tag, p -> p.add(1000, 0, 0)); // a second save pass must not convert twice
        assertNear(plotA, point(tag, 0));

        // Placing: the copy's plot is 16 blocks further along z, and the copy stands elsewhere, unrotated.
        BlockPos shift = new BlockPos(0, 0, 16);
        Vector3d copyPos = new Vector3d(-7, 70, 12);
        Vector3d newPlotOrigin = new Vector3d(plotOrigin).add(0, 0, 16);
        RopePoints.toWorld(tag, shift, p -> p.sub(newPlotOrigin).add(copyPos));
        assertNear(new Vector3d(plotA).sub(plotOrigin).add(copyPos), point(tag, 0));
        assertNear(new Vector3d(plotB).sub(plotOrigin).add(copyPos), point(tag, 1));
        assertFalse(tag.getCompound("Strand").contains(RopePoints.PLOT_POINTS), "the marker never reaches the world");
        assertEquals("e891c412-9328-4920-92f4-16401648d043", tag.getCompound("Strand").getString("uuid"));
    }

    @Test
    void olderSchematicRopeIsMovedToTheCopysStartConnector() {
        // World points of the original, 7 blocks away; no marker. The start attachment is already re-targeted.
        CompoundTag tag = owner(new BlockPos(10, 20, 30), new double[]{0.5, 1.5, -6.7}, new double[]{2.5, 1.4, -6.7});
        RopePoints.toWorld(tag, BlockPos.ZERO, p -> p.add(100, 0, 0)); // the copy's plot block (x,y,z) is at world (x+100,y,z)
        assertNear(new Vector3d(110.5, 20.5, 30.5), point(tag, 0));
        assertNear(new Vector3d(112.5, 20.4, 30.5), point(tag, 1)); // shape kept
    }

    @Test
    void blocksWithoutRopePointsAreUntouched() {
        CompoundTag chest = new CompoundTag();
        chest.putString("id", "minecraft:chest");
        CompoundTag before = chest.copy();
        assertFalse(RopePoints.has(chest));
        RopePoints.toPlot(chest, p -> p.add(1, 1, 1));
        RopePoints.toWorld(chest, BlockPos.ZERO, p -> p.add(1, 1, 1));
        assertEquals(before, chest);

        CompoundTag otherEnd = new CompoundTag();
        otherEnd.putBoolean("OwnStrand", false);
        assertFalse(RopePoints.has(otherEnd));
    }
}

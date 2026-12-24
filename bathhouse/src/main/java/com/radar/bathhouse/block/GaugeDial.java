package com.radar.bathhouse.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The two dials of the bath gauge: where a value stands on them, and which value somebody points at. In pixels of the
 * block as one sees it from the front: x to the right, y up; see bath_gauge() in tools/gen_models.py.
 */
public enum GaugeDial {
    TEMPERATURE(4.25F, 120.0F),
    HUMIDITY(11.75F, 100.0F);

    public static final float CENTRE_Y = 10.5F;
    /** The scale goes from here clockwise to the same angle on the other side, degrees from the top. */
    private static final float START = -135.0F;
    /** With the brass ring around the dial. */
    private static final double RADIUS = 3.75;

    private final float centreX;
    private final float fullScale;

    GaugeDial(float centreX, float fullScale) {
        this.centreX = centreX;
        this.fullScale = fullScale;
    }

    public float centreX() {
        return centreX;
    }

    public float fullScale() {
        return fullScale;
    }

    /** Where a value is on the dial: degrees clockwise from the top. */
    public float angle(float value) {
        return START - 2.0F * START * value / fullScale;
    }

    /**
     * The value that a player points at.
     *
     * @return NaN beside the dial; less than nothing, or more than the full scale, in the gap at its lower end
     */
    public double pointedAt(Direction facing, BlockPos pos, BlockHitResult hit) {
        if (hit.getDirection() != facing || !hit.getBlockPos().equals(pos)) {
            return Double.NaN;
        }
        Vec3 at = hit.getLocation().subtract(Vec3.atCenterOf(pos)).scale(16.0);
        Direction right = facing.getCounterClockWise();
        double x = at.x * right.getStepX() + at.z * right.getStepZ() + 8.0 - centreX;
        double y = at.y + 8.0 - CENTRE_Y;
        if (x * x + y * y > RADIUS * RADIUS) {
            return Double.NaN;
        }
        double angle = Math.toDegrees(Math.atan2(x, y));
        return (angle - START) / (-2.0 * START) * fullScale;
    }
}

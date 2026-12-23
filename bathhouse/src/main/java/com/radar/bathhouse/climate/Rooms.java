package com.radar.bathhouse.climate;

import com.radar.bathhouse.block.BathGaugeBlockEntity;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** All loaded gauges, to find the room that a block belongs to. Every level is used by its own thread only. */
public final class Rooms {
    private static final Direction[] SIDES = Direction.values();
    private static final Map<Level, Set<BathGaugeBlockEntity>> GAUGES = new ConcurrentHashMap<>();

    private Rooms() {
    }

    public static void add(Level level, BathGaugeBlockEntity gauge) {
        GAUGES.computeIfAbsent(level, key -> new LinkedHashSet<>()).add(gauge);
    }

    public static void remove(Level level, BathGaugeBlockEntity gauge) {
        Set<BathGaugeBlockEntity> gauges = GAUGES.get(level);
        if (gauges != null) {
            gauges.remove(gauge);
        }
    }

    /** The gauges of a level. */
    public static Set<BathGaugeBlockEntity> gauges(Level level) {
        Set<BathGaugeBlockEntity> gauges = GAUGES.get(level);
        return gauges == null ? Set.of() : gauges;
    }

    /** The gauge of the room that has this block in it, or in its walls; null if there is none. */
    @Nullable
    public static BathGaugeBlockEntity at(Level level, BlockPos pos) {
        for (BathGaugeBlockEntity gauge : gauges(level)) {
            RoomScan scan = gauge.scan();
            if (scan != null && isAt(scan, pos)) {
                return gauge.mainGauge();
            }
        }
        return null;
    }

    private static boolean isAt(RoomScan scan, BlockPos pos) {
        AABB bounds = scan.bounds();
        if (bounds == null || pos.getX() < bounds.minX - 1 || pos.getX() > bounds.maxX || pos.getY() < bounds.minY - 1
                || pos.getY() > bounds.maxY || pos.getZ() < bounds.minZ - 1 || pos.getZ() > bounds.maxZ) {
            return false;
        }
        if (scan.contains(pos)) {
            return true;
        }
        for (Direction side : SIDES) {
            if (scan.contains(pos.relative(side))) {
                return true;
            }
        }
        return false;
    }

    /** Temperature of the air around a block: of its room, or outside. */
    public static double temperature(Level level, BlockPos pos, Ambient ambient) {
        BathGaugeBlockEntity gauge = at(level, pos);
        return gauge == null ? ambient.temperature(level, pos) : gauge.temperature();
    }

    /** A level is gone, on the server or on a client that has left it. */
    public static void forget(LevelAccessor level) {
        GAUGES.remove(level);
    }

    public static void clear() {
        GAUGES.clear();
    }
}

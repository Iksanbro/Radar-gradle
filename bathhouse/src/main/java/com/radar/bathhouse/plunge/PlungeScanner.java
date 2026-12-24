package com.radar.bathhouse.plunge;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * Finds the basin behind a plunge thermometer: everything at or below the thermometer's height that is enclosed by
 * plunge walls (and stoves, chillers, the thermometer itself). The top stays open.
 */
public final class PlungeScanner {
    private static final Direction[] DIRECTIONS = Direction.values();

    private PlungeScanner() {
    }

    public static PlungeScan scan(Level level, BlockPos thermometer, Direction facing, int maxVolume) {
        PlungeScan first = null;
        for (Direction dir : order(facing)) {
            BlockPos start = thermometer.relative(dir);
            if (!level.isLoaded(start) || !isInterior(level.getBlockState(start))) {
                continue;
            }
            PlungeScan scan = flood(level, thermometer.getY(), start, maxVolume);
            if (scan.valid()) {
                return scan;
            }
            if (first == null) {
                first = scan;
            }
        }
        return first != null ? first : PlungeScan.invalid(Component.translatable("bathhouse.plunge.problem.no_basin"), null);
    }

    private static Direction[] order(Direction facing) {
        return new Direction[]{facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite()};
    }

    /** Water, shavings, air and benches make up the inside of a basin. */
    public static boolean isInterior(BlockState state) {
        Block block = state.getBlock();
        return state.isAir() || block instanceof SawdustBlock || block instanceof PlungeBenchBlock
                || (state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty());
    }

    public static boolean isMedium(BlockState state) {
        return state.getBlock() instanceof SawdustBlock || state.getFluidState().is(FluidTags.WATER);
    }

    private static PlungeScan flood(Level level, int rimY, BlockPos start, int maxVolume) {
        LongOpenHashSet interior = new LongOpenHashSet(16);
        long[] cells = new long[16]; // the queue of the fill; in the end, everything inside the basin
        int size = 0;
        int[] faces = new int[PlungeMaterial.values().length];
        Map<BlockPos, Integer> stoves = new HashMap<>(2);
        Set<BlockPos> chillers = new HashSet<>(2);
        interior.add(start.asLong());
        cells[size++] = start.asLong();
        int minX = start.getX(), minY = start.getY(), minZ = start.getZ();
        int maxX = minX, maxY = minY, maxZ = minZ;
        LevelChunk chunk = null;
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();

        for (int head = 0; head < size; head++) {
            long current = cells[head];
            for (Direction dir : DIRECTIONS) {
                long key = BlockPos.offset(current, dir);
                if (BlockPos.getY(key) > rimY || interior.contains(key)) {
                    continue;
                }
                next.set(key);
                if (chunk == null || chunk.getPos().x != next.getX() >> 4 || chunk.getPos().z != next.getZ() >> 4) {
                    chunk = level.getChunkSource().getChunkNow(next.getX() >> 4, next.getZ() >> 4);
                    if (chunk == null) {
                        return PlungeScan.invalid(Component.translatable("bathhouse.plunge.problem.no_basin"), null);
                    }
                }
                BlockState state = chunk.getBlockState(next);
                Block block = state.getBlock();
                if (isInterior(state)) {
                    if (size >= maxVolume) {
                        return PlungeScan.invalid(Component.translatable("bathhouse.plunge.problem.too_big", maxVolume), null);
                    }
                    interior.add(key);
                    if (size == cells.length) {
                        cells = Arrays.copyOf(cells, size * 2);
                    }
                    cells[size++] = key;
                    minX = Math.min(minX, next.getX());
                    minY = Math.min(minY, next.getY());
                    minZ = Math.min(minZ, next.getZ());
                    maxX = Math.max(maxX, next.getX());
                    maxY = Math.max(maxY, next.getY());
                    maxZ = Math.max(maxZ, next.getZ());
                } else if (block instanceof PlungeWallBlock wall) {
                    faces[wall.material().ordinal()]++;
                } else if (block instanceof PlungeThermometerBlock) {
                    faces[state.getValue(PlungeThermometerBlock.WALL).ordinal()]++;
                } else if (block instanceof PlungeStoveBlock) {
                    stoves.merge(next.immutable(), 1, Integer::sum);
                } else if (block instanceof PlungeChillerBlock) {
                    chillers.add(next.immutable());
                } else {
                    return PlungeScan.invalid(Component.translatable("bathhouse.plunge.problem.gap",
                            next.getX(), next.getY(), next.getZ(), block.getName()), next.immutable());
                }
            }
        }

        int water = 0;
        int sawdust = 0;
        int benches = 0;
        int surface = 0;
        for (int i = 0; i < size; i++) {
            BlockState state = level.getBlockState(next.set(cells[i]));
            if (state.getBlock() instanceof PlungeBenchBlock) {
                benches++;
            }
            if (!isMedium(state)) {
                continue;
            }
            if (state.getBlock() instanceof SawdustBlock) {
                sawdust++;
            } else {
                water++;
            }
            if (!isMedium(level.getBlockState(next.move(Direction.UP)))) {
                surface++;
            }
        }
        AABB bounds = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
        return new PlungeScan(true, null, null, interior, water, sawdust, benches, surface, faces, stoves, chillers, bounds);
    }
}

package com.radar.bathhouse.climate;

import com.radar.bathhouse.block.ApplianceBlock;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.block.SmokeVentBlock;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StovePartBlock;
import com.radar.bathhouse.stove.StoveStructure;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * Flood-fills the air of a room starting at the gauge. Anything with a collision shape is a wall,
 * except open doors, trapdoors and fence gates, through which the fill escapes.
 * <p>Every gauge does this every other second, so the fill works on packed positions and reads blocks straight from
 * their chunk instead of making an object for every block it looks at.</p>
 */
public final class RoomScanner {
    private static final Direction[] DIRECTIONS = Direction.values();

    private RoomScanner() {
    }

    public static RoomScan scan(Level level, BlockPos start, int maxVolume) {
        LongOpenHashSet interior = new LongOpenHashSet(64);
        long[] cells = new long[64]; // the queue of the fill; in the end, all air blocks of the room
        int size = 0;
        int[] faces = new int[WallMaterial.values().length];
        int marble = 0;
        List<BlockPos> sources = new ArrayList<>(2);
        List<BlockPos> stoveParts = new ArrayList<>(8);
        List<BlockPos> openVents = new ArrayList<>(0);
        List<BlockPos> closedVents = new ArrayList<>(2);
        List<BlockPos> draftFlues = new ArrayList<>(0);
        long mainGauge = start.asLong();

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
                if (interior.contains(key)) {
                    continue;
                }
                next.set(key);
                if (level.isOutsideBuildHeight(next)) {
                    return RoomScan.OPEN;
                }
                if (chunk == null || chunk.getPos().x != next.getX() >> 4 || chunk.getPos().z != next.getZ() >> 4) {
                    chunk = level.getChunkSource().getChunkNow(next.getX() >> 4, next.getZ() >> 4);
                    if (chunk == null) {
                        return RoomScan.OPEN;
                    }
                }
                BlockState state = chunk.getBlockState(next);
                if (isPassable(level, next, state)) {
                    if (size >= maxVolume) {
                        return RoomScan.OPEN;
                    }
                    interior.add(key);
                    if (size == cells.length) {
                        cells = Arrays.copyOf(cells, size * 2);
                    }
                    cells[size++] = key;
                    if (key < mainGauge && state.getBlock() instanceof BathGaugeBlock) {
                        mainGauge = key;
                    }
                    minX = Math.min(minX, next.getX());
                    minY = Math.min(minY, next.getY());
                    minZ = Math.min(minZ, next.getZ());
                    maxX = Math.max(maxX, next.getX());
                    maxY = Math.max(maxY, next.getY());
                    maxZ = Math.max(maxZ, next.getZ());
                    continue;
                }

                Block block = state.getBlock();
                if (block instanceof ApplianceBlock) {
                    remember(sources, next);
                } else if (block instanceof FireboxBlock || block instanceof StovePartBlock || block instanceof ChimneyBlock) {
                    if (stoveParts.contains(next)) {
                        continue; // seen from another side
                    }
                    BlockPos core = StoveStructure.findCore(level, next);
                    if (core != null) {
                        remember(sources, core);
                        stoveParts.add(next.immutable());
                    } else if (block instanceof ChimneyBlock) {
                        // A flue opening in the ceiling or wall: the smoke of a chimney-less stove goes through the room into it.
                        draftFlues.add(next.immutable());
                        stoveParts.add(next.immutable());
                    } else {
                        faces[WallMaterial.of(state).ordinal()]++; // a stray part is just a wall
                    }
                } else if (block instanceof SmokeVentBlock) {
                    remember(state.getValue(SmokeVentBlock.OPEN) ? openVents : closedVents, next);
                } else {
                    faces[WallMaterial.of(state).ordinal()]++;
                    if (WallMaterial.isMarble(state)) {
                        marble++;
                    }
                }
            }
        }

        AABB bounds = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
        return new RoomScan(true, interior, Arrays.copyOf(cells, size), faces, marble, sources, openVents, closedVents, draftFlues,
                BlockPos.of(mainGauge), bounds);
    }

    private static void remember(List<BlockPos> list, BlockPos pos) {
        if (!list.contains(pos)) {
            list.add(pos.immutable());
        }
    }

    /** Whether air (and heat) passes through this block. */
    public static boolean isPassable(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return true;
        }
        Block block = state.getBlock();
        if (block instanceof DoorBlock) {
            return state.getValue(DoorBlock.OPEN);
        }
        if (block instanceof TrapDoorBlock) {
            return state.getValue(TrapDoorBlock.OPEN);
        }
        if (block instanceof FenceGateBlock) {
            return state.getValue(FenceGateBlock.OPEN);
        }
        if (block instanceof BathGaugeBlock) {
            return true;
        }
        return state.getCollisionShape(level, pos).isEmpty();
    }
}

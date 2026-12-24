package com.radar.bathhouse.climate;

import com.radar.bathhouse.block.ApplianceBlock;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.SmokeVentBlock;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.Flue;
import com.radar.bathhouse.stove.StovePartBlock;
import com.radar.bathhouse.stove.StovePartType;
import com.radar.bathhouse.stove.StoveStructure;
import com.radar.bathhouse.water.WaterVesselBlock;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Flood-fills the air of a room starting at the gauge. Anything with a collision shape is a wall,
 * except open doors, trapdoors and fence gates, through which the fill escapes, and things like lanterns, which the air
 * goes round.
 * <p>Every gauge does this every other second, so the fill works on packed positions and reads blocks straight from
 * their chunk instead of making an object for every block it looks at.</p>
 */
public final class RoomScanner {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final double THIN = 2.0 / 16.0;

    private RoomScanner() {
    }

    public static RoomScan scan(Level level, BlockPos start, int maxVolume) {
        return scan(level, start, maxVolume, false);
    }

    /** Only the air of a room and where it gets out, for clients. Open doors end the room as well and are listed with the open vents. */
    public static RoomScan scanAir(Level level, BlockPos start, int maxVolume) {
        return scan(level, start, maxVolume, true);
    }

    /** @param airOnly leaves out sources and materials: what is remembered about materials belongs to the server thread */
    private static RoomScan scan(Level level, BlockPos start, int maxVolume, boolean airOnly) {
        LongOpenHashSet interior = new LongOpenHashSet(64);
        long[] cells = new long[64]; // the queue of the fill; in the end, all air blocks of the room
        int size = 0;
        int[] faces = new int[WallMaterial.values().length];
        int marble = 0;
        List<BlockPos> sources = new ArrayList<>(2);
        List<BlockPos> stoveParts = new ArrayList<>(8);
        List<BlockPos> flueBlocks = new ArrayList<>(8);
        List<BlockPos> openVents = new ArrayList<>(0);
        List<BlockPos> closedVents = new ArrayList<>(2);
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
                if (airOnly && isOpenDoor(state)) {
                    remember(openVents, next);
                    continue;
                }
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
                if (Flue.isFlue(state)) {
                    remember(flueBlocks, next); // it may only be passing through on its way from another room
                } else if (block instanceof SmokeVentBlock) {
                    remember(state.getValue(SmokeVentBlock.OPEN) ? openVents : closedVents, next);
                } else if (airOnly) {
                    continue;
                } else if (block instanceof ApplianceBlock) {
                    remember(sources, next);
                } else if (block instanceof FireboxBlock || block instanceof StovePartBlock) {
                    if (stoveParts.contains(next)) {
                        continue; // seen from another side
                    }
                    BlockPos core = StoveStructure.findCore(level, next);
                    if (core == null) {
                        faces[WallMaterial.of(state).ordinal()]++; // a stray part is just a wall
                        continue;
                    }
                    stoveParts.add(next.immutable());
                    if (!sources.contains(core) && heats(level, next, state, core)) {
                        sources.add(core.immutable());
                    }
                } else if (block instanceof WaterVesselBlock) {
                    continue; // a barrel is furniture and no part of the walls
                } else {
                    faces[WallMaterial.of(state).ordinal()]++;
                    if (WallMaterial.isMarble(state)) {
                        marble++;
                    }
                }
            }
        }

        List<BlockPos> draftFlues = new ArrayList<>(0);
        while (!flueBlocks.isEmpty()) {
            BlockPos pos = flueBlocks.getLast();
            Flue flue = Flue.through(level, pos);
            flueBlocks.removeAll(flue.blocks());
            flueBlocks.remove(pos);
            if (flue.cores().isEmpty() && draws(flue, interior)) {
                draftFlues.add(pos);
            }
        }

        AABB bounds = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
        return new RoomScan(true, interior, Arrays.copyOf(cells, size), faces, marble, sources, openVents, closedVents, draftFlues,
                BlockPos.of(mainGauge), bounds);
    }

    /** Whether a part gives its stove's heat to the room: of a stove whose heater stands elsewhere, only that heater does. */
    private static boolean heats(Level level, BlockPos pos, BlockState state, BlockPos core) {
        StovePartType part = StoveStructure.partType(state);
        if (part != null && part.slot() == StovePartType.Slot.CHAMBER) {
            return core.equals(pos.below()) || pos.equals(StoveStructure.assemble(level, core).chamberPos()); // a second heater only has hot stones
        }
        if (part == StovePartType.ASH_PIT || part == StovePartType.FUEL_TUNNEL) {
            return false;
        }
        StovePartType above = StoveStructure.partType(level.getBlockState(core.above()));
        return above != null && above.slot() == StovePartType.Slot.CHAMBER || !StoveStructure.assemble(level, core).apart();
    }

    /** A flue without a stove that opens into the room at one end and outside at the other: the smoke of a stove goes into it. */
    private static boolean draws(Flue flue, LongOpenHashSet interior) {
        boolean inlet = false;
        boolean outlet = false;
        for (Flue.Opening opening : flue.openings()) {
            if (opening.clear() && opening.open()) {
                boolean inside = interior.contains(opening.cell().asLong());
                inlet |= inside;
                outlet |= !inside;
            }
        }
        return inlet && outlet;
    }

    private static void remember(List<BlockPos> list, BlockPos pos) {
        if (!list.contains(pos)) {
            list.add(pos.immutable());
        }
    }

    /** Doors, trapdoors and gates that let the air through. */
    public static boolean isOpenDoor(BlockState state) {
        Block block = state.getBlock();
        return block instanceof DoorBlock && state.getValue(DoorBlock.OPEN) || block instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN)
                || block instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN);
    }

    /** What a block that borders a room counts as in its walls; null for what is no part of them: stoves, flues, windows, furniture. */
    @Nullable
    public static WallMaterial wall(Level level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (isPassable(level, pos, state) || Flue.isFlue(state) || block instanceof SmokeVentBlock || block instanceof ApplianceBlock
                || block instanceof WaterVesselBlock) {
            return null;
        }
        if ((block instanceof FireboxBlock || block instanceof StovePartBlock) && StoveStructure.findCore(level, pos) != null) {
            return null;
        }
        return WallMaterial.of(state);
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
        if (block instanceof BathGaugeBlock || block instanceof WaterVesselBlock vessel && vessel.type().low()) {
            return true;
        }
        if (state.isCollisionShapeFullBlock(level, pos)) {
            return false;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() || isThin(shape) && !isFixture(state);
    }

    /** The parts of a bath: however thin a flue is, the fill has to notice it. */
    private static boolean isFixture(BlockState state) {
        Block block = state.getBlock();
        return Flue.isFlue(state) || block instanceof FireboxBlock || block instanceof StovePartBlock || block instanceof ApplianceBlock
                || block instanceof SmokeVentBlock || block instanceof WaterVesselBlock;
    }

    /** A lantern, a candle, a flower pot, a lone post: it reaches to none of the blocks beside it. */
    private static boolean isThin(VoxelShape shape) {
        return shape.min(Direction.Axis.X) >= THIN && shape.max(Direction.Axis.X) <= 1.0 - THIN
                && shape.min(Direction.Axis.Z) >= THIN && shape.max(Direction.Axis.Z) <= 1.0 - THIN;
    }
}

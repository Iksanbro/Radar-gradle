package com.radar.bathhouse.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.radar.bathhouse.item.Tooltips;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.Flue;
import com.radar.bathhouse.stove.FlueMaterial;
import com.radar.bathhouse.stove.StovePartType;
import com.radar.bathhouse.stove.StoveStructure;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A piece of flue: a brick chimney or a steel pipe. Joined to a stove it carries the smoke outside: a "white" bath. Built
 * into the ceiling or wall of a room whose stove has no flue of its own, it draws the smoke through the room: "gray".
 * <p>Pieces standing on each other join by themselves. Put against the side of another piece, of a heater or of the back
 * of a firebox, a piece joins that one: this is how a flue turns sideways. Sneaking keeps them apart.</p>
 */
public class ChimneyBlock extends Block {
    public static final Codec<FlueMaterial> MATERIAL_CODEC = StringRepresentable.fromEnum(FlueMaterial::values);
    public static final MapCodec<ChimneyBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            propertiesCodec(),
            MATERIAL_CODEC.fieldOf("material").forGetter(ChimneyBlock::material)
    ).apply(instance, ChimneyBlock::new));
    /** Set into a ceiling or a wall: a plate with a hole that fills the whole block. */
    public static final BooleanProperty BUILT_IN = BooleanProperty.create("built_in");
    /** Nothing goes on above. A flue that stands upright ends here, with a crown of bricks or a rain cap. */
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    /** It stands on another piece or on a stove. */
    public static final BooleanProperty DOWN = PipeBlock.DOWN;
    private static final Direction[] SIDES = Direction.values();

    private final FlueMaterial material;
    /** Outlines by the {@link #arms} of the state. */
    private final VoxelShape[] shapes = new VoxelShape[1 << 6];
    /** The upper end of an upright flue. */
    private final VoxelShape crowned;

    public ChimneyBlock(Properties properties, FlueMaterial material) {
        super(properties);
        this.material = material;
        BlockState state = stateDefinition.any().setValue(BUILT_IN, false).setValue(TOP, true).setValue(DOWN, false);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = state.setValue(joint(side), false);
        }
        registerDefaultState(state);
        int lo = 8 - material.radius();
        int hi = 8 + material.radius();
        for (int arms = 0; arms < shapes.length; arms++) {
            VoxelShape shape = box(lo, lo, lo, hi, hi, hi);
            for (Direction side : SIDES) {
                if ((arms & bit(side)) != 0) {
                    shape = Shapes.or(shape, arm(side, lo, hi));
                }
            }
            shapes[arms] = shape;
        }
        crowned = switch (material) {
            case BRICK -> Shapes.or(box(4, 0, 4, 12, 16, 12), box(3, 12, 3, 13, 15, 13));
            case METAL -> Shapes.or(box(5, 0, 5, 11, 15, 11), box(3, 13, 3, 13, 14, 13));
        };
    }

    private static VoxelShape arm(Direction side, int lo, int hi) {
        return switch (side) {
            case DOWN -> box(lo, 0, lo, hi, lo, hi);
            case UP -> box(lo, hi, lo, hi, 16, hi);
            case NORTH -> box(lo, lo, 0, hi, hi, lo);
            case SOUTH -> box(lo, lo, hi, hi, hi, 16);
            case WEST -> box(0, lo, lo, lo, hi, hi);
            case EAST -> box(hi, lo, lo, 16, hi, hi);
        };
    }

    public FlueMaterial material() {
        return material;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BUILT_IN, TOP, DOWN, PipeBlock.NORTH, PipeBlock.EAST, PipeBlock.SOUTH, PipeBlock.WEST);
    }

    /** The property that tells whether it is joined to what stands on a (horizontal) side. */
    public static BooleanProperty joint(Direction side) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(side);
    }

    private static int bit(Direction side) {
        return 1 << side.ordinal();
    }

    /** Whether a flue block turns towards this horizontal side. */
    public static boolean reaches(BlockState state, Direction side) {
        return side.getAxis().isHorizontal() && state.getBlock() instanceof ChimneyBlock && state.getValue(joint(side));
    }

    /** The sides it is joined at. */
    private static int joints(BlockState state) {
        int joints = (state.getValue(TOP) ? 0 : bit(Direction.UP)) | (state.getValue(DOWN) ? bit(Direction.DOWN) : 0);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(joint(side))) {
                joints |= bit(side);
            }
        }
        return joints;
    }

    /** The sides the pipe goes to: those it is joined at, and its open end. */
    private static int arms(BlockState state) {
        int joints = joints(state);
        if (joints == 0) {
            return bit(Direction.UP) | bit(Direction.DOWN);
        }
        return Integer.bitCount(joints) == 1 ? joints | bit(SIDES[Integer.numberOfTrailingZeros(joints)].getOpposite()) : joints;
    }

    // ------------------------------------------------------------------------------------------- joining

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = defaultBlockState();
        if (!context.isSecondaryUseActive()) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = pos.relative(side);
                BlockState neighbour = level.getBlockState(beside);
                boolean clicked = side == context.getClickedFace().getOpposite();
                // Joins what it is put against, and goes on where an open end points at it.
                if (neighbour.getBlock() instanceof ChimneyBlock
                        ? clicked || pointsAt(neighbour, side.getOpposite())
                        : clicked && accepts(level, beside, neighbour, side.getOpposite())) {
                    state = state.setValue(joint(side), true);
                }
            }
        }
        return fit(state, level, pos);
    }

    /** A run that lies on its side and ends with its opening towards this side. */
    private static boolean pointsAt(BlockState state, Direction side) {
        return joints(state) == bit(side.getOpposite());
    }

    /** Whether a stove part takes a pipe at this side: a firebox anywhere but at its door, a heater or boiler all around. */
    private static boolean accepts(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        if (StoveStructure.isFirebox(state)) {
            return state.getValue(FireboxBlock.FACING) != side;
        }
        StovePartType type = StoveStructure.partType(state);
        return type == StovePartType.OPEN_HEATER
                || type != null && type.slot() == StovePartType.Slot.CHAMBER && StoveStructure.isFirebox(level.getBlockState(pos.below()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isHorizontal()) {
            state = state.setValue(joint(direction), neighbor.getBlock() instanceof ChimneyBlock
                    ? reaches(neighbor, direction.getOpposite())
                    : reaches(state, direction) && accepts(level, neighborPos, neighbor, direction.getOpposite()));
        }
        return fit(state, level, pos);
    }

    private static BlockState fit(BlockState state, BlockGetter level, BlockPos pos) {
        boolean builtIn = isBuiltIn(level, pos);
        return state.setValue(BUILT_IN, builtIn)
                .setValue(TOP, !builtIn && !Flue.goesOn(level, pos.above()))
                .setValue(DOWN, Flue.goesOn(level, pos.below()) || StoveStructure.isTop(level, pos.below()));
    }

    /**
     * In a ceiling there is something solid all around it (one side may be open), in a wall on both sides, above and below.
     * A flue that goes up in a niche of the wall is not built in.
     */
    private static boolean isBuiltIn(BlockGetter level, BlockPos pos) {
        boolean north = holds(level, pos, Direction.NORTH);
        boolean south = holds(level, pos, Direction.SOUTH);
        boolean west = holds(level, pos, Direction.WEST);
        boolean east = holds(level, pos, Direction.EAST);
        int around = (north ? 1 : 0) + (south ? 1 : 0) + (west ? 1 : 0) + (east ? 1 : 0);
        if (around == 4 || around == 3 && !inNiche(level, pos.above()) && !inNiche(level, pos.below())) {
            return true;
        }
        return (north && south || west && east) && holds(level, pos, Direction.UP) && holds(level, pos, Direction.DOWN);
    }

    private static boolean inNiche(BlockGetter level, BlockPos pos) {
        if (!Flue.isFlue(level.getBlockState(pos))) {
            return false;
        }
        int around = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            around += holds(level, pos, side) ? 1 : 0;
        }
        return around >= 3;
    }

    private static boolean holds(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos neighbor = pos.relative(side);
        BlockState state = level.getBlockState(neighbor);
        return !Flue.isFlue(state) && StoveStructure.partType(state) == null && !StoveStructure.isFirebox(state)
                && state.isFaceSturdy(level, neighbor, side.getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(joint(rotation.rotate(side)), state.getValue(joint(side)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(joint(mirror.mirror(side)), state.getValue(joint(side)));
        }
        return turned;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(BUILT_IN)) {
            return Shapes.block();
        }
        int arms = arms(state);
        return state.getValue(TOP) && arms == (bit(Direction.UP) | bit(Direction.DOWN)) ? crowned : shapes[arms];
    }

    // ------------------------------------------------------------------------------------------- smoke

    /** Smoke comes out of the open end of a flue whose stove is burning wood. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(2) != 0 || !state.getValue(BUILT_IN) && Integer.bitCount(joints(state)) >= 2) {
            return;
        }
        for (BlockPos core : Flue.through(level, pos).cores()) {
            if (!FireboxBlock.smokes(level.getBlockState(core))) {
                continue;
            }
            for (Flue.Opening opening : StoveStructure.assemble(level, core).flue().openings()) {
                Direction side = opening.side();
                if (opening.clear() && opening.open() && opening.cell().relative(side.getOpposite()).equals(pos)) {
                    double spread = side.getAxis().isVertical() ? 0.2 : 0.1;
                    level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                            pos.getX() + 0.5 + side.getStepX() * 0.55 + (random.nextDouble() - 0.5) * spread,
                            pos.getY() + 0.5 + side.getStepY() * 0.5,
                            pos.getZ() + 0.5 + side.getStepZ() * 0.55 + (random.nextDouble() - 0.5) * spread,
                            side.getStepX() * 0.03, side == Direction.UP ? 0.06 : side == Direction.DOWN ? 0.0 : 0.03, side.getStepZ() * 0.03);
                    return;
                }
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Tooltips.add(tooltip, ChatFormatting.GRAY, getDescriptionId() + ".tooltip");
        Tooltips.add(tooltip, ChatFormatting.DARK_GRAY, "bathhouse.tooltip.flue");
    }
}

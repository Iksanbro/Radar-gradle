package com.radar.bathhouse.block;

import com.mojang.serialization.MapCodec;
import com.radar.bathhouse.item.Tooltips;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StoveStructure;

/**
 * Brick flue, the top part of a stove. Stacked on the stove (on the firebox, heater or boiler, possibly with a damper
 * and a water tank in between) it carries the smoke away: a "white" bath. Built into the ceiling or wall of a room whose
 * stove has no chimney of its own, it draws the smoke through the room: a "gray" bath.
 */
public class ChimneyBlock extends Block {
    public static final MapCodec<ChimneyBlock> CODEC = simpleCodec(ChimneyBlock::new);
    /** Set into a ceiling or a wall: a plate with a hole that fills the whole block. */
    public static final BooleanProperty BUILT_IN = BooleanProperty.create("built_in");
    /** The last block of a flue, with a crown of bricks. */
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 16, 12);

    public ChimneyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BUILT_IN, false).setValue(TOP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BUILT_IN, TOP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return fit(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return fit(state, level, pos);
    }

    private static BlockState fit(BlockState state, BlockGetter level, BlockPos pos) {
        boolean builtIn = isBuiltIn(level, pos);
        return state.setValue(BUILT_IN, builtIn).setValue(TOP, !builtIn && !StoveStructure.isFlue(level.getBlockState(pos.above())));
    }

    /** In a ceiling there is something solid all around it (one side may be open), in a wall on both sides, above and below. */
    private static boolean isBuiltIn(BlockGetter level, BlockPos pos) {
        boolean north = holds(level, pos, Direction.NORTH);
        boolean south = holds(level, pos, Direction.SOUTH);
        boolean west = holds(level, pos, Direction.WEST);
        boolean east = holds(level, pos, Direction.EAST);
        int around = (north ? 1 : 0) + (south ? 1 : 0) + (west ? 1 : 0) + (east ? 1 : 0);
        return around >= 3 || (north && south || west && east) && holds(level, pos, Direction.UP) && holds(level, pos, Direction.DOWN);
    }

    private static boolean holds(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos neighbor = pos.relative(side);
        BlockState state = level.getBlockState(neighbor);
        return !StoveStructure.isFlue(state) && StoveStructure.partType(state) == null && !StoveStructure.isFirebox(state)
                && state.isFaceSturdy(level, neighbor, side.getOpposite());
    }

    public static boolean isChimney(BlockState state) {
        return state.getBlock() instanceof ChimneyBlock;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(BUILT_IN) ? Shapes.block() : SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        BlockState above = level.getBlockState(pos.above());
        if (StoveStructure.isFlue(above) || above.isSolidRender(level, pos.above()) || random.nextInt(2) != 0) {
            return;
        }
        // Smoke only rises from the top of a flue that stands on a burning wood stove.
        BlockPos core = StoveStructure.findCore(level, pos);
        if (core == null) {
            return;
        }
        BlockState firebox = level.getBlockState(core);
        if (firebox.getBlock() instanceof FireboxBlock block && block.type().burnsFuel() && firebox.getValue(FireboxBlock.LIT)) {
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.2, pos.getY() + 1.0,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.2, 0.0, 0.06, 0.0);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Tooltips.add(tooltip, ChatFormatting.GRAY, "block.bathhouse.chimney.tooltip");
    }
}

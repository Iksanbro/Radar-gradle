package com.radar.bathhouse.plunge;

import com.mojang.serialization.MapCodec;
import com.radar.bathhouse.item.Tooltips;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;

/** Loose cedar and linden shavings: you sink into them slowly. The medium of a sawdust plunge. */
public class SawdustBlock extends Block {
    public static final MapCodec<SawdustBlock> CODEC = simpleCodec(SawdustBlock::new);
    /** More of it above. The uppermost layer is a little lower and uneven. */
    public static final BooleanProperty COVERED = BooleanProperty.create("covered");

    public SawdustBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COVERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COVERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(COVERED, context.getLevel().getBlockState(context.getClickedPos().above()).getBlock() instanceof SawdustBlock);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.UP ? state.setValue(COVERED, neighbor.getBlock() instanceof SawdustBlock) : state;
    }

    /** Nothing to see between two heaps of sawdust, unless the other one is lower. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction direction) {
        return neighbor.getBlock() instanceof SawdustBlock
                && (direction.getAxis().isVertical() || !state.getValue(COVERED) || neighbor.getValue(COVERED));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        entity.makeStuckInBlock(state, new Vec3(0.85, 0.6, 0.85));
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        entity.resetFallDistance();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Tooltips.add(tooltip, ChatFormatting.GRAY, "block.bathhouse.sawdust.tooltip");
    }
}

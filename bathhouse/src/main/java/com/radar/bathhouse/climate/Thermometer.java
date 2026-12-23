package com.radar.bathhouse.climate;

import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.plunge.PlungeChillerBlock;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeRegistry;
import com.radar.bathhouse.plunge.PlungeStoveBlockEntity;
import com.radar.bathhouse.plunge.PlungeWallBlock;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StoveStructure;
import com.radar.bathhouse.water.WaterVesselBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;

/** How warm a block is, °C, for whoever holds a thermometer to it. Only the server knows. */
public final class Thermometer {
    private static final double LAVA = 1100.0;
    private static final double FIRE = 800.0;
    private static final double FURNACE = 600.0;
    private static final double MAGMA = 350.0;
    private static final double TORCH = 200.0;
    private static final double CANDLE = 60.0;
    private static final double PLUNGE_FIRE = 280.0;
    private static final double CHILLER = -5.0;

    /** What a temperature feels like. */
    public enum Feel {
        FREEZING("freezing", 1.0, 0x8AB4FF),
        COLD("cold", 13.0, 0x9BE7FF),
        COOL("cool", 25.0, 0xF4F4F0),
        WARM("warm", 43.0, 0xFFE56B),
        HOT("hot", 95.0, 0xFFB13D),
        SCALDING("scalding", 400.0, 0xFF7A3D),
        GLOWING("glowing", Double.POSITIVE_INFINITY, 0xFF5038);

        private static final Feel[] VALUES = values();

        private final String id;
        private final double below;
        private final int color;

        Feel(String id, double below, int color) {
            this.id = id;
            this.below = below;
            this.color = color;
        }

        public static Feel of(double temperature) {
            for (Feel feel : VALUES) {
                if (temperature < feel.below) {
                    return feel;
                }
            }
            return GLOWING;
        }

        public String translationKey() {
            return "bathhouse.feel." + id;
        }

        public int color() {
            return color;
        }
    }

    private Thermometer() {
    }

    /** @param side the side of the block that is touched: walls are as warm as the room on one side only */
    public static double measure(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        double own = ofDevice(level, pos, state);
        if (Double.isNaN(own)) {
            own = ofPlunge(level, pos, state, side);
        }
        double around = air(level, pos, side, state);
        return Double.isNaN(own) ? ofMatter(state, around) : own;
    }

    /** Stoves, appliances, vessels and gauges know it themselves. */
    private static double ofDevice(Level level, BlockPos pos, BlockState state) {
        BlockEntity device = level.getBlockEntity(pos);
        if (device instanceof BathGaugeBlockEntity gauge) {
            return gauge.temperature();
        }
        if (device instanceof ApplianceBlockEntity appliance) {
            return appliance.coreTemperature();
        }
        if (device instanceof WaterVesselBlockEntity vessel && vessel.waterAmount() > 0) {
            return vessel.temperature();
        }
        if (device instanceof PlungeControllerBlockEntity plunge) {
            return plunge.temperature();
        }
        if (device instanceof PlungeStoveBlockEntity stove && stove.isBurning()) {
            return PLUNGE_FIRE;
        }
        if (state.getBlock() instanceof PlungeChillerBlock && state.getValue(PlungeChillerBlock.POWERED)) {
            return CHILLER;
        }
        BlockPos core = StoveStructure.findCore(level, pos);
        return core != null && level.getBlockEntity(core) instanceof StoveBlockEntity stove ? stove.temperatureOf(pos) : Double.NaN;
    }

    /** Water, shavings, benches and walls of a plunge. */
    private static double ofPlunge(Level level, BlockPos pos, BlockState state, Direction side) {
        PlungeControllerBlockEntity plunge = PlungeRegistry.at(level, pos);
        if (plunge == null || plunge.scan() == null) {
            return Double.NaN;
        }
        if (plunge.scan().contains(pos)) {
            return plunge.temperature();
        }
        double around = air(level, pos, side, state);
        boolean insulated = state.getBlock() instanceof PlungeWallBlock wall && wall.material().insulated();
        double share = plunge.scan().contains(pos.relative(side)) ? 0.9 : insulated ? 0.15 : 0.5;
        return around + share * (plunge.temperature() - around);
    }

    /** The air at the side of a block, or its own temperature if it is a part of a room's walls. */
    private static double air(Level level, BlockPos pos, Direction side, BlockState state) {
        double outside = Climate.ambientTemperature(level, pos);
        BathGaugeBlockEntity gauge = Rooms.at(level, pos);
        RoomScan room = gauge == null ? null : gauge.scan();
        if (room == null) {
            return outside;
        }
        double share = room.contains(pos) ? 1.0 : throughWall(WallMaterial.of(state));
        if (share < 1.0 && room.contains(pos.relative(side))) {
            share = 1.0 - share;
        }
        return outside + share * (gauge.temperature() - outside);
    }

    /** How much of the room's warmth one feels on the outside of a wall. */
    private static double throughWall(WallMaterial material) {
        return switch (material) {
            case INSULATION -> 0.03;
            case WOOD -> 0.08;
            case STONE, OTHER -> 0.2;
            case GLASS -> 0.35;
        };
    }

    /** Fire is hot and ice is cold; all the rest is as warm as what is around it. */
    private static double ofMatter(BlockState state, double around) {
        FluidState fluid = state.getFluidState();
        Block block = state.getBlock();
        if (fluid.is(FluidTags.LAVA) || state.is(Blocks.LAVA_CAULDRON)) {
            return LAVA;
        }
        if (block instanceof BaseFireBlock || block instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) {
            return FIRE;
        }
        if (block instanceof AbstractFurnaceBlock && state.getValue(BlockStateProperties.LIT)) {
            return FURNACE;
        }
        if (state.is(Blocks.MAGMA_BLOCK)) {
            return MAGMA;
        }
        if (block instanceof BaseTorchBlock && !(block instanceof RedstoneTorchBlock)) {
            return TORCH;
        }
        if (block instanceof LanternBlock || block instanceof AbstractCandleBlock && state.getValue(AbstractCandleBlock.LIT)) {
            return Math.max(around, CANDLE);
        }
        if (state.is(Blocks.BLUE_ICE)) {
            return Math.min(around, -15.0);
        }
        if (state.is(Blocks.PACKED_ICE)) {
            return Math.min(around, -6.0);
        }
        if (state.is(BlockTags.ICE)) {
            return Math.min(around, 0.0);
        }
        if (state.is(BlockTags.SNOW)) {
            return Math.min(around, -1.0);
        }
        return fluid.is(FluidTags.WATER) ? Mth.clamp(around, 1.0, 30.0) : around;
    }
}

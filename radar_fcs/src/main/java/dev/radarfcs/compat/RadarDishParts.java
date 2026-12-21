package dev.radarfcs.compat;

import com.happysg.radar.block.radar.receiver.AbstractRadarFrame;
import com.happysg.radar.block.radar.receiver.RadarReceiverBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Детали антенны Create Radars: рамки отражателя (все виды тарелок и пластин) и приёмник. */
public final class RadarDishParts {
    private RadarDishParts() {}

    public static boolean is(BlockState state) {
        return state.getBlock() instanceof AbstractRadarFrame || state.getBlock() instanceof RadarReceiverBlock;
    }
}

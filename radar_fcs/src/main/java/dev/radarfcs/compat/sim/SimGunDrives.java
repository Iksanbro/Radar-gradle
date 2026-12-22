package dev.radarfcs.compat.sim;

import dev.radarfcs.block.GunDriveBlock;
import dev.radarfcs.block.GunDriveBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Привод орудия с выходной шестернёй - только при Simulated (класс грузится только тогда). */
public final class SimGunDrives {
    private SimGunDrives() {}

    public static GunDriveBlock block(net.minecraft.world.level.block.state.BlockBehaviour.Properties props) {
        GunDriveCogBlockEntity.initLookup();                                // и для приводов с выходом валом
        return new GunDriveCogBlock(props);
    }

    public static GunDriveBlockEntity blockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        return new GunDriveCogBlockEntity(type, pos, state);
    }
}

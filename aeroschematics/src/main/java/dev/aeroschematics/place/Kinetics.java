package dev.aeroschematics.place;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.aeroschematics.AeroSchematics;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Loading data into a kinetic block entity that already stands in a running network (a printed block whose data is
 * applied again after {@code setPlacedBy}, or handed its deferred links) leaves it at speed 0 without a source: the
 * stored speed and source were stripped from the schematic. It has to re-join the network like a freshly placed block.
 */
public final class Kinetics {
    private Kinetics() {
    }

    public static void rejoinNetwork(BlockEntity blockEntity) {
        if (blockEntity.getLevel() == null || blockEntity.getLevel().isClientSide || !(blockEntity instanceof KineticBlockEntity kinetic)) {
            return;
        }
        try {
            if (kinetic instanceof GeneratingKineticBlockEntity generator) {
                generator.reActivateSource = true;
            } else {
                kinetic.detachKinetics();
                kinetic.attachKinetics();
            }
            kinetic.setChanged();
        } catch (RuntimeException e) {
            AeroSchematics.LOGGER.debug("Could not reconnect {} to its kinetic network", blockEntity.getType(), e);
        }
    }
}

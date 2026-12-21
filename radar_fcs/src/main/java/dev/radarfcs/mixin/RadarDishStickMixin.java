package dev.radarfcs.mixin;

import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * Рамки отражателя и приёмник антенны Create Radars «липкие» (как слизь) ко всему подряд: при сборке радарного
 * подшипника (Create Radars 0.4.9.x) и любой сборки Create с антенной всё, что их касалось, приклеивалось и уезжало с
 * антенной. Теперь они липнут только друг к другу - как датчики сонара в том же моде. Суперклей работает как раньше.
 */
@Pseudo
@Mixin(targets = {"com.happysg.radar.block.radar.receiver.AbstractRadarFrame",
        "com.happysg.radar.block.radar.receiver.RadarReceiverBlock"}, remap = false)
public abstract class RadarDishStickMixin {
    public boolean canStickTo(BlockState state, BlockState other) {
        return dev.radarfcs.compat.RadarDishParts.is(other);
    }
}

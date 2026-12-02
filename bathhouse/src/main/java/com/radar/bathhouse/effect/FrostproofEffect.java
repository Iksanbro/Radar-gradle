package com.radar.bathhouse.effect;

import net.minecraft.world.entity.LivingEntity;

/**
 * Cold plunge, part 3: hardened by contrast — powder snow freezes you half as fast. (Not an immunity: stay long
 * enough and you will still freeze.)
 */
public class FrostproofEffect extends BathEffect {
    public FrostproofEffect(int color) {
        super(color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 2 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        // Vanilla adds one frozen tick per tick in powder snow; take back every second one.
        if (entity.getTicksFrozen() > 0) {
            entity.setTicksFrozen(entity.getTicksFrozen() - 1);
        }
        return true;
    }
}

package com.radar.bathhouse.effect;

import net.minecraft.world.entity.LivingEntity;

/** Mist hall, part 1: steamed-open pores — slow regeneration, 1 HP every 10 seconds. */
public class PurityEffect extends BathEffect {
    public static final int INTERVAL = 200;

    public PurityEffect(int color) {
        super(color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % INTERVAL == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.getHealth() < entity.getMaxHealth()) {
            entity.heal(1.0F);
        }
        return true;
    }
}

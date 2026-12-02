package com.radar.bathhouse.effect;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Failed mist hall, part 1 — Purity inverted at half strength: instead of healing 1 HP every 10 s it takes
 * 1 HP every 20 s, but never below one heart.
 */
public class CloggedPoresEffect extends BathEffect {
    public static final float MIN_HEALTH = 2.0F;
    public static final int INTERVAL = PurityEffect.INTERVAL * 2;

    public CloggedPoresEffect(int color) {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % INTERVAL == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.getHealth() > MIN_HEALTH) {
            entity.hurt(entity.damageSources().magic(), 1.0F);
        }
        return true;
    }
}

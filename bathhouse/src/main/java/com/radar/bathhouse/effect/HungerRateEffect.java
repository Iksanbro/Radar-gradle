package com.radar.bathhouse.effect;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

/**
 * Changes how fast a player gets hungry. Satiety (mist hall, part 2) takes away a little food exhaustion every tick;
 * Stuffiness (its failed-steaming inverse) adds half as much. Vanilla Hunger I adds 0.005 per tick.
 */
public class HungerRateEffect extends BathEffect {
    /** Satiety: −0.002 exhaustion per tick (40 % of Hunger I, in the other direction). */
    public static final float SATIETY = -0.002F;
    /** Stuffiness: +0.001 exhaustion per tick. */
    public static final float STUFFINESS = 0.001F;

    private final float exhaustionPerTick;

    public HungerRateEffect(MobEffectCategory category, int color, float exhaustionPerTick) {
        super(category, color);
        this.exhaustionPerTick = exhaustionPerTick;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity instanceof Player player) {
            if (exhaustionPerTick >= 0) {
                player.causeFoodExhaustion(exhaustionPerTick);
            } else {
                FoodData food = player.getFoodData();
                food.setExhaustion(Math.max(0.0F, food.getExhaustionLevel() + exhaustionPerTick));
            }
        }
        return true;
    }
}

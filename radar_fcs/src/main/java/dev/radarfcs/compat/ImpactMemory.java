package dev.radarfcs.compat;

import org.jetbrains.annotations.Nullable;

/**
 * Снаряд CBC (миксин {@code CannonProjectileMixin}) помнит поверхность последнего удара о блок: CBC может засчитать
 * рикошет и сломать блок одним ударом, и направление отскока считается уже по воздуху - берётся запомненная.
 */
public interface ImpactMemory {
    void radarfcsRemember(Ricochet.Impact impact);

    @Nullable
    Ricochet.Impact radarfcsImpact();
}

package dev.radarfcs.compat;

/** Снаряд CBC (миксин {@code CannonProjectileMixin}): отклонение из его баллистики - может ли он рикошетить вообще. */
public interface RicochetProjectile {
    /** Отклонение (deflection) из баллистики снаряда; меньше 0.01 - в CBC такой снаряд не рикошетит никогда. */
    double radarfcsDeflection();
}

package dev.radarfcs.compat.rocket;

import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Настройки носа ракеты на момент пуска (нос уходит в ракету вместе со стеком): вид наведения, типы целей тепловой
 * головки, сеть программируемого носа, цель, захваченная при пуске (автопуск), через сколько тиков после старта
 * включается тепловизор тепловой головки (у программируемого носа - наведение), точка на корабле-цели (координаты его
 * плота), назначенная целеуказателем.
 */
public record NoseData(Kind kind, int categories, @Nullable UUID network, @Nullable String lock, int seekDelay,
                       @Nullable net.minecraft.world.phys.Vec3 lockPoint) {
    public enum Kind { HEAT, NETWORK }

    public NoseData(Kind kind, int categories, @Nullable UUID network, @Nullable String lock, int seekDelay) {
        this(kind, categories, network, lock, seekDelay, null);
    }
}

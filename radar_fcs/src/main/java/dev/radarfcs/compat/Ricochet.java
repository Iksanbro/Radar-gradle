package dev.radarfcs.compat;

import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.radarfcs.FcsConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.CBCCompatTransformers;

/**
 * Рикошет снарядов CBC (миксины {@code dev.radarfcs.mixin}). CBC берёт нормаль из грани, в которую попал луч: у
 * неполного блока (полублок, ступенька) это грань его формы - снаряд, вошедший в клетку в лоб, «скользит» по верху
 * полублока и рикошетит; у блока корабля Sable грань - в координатах корабля (плота), а скорость - в мировых: у
 * повёрнутого корабля угол встречи неверный. Здесь нормаль - грань клетки блока, через которую в неё вошёл снаряд (по
 * его скорости относительно блока), в мировых осях (на корабле - с его поворотом).
 * <p>
 * Правило рикошета снарядов больших пушек: только под углом к поверхности меньше {@code ricochetMaxAngle} (80°, 90° -
 * удар в лоб), шанс растёт к касательному: 1 - угол / ricochetMaxAngle. Рикошет, который решил сам снаряд любого
 * класса (у аддонов CBC - свой расчёт), от угла ricochetMaxAngle и больше не допускается ({@link #keepBounce}).
 */
public final class Ricochet {
    /** Без конфига сервера (клиент до входа в мир) - по умолчанию. */
    static final double DEFAULT_MAX_ANGLE = 80;
    /** Сколько раз миксины позвали правку (диагностика: работает ли она в этой сборке модов). */
    private static final java.util.concurrent.atomic.AtomicLong ROLLS = new java.util.concurrent.atomic.AtomicLong();
    /** Сколько рикошетов (и запретов) записано в журнал с запуска сервера: без ricochetLog - не больше NOTE_LIMIT. */
    private static final java.util.concurrent.atomic.AtomicInteger NOTED = new java.util.concurrent.atomic.AtomicInteger();
    static final int NOTE_LIMIT = 30;
    private static final String ES_ROCKET = "com.example.cbcenhancedshells.rocket.RocketEntity";

    private Ricochet() {}

    /** Нормаль поверхности для снаряда: грань клетки блока, в которую он вошёл, в мировых осях; original - если не вышло. */
    public static Vec3 normal(Entity projectile, BlockHitResult hit, Vec3 original) {
        try {
            Level level = projectile.level();
            SubLevelAccess ship = SableCompat.containing(level, hit.getBlockPos());
            Vec3 v = relativeVelocity(projectile, hit, ship);
            Direction face = entryFace(hit.getBlockPos(), hit.getLocation(), v);
            if (face == null) return original;
            Vec3 n = Vec3.atLowerCornerOf(face.getNormal());
            // блок корабля Sable - нормаль из осей корабля в мировые; прочие - как у CBC (преобразователи других модов)
            return ship != null ? SableCompat.dirToWorld(ship, n) : CBCCompatTransformers.transformHitNormal(level, hit, n);
        } catch (RuntimeException e) {
            return original;
        }
    }

    /**
     * Вместо броска CBC «рикошет, если случайное < шанса CBC»: -∞ - рикошет, +∞ - нет (по правилу угла), r - решение
     * CBC (угол не определить).
     */
    public static double roll(Entity projectile, BlockHitResult hit, double r) {
        ROLLS.incrementAndGet();
        // снаряд, который в CBC не рикошетит никогда (отклонение 0 - картечь, осколки): так и остаётся
        if (projectile instanceof RicochetProjectile rp && rp.radarfcsDeflection() < 0.01) return Double.POSITIVE_INFINITY;
        double angle;
        try {
            angle = impactAngle(projectile, hit);
        } catch (RuntimeException e) {
            if (logging()) dev.radarfcs.FcsMod.LOG.warn("[radar_fcs] ricochet: {} - angle failed ({}), CBC decides", describe(projectile, hit), e.toString());
            return r;
        }
        if (Double.isNaN(angle)) {
            if (logging()) dev.radarfcs.FcsMod.LOG.info("[radar_fcs] ricochet: {} - no angle (velocity ~0), CBC decides", describe(projectile, hit));
            return r;
        }
        double max = maxAngle();
        boolean bounce = bounces(angle, r, max);
        if (logging()) {
            dev.radarfcs.FcsMod.LOG.info("[radar_fcs] ricochet: {} - angle to surface {} deg, chance {}%, roll {} -> {}", describe(projectile, hit),
                    String.format(java.util.Locale.ROOT, "%.1f", angle), String.format(java.util.Locale.ROOT, "%.0f", max <= 0 || angle >= max ? 0 : 100 * (1 - angle / max)),
                    String.format(java.util.Locale.ROOT, "%.2f", r), bounce ? "RICOCHET" : "no ricochet");
        }
        return bounce ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
    }

    /**
     * Снаряд решил отскочить (своим расчётом или по {@link #roll}): можно ли - угол к поверхности меньше
     * ricochetMaxAngle. Каждый такой случай - в журнал (без ricochetLog - первые {@value #NOTE_LIMIT} с запуска сервера).
     */
    public static boolean keepBounce(Entity projectile, BlockHitResult hit) {
        double max = maxAngle();
        double angle;
        try {
            angle = impactAngle(projectile, hit);
        } catch (RuntimeException e) {
            angle = Double.NaN;
        }
        boolean keep = Double.isNaN(angle) || (max > 0 && angle < max);
        String why = Double.isNaN(angle) ? "angle unknown" : "angle to surface " + String.format(java.util.Locale.ROOT, "%.1f", angle) + " deg";
        note(projectile, hit, why + (keep ? " -> RICOCHET" : " -> ricochet blocked (allowed only below " + max + " deg)"));
        return keep;
    }

    private static void note(Entity projectile, BlockHitResult hit, String what) {
        int n = logging() ? 0 : NOTED.incrementAndGet();
        if (n > NOTE_LIMIT) return;
        dev.radarfcs.FcsMod.LOG.info("[radar_fcs] ricochet: {} - {}{}", describe(projectile, hit), what,
                n == NOTE_LIMIT ? " (further ricochets are not logged; ricochetLog = true logs every decision)" : "");
    }

    /**
     * Боевая часть, которую ракета CBC Enchanced Shells выпускает при попадании в корабль Sable: ES 1.2.x ставит её в
     * точку удара в координатах плота корабля, а скорость оставляет мировой; Sable выталкивает её из плота в мир и
     * поворачивает скорость на поворот корабля (как будто скорость в его осях) - боевая часть летит вбок или назад
     * («рикошет» при ударе в лоб). Здесь, до появления в мире, точка переводится в мировые координаты (как в ES 1.5):
     * скорость остаётся скоростью ракеты. back - на сколько ES отступил от точки удара назад по скорости.
     */
    public static void warheadToWorld(Level level, Entity warhead, Vec3 motion, double back) {
        try {
            Vec3 pos = warhead.position();
            SubLevelAccess ship = SableCompat.containing(level, net.minecraft.core.BlockPos.containing(pos));
            if (ship == null) return;
            Vec3 d = motion.lengthSqr() > 1.0E-6 ? motion.normalize().scale(back) : Vec3.ZERO;
            Vec3 w = SableCompat.pointToWorld(ship, pos.add(d)).subtract(d);
            warhead.moveTo(w.x, w.y, w.z, warhead.getYRot(), warhead.getXRot());
            if (logging()) dev.radarfcs.FcsMod.LOG.info("[radar_fcs] rocket warhead {} #{}: ship point {} -> world {} (velocity {})",
                    net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(warhead.getType()), warhead.getId(), pos, w, warhead.getDeltaMovement());
        } catch (RuntimeException e) {
            dev.radarfcs.FcsMod.LOG.warn("[radar_fcs] rocket warhead position fix failed: {}", e.toString());
        }
    }

    /** Журнал решений включён (конфиг сервера {@code ricochetLog}). */
    static boolean logging() {
        try {
            return FcsConfig.RICOCHET_LOG.get();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Для журнала: снаряд, блок, корабль Sable, грань CBC и грань клетки, скорость. */
    private static String describe(Entity projectile, BlockHitResult hit) {
        try {
            Level level = projectile.level();
            SubLevelAccess ship = SableCompat.containing(level, hit.getBlockPos());
            Vec3 v = relativeVelocity(projectile, hit, ship);
            Direction face = entryFace(hit.getBlockPos(), hit.getLocation(), v);
            return String.format(java.util.Locale.ROOT, "%s #%d hit %s at %s (%s), CBC face %s, cell face %s, rel. velocity %s",
                    net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType()), projectile.getId(),
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(hit.getBlockPos()).getBlock()),
                    hit.getBlockPos().toShortString(), ship == null ? "world" : "ship " + ship.getUniqueId().toString().substring(0, 8),
                    hit.getDirection(), face, v);
        } catch (RuntimeException e) {
            return projectile.getType() + " #" + projectile.getId();
        }
    }

    /**
     * При запуске сервера - в журнал, действует ли правка: миксины в CBC применились (их обработчики есть в классах
     * снарядов CBC). Нет - другая версия CBC без этих мест или другой мод переписал их: рикошет - по правилам CBC.
     */
    public static void logStatus() {
        NOTED.set(0);
        int impact = hooks("rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile");
        int bounce = hooks("rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile");
        int warhead = hooks(ES_ROCKET);
        String wh = warhead < 0 ? "no CBC Enchanced Shells" : warhead >= 1 ? "on" : "NOT active";
        if (impact >= 2 && bounce >= 2) {
            dev.radarfcs.FcsMod.LOG.info("[radar_fcs] CBC ricochet fix active (max angle {} deg, log {}, calls so far {}); rocket warhead position fix {}",
                    maxAngle(), logging(), ROLLS.get(), wh);
        } else {
            dev.radarfcs.FcsMod.LOG.warn("[radar_fcs] CBC ricochet fix NOT active: hooks found - shell impact {} of 2, bounce check {} of 2,"
                    + " warhead hook {} (other CBC version or another mod changed these methods); ricochets follow CBC's own rules", impact, bounce, wh);
        }
        if (warhead == 0) {
            dev.radarfcs.FcsMod.LOG.warn("[radar_fcs] CBC Enchanced Shells rocket warhead position fix NOT active (other ES version):"
                    + " a warhead released on a Sable ship may fly off in a wrong direction");
        }
    }

    /** Обработчики миксинов этого мода в классе; -1 - класса нет (мод не установлен). */
    private static int hooks(String className) {
        Class<?> c;
        try {
            c = Class.forName(className, false, Ricochet.class.getClassLoader());
        } catch (Throwable t) {
            return -1;
        }
        int n = 0;
        for (var m : c.getDeclaredMethods()) if (m.getName().contains("radarFcs$")) n++;
        return n;
    }

    /** Рикошет при угле к поверхности angle (градусы) и случайном r из [0, 1). */
    public static boolean bounces(double angle, double r, double maxAngle) {
        if (maxAngle <= 0 || angle >= maxAngle) return false;
        return r < 1.0 - angle / maxAngle;
    }

    /** Угол траектории к поверхности (градусы, 90 - в лоб) - к грани клетки блока, в которую вошёл снаряд; NaN - не определить. */
    public static double impactAngle(Entity projectile, BlockHitResult hit) {
        SubLevelAccess ship = SableCompat.containing(projectile.level(), hit.getBlockPos());
        Vec3 v = relativeVelocity(projectile, hit, ship);
        if (v.lengthSqr() < 1e-10) return Double.NaN;
        Direction face = entryFace(hit.getBlockPos(), hit.getLocation(), v);
        if (face == null) return Double.NaN;
        double sin = Math.abs(v.normalize().dot(Vec3.atLowerCornerOf(face.getNormal())));
        return Math.toDegrees(Math.asin(Math.min(1.0, sin)));
    }

    static double maxAngle() {
        try {
            return FcsConfig.RICOCHET_MAX_ANGLE.get();
        } catch (RuntimeException e) {
            return DEFAULT_MAX_ANGLE;
        }
    }

    /** Скорость снаряда относительно блока в осях блока (у корабля Sable - его плота: попадание CBC в нём). */
    private static Vec3 relativeVelocity(Entity projectile, BlockHitResult hit, @Nullable SubLevelAccess ship) {
        Vec3 v = projectile.getDeltaMovement();
        if (ship == null) return v;
        v = v.subtract(SableCompat.pointVelocity(projectile.level(), ship, hit.getLocation()));
        return SableCompat.dirToLocal(ship, v);
    }

    /**
     * Грань клетки блока pos, через которую в неё входит луч вдоль v к точке loc; точка попадания не у клетки (другие
     * координаты) - луч через центр клетки; null - нет скорости.
     */
    @Nullable
    static Direction entryFace(BlockPos pos, Vec3 loc, Vec3 v) {
        if (v.lengthSqr() < 1e-10) return null;
        Vec3 d = v.normalize();
        List<AABB> cell = List.of(new AABB(0, 0, 0, 1, 1, 1));
        BlockHitResult r = AABB.clip(cell, loc.subtract(d.scale(3)), loc.add(d.scale(3)), pos);
        if (r == null) {
            Vec3 c = Vec3.atCenterOf(pos);
            r = AABB.clip(cell, c.subtract(d.scale(3)), c.add(d.scale(3)), pos);
        }
        return r == null ? null : r.getDirection();
    }
}

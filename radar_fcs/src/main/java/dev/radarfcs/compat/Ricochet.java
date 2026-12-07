package dev.radarfcs.compat;

import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.radarfcs.FcsConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.CBCCompatTransformers;

/**
 * Поверхность, о которую бьётся снаряд CBC (миксины {@code dev.radarfcs.mixin}): от неё CBC считает угол встречи -
 * пробитие и рикошет по своим правилам (шанс, предельный угол, твёрдость блока) - и направление отскока. CBC берёт грань
 * формы блока, в которую попал луч, а у корабля Sable она приходила в осях корабля; здесь поверхность считается по
 * скорости снаряда относительно блока (на корабле - в его осях) и переводится в мировые оси:
 * <ul>
 * <li>ступенька - треугольный склон 45° от нижнего переднего края к верхнему заднему: со стороны скоса (спереди и
 * сверху; у перевёрнутой - снизу) снаряд бьётся о склон, сзади, снизу (сверху) и с боков - о плоские грани;</li>
 * <li>полублок - полублок: верх (низ) на половине высоты, боковые грани - половинной высоты;</li>
 * <li>остальные блоки - грань клетки блока, через которую вошёл снаряд.</li>
 * </ul>
 */
public final class Ricochet {
    /** Сколько раз миксины позвали правку (диагностика: работает ли она в этой сборке модов). */
    private static final java.util.concurrent.atomic.AtomicLong CALLS = new java.util.concurrent.atomic.AtomicLong();
    /** Сколько рикошетов записано в журнал с запуска сервера: без ricochetLog - не больше NOTE_LIMIT. */
    private static final java.util.concurrent.atomic.AtomicInteger NOTED = new java.util.concurrent.atomic.AtomicInteger();
    static final int NOTE_LIMIT = 30;

    private Ricochet() {}

    /** Поверхность в осях блока: внешняя нормаль и что это (для журнала). */
    public record Surface(Vec3 normal, String kind) {}

    /** Удар о блок: где, что за блок (до удара), поверхность, её нормаль в мировых осях, скорость относительно блока. */
    public record Impact(BlockPos pos, Vec3 loc, BlockState state, Surface surface, Vec3 worldNormal, Vec3 relVelocity) {
        boolean matches(BlockHitResult hit) {
            return pos.equals(hit.getBlockPos()) && loc.distanceToSqr(hit.getLocation()) < 1e-12;
        }
    }

    /**
     * Нормаль поверхности для снаряда в мировых осях ({@link #surface}) при расчёте удара (пробитие, рикошет);
     * original - если не вышло. Удар запоминается в снаряде - для направления отскока.
     */
    public static Vec3 normal(Entity projectile, BlockHitResult hit, Vec3 original) {
        CALLS.incrementAndGet();
        try {
            Impact impact = impact(projectile, hit);
            if (impact == null) return original;
            if (projectile instanceof ImpactMemory m) m.radarfcsRemember(impact);
            return impact.worldNormal();
        } catch (RuntimeException e) {
            return original;
        }
    }

    /**
     * Нормаль для направления отскока: поверхность, запомненная при расчёте этого же удара (CBC мог уже сломать блок -
     * на его месте воздух), иначе - как {@link #normal}.
     */
    public static Vec3 bounceNormal(Entity projectile, BlockHitResult hit, Vec3 original) {
        Impact last = remembered(projectile, hit);
        return last != null ? last.worldNormal() : normal(projectile, hit, original);
    }

    @Nullable
    private static Impact remembered(Entity projectile, BlockHitResult hit) {
        Impact last = projectile instanceof ImpactMemory m ? m.radarfcsImpact() : null;
        return last != null && last.matches(hit) ? last : null;
    }

    @Nullable
    private static Impact impact(Entity projectile, BlockHitResult hit) {
        Level level = projectile.level();
        SubLevelAccess ship = SableCompat.containing(level, hit.getBlockPos());
        Vec3 v = relativeVelocity(projectile, hit, ship);
        BlockState state = level.getBlockState(hit.getBlockPos());
        Surface s = surface(state, hit.getBlockPos(), hit.getLocation(), v);
        if (s == null) return null;
        // блок корабля Sable - нормаль из осей корабля в мировые; прочие - как у CBC (преобразователи других модов)
        Vec3 world = ship != null ? SableCompat.dirToWorld(ship, s.normal()) : CBCCompatTransformers.transformHitNormal(level, hit, s.normal());
        return new Impact(hit.getBlockPos().immutable(), hit.getLocation(), state, s, world, v);
    }

    /**
     * Поверхность блока state в pos, о которую бьётся луч вдоль v к точке loc (оси блока); null - нет скорости. Луч -
     * отрезок loc ± 3 блока по скорости: точка попадания CBC на форме блока, луч до неё приходит снаружи клетки.
     */
    @Nullable
    public static Surface surface(BlockState state, BlockPos pos, Vec3 loc, Vec3 v) {
        if (v.lengthSqr() < 1e-10) return null;
        Vec3 d = v.normalize();
        Vec3 from = loc.subtract(d.scale(3)), to = loc.add(d.scale(3));
        if (state.getBlock() instanceof StairBlock && state.hasProperty(StairBlock.FACING) && state.hasProperty(StairBlock.HALF)) {
            Surface s = stairs(state.getValue(StairBlock.FACING), state.getValue(StairBlock.HALF) == Half.TOP, pos, from, to);
            if (s != null) return s;
        } else if (state.getBlock() instanceof SlabBlock && state.hasProperty(SlabBlock.TYPE)) {
            SlabType type = state.getValue(SlabBlock.TYPE);
            AABB box = type == SlabType.BOTTOM ? new AABB(0, 0, 0, 1, 0.5, 1) : type == SlabType.TOP ? new AABB(0, 0.5, 0, 1, 1, 1) : new AABB(0, 0, 0, 1, 1, 1);
            BlockHitResult r = AABB.clip(List.of(box), from, to, pos);
            if (r != null) return new Surface(unit(r.getDirection()), "slab " + r.getDirection().getName());
        }
        Direction face = entryFace(pos, loc, v);
        return face == null ? null : new Surface(unit(face), "face " + face.getName());
    }

    /**
     * Ступенька как треугольная призма: основание, задняя грань (на стороне facing), две боковые и склон от нижнего
     * переднего края к верхнему заднему (у перевёрнутой - от верхнего переднего к нижнему заднему). Грань, через которую
     * отрезок from-to входит в призму (Сайрус - Бек); не входит - null.
     */
    @Nullable
    private static Surface stairs(Direction facing, boolean upsideDown, BlockPos pos, Vec3 from, Vec3 to) {
        Vec3 c = Vec3.atCenterOf(pos);
        Vec3 f = unit(facing), h = new Vec3(0, upsideDown ? -1 : 1, 0), w = unit(facing.getClockWise());
        Vec3 slope = f.scale(-1).add(h).normalize();
        Vec3[] normals = {h.scale(-1), f, w, w.scale(-1), slope};
        Vec3[] points = {c.subtract(h.scale(0.5)), c.add(f.scale(0.5)), c.add(w.scale(0.5)), c.subtract(w.scale(0.5)),
                c.subtract(f.scale(0.5)).subtract(h.scale(0.5))};
        String[] names = {upsideDown ? "stairs top" : "stairs bottom", "stairs back", "stairs side", "stairs side", "stairs slope"};
        Vec3 seg = to.subtract(from);
        double tIn = 0, tOut = 1;
        int face = -1;
        for (int i = 0; i < normals.length; i++) {
            double num = normals[i].dot(points[i].subtract(from));
            double den = normals[i].dot(seg);
            if (Math.abs(den) < 1e-12) {
                if (num < 0) return null;                                       // вдоль грани и снаружи
                continue;
            }
            double t = num / den;
            if (den < 0) {
                if (t > tIn) {
                    tIn = t;
                    face = i;
                }
            } else if (t < tOut) {
                tOut = t;
            }
            if (tIn > tOut) return null;
        }
        return face < 0 ? null : new Surface(normals[face], names[face] + " (" + facing.getName() + ")");
    }

    private static Vec3 unit(Direction d) {
        return Vec3.atLowerCornerOf(d.getNormal());
    }

    /** Угол траектории к поверхности (градусы, 90 - в лоб), относительно блока; NaN - не определить. */
    public static double impactAngle(Entity projectile, BlockHitResult hit) {
        Impact i = remembered(projectile, hit);
        if (i == null) i = impact(projectile, hit);
        if (i == null) return Double.NaN;
        return Math.toDegrees(Math.asin(Math.min(1.0, Math.abs(i.relVelocity().normalize().dot(i.surface().normal())))));
    }

    /**
     * Итог удара снаряда о блок (решение CBC или аддона по его правилам): рикошет - в журнал (без ricochetLog - первые
     * {@value #NOTE_LIMIT} с запуска сервера), с ricochetLog - каждый удар.
     */
    public static void noteImpact(Entity projectile, BlockHitResult hit, String outcome, boolean ricochet) {
        boolean all = logging();
        if (!all && !ricochet) return;
        int n = all ? 0 : NOTED.incrementAndGet();
        if (n > NOTE_LIMIT) return;
        String angle;
        try {
            double a = impactAngle(projectile, hit);
            angle = Double.isNaN(a) ? "?" : String.format(java.util.Locale.ROOT, "%.1f", a);
        } catch (RuntimeException e) {
            angle = "?";
        }
        dev.radarfcs.FcsMod.LOG.info("[radar_fcs] {}: {} - angle to surface {} deg{}", ricochet ? "ricochet" : "impact " + outcome,
                describe(projectile, hit), angle, n == NOTE_LIMIT ? " (further ricochets are not logged; ricochetLog = true logs every impact)" : "");
    }

    /** Журнал всех ударов включён (конфиг сервера {@code ricochetLog}). */
    static boolean logging() {
        try {
            return FcsConfig.RICOCHET_LOG.get();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Для журнала: снаряд, блок (до удара), корабль, грань CBC и поверхность, скорость относительно блока. */
    private static String describe(Entity projectile, BlockHitResult hit) {
        try {
            Level level = projectile.level();
            SubLevelAccess ship = SableCompat.containing(level, hit.getBlockPos());
            Impact i = remembered(projectile, hit);
            if (i == null) i = impact(projectile, hit);
            BlockState state = i != null ? i.state() : level.getBlockState(hit.getBlockPos());
            return String.format(java.util.Locale.ROOT, "%s #%d hit %s at %s (%s), CBC face %s, surface %s, rel. velocity %s",
                    net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType()), projectile.getId(),
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()),
                    hit.getBlockPos().toShortString(), ship == null ? "world" : "ship " + ship.getUniqueId().toString().substring(0, 8),
                    hit.getDirection(), i == null ? "?" : i.surface().kind(), i == null ? "?" : i.relVelocity());
        } catch (RuntimeException e) {
            return projectile.getType() + " #" + projectile.getId();
        }
    }

    /**
     * При запуске сервера - в журнал, действует ли правка: миксины в CBC применились (их обработчики есть в классах
     * снарядов CBC). Нет - другая версия CBC без этих мест или другой мод переписал их: поверхность - как у CBC.
     */
    public static void logStatus() {
        NOTED.set(0);
        int impact = hooks("rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile");
        int bounce = hooks("rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile");
        if (impact >= 1 && bounce >= 2) {
            dev.radarfcs.FcsMod.LOG.info("[radar_fcs] CBC impact surface fix active (stairs - slope, slabs - half blocks, Sable ships - turned; log {}, calls so far {})",
                    logging(), CALLS.get());
        } else {
            dev.radarfcs.FcsMod.LOG.warn("[radar_fcs] CBC impact surface fix NOT active: hooks found - shell impact {} of 1, bounce {} of 2"
                    + " (other CBC version or another mod changed these methods); surfaces follow CBC's own rules", impact, bounce);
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

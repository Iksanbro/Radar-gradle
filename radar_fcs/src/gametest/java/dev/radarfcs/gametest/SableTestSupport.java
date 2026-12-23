package dev.radarfcs.gametest;

import dev.radarfcs.FcsMod;
import dev.radarfcs.registry.FcsRegistry;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/**
 * Корабли Sable для игровых тестов. Отдельный класс: сигнатуры FcsGameTests не ссылаются на Sable,
 * поэтому тесты загружаются и без него (тесты кораблей тогда пропускаются).
 */
final class SableTestSupport {
    private SableTestSupport() {}


    /**
     * Корабль Sable из куба железных блоков, летящий туда-обратно по прямой со скоростью velPerTick
     * (span блоков в одну сторону). В игровом тесте физика Sable корабль по горизонтали не смещает,
     * поэтому траектория задаётся телепортом каждый тик, а скорость тела выставляется той же -
     * так Sable сообщает честную скорость, а корабль действительно летит.
     */
    static Object ship(GameTestHelper h, BlockPos minRel, int size, Vec3 velPerTick, double span,
                       boolean transponder) {
        return ship(h, minRel, size, velPerTick, span, transponder ? "" : null);
    }

    /** То же; transponderCode != null - на корабле транспондер «свой» с этим кодом в режиме «сублевел». */
    static Object ship(GameTestHelper h, BlockPos minRel, int size, Vec3 velPerTick, double span,
                       @org.jetbrains.annotations.Nullable String transponderCode) {
        return ship(h, minRel, size, velPerTick, span, transponderCode, dev.radarfcs.iff.TransponderMode.SUBLEVEL, 12);
    }

    /** Корабль с транспондером с кодом, режимом выделения и радиусом. */
    static Object ship(GameTestHelper h, BlockPos minRel, int size, Vec3 velPerTick, double span,
                       @org.jetbrains.annotations.Nullable String transponderCode, dev.radarfcs.iff.TransponderMode mode, int radius) {
        for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) for (int z = 0; z < size; z++)
            h.setBlock(minRel.offset(x, y, z), Blocks.IRON_BLOCK.defaultBlockState());
        if (transponderCode != null) {
            BlockPos tp = minRel.offset(size / 2, size - 1, size / 2);
            h.setBlock(tp, FcsRegistry.IFF_TRANSPONDER.get().defaultBlockState());
            if (h.getLevel().getBlockEntity(h.absolutePos(tp)) instanceof dev.radarfcs.block.IffTransponderBlockEntity t
                    && (!transponderCode.isEmpty() || mode != dev.radarfcs.iff.TransponderMode.SUBLEVEL || NAME.get() != null)) {
                t.apply(new dev.radarfcs.iff.TransponderSettings(transponderCode, NAME.get() == null ? "" : NAME.get(), mode, radius,
                        dev.radarfcs.iff.InheritPolicy.ALL), null);
            }
        }
        BlockPos min = h.absolutePos(minRel), max = min.offset(size - 1, size - 1, size - 1);
        ServerSubLevel sub = track(SubLevelAssemblyHelper.assembleBlocks(h.getLevel(), min, BlockPos.betweenClosed(min, max),
                new BoundingBox3i(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ())));
        double speed = velPerTick.length();
        int leg = speed < 1e-9 ? Integer.MAX_VALUE : Math.max(1, (int) Math.round(span / speed));
        org.joml.Vector3d p0 = new org.joml.Vector3d(sub.logicalPose().position());
        org.joml.Quaterniond q0 = new org.joml.Quaterniond(sub.logicalPose().orientation());
        AtomicInteger tick = new AtomicInteger();
        h.onEachTick(() -> {
            if (sub.isRemoved()) return;
            int t = tick.getAndIncrement();
            RigidBodyHandle body = RigidBodyHandle.of(sub);
            if (body == null || !body.isValid()) return;
            int ph = leg == Integer.MAX_VALUE ? t : t % (2 * leg);
            double k = ph < leg ? ph : 2.0 * leg - ph;
            double sign = ph < leg ? 1 : -1;
            org.joml.Vector3d pos = new org.joml.Vector3d(p0).add(velPerTick.x * k, velPerTick.y * k, velPerTick.z * k);
            body.teleport(pos, q0);
            org.joml.Vector3d cur = body.getLinearVelocity(new org.joml.Vector3d());
            org.joml.Vector3d ang = body.getAngularVelocity(new org.joml.Vector3d());
            org.joml.Vector3d want = new org.joml.Vector3d(velPerTick.x * sign, velPerTick.y * sign, velPerTick.z * sign).mul(20.0);
            body.addLinearAndAngularVelocity(want.sub(cur), ang.negate());
            if (Boolean.getBoolean("radar_fcs.shipdebug") || t % 10 == 0) {
                var b = sub.boundingBox();
                var pp = sub.logicalPose().position();
                FcsMod.LOG.info("[radar_fcs test] ship t={} box=({} {} {}) pose=({} {} {}) vel/tick=({} {} {})", t,
                        f((b.minX() + b.maxX()) / 2), f((b.minY() + b.maxY()) / 2), f((b.minZ() + b.maxZ()) / 2),
                        f(pp.x()), f(pp.y()), f(pp.z()), f(cur.x / 20), f(cur.y / 20), f(cur.z / 20));
            }
        });
        return sub;
    }

    /** Неподвижная постройка Sable из уже поставленных блоков minRel..maxRel (держится на месте каждый тик). */
    static Object staticSub(GameTestHelper h, BlockPos minRel, BlockPos maxRel) {
        BlockPos min = h.absolutePos(minRel), max = h.absolutePos(maxRel);
        ServerSubLevel sub = track(SubLevelAssemblyHelper.assembleBlocks(h.getLevel(), min, BlockPos.betweenClosed(min, max),
                new BoundingBox3i(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ())));
        org.joml.Vector3d p0 = new org.joml.Vector3d(sub.logicalPose().position());
        org.joml.Quaterniond q0 = new org.joml.Quaterniond(sub.logicalPose().orientation());
        h.onEachTick(() -> {
            if (sub.isRemoved()) return;
            RigidBodyHandle body = RigidBodyHandle.of(sub);
            if (body == null || !body.isValid()) return;
            body.teleport(p0, q0);
            org.joml.Vector3d v = body.getLinearVelocity(new org.joml.Vector3d());
            org.joml.Vector3d w = body.getAngularVelocity(new org.joml.Vector3d());
            body.addLinearAndAngularVelocity(v.negate(), w.negate());
        });
        return sub;
    }

    /**
     * Неподвижная постройка Sable, повёрнутая вокруг вертикали на yawDeg (вокруг своего центра): блоки плота остаются
     * в своих координатах, а мир видит её повёрнутой.
     */
    static Object staticSubRotated(GameTestHelper h, BlockPos minRel, BlockPos maxRel, double yawDeg) {
        return staticSubRotated(h, minRel, maxRel, yawDeg, 0);
    }

    /** То же с наклоном вокруг оси z (tiltDeg > 0 - сторона +x поднята): наклонная палуба. */
    static Object staticSubRotated(GameTestHelper h, BlockPos minRel, BlockPos maxRel, double yawDeg, double tiltDeg) {
        BlockPos min = h.absolutePos(minRel), max = h.absolutePos(maxRel);
        ServerSubLevel sub = track(SubLevelAssemblyHelper.assembleBlocks(h.getLevel(), min, BlockPos.betweenClosed(min, max),
                new BoundingBox3i(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ())));
        org.joml.Vector3d p0 = new org.joml.Vector3d(sub.logicalPose().position());
        org.joml.Quaterniond q = new org.joml.Quaterniond(sub.logicalPose().orientation()).rotateY(Math.toRadians(yawDeg))
                .rotateZ(Math.toRadians(tiltDeg));
        h.onEachTick(() -> {
            if (sub.isRemoved()) return;
            RigidBodyHandle body = RigidBodyHandle.of(sub);
            if (body == null || !body.isValid()) return;
            body.teleport(p0, q);
            org.joml.Vector3d v = body.getLinearVelocity(new org.joml.Vector3d());
            org.joml.Vector3d w = body.getAngularVelocity(new org.joml.Vector3d());
            body.addLinearAndAngularVelocity(v.negate(), w.negate());
        });
        return sub;
    }

    /**
     * Неподвижная постройка Sable из уже поставленных блоков rel в этом порядке: первый - корень карты связности Sable
     * (обычно он случайный), он же встаёт в центр плота ({@link #plotCenter}).
     */
    static Object staticSubInOrder(GameTestHelper h, java.util.List<BlockPos> rel) {
        java.util.List<BlockPos> abs = new java.util.ArrayList<>();
        for (BlockPos p : rel) abs.add(h.absolutePos(p));
        ServerSubLevel sub = track(SubLevelAssemblyHelper.assembleBlocks(h.getLevel(), abs.get(0), abs, BoundingBox3i.from(abs)));
        org.joml.Vector3d p0 = new org.joml.Vector3d(sub.logicalPose().position());
        org.joml.Quaterniond q0 = new org.joml.Quaterniond(sub.logicalPose().orientation());
        h.onEachTick(() -> {
            if (sub.isRemoved()) return;
            RigidBodyHandle body = RigidBodyHandle.of(sub);
            if (body != null && body.isValid()) body.teleport(p0, q0);
        });
        return sub;
    }

    /** Все под-уровни измерения (для уборки отколовшихся кусков). */
    static java.util.Set<java.util.UUID> allSubs(net.minecraft.server.level.ServerLevel level) {
        java.util.Set<java.util.UUID> out = new java.util.HashSet<>();
        for (var s : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getAllSubLevels()) out.add(s.getUniqueId());
        return out;
    }

    /** Постройки, собранные тестами: убираются между пакетами (иначе стоящие корабли - цели в соседних тестах). */
    private static final java.util.List<ServerSubLevel> CREATED = new java.util.ArrayList<>();

    private static ServerSubLevel track(ServerSubLevel sub) {
        if (sub != null) CREATED.add(sub);
        return sub;
    }

    /** Запомнить постройку, собранную не тестом (подшипник орудия), - её тоже убрать после пакета. */
    static void trackId(net.minecraft.server.level.ServerLevel level, java.util.UUID id) {
        if (id == null) return;
        var s = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getSubLevel(id);
        if (s instanceof ServerSubLevel ss) track(ss);
    }

    /** Убрать постройки, собранные тестами. */
    static void removeAll(net.minecraft.server.level.ServerLevel level) {
        var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
        // снаряды CBC, застрявшие в корабле, живут в его плоте: при удалении корабля Sable выталкивает их в мир, а CBC
        // при этом спрашивает скорость уже удалённого тела корабля - падение сервера («Body has been removed»)
        if (!CREATED.isEmpty()) {
            java.util.List<net.minecraft.world.entity.Entity> shells = new java.util.ArrayList<>();
            for (var e : level.getAllEntities()) if (e instanceof rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile) shells.add(e);
            shells.forEach(net.minecraft.world.entity.Entity::discard);
        }
        for (ServerSubLevel sub : CREATED) {
            if (container != null && !sub.isRemoved()) {
                container.removeSubLevel(sub, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
        CREATED.clear();
    }

    /**
     * Перенести блоки из плота под-уровня в новый под-уровень - как Sable при расколе постройки (те же
     * {@code beforeMove}/{@code afterMove} у блоков; новый под-уровень Sable сам ставит в мир на месте блоков).
     * Возвращает id нового.
     */
    static java.util.UUID splitOff(net.minecraft.server.level.ServerLevel level, java.util.List<BlockPos> plotBlocks) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : plotBlocks) {
            x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
        }
        ServerSubLevel sub = track(SubLevelAssemblyHelper.assembleBlocks(level, plotBlocks.get(0), plotBlocks,
                new BoundingBox3i(x0, y0, z0, x1, y1, z1)));
        return sub.getUniqueId();
    }

    /**
     * То же, что {@link #splitOff}, но как раскол Sable целиком: сначала обработчики раскола (Simulated, radar_fcs)
     * добавляют к переносу свои блоки (разобранные контрапшены), затем перенос.
     */
    @SuppressWarnings("unchecked")
    static java.util.UUID splitOffLikeSable(net.minecraft.server.level.ServerLevel level, java.util.List<BlockPos> plotBlocks) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : plotBlocks) {
            x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
        }
        BoundingBox3i bounds = new BoundingBox3i(x0, y0, z0, x1, y1, z1);
        java.util.List<BlockPos> blocks = new java.util.ArrayList<>(plotBlocks);
        try {
            var f = dev.ryanhcode.sable.sublevel.plot.heat.SubLevelHeatMapManager.class.getDeclaredField("LISTENERS");
            f.setAccessible(true);
            for (var l : (java.util.Collection<dev.ryanhcode.sable.sublevel.plot.heat.SubLevelHeatMapManager.SplitListener>) f.get(null)) {
                l.addBlocks(level, bounds, blocks);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        ServerSubLevel sub = track(SubLevelAssemblyHelper.assembleBlocks(level, blocks.get(0), blocks, bounds));
        return sub.getUniqueId();
    }

    /** Положение под-уровня в мире (его поза) или null. */
    static org.joml.Vector3dc subPosition(net.minecraft.server.level.ServerLevel level, java.util.UUID id) {
        if (id == null) return null;
        var s = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getSubLevel(id);
        return s == null || s.isRemoved() ? null : new org.joml.Vector3d(s.logicalPose().position());
    }

    /** Центр плота постройки (сборка переносит в него угол min). */
    static BlockPos plotCenter(Object handle) {
        return ((ServerSubLevel) handle).getPlot().getCenterBlock();
    }

    /** Точка плота под-уровня id в мире (null - под-уровня нет). */
    static org.joml.Vector3dc toWorld(net.minecraft.server.level.ServerLevel level, java.util.UUID id, Vec3 plotPoint) {
        var s = id == null ? null : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getSubLevel(id);
        return s == null ? null : s.logicalPose().transformPosition(new org.joml.Vector3d(plotPoint.x, plotPoint.y, plotPoint.z));
    }

    /** Удалить под-уровень, как команда Sable: блоки плота пропадают без разборки. */
    static void removeSub(net.minecraft.server.level.ServerLevel level, java.util.UUID id) {
        var c = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
        if (id != null && c.getSubLevel(id) instanceof ServerSubLevel s && !s.isRemoved()) {
            c.removeSubLevel(s, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
        }
    }

    /** Угол между ориентациями двух под-уровней, градусы (NaN - одного нет). */
    static double turnBetween(net.minecraft.server.level.ServerLevel level, java.util.UUID a, java.util.UUID b) {
        var c = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
        var sa = a == null ? null : c.getSubLevel(a);
        var sb = b == null ? null : c.getSubLevel(b);
        if (sa == null || sb == null) return Double.NaN;
        org.joml.Quaterniond d = new org.joml.Quaterniond(sa.logicalPose().orientation()).conjugate().mul(sb.logicalPose().orientation());
        return Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(d.w))));
    }

    static java.util.UUID subId(Object handle) {
        return ((ServerSubLevel) handle).getUniqueId();
    }

    /** Диагностика: где под-уровень id, его габарит и блоки его плота (куб r вокруг его плота по границам). */
    static String describeSub(net.minecraft.server.level.ServerLevel level, java.util.UUID id) {
        var s = id == null ? null : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getSubLevel(id);
        if (!(s instanceof ServerSubLevel ss) || ss.isRemoved()) return "none";
        var b = ss.boundingBox();
        java.util.Map<String, Integer> blocks = new java.util.TreeMap<>();
        var plot = ss.getPlot();
        BlockPos c = plot.getCenterBlock();
        for (int dx = -24; dx <= 24; dx++) for (int dy = -24; dy <= 24; dy++) for (int dz = -24; dz <= 24; dz++) {
            BlockPos q = c.offset(dx, dy, dz);
            if (!level.isLoaded(q)) continue;
            var st = level.getBlockState(q);
            if (st.isAir()) continue;
            if (!java.util.Objects.equals(dev.radarfcs.compat.SableCompat.containingId(level, q), id)) continue;
            blocks.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath() + "@" + q.toShortString(), 1, Integer::sum);
        }
        return String.format(java.util.Locale.ROOT, "pos %.1f %.1f %.1f box %.1f..%.1f/%.1f..%.1f/%.1f..%.1f blocks %s",
                ss.logicalPose().position().x(), ss.logicalPose().position().y(), ss.logicalPose().position().z(),
                b.minX(), b.maxX(), b.minY(), b.maxY(), b.minZ(), b.maxZ(), blocks);
    }

    /** Имя транспондера следующего корабля (для теста имён). */
    static final ThreadLocal<String> NAME = new ThreadLocal<>();

    /** Мировые границы корабля. */
    static net.minecraft.world.phys.AABB box(Object handle) {
        var b = ((ServerSubLevel) handle).boundingBox();
        return new net.minecraft.world.phys.AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    /** Диагностика: поза и габарит корабля, трек вычислителя и снаряды CBC по тикам. */
    static void probeShip(GameTestHelper h, Object handle, dev.radarfcs.block.FireControlBlockEntity be) {
        ServerSubLevel sub = (ServerSubLevel) handle;
        AtomicInteger tick = new AtomicInteger();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.LevelTickEvent.Pre e) -> {
            if (e.getLevel() != h.getLevel() || sub.isRemoved() || tick.get() > 60) return;
            var pp = sub.logicalPose().position();
            FcsMod.LOG.info("[radar_fcs probe] ship pre t={} pose=({} {} {})", tick.get(), f(pp.x()), f(pp.y()), f(pp.z()));
        });
        h.onEachTick(() -> {
            int t = tick.getAndIncrement();
            if (sub.isRemoved() || t > 60) return;
            var b = sub.boundingBox();
            var pp = sub.logicalPose().position();
            StringBuilder sb = new StringBuilder();
            for (var tr : be.sensor().all()) sb.append(String.format(java.util.Locale.ROOT, " track %s pos=(%.2f %.2f %.2f) vel=(%.2f %.2f %.2f) last=%d",
                    tr.name, tr.pos.x(), tr.pos.y(), tr.pos.z(), tr.vel.x(), tr.vel.y(), tr.vel.z(), tr.lastTick));
            for (AbstractCannonProjectile p : h.getLevel().getEntitiesOfClass(AbstractCannonProjectile.class, new AABB(pp.x(), pp.y(), pp.z(), pp.x(), pp.y(), pp.z()).inflate(80))) {
                sb.append(String.format(java.util.Locale.ROOT, " proj#%d=(%.2f %.2f %.2f)", p.getId(), p.getX(), p.getY(), p.getZ()));
                Vec3 v = p.getDeltaMovement();
                if (v.lengthSqr() > 1e-6) {
                    Vec3 a = p.position(), bpt = a.add(v.normalize().scale(1.0));
                    var hit = h.getLevel().clip(new net.minecraft.world.level.ClipContext(a, bpt, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS)
                        sb.append(" ahead=").append(h.getLevel().getBlockState(hit.getBlockPos())).append(" at ").append(hit.getBlockPos().toShortString());
                }
            }
            FcsMod.LOG.info("[radar_fcs probe] ship end t={} game={} box=({} {} {}) pose=({} {} {}){}", t, h.getLevel().getGameTime(),
                    f((b.minX() + b.maxX()) / 2), f((b.minY() + b.maxY()) / 2), f((b.minZ() + b.maxZ()) / 2), f(pp.x()), f(pp.y()), f(pp.z()), sb);
        });
    }

    private static String f(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    /**
     * Снаряд CBC прошёл через корабль. Габарит берётся вокруг текущей позы (boundingBox Sable отстаёт на тик),
     * учитывается и прошлый габарит - попадание засчитывается, если отрезок полёта за тик задел любой из них.
     */
    static AtomicInteger watchShipHits(GameTestHelper h, Object handle, String name) {
        ServerSubLevel sub = (ServerSubLevel) handle;
        AtomicInteger hits = new AtomicInteger();
        java.util.Map<Integer, Vec3> last = new java.util.HashMap<>();
        java.util.Set<Integer> counted = new java.util.HashSet<>();
        AABB[] prevBox = {null};
        h.onEachTick(() -> {
            if (sub.isRemoved()) return;
            var b = sub.boundingBox();
            var pp = sub.logicalPose().position();
            double hx = (b.maxX() - b.minX()) / 2, hy = (b.maxY() - b.minY()) / 2, hz = (b.maxZ() - b.minZ()) / 2;
            AABB box = new AABB(pp.x() - hx, pp.y() - hy, pp.z() - hz, pp.x() + hx, pp.y() + hy, pp.z() + hz).inflate(0.3);
            for (AbstractCannonProjectile p : h.getLevel().getEntitiesOfClass(AbstractCannonProjectile.class, box.inflate(80))) {
                Vec3 prev = last.getOrDefault(p.getId(), p.position()), cur = p.position();
                last.put(p.getId(), cur);
                if (counted.contains(p.getId())) continue;
                boolean hit = box.contains(cur) || box.clip(prev, cur).isPresent();
                if (!hit && prevBox[0] != null) hit = prevBox[0].contains(cur) || prevBox[0].clip(prev, cur).isPresent();
                if (hit) {
                    counted.add(p.getId());
                    hits.incrementAndGet();
                    FcsMod.LOG.info("[radar_fcs test] {}: projectile #{} hit ship box {}", name, p.getId(), box);
                } else if (prev.distanceTo(cur) > 0.1) {
                    double d = Math.sqrt(box.distanceToSqr(cur));
                    if (d < 8) FcsMod.LOG.info("[radar_fcs test] {}: projectile #{} near ship, gap {}", name, p.getId(),
                            String.format(java.util.Locale.ROOT, "%.2f", d));
                }
            }
            prevBox[0] = box;
        });
        return hits;
    }
}

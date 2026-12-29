package dev.radarfcs.compat;

import dev.radarfcs.FcsMod;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Физические конструкции Sable / Create Aeronautics через Sable companion (MIT).
 * Companion встроен в Create Radars, поэтому доступен всегда; без Sable он возвращает пустые результаты.
 * Блоки корабля живут в «плот»-координатах: для мировых позиций нужен перевод через позу корабля.
 */
public final class SableCompat {
    private static boolean broken;

    private SableCompat() {}

    /** Корабль: id, имя, мировой центр, мировые границы, скорость (блоков/тик). */
    public record Ship(UUID id, String name, Vec3 center, AABB box, Vec3 velocity, SubLevelAccess access) {
        public double radius() {
            return Math.max(1.0, Math.min(box.getXsize(), Math.min(box.getYsize(), box.getZsize())) * 0.5);
        }
    }

    @Nullable
    private static SableCompanion api() {
        if (broken) return null;
        try {
            return SableCompanion.INSTANCE;
        } catch (Throwable t) {
            broken = true;
            FcsMod.LOG.warn("[radar_fcs] Sable companion unavailable: {}", t.toString());
            return null;
        }
    }

    /** Когда последний раз писали в лог разовую ошибку Sable (не чаще раза в минуту). */
    private static long lastTransientLog = Long.MIN_VALUE;

    /**
     * Ошибка вызова Sable. Несовместимая версия (нет класса/метода) - совместимость выключается до перезапуска; разовая
     * ошибка (тело постройки только что удалено - разобрали, сломали) - только этот вызов, совместимость остаётся.
     */
    private static void fail(Throwable t) {
        if (t instanceof LinkageError) {
            if (!broken) FcsMod.LOG.warn("[radar_fcs] Sable companion incompatible, ships disabled: {}", t.toString());
            broken = true;
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastTransientLog > 60_000) {
            lastTransientLog = now;
            FcsMod.LOG.warn("[radar_fcs] Sable companion call failed (skipped): {}", t.toString());
        }
    }

    /**
     * Мир-модель (сцены Ponder, схематики Create - уровни из net.createmod): у Sable в нём ничего нет, а ошибка его
     * API выключила бы совместимость на всю игру - такие уровни не спрашиваем.
     */
    private static boolean virtual(Level level) {
        return level == null || level.getClass().getName().startsWith("net.createmod.");
    }

    /** Корабль, в плоте которого находится блок, или null (блок в обычном мире). */
    @Nullable
    public static SubLevelAccess containing(Level level, BlockPos pos) {
        SableCompanion api = api();
        if (api == null || virtual(level)) return null;
        try {
            return api.getContaining(level, (net.minecraft.core.Vec3i) pos);
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    @Nullable
    public static UUID containingId(Level level, BlockPos pos) {
        SubLevelAccess s = containing(level, pos);
        return s == null ? null : s.getUniqueId();
    }

    /** Корабль, на котором стоит или едет сущность. */
    @Nullable
    public static UUID trackingShipId(Entity e) {
        SableCompanion api = api();
        if (api == null) return null;
        try {
            SubLevelAccess s = api.getTrackingOrVehicleSubLevel(e);
            if (s == null) s = api.getContaining(e);
            return s == null ? null : s.getUniqueId();
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    /** Мировая позиция точки (если точка в плоте корабля - через позу корабля). */
    public static Vec3 toWorld(Level level, Vec3 pos) {
        SableCompanion api = api();
        if (api == null || virtual(level)) return pos;
        try {
            return api.projectOutOfSubLevel(level, (net.minecraft.core.Position) pos);
        } catch (Throwable t) {
            fail(t);
            return pos;
        }
    }

    /**
     * Клиент: мировая точка в позе, в которой постройка Sable рисуется в этом кадре (между тиками), - чтобы вид камеры
     * на движущейся постройке не дёргался относительно неё. Точка не в постройке - как есть.
     */
    public static Vec3 toWorldRender(Level level, BlockPos pos, Vec3 local, float partialTick) {
        SableCompanion api = api();
        if (api == null || virtual(level) || !level.isClientSide) return local;
        try {
            dev.ryanhcode.sable.companion.ClientSubLevelAccess c = api.getContainingClient((net.minecraft.core.Vec3i) pos);
            return c == null ? local : c.renderPose(partialTick).transformPosition(local);
        } catch (Throwable t) {
            return toWorld(level, local);                                  // на клиенте совместимость не выключаем
        }
    }

    /** Мировая позиция точки плота корабля по его текущей позе; null - тело постройки удалено. */
    @Nullable
    public static Vec3 pointToWorld(SubLevelAccess ship, Vec3 local) {
        try {
            return ship.logicalPose().transformPosition(local);
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    /** Направление из плот-координат корабля в мировые. */
    public static Vec3 dirToWorld(@Nullable SubLevelAccess ship, Vec3 dir) {
        if (ship == null) return dir;
        try {
            Quaterniondc q = ship.logicalPose().orientation();
            Vector3d v = q.transform(new Vector3d(dir.x, dir.y, dir.z));
            return new Vec3(v.x, v.y, v.z);
        } catch (Throwable t) {
            fail(t);
            return dir;
        }
    }

    /** Направление из мировых координат в плот-координаты корабля. */
    public static Vec3 dirToLocal(@Nullable SubLevelAccess ship, Vec3 dir) {
        if (ship == null) return dir;
        try {
            Quaterniondc q = ship.logicalPose().orientation();
            Vector3d v = q.transformInverse(new Vector3d(dir.x, dir.y, dir.z));
            return new Vec3(v.x, v.y, v.z);
        } catch (Throwable t) {
            fail(t);
            return dir;
        }
    }

    /** Скорость точки корабля (в плот-координатах), блоков/тик. */
    public static Vec3 pointVelocity(Level level, @Nullable SubLevelAccess ship, Vec3 localPoint) {
        SableCompanion api = api();
        if (api == null || ship == null) return Vec3.ZERO;
        try {
            return rawPointVelocity(api, level, ship, localPoint);
        } catch (Throwable t) {
            fail(t);
            return Vec3.ZERO;
        }
    }

    /** Скорость точки, блоков/тик; тело постройки удалено - исключение. */
    private static Vec3 rawPointVelocity(SableCompanion api, Level level, SubLevelAccess ship, Vec3 localPoint) {
        Vector3d v = api.getVelocity(level, ship, new Vector3d(localPoint.x, localPoint.y, localPoint.z), new Vector3d());
        return new Vec3(v.x / 20.0, v.y / 20.0, v.z / 20.0);
    }

    /** Скорость центра масс корабля, блоков/тик (Sable отдаёт блоки/сек). */
    public static Vec3 velocity(Level level, SubLevelAccess ship) {
        try {
            Vector3dc rp = ship.logicalPose().rotationPoint();
            return pointVelocity(level, ship, new Vec3(rp.x(), rp.y(), rp.z()));
        } catch (Throwable t) {
            fail(t);
            return Vec3.ZERO;
        }
    }

    /** Имя корабля: заданное в Sable или «ship-» и начало его id (как у отметок радара). */
    public static String name(SubLevelAccess s) {
        String name = s.getName();
        return name == null || name.isBlank() ? "ship-" + s.getUniqueId().toString().substring(0, 4) : name;
    }

    /** Корабль для вычислителя; тело постройки удалено (разобрали в этом тике) - исключение. */
    public static Ship describe(Level level, SubLevelAccess s) {
        BoundingBox3dc b = s.boundingBox();
        AABB box = new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
        String name = name(s);
        // центр масс: к нему относится скорость от физики Sable (центр габарита при вращении «гуляет»).
        // Габарит Sable отстаёт от позы на тик: у быстрого корабля центр масс впереди габарита на перемещение
        // за тик, и центр габарита дал бы цель с опозданием на тик (3.5 блока на 70 м/с)
        SableCompanion api = api();
        Vector3dc rp0 = s.logicalPose().rotationPoint();
        Vec3 vel = api == null ? Vec3.ZERO : rawPointVelocity(api, level, s, new Vec3(rp0.x(), rp0.y(), rp0.z()));
        Vec3 center = box.getCenter();
        try {
            Vector3dc rp = s.logicalPose().rotationPoint();
            Vec3 com = s.logicalPose().transformPosition(new Vec3(rp.x(), rp.y(), rp.z()));
            if (box.expandTowards(vel).expandTowards(vel.scale(-1)).inflate(1.0).contains(com)) center = com;
        } catch (Throwable ignored) {
        }
        return new Ship(s.getUniqueId(), name, center, box, vel, s);
    }

    /** Мировые границы корабля, в плоте которого блок, или null (блок в обычном мире). */
    @Nullable
    public static AABB worldBox(Level level, BlockPos pos) {
        SubLevelAccess s = containing(level, pos);
        if (s == null) return null;
        try {
            BoundingBox3dc b = s.boundingBox();
            return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    /** Корабли, пересекающие мировую область. */
    public static List<Ship> shipsIn(Level level, AABB area) {
        List<Ship> out = new ArrayList<>();
        SableCompanion api = api();
        if (api == null || virtual(level)) return out;
        try {
            for (SubLevelAccess s : api.getAllIntersecting(level, new BoundingBox3d(area))) {
                if (s == null) continue;
                try {
                    out.add(describe(level, s));
                } catch (Throwable t) {
                    if (t instanceof LinkageError) throw t;
                    // тело постройки удалено (разобрали подшипник, сломали корабль в этом тике) - пропустить её
                }
            }
        } catch (Throwable t) {
            fail(t);
        }
        return out;
    }

    @Nullable
    public static Ship find(Level level, UUID id, Vec3 near, double searchRadius) {
        for (Ship s : shipsIn(level, new AABB(near, near).inflate(searchRadius))) {
            if (s.id().equals(id)) return s;
        }
        return null;
    }

    /** Блок постройки для прицеливания: место в плоте, точка блока (плот), полноценный ли он (целый куб). */
    public record CoreBlock(BlockPos pos, Vec3 point, boolean full) {}

    /** Больше блоков за один поиск {@link #coreBlock} не смотрим (пустая середина до 64 x 64 x 64 помещается). */
    private static final int CORE_SCAN = 300_000;

    /**
     * Полноценный блок (целый куб) постройки, ближайший к её центру масс: сам центр у полых, рамных и Г-образных построек -
     * в воздухе. Полноценных нет - ближайший блок с любой твёрдой частью; ничего не найдено - null. Обход - кубическими
     * слоями от центра наружу в пределах габарита, только по загруженным чанкам: обычно хватает нескольких слоёв.
     */
    @Nullable
    public static CoreBlock coreBlock(Level level, Ship ship) {
        try {
            var pose = ship.access().logicalPose();
            Vector3dc rp = pose.rotationPoint();
            Vec3 c = new Vec3(rp.x(), rp.y(), rp.z());
            // габарит мировой и отстаёт от позы на тик: в плот - по углам, с запасом
            AABB w = ship.box().inflate(1 + ship.velocity().length());
            Vec3 first = pose.transformPositionInverse(new Vec3(w.minX, w.minY, w.minZ));
            AABB box = new AABB(first, first);
            for (int i = 1; i < 8; i++) {
                Vec3 v = pose.transformPositionInverse(new Vec3((i & 1) == 0 ? w.minX : w.maxX, (i & 2) == 0 ? w.minY : w.maxY,
                        (i & 4) == 0 ? w.minZ : w.maxZ));
                box = box.minmax(new AABB(v, v));
            }
            BlockPos o = BlockPos.containing(c), lo = BlockPos.containing(box.minX, box.minY, box.minZ), hi = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
            int last = Math.max(Math.max(Math.max(o.getX() - lo.getX(), hi.getX() - o.getX()), Math.max(o.getY() - lo.getY(), hi.getY() - o.getY())),
                    Math.max(o.getZ() - lo.getZ(), hi.getZ() - o.getZ()));
            net.minecraft.world.level.BlockGetter blocks = plain(level);
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            CoreBlock full = null, part = null;
            double fullD = Double.POSITIVE_INFINITY, partD = Double.POSITIVE_INFINITY;
            int seen = 0;
            for (int r = 0; r <= last && seen < CORE_SCAN; r++) {
                if (r > 0 && (r - 0.5) * (r - 0.5) > fullD) break;       // в этом слое и дальше ближе уже не будет
                for (int x = Math.max(o.getX() - r, lo.getX()); x <= Math.min(o.getX() + r, hi.getX()); x++) {
                    for (int y = Math.max(o.getY() - r, lo.getY()); y <= Math.min(o.getY() + r, hi.getY()); y++) {
                        boolean face = Math.abs(x - o.getX()) == r || Math.abs(y - o.getY()) == r;
                        int z0 = face ? Math.max(o.getZ() - r, lo.getZ()) : o.getZ() - r, z1 = face ? Math.min(o.getZ() + r, hi.getZ()) : o.getZ() + r;
                        for (int z = z0; z <= z1; z += face ? 1 : 2 * r) {
                            if (z < lo.getZ() || z > hi.getZ()) continue;
                            seen++;
                            q.set(x, y, z);
                            var st = blocks.getBlockState(q);
                            if (st.isAir()) continue;
                            boolean cube = st.isCollisionShapeFullBlock(blocks, q);
                            if (!cube && full != null) continue;
                            Vec3 at = Vec3.atCenterOf(q);
                            if (!cube) {
                                var shape = st.getCollisionShape(blocks, q);
                                if (shape.isEmpty()) continue;
                                at = shape.bounds().getCenter().add(x, y, z);
                            }
                            double d = at.distanceToSqr(c);
                            if (d >= (cube ? fullD : partD) || !ship.id().equals(containingId(level, q))) continue;
                            if (cube) {
                                fullD = d;
                                full = new CoreBlock(q.immutable(), at, true);
                            } else {
                                partD = d;
                                part = new CoreBlock(q.immutable(), at, false);
                            }
                        }
                    }
                }
            }
            return full != null ? full : part;
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    /** Блок, найденный {@link #coreBlock}, ещё на месте (не сломан, не заменён неполным). */
    public static boolean coreStands(Level level, CoreBlock b) {
        net.minecraft.world.level.BlockGetter blocks = plain(level);
        var st = blocks.getBlockState(b.pos());
        return b.full() ? st.isCollisionShapeFullBlock(blocks, b.pos()) : !st.getCollisionShape(blocks, b.pos()).isEmpty();
    }

    /** Лучи длиннее этого не трассируем: такой луч - признак смешанных координат (мир и плот), а не взгляда. */
    public static final double MAX_RAY = 1024;

    /**
     * Блоки уровня «как есть», без надстройки Sable. Sable переписывает {@code BlockGetter.clip}: у {@code Level} он
     * добавляет к лучу постройки (точка попадания - в координатах плота!) и переводит в мир концы луча, лежащие в
     * плоте, - каждый отдельно. Луч в координатах плота, у которого в плоте только один конец, превращается в луч на
     * миллионы блоков (мир - плот), и трассировка зависает на секунды. Через эту обёртку (не {@code Level}) трассировка
     * идёт только по блокам, как в ванили.
     *
     * <p>На сервере чанк берётся только готовый ({@code getChunkNow}; плоты Sable он тоже отдаёт): незагруженные и ещё
     * загружающиеся чанки - пустота. Обычный {@code Level.getBlockState} на сервере чанк догружает или генерирует прямо
     * в тике (луч на сотни блоков в сторону от игрока - зависание сервера на секунды).
     */
    public static net.minecraft.world.level.BlockGetter plain(Level level) {
        if (level instanceof net.minecraft.server.level.ServerLevel sl) return new ReadyBlocks(sl);
        return new net.minecraft.world.level.BlockGetter() {
            @Nullable
            @Override
            public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos pos) {
                return level.getBlockEntity(pos);
            }

            @Override
            public net.minecraft.world.level.block.state.BlockState getBlockState(BlockPos pos) {
                return level.getBlockState(pos);
            }

            @Override
            public net.minecraft.world.level.material.FluidState getFluidState(BlockPos pos) {
                return level.getFluidState(pos);
            }

            @Override
            public int getHeight() {
                return level.getHeight();
            }

            @Override
            public int getMinBuildHeight() {
                return level.getMinBuildHeight();
            }
        };
    }

    /** Блоки серверного мира только из готовых чанков. На один луч - один экземпляр (помнит последний чанк). */
    private static final class ReadyBlocks implements net.minecraft.world.level.BlockGetter {
        private final net.minecraft.server.level.ServerLevel level;
        private boolean cached;
        private long cachedKey;
        @Nullable
        private net.minecraft.world.level.chunk.LevelChunk cachedChunk;

        ReadyBlocks(net.minecraft.server.level.ServerLevel level) {
            this.level = level;
        }

        @Nullable
        private net.minecraft.world.level.chunk.LevelChunk chunk(BlockPos pos) {
            if (level.isOutsideBuildHeight(pos)) return null;
            int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
            long key = net.minecraft.world.level.ChunkPos.asLong(cx, cz);
            if (!cached || key != cachedKey) {
                cachedChunk = level.getChunkSource().getChunkNow(cx, cz);
                cachedKey = key;
                cached = true;
            }
            return cachedChunk;
        }

        @Nullable
        @Override
        public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos pos) {
            net.minecraft.world.level.chunk.LevelChunk c = chunk(pos);
            return c == null ? null : c.getBlockEntity(pos);
        }

        @Override
        public net.minecraft.world.level.block.state.BlockState getBlockState(BlockPos pos) {
            net.minecraft.world.level.chunk.LevelChunk c = chunk(pos);
            return c == null ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : c.getBlockState(pos);
        }

        @Override
        public net.minecraft.world.level.material.FluidState getFluidState(BlockPos pos) {
            net.minecraft.world.level.chunk.LevelChunk c = chunk(pos);
            return c == null ? net.minecraft.world.level.material.Fluids.EMPTY.defaultFluidState() : c.getFluidState(pos);
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }
    }

    /**
     * Луч from-to только по блокам самого мира (без построек Sable), точка попадания - в мировых координатах.
     * null - промах или луч негодный (длиннее {@link #MAX_RAY}, NaN).
     */
    @Nullable
    public static Vec3 clipWorld(Level level, Vec3 from, Vec3 to) {
        double len = from.distanceTo(to);
        if (!(len <= MAX_RAY)) return null;
        net.minecraft.world.phys.BlockHitResult bh = plain(level).clip(new net.minecraft.world.level.ClipContext(from, to,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return bh.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? null : bh.getLocation();
    }

    /**
     * Постройки одного орудия: те, в плотах которых стоят его части, и соседние с ними (габариты касаются, rounds
     * раз) - поворотная платформа без частей мода между подшипниками тоже попадает. exclude - основание (корабль
     * или постройка под приводом курса): его и всё, что достаётся только через него, не берём.
     */
    public static java.util.Set<UUID> cluster(Level level, java.util.Collection<BlockPos> parts, java.util.Set<UUID> exclude, int rounds) {
        java.util.Map<UUID, SubLevelAccess> found = new java.util.HashMap<>();
        SableCompanion api = api();
        if (api == null || virtual(level)) return java.util.Set.of();
        try {
            for (BlockPos p : parts) {
                SubLevelAccess s = containing(level, p);
                if (s != null && !exclude.contains(s.getUniqueId())) found.put(s.getUniqueId(), s);
            }
            java.util.List<SubLevelAccess> frontier = new ArrayList<>(found.values());
            for (int r = 0; r < rounds && !frontier.isEmpty(); r++) {
                java.util.List<SubLevelAccess> next = new ArrayList<>();
                for (SubLevelAccess s : frontier) {
                    BoundingBox3dc b = s.boundingBox();
                    AABB box = new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).inflate(1.0);
                    for (SubLevelAccess o : api.getAllIntersecting(level, new BoundingBox3d(box))) {
                        if (o == null || exclude.contains(o.getUniqueId()) || found.containsKey(o.getUniqueId())) continue;
                        found.put(o.getUniqueId(), o);
                        next.add(o);
                    }
                }
                frontier = next;
            }
        } catch (Throwable t) {
            fail(t);
        }
        return found.keySet();
    }

    /** Попадание луча в постройку Sable: точка в мире, скорость этой точки (блоков/тик), id постройки. */
    public record ShipHit(Vec3 point, Vec3 velocity, UUID ship, net.minecraft.core.BlockPos block) {}

    /**
     * Луч from-to по блокам построек Sable (кораблей, поворотных частей): луч переводится в координаты каждой постройки
     * на пути (её плот) и проверяется по её блокам. Ближайшее попадание или null. ignore - своя постройка (камера на ней).
     *
     * @param blocks   откуда брать блоки плота (на сервере - только загруженные чанки). {@code Level} сюда передавать
     *                 нельзя (см. {@link #plain}) - он заменяется обёрткой
     * @param velocity считать ли скорость точки (на клиенте не нужна)
     */
    @Nullable
    public static ShipHit clipShips(Level level, Vec3 from, Vec3 to, java.util.function.Predicate<UUID> ignore, net.minecraft.world.level.BlockGetter blocks,
                                    boolean velocity) {
        SableCompanion api = api();
        if (api == null || virtual(level)) return null;
        double len = from.distanceTo(to);
        if (!(len <= MAX_RAY)) return null;                              // NaN или концы в разных системах координат
        if (blocks instanceof Level l) blocks = plain(l);                // иначе Sable «переведёт» луч плота в мир
        ShipHit best = null;
        double bestD = Double.POSITIVE_INFINITY;
        try {
            AABB area = new AABB(from, to).inflate(1);
            for (SubLevelAccess s : api.getAllIntersecting(level, new BoundingBox3d(area))) {
                if (s == null || ignore.test(s.getUniqueId())) continue;
                BoundingBox3dc b = s.boundingBox();
                AABB box = new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).inflate(0.5);
                if (!box.contains(from) && box.clip(from, to).isEmpty()) continue;
                var pose = s.logicalPose();
                Vec3 lf = pose.transformPositionInverse(from), lt = pose.transformPositionInverse(to);
                if (!(lf.distanceTo(lt) <= len + 8)) continue;             // поза с масштабом или мусором - не трассируем
                net.minecraft.world.phys.BlockHitResult bh = blocks.clip(new net.minecraft.world.level.ClipContext(lf, lt,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                        net.minecraft.world.phys.shapes.CollisionContext.empty()));
                if (bh.getType() == net.minecraft.world.phys.HitResult.Type.MISS) continue;
                Vec3 w = pose.transformPosition(bh.getLocation());
                double d = w.distanceToSqr(from);
                if (d < bestD) {
                    bestD = d;
                    Vec3 v = velocity ? pointVelocity(level, s, bh.getLocation()) : Vec3.ZERO;
                    best = new ShipHit(w, v, s.getUniqueId(), bh.getBlockPos().immutable());
                }
            }
        } catch (Throwable t) {
            // на клиенте часть API Sable может быть недоступна - без построек, совместимость не выключаем
            if (!level.isClientSide) fail(t);
            return null;
        }
        return best;
    }
}

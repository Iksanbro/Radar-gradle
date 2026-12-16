package dev.radarfcs.link;

import dev.radarfcs.block.CameraBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Просмотр через дальнюю камеру - как если бы игрок стоял у неё. Пока игрок смотрит через камеру в выгруженных чанках
 * (или дальше половины своей дальности прорисовки), сервер считает его чанки от глаза камеры: загружает и симулирует
 * территорию вокруг неё на дальность прорисовки и отправляет её игроку (миксины {@code ChunkMapCameraMixin} - тикет
 * игрока и отслеживание чанков, {@code TrackedEntityCameraMixin} - какие сущности ему видны). Тело игрока у монитора
 * держит свой тикет (чанк с телом и соседние загружены и тикают). Мобы у камеры не исчезают «без игрока поблизости»
 * ({@link #nearView}). Камера, через которую никто не смотрит, ничего не грузит.
 */
public final class CameraViews {
    /** Просмотр: измерение, камера, глаз камеры (центр загрузки), чанк тела игрока (его тикет). */
    private record View(ResourceKey<Level> dim, BlockPos camera, Vec3 eye, ChunkPos body) {}

    private static final Map<UUID, View> VIEWS = new HashMap<>();
    /** Тело игрока, пока он смотрит через дальнюю камеру. */
    private static final TicketType<ChunkPos> BODY = TicketType.create("radar_fcs_camera_body", Comparator.comparingLong(ChunkPos::toLong));
    /** Радиус тикета тела: чанк с телом тикает (сущности), соседние - блоки. */
    private static final int BODY_RADIUS = 2;
    /** Мобы ближе этого к глазу камеры не исчезают (как у игрока - 128 блоков). */
    private static final double KEEP_MOBS = 128;

    private CameraViews() {}

    /** Секция, от которой сервер считает чанки игрока (null - обычная, от самого игрока). */
    @Nullable
    public static SectionPos section(ServerPlayer p) {
        View v = view(p);
        return v == null ? null : SectionPos.of(BlockPos.containing(v.eye));
    }

    /** Чанк, от которого считается отслеживание чанков игрока (null - обычный). */
    @Nullable
    public static ChunkPos chunk(ServerPlayer p) {
        View v = view(p);
        return v == null ? null : new ChunkPos(BlockPos.containing(v.eye));
    }

    /** Откуда игрок «видит» сущности (null - от себя). */
    @Nullable
    public static Vec3 eye(ServerPlayer p) {
        View v = view(p);
        return v == null ? null : v.eye;
    }

    public static boolean viewing(UUID player) {
        return VIEWS.containsKey(player);
    }

    @Nullable
    private static View view(ServerPlayer p) {
        if (VIEWS.isEmpty()) return null;
        View v = VIEWS.get(p.getUUID());
        return v != null && v.dim == p.level().dimension() ? v : null;
    }

    /** Дальность прорисовки игрока, чанков (как у сервера: запрошенная клиентом, не больше серверной). */
    public static int viewDistance(ServerPlayer p) {
        int server = p.server.getPlayerList().getViewDistance();
        int req = p.requestedViewDistance();
        return Math.max(2, Math.min(server, req > 0 ? req : server));
    }

    /**
     * Нужен ли просмотр «как игрок у камеры»: чанк камеры не был загружен или камера дальше половины дальности
     * прорисовки игрока (иначе её окрестности у игрока и так есть - вид открывается сразу).
     */
    public static boolean remote(ServerPlayer p, Vec3 eye, boolean wasLoaded) {
        if (!wasLoaded) return true;
        ChunkPos a = p.chunkPosition(), b = new ChunkPos(BlockPos.containing(eye));
        return Math.max(Math.abs(a.x - b.x), Math.abs(a.z - b.z)) > viewDistance(p) / 2;
    }

    /** Начать просмотр через камеру: тело - под тикет, загрузка и отправка чанков - от глаза камеры. */
    public static void begin(ServerPlayer p, CameraBlockEntity cam) {
        end(p);
        ServerLevel level = p.serverLevel();
        ChunkPos body = p.chunkPosition();
        level.getChunkSource().addRegionTicket(BODY, body, BODY_RADIUS, body, true);
        VIEWS.put(p.getUUID(), new View(level.dimension(), cam.getBlockPos().immutable(), cam.eye(), body));
        level.getChunkSource().move(p);
    }

    /** Закончить просмотр: чанки игрока - снова от него самого. */
    public static void end(ServerPlayer p) {
        View v = VIEWS.remove(p.getUUID());
        if (v == null) return;
        release(p.server, v);
        if (p.level().dimension() == v.dim) p.serverLevel().getChunkSource().move(p);
    }

    /** Камера перестала слушаться игрока (вышел, отобрали, монитор без питания). */
    public static void end(MinecraftServer server, UUID player, BlockPos camera) {
        View v = VIEWS.get(player);
        if (v == null || !v.camera.equals(camera)) return;
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null) {
            end(p);
        } else {
            VIEWS.remove(player);
            release(server, v);
        }
    }

    private static void release(MinecraftServer server, View v) {
        ServerLevel level = server.getLevel(v.dim);
        if (level != null) level.getChunkSource().removeRegionTicket(BODY, v.body, BODY_RADIUS, v.body, true);
    }

    /** Раз в тик: просмотр действует, пока камера на месте и слушается игрока; тикет тела и центр загрузки - за ними. */
    public static void tick(MinecraftServer server) {
        if (VIEWS.isEmpty()) return;
        for (UUID id : new ArrayList<>(VIEWS.keySet())) {
            View v = VIEWS.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            ServerLevel level = server.getLevel(v.dim);
            if (p == null || level == null || p.level() != level || !p.isAlive()) {
                VIEWS.remove(id);
                release(server, v);
                continue;
            }
            if (!level.isLoaded(v.camera) || !(level.getBlockEntity(v.camera) instanceof CameraBlockEntity cam) || !cam.acceptsControl(id)) {
                end(p);
                continue;
            }
            ChunkPos body = p.chunkPosition();
            Vec3 eye = cam.eye();
            boolean moved = eye.distanceToSqr(v.eye) > 0.25;
            // сущности в чанках, дошедших до игрока позже, привязываются к нему, только когда он «двигается» -
            // а тело у монитора стоит: раз в полсекунды тот же пересчёт, что при шаге игрока
            if (!moved && server.getTickCount() % 10 == 0) level.getChunkSource().move(p);
            if (body.equals(v.body) && !moved) continue;
            if (!body.equals(v.body)) {
                level.getChunkSource().addRegionTicket(BODY, body, BODY_RADIUS, body, true);
                level.getChunkSource().removeRegionTicket(BODY, v.body, BODY_RADIUS, v.body, true);
            }
            SectionPos was = SectionPos.of(BlockPos.containing(v.eye));
            VIEWS.put(id, new View(v.dim, v.camera, moved ? eye : v.eye, body));
            // камера на корабле Sable едет - центр загрузки за ней
            if (moved && !SectionPos.of(BlockPos.containing(eye)).equals(was)) level.getChunkSource().move(p);
        }
    }

    /** Кто-то смотрит через камеру рядом с точкой (моб у камеры не исчезает «без игрока поблизости»). */
    public static boolean nearView(Level level, Vec3 pos) {
        if (VIEWS.isEmpty()) return false;
        for (View v : VIEWS.values()) {
            if (v.dim == level.dimension() && v.eye.distanceToSqr(pos) <= KEEP_MOBS * KEEP_MOBS) return true;
        }
        return false;
    }

    /** Игроки, которые сейчас смотрят через дальние камеры (тесты, отладка). */
    public static List<UUID> viewers() {
        return List.copyOf(VIEWS.keySet());
    }

    public static void clear() {
        VIEWS.clear();
    }
}

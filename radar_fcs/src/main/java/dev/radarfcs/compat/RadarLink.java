package dev.radarfcs.compat;

import com.happysg.radar.block.controller.id.IDManager;
import com.happysg.radar.block.radar.behavior.IRadar;
import com.happysg.radar.block.radar.track.RadarTrack;
import dev.radarfcs.FcsConfig;
import dev.radarfcs.FcsMod;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Необязательная связь с Create: Radars (если он установлен). Используются только методы, общие для версий 0.4.9.x и 5.x:
 * IRadar.getTracks/getRange/isRunning/getWorldPos и RadarTrack.getId/getPosition/getVelocity/
 * getScannedTime/getTrackCategory/getEntityType. Любая несовместимость отключает интеграцию без падения игры.
 */
public final class RadarLink {
    private static boolean apiBroken;

    private RadarLink() {}

    /** Цель радара в нейтральном виде. category - имя категории Create Radars (HOSTILE, PLAYER, SABLE...). */
    public record Contact(String id, String category, Vec3 position, Vec3 velocity, long scannedTime, String entityType) {}

    private static void fail(Throwable t) {
        if (!apiBroken) FcsMod.LOG.warn("[radar_fcs] Create Radars API mismatch, falling back to direct sensing: {}", t.toString());
        apiBroken = true;
    }

    public static boolean apiAvailable() { return Mods.CREATE_RADARS && !apiBroken; }

    /** Блок-радар: реализует IRadar или его ID указан в конфиге. */
    public static boolean isRadar(BlockEntity be) {
        if (!Mods.CREATE_RADARS) return false;
        if (!apiBroken) {
            try {
                if (be instanceof IRadar) return true;
            } catch (Throwable t) {
                fail(t);
            }
        }
        String id = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString();
        return FcsConfig.RADAR_BLOCKS.get().contains(id);
    }

    /** Монитор Create Radars (любой блок стены). */
    public static boolean isMonitor(BlockEntity be) {
        if (!Mods.CREATE_RADARS) return false;
        try {
            return be instanceof com.happysg.radar.block.monitor.MonitorBlockEntity;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Цель, выбранная игроком на мониторе Create Radars (id трека: UUID сущности или корабля), или null.
     * Выбор хранится у ведущего блока монитора: 0.4.9.x - getController(), 5.x - getMonitorControllerPos().
     */
    @Nullable
    public static String monitorSelection(BlockEntity be) {
        if (!isMonitor(be)) return null;
        try {
            com.happysg.radar.block.monitor.MonitorBlockEntity m = (com.happysg.radar.block.monitor.MonitorBlockEntity) be;
            com.happysg.radar.block.monitor.MonitorBlockEntity master = monitorController(m);
            String sel = master != null ? master.selectedEntity : m.selectedEntity;
            return sel == null || sel.isEmpty() ? null : sel;
        } catch (Throwable t) {
            return null;
        }
    }

    @Nullable
    private static com.happysg.radar.block.monitor.MonitorBlockEntity monitorController(com.happysg.radar.block.monitor.MonitorBlockEntity m) {
        java.lang.reflect.Method get = method(m.getClass(), "getController");
        if (get != null) {
            try {
                Object c = get.invoke(m);
                if (c instanceof com.happysg.radar.block.monitor.MonitorBlockEntity mc) return mc;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // 5.x
            }
        }
        java.lang.reflect.Method pos = method(m.getClass(), "getMonitorControllerPos");
        if (pos != null) {
            try {
                Object p = pos.invoke(m);
                if (p instanceof BlockPos bp && m.getLevel() != null
                        && m.getLevel().getBlockEntity(bp) instanceof com.happysg.radar.block.monitor.MonitorBlockEntity mc) return mc;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // нет ведущего
            }
        }
        return null;
    }

    /**
     * Публичные методы без параметров по классу и имени: ищутся один раз (раньше - {@code getMethod} при каждом вызове,
     * а отсутствующий в этой версии Create: Radars метод ещё и бросал исключение - каждый тик монитора и каждый кадр).
     */
    private static final java.util.Map<Class<?>, java.util.Map<String, java.util.Optional<java.lang.reflect.Method>>> METHODS =
            new java.util.concurrent.ConcurrentHashMap<>();

    @Nullable
    private static java.lang.reflect.Method method(Class<?> c, String name) {
        return METHODS.computeIfAbsent(c, k -> new java.util.concurrent.ConcurrentHashMap<>()).computeIfAbsent(name, n -> {
            try {
                return java.util.Optional.of(c.getMethod(n));
            } catch (NoSuchMethodException | RuntimeException | LinkageError e) {
                return java.util.Optional.empty();
            }
        }).orElse(null);
    }

    public static boolean isRunning(BlockEntity be) {
        if (!Mods.CREATE_RADARS) return false;
        if (apiBroken) return true;
        try {
            return !(be instanceof IRadar r) || r.isRunning();
        } catch (Throwable t) {
            fail(t);
            return true;
        }
    }

    public static float range(BlockEntity be) {
        if (!apiAvailable()) return 0;
        try {
            return be instanceof IRadar r ? r.getRange() : 0;
        } catch (Throwable t) {
            fail(t);
            return 0;
        }
    }

    /**
     * Куда смотрит луч радара: мировой курс в градусах (0 - на юг, +Z; 90 - на восток, +X), как его отдаёт
     * IRadar.getGlobalAngle(); NaN - неизвестно.
     */
    public static float angle(BlockEntity be) {
        if (!apiAvailable() || !(be instanceof IRadar r)) return Float.NaN;
        try {
            return r.getGlobalAngle();
        } catch (Throwable t) {
            return Float.NaN;
        }
    }

    /** Скорость поворота луча, градусов за тик (0 - неподвижный радар); есть только в Create Radars 5.x. */
    public static float sweepSpeed(BlockEntity be) {
        Object v = callFloat(be, "getDisplayAngularSpeedDegreesPerTick", "getSweepAngularSpeedDegreesPerTick");
        return v instanceof Float f && Float.isFinite(f) ? f : 0;
    }

    /** Ширина луча (обзора), градусов; у 0.4.9.x метода нет - по виду радара. */
    public static float fov(BlockEntity be, boolean rotating) {
        Object v = callFloat(be, "getDisplayFovDegrees", "getFovDegrees");
        if (v instanceof Float f && f > 0 && f <= 360) return f;
        return rotating ? 30 : 45;
    }

    @Nullable
    private static Object callFloat(BlockEntity be, String... names) {
        if (!apiAvailable() || !(be instanceof IRadar)) return null;
        for (String n : names) {
            java.lang.reflect.Method m = method(be.getClass(), n);
            if (m == null) continue;                                       // нет в этой версии
            try {
                return m.invoke(be);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // сбой вызова - следующее имя
            }
        }
        return null;
    }

    /** Позиция радара, которую он сам сообщает (у радара на корабле - мировая). */
    public static BlockPos worldPos(BlockEntity be) {
        if (apiAvailable()) {
            try {
                if (be instanceof IRadar r && r.getWorldPos() != null) return r.getWorldPos();
            } catch (Throwable t) {
                fail(t);
            }
        }
        return be.getBlockPos();
    }

    /** Цели радара; null, если API недоступно. */
    @Nullable
    public static List<Contact> contacts(BlockEntity be) {
        if (!apiAvailable() || !(be instanceof IRadar)) return null;
        try {
            IRadar r = (IRadar) be;
            Collection<RadarTrack> tracks = r.getTracks();
            List<Contact> out = new ArrayList<>(tracks == null ? 0 : tracks.size());
            if (tracks == null) return out;
            for (RadarTrack t : List.copyOf(tracks)) {
                if (t == null || t.getPosition() == null) continue;
                Vec3 v = t.getVelocity() == null ? Vec3.ZERO : t.getVelocity();
                out.add(new Contact(t.getId(), t.getTrackCategory().name(), t.getPosition(), v,
                        t.getScannedTime(), String.valueOf(t.getEntityType())));
            }
            return out;
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    /**
     * Корабль отмечен идентификационным транспондером Create Radars с секретным ID из списка своих.
     * Пустой список - функция отключена.
     */
    public static boolean shipHasFriendlyRadarId(UUID ship, List<? extends String> friendlyIds) {
        if (friendlyIds.isEmpty() || !apiAvailable()) return false;
        try {
            IDManager.IDRecord rec = IDManager.getIDRecordByShipId(ship);
            return rec != null && friendlyIds.contains(rec.secretID());
        } catch (Throwable t) {
            return false;
        }
    }
}

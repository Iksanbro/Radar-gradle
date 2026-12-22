package dev.radarfcs.block;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.radarfcs.FcsConfig;
import dev.radarfcs.FcsDev;
import dev.radarfcs.compat.CbcMount;
import dev.radarfcs.compat.RadarLink;
import dev.radarfcs.compat.SableCompat;
import dev.radarfcs.core.EngageSettings;
import dev.radarfcs.core.Track;
import dev.radarfcs.core.Vec;
import dev.radarfcs.energy.EnergyBuffer;
import dev.radarfcs.fcs.FcsControl;
import dev.radarfcs.fcs.ManualAim;
import dev.radarfcs.fcs.MountState;
import dev.radarfcs.fcs.SettingsNbt;
import dev.radarfcs.fcs.Status;
import dev.radarfcs.fcs.TargetSensor;
import dev.radarfcs.link.LinkKind;
import dev.radarfcs.link.LinkRegistry;
import dev.radarfcs.registry.FcsRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import org.jetbrains.annotations.Nullable;

/**
 * Вычислитель управления огнём.
 * Цикл: обнаружение станков и радаров (plug & play) -> сенсор и треки -> для каждой пушки
 * выбор ближайшей цели -> баллистическое решение с упреждением -> привод с ограничением скорости
 * и мёртвой зоной -> огонь, только если фактический ствол в допуске и траектория безопасна.
 */
public class FireControlBlockEntity extends BlockEntity implements IHaveGoggleInformation {

    private final TargetSensor sensor = new TargetSensor();
    private final Map<BlockPos, MountState> mounts = new LinkedHashMap<>();
    /** Радары Create Radars на линках. */
    private final List<BlockEntity> radars = new ArrayList<>();
    private int runningRadars;
    private long lastDiscover = Long.MIN_VALUE / 2;
    private boolean hold;
    @Nullable private UUID owner;
    private String ownerTeam = "";
    private Set<UUID> platformShips = Set.of();
    /**
     * Постройки Sable самих сборных орудий (поворотные части на подшипниках и платформы между ними): для всех пушек
     * этого вычислителя - свои, не цели и не помеха (как в 1.0). Корабль, на котором орудие стоит, сюда не входит.
     */
    private Set<UUID> turretShips = Set.of();
    /**
     * Бывшие поворотные части своих орудий (подшипник разобран или пересобран - постройка удалена, у новой другой id):
     * id -> до какого тика ещё свои. Трек удалённой постройки живёт ещё до 2 с (таймаут трека, отметка радара), и без
     * этого вычислитель наводился на место собственной поворотной части (стресс-тест: подшипник курса щёлкают ПКМ).
     */
    private final Map<UUID, Long> formerTurretShips = new HashMap<>();
    private static final int FORMER_TURRET_TICKS = 200;
    /** Свои для целей: поворотные части орудий и недавно бывшие ими. */
    private Set<UUID> ownTurretShips = Set.of();
    @Nullable private UUID ownShip;
    /** Настройки этого вычислителя (экран настроек). */
    private EngageSettings settings = new EngageSettings();
    /** Настройки с учётом памяти: в списках действуют первые capacity записей. */
    @Nullable private EngageSettings effective;
    /** Записей в каждом списке: 16 + 16 за каждый блок памяти с питанием в сети. */
    private int capacity = MemoryBlockEntity.BASE;
    private final List<BlockPos> memories = new ArrayList<>();
    /** Электричество (FE) и есть ли питание в этом тике. */
    private final EnergyBuffer energy = new EnergyBuffer(1024, this::setChanged);
    private boolean powered = true;
    /** false - пушки разобраны кнопкой «Разобрать» и не собираются автоматически. */
    private boolean assembleWanted = true;
    /** Выстрелы всех пушек по каждой цели и цели, сброшенные после заданного числа выстрелов. */
    private final Map<String, Integer> shotsAt = new java.util.HashMap<>();
    /** Понижения «сброса после N выстрелов» - общие для всех пушек вычислителя: id цели -> тик понижения. */
    private final Map<String, Long> demoted = new java.util.HashMap<>();
    /** Мониторы сети: с них назначение цели, на них - отметки целей под огнём; мониторы Create Radars - выбор цели. */
    private final List<BlockPos> linkedMonitors = new ArrayList<>();
    private final List<BlockPos> crMonitors = new ArrayList<>();
    /** Камеры сети: пока игрок смотрит через одну из них, пушки наводятся по её взгляду. */
    private final List<BlockPos> cameras = new ArrayList<>();

    // сводка для клиента (очки инженера) и Display Link
    private CompoundTag summary = new CompoundTag();
    private long lastSummary = Long.MIN_VALUE / 2;

    public FireControlBlockEntity(BlockPos pos, BlockState state) {
        super(FcsRegistry.FIRE_CONTROL_BE.get(), pos, state);
        virtual = false;
    }

    // ---------------------------------------------------------------- встроенный вычислитель (без блока)

    /**
     * Встроенный вычислитель без блока: камера, через которую смотрят (пушки сети слушаются камеры и без вычислителя),
     * и список орудий сети для монитора камер. Стоит на позиции камеры (монитора), ищет аппаратуру в её радарных сетях;
     * питание, радары, цели, автоприцел и сводка - не его: управляет только орудиями, которыми сейчас управляет камера,
     * остальные не трогает. Ранг - после всех настоящих вычислителей: станок, который видит вычислитель сети, остаётся за ним.
     */
    private final boolean virtual;

    private FireControlBlockEntity(ServerLevel level, BlockPos pos) {
        super(FcsRegistry.FIRE_CONTROL_BE.get(), pos.immutable(), FcsRegistry.FIRE_CONTROL.get().defaultBlockState());
        virtual = true;
        setLevel(level);
        powered = true;
    }

    /** Встроенный вычислитель на позиции pos (камера или монитор камер). */
    public static FireControlBlockEntity headless(ServerLevel level, BlockPos pos) {
        return new FireControlBlockEntity(level, pos);
    }

    /** Ранг встроенного вычислителя - после всех настоящих (в том числе без питания). */
    private static final int HEADLESS_RANK = 100_000;

    public boolean isHeadless() {
        return virtual;
    }

    /** Тик встроенного вычислителя камеры: пока через неё смотрят. */
    public void tickHeadless(ServerLevel level) {
        long now = level.getGameTime();
        if (discoverDue(now)) {
            discover(level, now);
            // сама камера (на её позиции стоит встроенный вычислитель) в поиске по сетям себя не находит
            if (!cameras.contains(worldPosition) && level.getBlockEntity(worldPosition) instanceof CameraBlockEntity) {
                cameras.add(worldPosition);
            }
        }
        List<ManualAim> manuals = manualAims(level, now);
        List<MountState> order = new ArrayList<>(mounts.size());
        for (MountState m : mounts.values()) if (m.turret == null || m.pos.equals(m.turret.leader)) order.add(m);
        for (MountState m : mounts.values()) if (m.turret != null && !m.pos.equals(m.turret.leader)) order.add(m);
        boolean docked = dev.radarfcs.dock.DockHold.any(level, now);
        for (MountState m : order) {
            ManualAim a = manualFor(manuals, m);
            if (a == null) {                                   // орудие не назначено камере - не трогаем
                FcsControl.standDown(level, this, m, Status.IDLE);
                continue;
            }
            if (docked && dev.radarfcs.dock.DockHold.held(level, SableCompat.containingId(level, m.pos), now)) {
                FcsControl.cease(level, m, Status.DOCKED);
                continue;
            }
            FcsControl.control(level, this, m, sensor, now, false, effectiveSettings().iffRule(), platformShips, null, a);
        }
    }

    /** Орудия сети для монитора камер без вычислителя: ключ -> подпись (поиск аппаратуры, без управления). */
    public static java.util.Map<Long, String> scanGuns(ServerLevel level, BlockPos pos) {
        FireControlBlockEntity f = new FireControlBlockEntity(level, pos);
        f.discover(level, level.getGameTime());
        java.util.Map<Long, String> out = f.gunLabels(level);
        for (MountState m : f.mounts.values()) m.stopListening();
        f.mounts.clear();
        return out;
    }

    @Override
    public void setChanged() {
        if (!virtual) super.setChanged();
    }

    // ---------------------------------------------------------------- приоритет в сети

    /** Наибольший номер приоритета вычислителя в сети (1 - главный). */
    public static final int MAX_PRIORITY = 99;
    /** Номер приоритета в радарной сети: 1..99, меньше - главнее; 0 - ещё не назначен (вычислитель вне сети). */
    private int netPriority;
    /** Номер задан игроком: при подключении к новой сети не переназначается. */
    private boolean netPriorityManual;
    /** Сети, в которых номер назначен автоматически (подключение к другой сети - новый номер). */
    private final Set<UUID> priorityNets = new HashSet<>();
    /** Текущие радарные сети вычислителя (обновляются при поиске аппаратуры). */
    private Set<UUID> networks = Set.of();
    /** Главный в своих сетях: ни у одного загруженного вычислителя этих сетей номер не меньше. */
    private boolean master = true;

    /** Порядок вычислителей сети: главный - первый (номер приоритета, при равных - позиция). */
    public static final java.util.Comparator<FireControlBlockEntity> BY_RANK =
            java.util.Comparator.comparingInt(FireControlBlockEntity::rank).thenComparingLong(f -> f.getBlockPos().asLong());

    /** Номер приоритета в сети (0 - не назначен). */
    public int networkPriority() {
        return netPriority;
    }

    /** Номер для сравнения: не назначенный - после всех, без питания - после всех с питанием (главным стал бы запасной). */
    public int rank() {
        if (virtual) return HEADLESS_RANK;
        return (netPriority <= 0 ? MAX_PRIORITY + 1 : netPriority) + (powered ? 0 : 1000);
    }

    public boolean isMaster() {
        return master;
    }

    /** Радарные сети вычислителя (на момент последнего поиска аппаратуры). */
    public Set<UUID> networks() {
        return networks;
    }

    /** Номер приоритета с экрана (игрок): 1..99, дальше не переназначается автоматически. */
    public void setNetworkPriority(int p) {
        int v = Math.max(1, Math.min(MAX_PRIORITY, p));
        if (v == netPriority && netPriorityManual) return;
        netPriority = v;
        netPriorityManual = true;
        lastDiscover = Long.MIN_VALUE / 2;                                  // главный пересчитается в этом же тике
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /**
     * Сети и номер приоритета: первый вычислитель сети получает 1, следующие - на 1 больше наибольшего номера в
     * их сетях; подключение к другой сети - новый номер (если номер не задан игроком). Главный - с наименьшим номером
     * (при равных - с меньшей позицией): он управляет пушками сети ({@code MountClaims}), его цель - цель сети,
     * его настройки ракет - залп сети.
     */
    private void updateNetworkPriority(ServerLevel level) {
        if (virtual) {                                                     // встроенный: не главный, номера нет
            networks = Set.copyOf(LinkRegistry.networksOf(level, worldPosition));
            master = false;
            return;
        }
        Set<UUID> nets = Set.copyOf(LinkRegistry.networksOf(level, worldPosition));
        networks = nets;
        List<FireControlBlockEntity> others = new ArrayList<>();
        for (UUID n : nets) for (FireControlBlockEntity f : dev.radarfcs.fcs.NetworkTargets.computers(level, n)) {
            if (f != this && !others.contains(f)) others.add(f);
        }
        boolean changed = false;
        if (!nets.isEmpty() && (netPriority <= 0 || (!netPriorityManual && !priorityNets.containsAll(nets)))) {
            int max = 0;
            for (FireControlBlockEntity f : others) max = Math.max(max, f.netPriority);
            int v = Math.min(MAX_PRIORITY, max + 1);
            if (v != netPriority) changed = true;
            netPriority = v;
            priorityNets.clear();
            priorityNets.addAll(nets);
            setChanged();
        }
        boolean m = true;
        for (FireControlBlockEntity f : others) if (BY_RANK.compare(f, this) < 0) m = false;
        if (m != master) changed = true;
        master = m;
        if (changed) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FireControlBlockEntity be) {
        if (level instanceof ServerLevel sl) be.tick(sl);
    }

    // ---------------------------------------------------------------- цикл

    private void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (discoverDue(now)) discover(level, now);
        // питание: без электричества вычислитель не видит целей и не управляет пушками
        int usage = FcsConfig.safe(FcsConfig.FCS_USAGE);
        energy.fit(usage);
        boolean p = !EnergyBuffer.required() || energy.consume(usage);
        if (p != powered) {
            powered = p;
            lastSummary = Long.MIN_VALUE / 2;
        }
        if (now % 20 == 0) updateCapacity(level);
        if (!powered) {
            sensor.clear();
            for (MountState m : mounts.values()) FcsControl.cease(level, m, Status.NO_ENERGY);
            if (now - lastSummary >= 20) {
                lastSummary = now;
                updateSummary(level);
            }
            return;
        }
        Vec origin = origin(level);
        // цели - только с работающих радаров Create Radars на линках
        List<BlockEntity> live = new ArrayList<>();
        for (BlockEntity r : radars) if (!r.isRemoved() && RadarLink.isRunning(r)) live.add(r);
        runningRadars = live.size();
        // ручное наведение: цель, выбранная на мониторе сети (своём или Create Radars)
        String des = designation(level, now);
        List<ManualAim> manuals = manualAims(level, now);
        if (runningRadars == 0 && !FcsDev.radarless && des == null && manuals.isEmpty()) {
            sensor.clear();
            for (MountState m : mounts.values()) FcsControl.cease(level, m, Status.NO_RADAR);
        } else {
            if (now % FcsConfig.SCAN_INTERVAL.get() == 0) {
                Set<String> excl = exclusions(level);
                // корабль, назначенный целеуказателем с точкой, - по этой точке (пушки целятся в неё, не в центр)
                sensor.aimAt(des, des == null ? null : designationPoint);
                // цели, по которым пушки уже работают, - остановившись, не сбрасываются (перезарядка дольше секунды)
                Set<String> engaged = new java.util.HashSet<>();
                for (MountState m : mounts.values()) {
                    if (m.targetId != null && (m.status == Status.FIRE || m.status == Status.AIMING || m.status == Status.NO_AMMO
                            || m.status == Status.PAUSE)) engaged.add(m.targetId);
                }
                sensor.sense(level, live, context(level), now, sensorSettings(), t -> excl.contains(t.id), des,
                        engaged);
                // цели, которых больше нет, - из учёта выстрелов
                if (now % 100 == 0) {
                    shotsAt.keySet().removeIf(id -> sensor.get(id) == null);
                    demoted.keySet().removeIf(id -> sensor.get(id) == null);
                    for (MountState m : mounts.values()) m.shotsAt.keySet().removeIf(id -> sensor.get(id) == null);
                }
            }
            List<MountState> order = new ArrayList<>(mounts.size());
            for (MountState m : mounts.values()) if (m.turret == null || m.pos.equals(m.turret.leader)) order.add(m);
            for (MountState m : mounts.values()) if (m.turret != null && !m.pos.equals(m.turret.leader)) order.add(m);
            boolean docked = dev.radarfcs.dock.DockHold.any(level, now);
            for (MountState m : order) {
                m.pick.shareDemoted(demoted);                                  // приоритеты целей - общие для всех пушек
                // пушка на пристыкованном корабле неактивна
                if (docked && dev.radarfcs.dock.DockHold.held(level, SableCompat.containingId(level, m.pos), now)) {
                    FcsControl.cease(level, m, Status.DOCKED);
                    continue;
                }
                // орудие слушается последней по времени камеры, которой оно назначено (остальные - автоприцел)
                FcsControl.control(level, this, m, sensor, now, hold, effectiveSettings().iffRule(), platformShips, des,
                        manualFor(manuals, m));
                if (m.targetId != null && (m.status == Status.FIRE || m.status == Status.AIMING)) {
                    UUID tid = uuidOrNull(m.targetId);
                    if (tid != null) {
                        for (BlockPos mp : linkedMonitors) {
                            if (level.isLoaded(mp) && level.getBlockEntity(mp) instanceof RadarMonitorBlockEntity mon) {
                                mon.markEngaged(tid, now + 30);
                            }
                        }
                    }
                }
            }
            if (now % 10 == 0) FcsControl.visuals(level, sensor, mounts.values(), origin);
        }
        if (now - lastSummary >= 20) {
            lastSummary = now;
            updateSummary(level);
        }
    }

    @Nullable
    private static UUID uuidOrNull(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private TargetSensor.Context context(ServerLevel level) {
        Vec o = origin(level);
        // от снарядов защищаются вычислитель и его пушки (и свои зоны транспондеров - по правилу кодов)
        List<Vec> guard = new ArrayList<>();
        guard.add(o);
        for (MountState m : mounts.values()) {
            Vec3 w = SableCompat.toWorld(level, Vec3.atCenterOf(m.pos));
            guard.add(new Vec(w.x, w.y, w.z));
        }
        // корабли для вычислителя - свой-чужой только по транспондеру (свой корабль каждой пушки - MountState.ownShips);
        // свои - только постройки самих сборных орудий (их поворотные части)
        return new TargetSensor.Context(owner, ownerTeam, effectiveSettings().iffRule(), ownTurretShips, o, guard, worldPosition,
                interceptAllowed());
    }

    /**
     * Можно ли сбивать снаряды и ракеты: только с модом CBC Interception (без него снаряды CBC пролетают друг сквозь
     * друга). Без мода снаряды - не цели (пушки на них не наводятся), вкладка «Перехват» серая.
     */
    public static boolean interceptAllowed() {
        if (dev.radarfcs.FcsDev.interceptWithoutMod) return true;
        return !dev.radarfcs.FcsDev.hideInterceptMod && dev.radarfcs.compat.Interception.available();
    }

    @Nullable
    public UUID owner() { return owner; }

    public String ownerTeam() { return ownerTeam; }

    /** Мировая позиция вычислителя (на корабле - через позу корабля). */
    public Vec origin(Level level) {
        Vec3 w = SableCompat.toWorld(level, Vec3.atCenterOf(worldPosition));
        return new Vec(w.x, w.y, w.z);
    }

    /** Точка на назначенном корабле (плот), куда ткнули целеуказателем, - вместе с последним {@link #designation}. */
    @Nullable private net.minecraft.world.phys.Vec3 designationPoint;

    /** Цель, назначенная вручную на мониторе сети: своём радарном или Create Radars (id трека) или null. */
    @Nullable
    private String designation(ServerLevel level, long now) {
        designationPoint = null;
        for (BlockPos p : linkedMonitors) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof RadarMonitorBlockEntity m) {
                UUID d = m.localDesignation(now);
                if (d != null) {
                    designationPoint = m.localDesignationPoint(now);
                    return d.toString();
                }
            }
        }
        for (BlockPos p : crMonitors) {
            if (!level.isLoaded(p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            String sel = be == null ? null : RadarLink.monitorSelection(be);
            if (sel != null) return sel;
        }
        return null;
    }

    /** Цели, исключённые на своих мониторах сети (колесо мыши): по ним огня нет. */
    private Set<String> exclusions(ServerLevel level) {
        Set<String> out = new HashSet<>();
        for (BlockPos p : linkedMonitors) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof RadarMonitorBlockEntity m) {
                for (UUID id : m.exclusions()) out.add(id.toString());
            }
        }
        return out;
    }

    /** Ручное наведение с камер сети, которыми сейчас управляют игроки: от последней по времени к первой. */
    private List<ManualAim> manualAims(ServerLevel level, long now) {
        List<ManualAim> out = new ArrayList<>();
        for (BlockPos p : cameras) {
            if (!level.isLoaded(p) || !(level.getBlockEntity(p) instanceof CameraBlockEntity cam)) continue;
            ManualAim a = cam.manualAim(now);
            if (a != null) out.add(a);
        }
        out.sort((a, b) -> Long.compare(b.stamp(), a.stamp()));
        return out;
    }

    /** Ключ орудия для выбора с камеры: сборное орудие/приводах - его ключ, обычная пушка - станок. */
    public static long gunKey(MountState m) {
        return (m.turret != null ? m.turret.key : m.pos).asLong();
    }

    /** Камера, которая сейчас управляет этой пушкой (последняя по времени из назначенных ей), или null. */
    @Nullable
    private static ManualAim manualFor(List<ManualAim> manuals, MountState m) {
        long key = gunKey(m);
        for (ManualAim a : manuals) if (a.controls(key)) return a;
        return null;
    }

    /** Ручное наведение сейчас - последняя камера (для тестов и сводки). */
    @Nullable
    public ManualAim currentManualAim() {
        if (!(level instanceof ServerLevel sl)) return null;
        List<ManualAim> l = manualAims(sl, sl.getGameTime());
        return l.isEmpty() ? null : l.get(0);
    }

    /** Ручное наведение этой пушки сейчас (для тестов). */
    @Nullable
    public ManualAim manualAimFor(MountState m) {
        return level instanceof ServerLevel sl ? manualFor(manualAims(sl, sl.getGameTime()), m) : null;
    }

    /** Орудия вычислителя для выбора с монитора камер: ключ -> подпись. */
    public java.util.Map<Long, String> gunLabels(ServerLevel level) {
        java.util.Map<Long, String> out = new LinkedHashMap<>();
        for (MountState m : mounts.values()) {
            long k = gunKey(m);
            if (out.containsKey(k)) continue;
            String name = m.turret != null ? m.turret.settings(level).name : "";
            String type = m.mount != null ? m.mount.typeName() : "Sight";
            // на корабле Sable - мировые координаты (плот далеко)
            BlockPos p = BlockPos.containing(SableCompat.toWorld(level, Vec3.atCenterOf(m.turret != null ? m.turret.key : m.pos)));
            out.put(k, (name.isEmpty() ? type : name) + (m.turret != null ? " *" : "") + " [" + p.getX() + " " + p.getY() + " " + p.getZ() + "]");
        }
        return out;
    }

    /** Назначенная сейчас цель (для экрана и тестов). */
    @Nullable
    public String currentDesignation() {
        return level instanceof ServerLevel sl ? designation(sl, sl.getGameTime()) : null;
    }

    /** Точка на назначенном корабле (координаты его плота), куда ткнули целеуказателем, или null. */
    @Nullable
    public net.minecraft.world.phys.Vec3 currentDesignationPoint() {
        return level instanceof ServerLevel sl && designation(sl, sl.getGameTime()) != null ? designationPoint : null;
    }

    /** Пересмотреть подключённую аппаратуру в ближайший тик (линк поставлен или снят). */
    public void requestDiscover() {
        lastDiscover = Long.MIN_VALUE / 2;
    }

    /** Перестройка сборного орудия: измерение и точка в мире. */
    private record HardwareChange(net.minecraft.resources.ResourceKey<Level> dim, Vec3 at) {}
    /** Последние перестройки (кольцо) и их общее число. */
    private static final HardwareChange[] CHANGES = new HardwareChange[64];
    private static int hardwareEpoch;
    /** Перестройки ближе этого (блоков) - повод пересмотреть аппаратуру сразу. */
    private static final double CHANGE_RADIUS = 512;
    /** Перестройка, которую этот вычислитель уже видел. */
    private int seenEpoch;

    /**
     * Поворотная часть сборного орудия собрана, разобрана или перенесена в другой под-уровень (pos - подшипник, в плоте
     * или в мире): позиции частей орудия в плотах и id его построек сменились - вычислители поблизости пересматривают
     * аппаратуру в ближайший тик. Иначе до 2 с (интервал поиска) вычислитель держал старые позиции, а новую поворотную
     * часть своего орудия видел чужим кораблём и наводился на неё (стресс-тест: подшипник курса щёлкают ПКМ). Дальние
     * вычислители не пересматривают: на большом сервере щелчки подшипника не должны будить всех.
     */
    public static void hardwareChanged(Level level, BlockPos pos) {
        Vec3 at = SableCompat.toWorld(level, Vec3.atCenterOf(pos));
        CHANGES[hardwareEpoch % CHANGES.length] = new HardwareChange(level.dimension(), at);
        hardwareEpoch++;
    }

    /** Пора пересмотреть аппаратуру: по таймеру или после перестройки орудия поблизости. */
    private boolean discoverDue(long now) {
        boolean due = now - lastDiscover >= FcsConfig.DISCOVER_INTERVAL.get();
        int e = hardwareEpoch;
        if (!due && e != seenEpoch && level != null) {
            if (e - seenEpoch > CHANGES.length) {
                due = true;
            } else {
                Vec3 me = SableCompat.toWorld(level, Vec3.atCenterOf(worldPosition));
                for (int i = seenEpoch; i < e && !due; i++) {
                    HardwareChange c = CHANGES[i % CHANGES.length];
                    due = c != null && c.dim() == level.dimension() && c.at().distanceToSqr(me) < CHANGE_RADIUS * CHANGE_RADIUS;
                }
            }
        }
        seenEpoch = e;
        if (due) lastDiscover = now;
        return due;
    }

    /** Подключённая аппаратура - только на радарных линках: станки CBC, радары Create Radars, мониторы. */
    private void discover(ServerLevel level, long now) {
        updateNetworkPriority(level);
        Set<BlockPos> found = new HashSet<>();
        Map<BlockPos, dev.radarfcs.fcs.Turret> turrets = new LinkedHashMap<>();
        radars.clear();
        linkedMonitors.clear();
        crMonitors.clear();
        memories.clear();
        cameras.clear();
        for (BlockPos p : LinkRegistry.linkedTo(level, worldPosition)) {
            if (!level.isLoaded(p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            LinkKind k = LinkKind.of(be);
            if (k == null) continue;
            // часть сборного орудия (прицел, привод или станок в орудийной сети с прицелом) - всё орудие
            if ((k == LinkKind.MOUNT || k == LinkKind.SIGHT || k == LinkKind.GUN_DRIVE)
                    && addTurret(level, p, turrets, found)) continue;
            switch (k) {
                case MOUNT -> {
                    BlockPos key = p.immutable();
                    found.add(key);
                    MountState m = mounts.computeIfAbsent(key, MountState::new);
                    m.bind(CbcMount.of(be));
                    m.turret = null;
                }
                case RADAR -> radars.add(be);
                case MONITOR -> {
                    RadarMonitorBlockEntity m = ((RadarMonitorBlockEntity) be).master();
                    if (!linkedMonitors.contains(m.getBlockPos())) linkedMonitors.add(m.getBlockPos());
                }
                case CR_MONITOR -> crMonitors.add(p.immutable());
                case MEMORY -> memories.add(p.immutable());
                case CAMERA -> cameras.add(p.immutable());
                default -> { }
            }
        }
        Iterator<Map.Entry<BlockPos, MountState>> it = mounts.entrySet().iterator();
        while (it.hasNext()) {
            MountState m = it.next().getValue();
            if (!found.contains(m.pos)) {
                FcsControl.release(level, this, m);
                it.remove();
            }
        }
        // ведущий каждого орудия - его первое состояние: он командует приводами
        for (dev.radarfcs.fcs.Turret t : turrets.values()) t.leader = null;
        for (MountState m : mounts.values()) {
            if (m.turret != null && m.turret.main != null && m.pos.equals(m.turret.main)) m.turret.leader = m.pos;
        }
        for (MountState m : mounts.values()) if (m.turret != null && m.turret.leader == null) m.turret.leader = m.pos;
        // корабли, на которых стоит каждая пушка (и поворотные части её орудия): по ним эта пушка не стреляет, их
        // корпус ей не помеха. Свой-чужой для кораблей - только транспондер: корабль с пушками этого вычислителя
        // для других его пушек - обычная цель
        Set<UUID> ships = new HashSet<>(), turretParts = new HashSet<>();
        ownShip = SableCompat.containingId(level, worldPosition);
        for (MountState m : mounts.values()) {
            Set<UUID> own = new HashSet<>();
            UUID s = SableCompat.containingId(level, m.pos);
            if (s != null) own.add(s);
            if (m.turret != null) {
                // корабль и поворотные части (подшипники) под прицелом, приводами и станками орудия
                List<BlockPos> parts = new ArrayList<>(m.turret.mounts);
                parts.addAll(m.turret.drives);
                if (m.turret.sight != null) parts.add(m.turret.sight);
                for (BlockPos rp : parts) {
                    UUID c = level.isLoaded(rp) ? SableCompat.containingId(level, rp) : null;
                    if (c != null) own.add(c);
                }
                // поворотные части орудия (и платформа между подшипниками без блоков мода) - своя постройка орудия:
                // радар видит их как корабли, и без этого орудие наводилось на собственную поворотную часть
                Set<UUID> gun = FcsControl.gunShips(level, m.turret, m.turret.driveEntities(level));
                own.addAll(gun);
                turretParts.addAll(gun);
            }
            m.ownShips = Set.copyOf(own);
            ships.addAll(own);
        }
        platformShips = Set.copyOf(ships);
        for (UUID old : turretShips) if (!turretParts.contains(old)) formerTurretShips.put(old, now + FORMER_TURRET_TICKS);
        formerTurretShips.keySet().removeAll(turretParts);
        formerTurretShips.values().removeIf(until -> until < now);
        turretShips = Set.copyOf(turretParts);
        if (formerTurretShips.isEmpty()) {
            ownTurretShips = turretShips;
        } else {
            Set<UUID> all = new HashSet<>(turretParts);
            all.addAll(formerTurretShips.keySet());
            ownTurretShips = Set.copyOf(all);
        }
        updateCapacity(level);
    }

    /**
     * Сборное орудие по его части p: прицел, приводы и станки CBC орудийной сети. Станки орудия - состояния
     * пушек с общим орудием; орудие без станков - одно состояние на прицеле (огонь сигналом прицела).
     * Без прицела орудие - станки с приводами (наводится ствол первого станка).
     * false - не орудие (станок без прицела, приводов - обычная пушка).
     */
    private boolean addTurret(ServerLevel level, BlockPos p, Map<BlockPos, dev.radarfcs.fcs.Turret> turrets, Set<BlockPos> found) {
        List<BlockPos> group = dev.radarfcs.link.GunLinks.group(level, p);
        BlockPos sight = null;
        List<BlockPos> guns = new ArrayList<>(), drv = new ArrayList<>();
        for (BlockPos q : group) {
            if (!level.isLoaded(q)) continue;
            BlockEntity be = level.getBlockEntity(q);
            if (be instanceof SightBlockEntity) {
                if (sight == null) sight = q.immutable();
            } else if (be instanceof GunDriveBlockEntity) {
                drv.add(q.immutable());
            } else if (be != null && CbcMount.of(be) != null) {
                guns.add(q.immutable());
            }
        }
        // орудие - есть прицел или станок с приводами (тогда наводится его ствол)
        if (sight == null && (guns.isEmpty() || drv.isEmpty())) return false;
        // основная пушка из настроек орудия (Shift+ПКМ по орудийному линку на станке) - ключ орудия без прицела и ведущий
        java.util.Set<UUID> nets = java.util.Set.copyOf(dev.radarfcs.link.GunLinks.groupNetworks(level, p));
        BlockPos main = dev.radarfcs.link.GunLinks.settingsOf(level, nets).mainMount;
        if (main != null && !guns.contains(main)) main = null;
        BlockPos key = sight != null ? sight : main != null ? main : guns.get(0);
        if (turrets.containsKey(key)) return true;
        dev.radarfcs.fcs.Turret t = turretFor(sight, key);
        t.drives = List.copyOf(drv);
        t.networks = nets;
        t.main = main;
        t.mounts = List.copyOf(guns);
        turrets.put(key, t);
        if (guns.isEmpty()) {
            found.add(sight);
            MountState m = mounts.computeIfAbsent(sight, MountState::new);
            m.mount = null;
            m.turret = t;
        } else {
            for (BlockPos g : guns) {
                found.add(g);
                MountState m = mounts.computeIfAbsent(g, MountState::new);
                m.bind(CbcMount.of(level.getBlockEntity(g)));
                m.turret = t;
            }
        }
        return true;
    }

    /** Орудие с этим прицелом из уже известных состояний (сохраняет решение ведущего) или новое. */
    private dev.radarfcs.fcs.Turret turretFor(@Nullable BlockPos sight, BlockPos key) {
        for (MountState m : mounts.values()) {
            if (m.turret != null && m.turret.key.equals(key) && java.util.Objects.equals(m.turret.sight, sight)) return m.turret;
        }
        return new dev.radarfcs.fcs.Turret(sight, key);
    }

    /** Состояние пушки (станка или прицела орудия) или null. */
    @Nullable
    public MountState mountState(@Nullable BlockPos pos) {
        return pos == null ? null : mounts.get(pos);
    }

    /** Ёмкость списков: 16 + 16 за каждый блок памяти с питанием в сети. */
    private void updateCapacity(ServerLevel level) {
        int n = 0;
        for (BlockPos p : memories) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof MemoryBlockEntity m && m.powered()) n++;
        }
        int cap = Math.min(EngageSettings.MAX_LIST, MemoryBlockEntity.BASE + MemoryBlockEntity.PER_BLOCK * n);
        if (cap != capacity) {
            capacity = cap;
            effective = null;
            lastSummary = Long.MIN_VALUE / 2;
        }
    }

    /** Записей в каждом списке (белый и чёрный списки целей, коды «свой-чужой»). */
    public int capacity() {
        return capacity;
    }

    /** Настройки, которые действуют: в списках - первые capacity записей. */
    public EngageSettings effectiveSettings() {
        if (effective == null) {
            effective = settings.limited(capacity);
            sensorEffective = effective.sensorUnion();
        }
        return effective;
    }

    /** Для сенсора: типы целей, разрешённые вычислителю или хотя бы одной пушке со своими целями. */
    private EngageSettings sensorSettings() {
        effectiveSettings();
        return sensorEffective;
    }

    @Nullable private EngageSettings sensorEffective;

    public EnergyBuffer energy() {
        return energy;
    }

    public boolean powered() {
        return powered;
    }

    public void releaseAll() {
        if (level instanceof ServerLevel sl) {
            for (MountState m : mounts.values()) {
                if (virtual) FcsControl.releaseOwned(sl, this, m);
                else FcsControl.release(sl, this, m);
            }
        }
        mounts.clear();
    }

    @Override
    public void setRemoved() {
        releaseAll();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        releaseAll();
        super.onChunkUnloaded();
    }

    // ------------------------------------------------------------ интерфейс

    public void setOwner(Player p) {
        owner = p.getUUID();
        Team t = p.getTeam();
        ownerTeam = t != null ? t.getName() : "";
        setChanged();
    }

    /** Видит и меняет ли игрок коды «свой-чужой» этого вычислителя (владелец, его команда, оператор). */
    public boolean canEditIff(Player p) {
        return dev.radarfcs.iff.IffAccess.canEdit(p, owner, ownerTeam);
    }

    public void toggleHold(Player p) {
        hold = !hold;
        setChanged();
        p.displayClientMessage(Component.translatable(hold ? "radar_fcs.msg.hold" : "radar_fcs.msg.free")
                .withStyle(hold ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
    }

    public int activeTargetCount() {
        return summary.getInt("Targets");
    }

    public EngageSettings settings() {
        return settings;
    }

    /** Новые настройки с экрана (проверяются здесь); p - кому сообщить (null - никому). */
    public void applySettings(EngageSettings s, @Nullable Player p) {
        EngageSettings next = s.copy().sanitize();
        if (p != null && !canEditIff(p)) {                               // чужим коды «свой-чужой» не менять
            next.iffWhitelist = settings.iffWhitelist;
            next.iffCodes.clear();
            next.iffCodes.addAll(settings.iffCodes);
        } else if (p != null && owner == null) {
            setOwner(p);
        }
        settings = next;
        effective = null;
        demoted.clear();                                                    // понижения «сброса после N выстрелов» - заново
        for (MountState m : mounts.values()) m.shotsAt.clear();
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        if (p != null) p.displayClientMessage(Component.translatable("radar_fcs.msg.settings_saved").withStyle(ChatFormatting.GREEN), true);
    }

    public boolean assembleWanted() {
        return assembleWanted;
    }

    /** Кнопка «Собрать»: собрать все пушки вычислителя сейчас и снова собирать их автоматически. */
    public void assembleAll(@Nullable Player p) {
        assembleWanted = true;
        setChanged();
        int ok = 0, total = 0;
        long now = level == null ? 0 : level.getGameTime();
        for (MountState m : mounts.values()) {
            if (m.mount == null || !m.mount.isValid() || m.status == Status.OTHER_FCS) continue;
            if (level instanceof ServerLevel sl) dev.radarfcs.fcs.MountHolds.release(sl, m.pos);   // и разобранные передатчиком
            total++;
            if (FcsControl.assemble(m, now)) ok++;
        }
        lastSummary = Long.MIN_VALUE / 2;
        if (p != null) p.displayClientMessage(Component.translatable("radar_fcs.msg.assembled", ok, total)
                .withStyle(ok == total ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
    }

    /** Кнопка «Разобрать»: разобрать все пушки вычислителя; до «Собрать» он их не собирает. */
    public void disassembleAll(@Nullable Player p) {
        assembleWanted = false;
        setChanged();
        int n = 0;
        for (MountState m : mounts.values()) {
            if (m.status == Status.OTHER_FCS) continue;
            if (FcsControl.disassemble(m)) n++;
        }
        lastSummary = Long.MIN_VALUE / 2;
        if (p != null) p.displayClientMessage(Component.translatable("radar_fcs.msg.disassembled", n).withStyle(ChatFormatting.GRAY), true);
    }

    /** Настройки для всех клиентов: коды «свой-чужой» скрыты (их получает только тот, кому можно, при открытии экрана). */
    public EngageSettings settingsForClients() {
        EngageSettings s = settings.copy();
        s.iffCodes.clear();
        return s;
    }

    /**
     * Выстрел орудия этого вычислителя по цели: учёт для «сброса после N выстрелов». Считает каждое орудие: сделав свои
     * N выстрелов, оно понижает цель для всех пушек вычислителя (приоритеты общие) - все уходят на следующую цель, а эта
     * остаётся целью, но последней в своей группе приоритета (уровень типа цели: снаряды, мобы, корабли...); счёт по
     * ней у всех - заново. Других целей нет - пушки возвращаются к ней.
     */
    public void onShotAt(MountState gun, String targetId, long now) {
        shotsAt.merge(targetId, 1, Integer::sum);
        int n = gun.shotsAt.merge(targetId, 1, Integer::sum);
        dev.radarfcs.core.Track t = sensor.get(targetId);          // у каждого типа цели свой счёт до понижения
        int limit = t == null ? 0 : settings.dropAfterShots(t);
        if (limit <= 0 || n < limit) return;
        for (MountState m : mounts.values()) m.shotsAt.remove(targetId);
        gun.pick.shareDemoted(demoted);
        gun.pick.demote(targetId, now);
    }

    // ---------------------------------------------------------------- сводка

    private void updateSummary(ServerLevel level) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Radars", runningRadars);
        if (!networks.isEmpty()) {
            tag.putInt("NetPriority", netPriority);
            tag.putBoolean("Master", master);
        }
        tag.putBoolean("Power", powered);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("EnergyCap", energy.getMaxEnergyStored());
        tag.putInt("Usage", EnergyBuffer.required() ? FcsConfig.safe(FcsConfig.FCS_USAGE) : 0);
        tag.putInt("Capacity", capacity);
        tag.putInt("Memory", memories.size());
        tag.putInt("RadarBlocks", radars.size());
        tag.putBoolean("RadarOk", runningRadars > 0 || FcsDev.radarless);
        tag.putBoolean("Hold", hold);
        tag.putBoolean("IffWhitelist", settings.iffWhitelist);
        tag.putInt("IffCodes", settings.iffCodes.size());
        tag.putInt("Targets", sensor.active().size());
        tag.putInt("Contacts", sensor.usedRadar() ? sensor.contacts() : sensor.all().size());
        tag.putBoolean("Direct", !sensor.usedRadar());
        tag.putBoolean("Intercept", interceptAllowed());
        int incoming = 0;
        for (dev.radarfcs.core.Track t : sensor.active()) if (t.kind == dev.radarfcs.core.Track.Kind.PROJECTILE) incoming++;
        tag.putInt("Incoming", incoming);
        tag.putIntArray("Links", new int[]{mounts.size(), radars.size(), linkedMonitors.size() + crMonitors.size()});
        Set<String> engaged = new HashSet<>();
        ListTag ml = new ListTag();
        for (MountState m : mounts.values()) {
            CompoundTag mt = new CompoundTag();
            mt.putInt("S", m.status.ordinal());
            mt.putString("N", m.mount == null ? (m.turret != null ? "@sight" : "?") : m.mount.typeName());
            if (m.turret != null) {
                mt.putBoolean("R", true);
                String gn = m.turret.settings(level).name;
                if (!gn.isEmpty()) mt.putString("G", gn);
            }
            mt.putLong("Q", m.pos.asLong());
            if (settings.mountTargets.containsKey(m.pos.asLong())) mt.putBoolean("C", true);
            if (m.targetName != null && (m.status == Status.FIRE || m.status == Status.AIMING || m.status == Status.HOLD
                    || m.status == Status.BLOCKED_FRIENDLY || m.status == Status.BLOCKED_TERRAIN || m.status == Status.NO_AMMO
                    || m.status == Status.NO_POWER || m.status == Status.NO_CONTROLLER || m.status == Status.PAUSE
                    || m.status == Status.TURRET_NO_POWER || m.status == Status.CAMERA)) {
                mt.putString("T", m.targetName);
                mt.putFloat("D", (float) m.distance);
                mt.putFloat("E", (float) m.aimError);
                if (Double.isFinite(m.predictedMiss)) mt.putFloat("M", (float) m.predictedMiss);
                if (m.targetId != null) engaged.add(m.targetId);
            }
            // разброс CBC: отклонение направления до 0.0172*spread рад, т.е. примерно spread градусов
            if (m.estimate != null && Double.isFinite(m.estimate.spread())) mt.putFloat("P", (float) (m.estimate.spread() * 0.987));
            mt.putInt("L", m.correction.shots());
            if (m.note != null) mt.putString("X", m.note);
            ml.add(mt);
        }
        tag.put("Mounts", ml);
        Vec o = origin(level);
        ListTag tl = new ListTag();
        int n = 0;
        for (Track t : sensor.active()) {
            if (n++ >= 8) break;
            CompoundTag tt = new CompoundTag();
            tt.putString("N", t.name);
            tt.putFloat("D", (float) t.pos.distance(o));
            tt.putFloat("V", (float) (t.speedPerTick() * 20));
            tt.putBoolean("E", engaged.contains(t.id));
            tt.putString("K", t.kind.name());
            tl.add(tt);
        }
        tag.put("List", tl);
        boolean changed = !tag.equals(summary);
        summary = tag;
        boolean eng = !engaged.isEmpty();
        BlockState st = getBlockState();
        if (st.hasProperty(FireControlBlock.ENGAGED) && st.getValue(FireControlBlock.ENGAGED) != eng) {
            level.setBlock(worldPosition, st.setValue(FireControlBlock.ENGAGED, eng), 3);
        } else if (changed) {
            level.sendBlockUpdated(worldPosition, st, st, 3);
        }
        if (changed) level.updateNeighbourForOutputSignal(worldPosition, st.getBlock());
    }

    /** Строки сводки (общие для чата, очков и Display Link). */
    public static List<Component> summaryLines(CompoundTag s, boolean full) {
        List<Component> out = new ArrayList<>();
        boolean radarOk = s.getBoolean("RadarOk");
        if (s.contains("Power") && !s.getBoolean("Power")) {
            out.add(Component.translatable("radar_fcs.report.no_energy", s.getInt("Usage")).withStyle(ChatFormatting.RED));
        }
        out.add(Component.translatable("radar_fcs.report.header").withStyle(ChatFormatting.AQUA)
                .append(Component.literal("  "))
                .append(radarOk
                        ? Component.translatable("radar_fcs.report.radar_ok", s.getInt("Radars")).withStyle(ChatFormatting.GREEN)
                        : Component.translatable("radar_fcs.report.radar_missing").withStyle(ChatFormatting.RED)));
        out.add(Component.translatable(s.getBoolean("Hold") ? "radar_fcs.report.hold" : "radar_fcs.report.free")
                .withStyle(s.getBoolean("Hold") ? ChatFormatting.GOLD : ChatFormatting.GREEN)
                .append(Component.literal("  "))
                .append(Component.translatable(s.getBoolean("IffWhitelist") ? "radar_fcs.report.iff_white" : "radar_fcs.report.iff_black",
                        s.getInt("IffCodes")).withStyle(ChatFormatting.GRAY)));
        if (full) out.add(Component.translatable(s.getBoolean("Direct") ? "radar_fcs.report.sensor_direct" : "radar_fcs.report.sensor_radar",
                s.getInt("Contacts")).withStyle(ChatFormatting.DARK_GRAY));
        int[] links = s.getIntArray("Links");
        if (full && links.length == 3) out.add(Component.translatable("radar_fcs.report.links", links[0], links[1], links[2])
                .withStyle(ChatFormatting.AQUA));
        if (full && s.contains("Intercept")) out.add(s.getBoolean("Intercept")
                ? Component.translatable("radar_fcs.report.intercept_on", s.getInt("Incoming")).withStyle(ChatFormatting.GRAY)
                : Component.translatable("radar_fcs.report.intercept_off").withStyle(ChatFormatting.GOLD));
        if (s.contains("NetPriority")) out.add(Component.translatable(s.getBoolean("Master") ? "radar_fcs.report.priority_master"
                : "radar_fcs.report.priority_backup", s.getInt("NetPriority")).withStyle(s.getBoolean("Master") ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        if (full && s.contains("Capacity")) out.add(Component.translatable("radar_fcs.report.memory", s.getInt("Capacity"),
                s.getInt("Memory")).withStyle(ChatFormatting.GRAY));
        if (full && s.getInt("Usage") > 0) out.add(Component.translatable("radar_fcs.energy.stored", s.getInt("Energy"),
                s.getInt("EnergyCap"), s.getInt("Usage")).withStyle(ChatFormatting.DARK_GRAY));
        ListTag ml = s.getList("Mounts", Tag.TAG_COMPOUND);
        out.add(Component.translatable("radar_fcs.report.guns", ml.size()).withStyle(ChatFormatting.WHITE));
        for (int i = 0; i < ml.size(); i++) {
            CompoundTag m = ml.getCompound(i);
            Status st = Status.byOrdinal(m.getInt("S"));
            Component name = "@sight".equals(m.getString("N")) ? Component.translatable("radar_fcs.report.sight_gun")
                    : Component.literal(m.getString("N"));
            if (m.getBoolean("R")) name = Component.translatable("radar_fcs.report.turret", name);
            if (m.contains("G")) name = Component.literal(m.getString("G") + " (").append(name).append(")");
            MutableComponent line = Component.literal(" ").append(name).append(": ").withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable(st.key()).withStyle(st.color));
            if (m.contains("T")) {
                line.append(Component.translatable("radar_fcs.report.engaging", m.getString("T"),
                        String.format(Locale.ROOT, "%.0f", m.getFloat("D"))).withStyle(ChatFormatting.WHITE));
                if (full && m.contains("M")) line.append(Component.translatable("radar_fcs.report.miss",
                        String.format(Locale.ROOT, "%.1f", m.getFloat("M"))).withStyle(ChatFormatting.DARK_GRAY));
            }
            if (m.contains("X")) line.append(Component.literal(" (" + m.getString("X") + ")").withStyle(ChatFormatting.DARK_GRAY));
            if (m.getBoolean("C")) line.append(Component.translatable("radar_fcs.report.own_targets").withStyle(ChatFormatting.AQUA));
            if (full && m.contains("P") && m.getFloat("P") >= 0.5f) line.append(Component.translatable("radar_fcs.report.spread",
                    String.format(Locale.ROOT, "%.1f", m.getFloat("P"))).withStyle(m.getFloat("P") >= 2f ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
            if (full && m.getInt("L") > 0) line.append(Component.translatable("radar_fcs.report.learned", m.getInt("L"))
                    .withStyle(ChatFormatting.DARK_GRAY));
            out.add(line);
        }
        ListTag tl = s.getList("List", Tag.TAG_COMPOUND);
        if (tl.isEmpty()) {
            out.add(Component.translatable("radar_fcs.report.no_targets").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            out.add(Component.translatable("radar_fcs.report.targets", s.getInt("Targets")).withStyle(ChatFormatting.WHITE));
            for (int i = 0; i < tl.size(); i++) {
                CompoundTag t = tl.getCompound(i);
                boolean e = t.getBoolean("E");
                out.add(Component.translatable("radar_fcs.report.target", e ? "◎" : "●", t.getString("N"),
                        String.format(Locale.ROOT, "%.0f", t.getFloat("D")), String.format(Locale.ROOT, "%.1f", t.getFloat("V")))
                        .withStyle(e ? ChatFormatting.RED : ChatFormatting.GOLD));
            }
        }
        return out;
    }

    public CompoundTag summary() {
        return summary;
    }

    /** Для тестов и отладки. */
    public List<MountState> mountStates() {
        return List.copyOf(mounts.values());
    }

    public TargetSensor sensor() {
        return sensor;
    }

    /** Радары Create Radars на линках. */
    public List<BlockEntity> linkedRadars() {
        return radars;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        for (Component c : summaryLines(summary, isPlayerSneaking)) tooltip.add(Component.literal("    ").append(c));
        return true;
    }

    // ------------------------------------------------------------ сохранение

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Hold", hold);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("OwnerTeam", ownerTeam);
        tag.put("Settings", SettingsNbt.write(settings));
        tag.putBoolean("Assemble", assembleWanted);
        if (netPriority > 0) tag.putInt("NetPriority", netPriority);
        tag.putBoolean("NetPriorityManual", netPriorityManual);
        tag.putBoolean("Master", master);
        if (!priorityNets.isEmpty()) {
            ListTag nl = new ListTag();
            for (UUID n : priorityNets) nl.add(net.minecraft.nbt.NbtUtils.createUUID(n));
            tag.put("PriorityNets", nl);
        }
        energy.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        hold = tag.getBoolean("Hold");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerTeam = tag.getString("OwnerTeam");
        settings = SettingsNbt.read(tag.getCompound("Settings"));
        assembleWanted = !tag.contains("Assemble") || tag.getBoolean("Assemble");
        netPriority = Math.max(0, Math.min(MAX_PRIORITY, tag.getInt("NetPriority")));
        netPriorityManual = tag.getBoolean("NetPriorityManual");
        master = !tag.contains("Master") || tag.getBoolean("Master");
        priorityNets.clear();
        for (Tag t : tag.getList("PriorityNets", Tag.TAG_INT_ARRAY)) priorityNets.add(net.minecraft.nbt.NbtUtils.loadUUID(t));
        energy.load(tag);
        effective = null;
        if (tag.contains("Summary", Tag.TAG_COMPOUND)) summary = tag.getCompound("Summary");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        tag.put("Settings", SettingsNbt.write(settingsForClients()));   // без кодов «свой-чужой»
        tag.put("Summary", summary.copy());
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

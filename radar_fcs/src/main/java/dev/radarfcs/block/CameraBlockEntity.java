package dev.radarfcs.block;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.radarfcs.compat.SableCompat;
import dev.radarfcs.core.Vec;
import dev.radarfcs.fcs.ManualAim;
import dev.radarfcs.registry.FcsRegistry;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Камера: с монитора камер игрок смотрит от её лица. Пока он управляет камерой, вычислители её сети наводят все
 * пушки на точку, куда она смотрит (блок или сущность на луче), и стреляют, пока зажат огонь; автоприцеливание
 * в это время приостановлено. Управление держится, пока клиент присылает команды (не реже раза в TIMEOUT тиков).
 */
public class CameraBlockEntity extends BlockEntity implements IHaveGoggleInformation,
        com.simibubi.create.api.schematic.nbt.PartialSafeNBT {
    /** Дальность луча взгляда, блоков (по загруженным чанкам). */
    public static final double RANGE = 384;
    /** Без команд игрока дольше - управление снято, автоприцеливание возвращается. */
    public static final int TIMEOUT = 10;
    public static final int NAME_MAX = 24;

    private String name = "";
    /**
     * Своя радарная сеть камеры (без радарного линка, как фабричный датчик Create): предмет камеры настраивается ПКМ по
     * радарному линку и ставится уже в сети. Занимает одно подключение в лимите сети. null - только через линк.
     */
    @Nullable private UUID network;
    private boolean registered;
    /** Чанк выгружается (setRemoved после этого - не снятие блока: камера остаётся в {@link dev.radarfcs.link.CameraIndex}). */
    private boolean unloading;
    /** Орудия, которыми управляет камера (ключи: станок или орудие), пустой набор - все орудия сети. */
    private java.util.Set<Long> guns = java.util.Set.of();
    @Nullable private UUID controller;
    @Nullable private BlockPos controlMonitor;
    private long lastControl = Long.MIN_VALUE / 2;
    private float viewYaw, viewPitch;
    /** Взгляд уже задавался игроком (иначе - от грани установки); последний взгляд сохраняется. */
    private boolean hasView;
    private long lastViewSync = Long.MIN_VALUE / 2;
    private boolean viewDirty;
    // клиент: прошлый и новый взгляд для плавного поворота головы
    private float clientPrevYaw, clientPrevPitch;
    private long clientViewTime = Long.MIN_VALUE / 2;
    private boolean fire;
    @Nullable private Vec3 aimPoint;
    private long lastLookError = Long.MIN_VALUE / 2;
    /** Скорость точки взгляда (корабль Sable, сущность), блоков/тик: пушки берут упреждение. */
    private Vec3 aimVelocity = Vec3.ZERO;
    /** Во что упёрся взгляд (блок, постройка, сущность) - чтобы орудие не наводилось само на себя. */
    private ManualAim.Hit aimHit = ManualAim.Hit.NONE;
    /**
     * Камера стоит на поворотной части орудия, которым управляет: постройки этого орудия луч пропускает (смотрит сквозь
     * своё орудие), иначе точка взгляда ехала бы вместе с орудием и оно гонялось бы за ней. Задаёт вычислитель.
     */
    private java.util.Set<UUID> ignoredShips = java.util.Set.of();
    private long ignoredUntil = Long.MIN_VALUE / 2;

    public void ignoreGun(java.util.Set<UUID> ships, long now) {
        boolean changed = now > ignoredUntil || !ships.equals(ignoredShips);
        ignoredShips = java.util.Set.copyOf(ships);
        ignoredUntil = now + 10;
        if (changed) viewDirty = true;      // клиенту, смотрящему через камеру: его оверлей расстояния пропускает их так же
    }

    /** Постройки своего орудия, сквозь которые смотрит камера (на клиенте - что прислал сервер). */
    public java.util.Set<UUID> ignoredShips() {
        if (level != null && !level.isClientSide && level.getGameTime() > ignoredUntil) return java.util.Set.of();
        return ignoredShips;
    }

    /** Камера-целеуказатель: пушками не управляет, ЛКМ через неё - назначение цели сети ({@link #designate}). */
    public boolean designator() {
        return getBlockState().getBlock() instanceof DesignatorCameraBlock;
    }

    /** Сервер: луч камеры-целеуказателя уже разослан клиентам (включён/выключен). */
    private boolean laserSynced;
    /** Клиент: луч камеры-целеуказателя включён (через неё смотрят) и когда это пришло с сервера. */
    private boolean clientLaser;
    private long clientLaserTime = Long.MIN_VALUE / 2;
    /** Клиент: камеры-целеуказатели с включённым лучом (рисуются лучи, см. {@code client/DesignatorClient}). */
    private static final java.util.Set<CameraBlockEntity> CLIENT_LASERS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** Клиент: камеры-целеуказатели, через которые сейчас смотрят (луч виден всем). */
    public static java.util.List<CameraBlockEntity> clientLasers() {
        java.util.List<CameraBlockEntity> out = new java.util.ArrayList<>();
        for (CameraBlockEntity c : CLIENT_LASERS) {
            if (!c.isRemoved() && c.clientLaser && c.level != null && c.level.getGameTime() - c.clientLaserTime <= 60) out.add(c);
        }
        return out;
    }

    public CameraBlockEntity(BlockPos pos, BlockState state) {
        super(FcsRegistry.CAMERA_BE.get(), pos, state);
    }

    public Direction facing() {
        BlockState st = getBlockState();
        return st.hasProperty(CameraBlock.FACING) ? st.getValue(CameraBlock.FACING) : Direction.NORTH;
    }

    /**
     * Центр шара-головы (в координатах блока, на корабле - плот-координаты): под поворотным цилиндром; у камеры на полу
     * (FACING = UP) цилиндр снизу, шар сверху.
     */
    public Vec3 pivot() {
        return Vec3.atCenterOf(worldPosition).add(0, facing() == Direction.UP ? 3.0 / 16 : -3.0 / 16, 0);
    }

    /** Глаз камеры в мире: центр шара-головы (на корабле Sable - через позу корабля). Свой корпус в виде камеры не рисуется. */
    public Vec3 eye() {
        return level == null ? pivot() : SableCompat.toWorld(level, pivot());
    }

    /** Куда смотрит камера сейчас: последний взгляд игрока или от грани установки - {yaw, pitch}. */
    public float[] view() {
        return hasView ? new float[]{viewYaw, viewPitch} : defaultView();
    }

    /** Клиент: взгляд для отрисовки головы - плавно от прошлого к новому за 2 тика. */
    public float[] renderView(float partialTicks) {
        float[] v = view();
        if (level == null) return v;
        float t = Math.max(0, Math.min(1, (level.getGameTime() - clientViewTime + partialTicks) / 2f));
        float dy = net.minecraft.util.Mth.wrapDegrees(v[0] - clientPrevYaw);
        return new float[]{clientPrevYaw + dy * t, clientPrevPitch + (v[1] - clientPrevPitch) * t};
    }

    /** Курс и наклон взгляда по умолчанию - от грани, на которой стоит камера: {yaw, pitch} Minecraft. */
    public float[] defaultView() {
        Direction f = facing();
        if (f == Direction.UP) return new float[]{0, -89};
        if (f == Direction.DOWN) return new float[]{0, 89};
        return new float[]{f.toYRot(), 0};
    }

    public String name() {
        return name;
    }

    /** Имя для списка камер: заданное или «Камера X Y Z». */
    public Component displayName() {
        return name.isEmpty() ? Component.translatable("radar_fcs.camera.default_name", worldPosition.getX(), worldPosition.getY(), worldPosition.getZ())
                : Component.literal(name);
    }

    public void setName(String n) {
        String s = ChatFormatting.stripFormatting(n == null ? "" : n);
        s = s == null ? "" : s.strip();
        name = s.length() > NAME_MAX ? s.substring(0, NAME_MAX) : s;
        setChanged();
        index();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public long lastControl() {
        return lastControl;
    }

    /** Кто сейчас управляет камерой (null - никто). */
    @Nullable
    public UUID controller(long now) {
        return controller != null && now - lastControl <= TIMEOUT ? controller : null;
    }

    @Nullable
    public BlockPos controlMonitor() {
        return controlMonitor;
    }

    /** Начать управление с монитора камер; false - камерой уже управляет другой игрок. */
    public boolean startControl(ServerPlayer p, BlockPos monitor) {
        return startControl(p.getUUID(), monitor, p.serverLevel().getGameTime());
    }

    /**
     * Может ли игрок продолжать управление: он его начал, и с тех пор камеру никто другой не занял. Пауза в пакетах
     * (клиент завис, лаг сети) - не потеря управления: {@link #controller} на время паузы освобождает камеру для
     * других и возвращает пушки автоприцелу, но следующий же пакет этого игрока управление продолжает. Раньше после
     * паузы дольше {@link #TIMEOUT} пакеты молча отбрасывались - пушки не слушались камеру до перезахода в неё.
     */
    public boolean acceptsControl(UUID who) {
        return who.equals(controller);
    }

    public boolean startControl(UUID who, BlockPos monitor, long now) {
        UUID c = controller(now);
        if (c != null && !c.equals(who)) return false;
        controller = who;
        controlMonitor = monitor.immutable();
        lastControl = now;
        float[] v = view();                                        // с последнего положения
        viewYaw = v[0];
        viewPitch = v[1];
        hasView = true;
        fire = false;
        aimPoint = null;
        syncLaser();
        return true;
    }

    /** Команда игрока: куда смотрит камера и зажат ли огонь. */
    public void control(@Nullable Entity player, float yaw, float pitch, boolean fire) {
        if (!(level instanceof ServerLevel sl)) return;
        lastControl = sl.getGameTime();
        float ny = net.minecraft.util.Mth.wrapDegrees(yaw), np = Math.max(-90, Math.min(90, pitch));
        if (!hasView || Math.abs(net.minecraft.util.Mth.wrapDegrees(ny - viewYaw)) > 0.05f || Math.abs(np - viewPitch) > 0.05f) {
            viewDirty = true;
            setChanged();
        }
        viewYaw = ny;
        viewPitch = np;
        hasView = true;
        // голову видят другие игроки: рассылка не чаще раза в 2 тика
        if (viewDirty && sl.getGameTime() - lastViewSync >= 2) {
            viewDirty = false;
            lastViewSync = sl.getGameTime();
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        this.fire = fire && !designator();                         // через камеру-целеуказатель не стреляют
        Vec3 point;
        try {
            point = lookPoint(sl, player);
        } catch (RuntimeException e) {
            // сбой луча (чужой мод, постройка в переходном состоянии) не должен оставлять орудия со старой точкой:
            // наводим по направлению взгляда, в журнал - не чаще раза в 10 секунд
            if (sl.getGameTime() - lastLookError >= 200) {
                lastLookError = sl.getGameTime();
                dev.radarfcs.FcsMod.LOG.warn("[radar_fcs] camera look ray failed at {}: {}", worldPosition, e.toString());
            }
            aimHit = ManualAim.Hit.NONE;
            aimVelocity = Vec3.ZERO;
            point = eye().add(Vec3.directionFromRotation(viewPitch, viewYaw).scale(RANGE));
        }
        aimPoint = point;
    }

    /** Задать управление без игрока (игровые тесты). */
    public void controlForTest(UUID who, float yaw, float pitch, boolean fire) {
        controller = who;
        control(null, yaw, pitch, fire);
    }

    public void stopControl(UUID who) {
        // дальний просмотр (загрузка у камеры) - закончен
        if (level instanceof net.minecraft.server.level.ServerLevel sl) dev.radarfcs.link.CameraViews.end(sl.getServer(), who, worldPosition);
        if (who.equals(controller)) {
            controller = null;
            controlMonitor = null;
            fire = false;
            aimPoint = null;
            lastControl = Long.MIN_VALUE / 2;
            syncLaser();
        }
    }

    /**
     * Камера-целеуказатель: ЛКМ (exclude = false) или нажатие колеса игрока, который через неё смотрит. Луч - от глаза
     * камеры по её взгляду, как у лазерного целеуказателя ({@link dev.radarfcs.item.LaserDesignatorItem#trace}): цель
     * на нём назначается на всех радарных мониторах сети камеры (корабль - с точкой, куда смотрит камера), луч в
     * пустоту снимает назначение; колесо - исключить цель из огня или вернуть.
     *
     * @return цель назначена (или исключение переключено)
     */
    public boolean designate(@Nullable net.minecraft.world.entity.player.Player p, boolean exclude) {
        if (!designator() || !(level instanceof ServerLevel sl)) return false;
        java.util.List<RadarMonitorBlockEntity> monitors = monitors(sl);
        if (monitors.isEmpty()) {
            if (p != null) p.displayClientMessage(Component.translatable("radar_fcs.designator_camera.no_monitor")
                    .withStyle(net.minecraft.ChatFormatting.GOLD), true);
            return false;
        }
        Vec3 eye = eye();
        Vec3 end = eye.add(Vec3.directionFromRotation(viewPitch, viewYaw).scale(dev.radarfcs.item.LaserDesignatorItem.RANGE));
        UUID own = SableCompat.containingId(sl, worldPosition);
        java.util.Set<UUID> gun = ignoredShips();
        var aim = dev.radarfcs.item.LaserDesignatorItem.trace(sl, p, id -> id.equals(own) || gun.contains(id), eye.add(end.subtract(eye).normalize().scale(0.9)), end);
        sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(), net.minecraft.sounds.SoundSource.BLOCKS,
                0.6f, exclude ? 1.2f : 1.8f);
        if (aim.ids().isEmpty()) {
            if (exclude) {
                if (p != null) p.displayClientMessage(Component.translatable("radar_fcs.designator.nothing").withStyle(net.minecraft.ChatFormatting.GRAY), true);
            } else {
                for (RadarMonitorBlockEntity m : monitors) m.designate(null, p);  // мимо цели (блок, воздух) - снять назначение
            }
            return false;
        }
        for (UUID id : aim.ids()) {
            boolean any = false;
            for (RadarMonitorBlockEntity m : monitors) {
                if (exclude) any |= m.toggleExclusionTracked(id, p);
                // корабль под лучом - с точкой, куда смотрит камера: пушки и ракеты сети целятся в неё
                else any |= m.designateTracked(id, p, id.equals(aim.ship()) ? aim.shipPoint() : null);
            }
            if (any) return true;
        }
        if (p != null) p.displayClientMessage(Component.translatable("radar_fcs.designator.not_tracked").withStyle(net.minecraft.ChatFormatting.GOLD), true);
        return false;
    }

    /** Радарные мониторы сетей камеры - своей и через передатчики на ней (ведущие блоки стен, загруженные). */
    private java.util.List<RadarMonitorBlockEntity> monitors(ServerLevel sl) {
        java.util.List<RadarMonitorBlockEntity> out = new java.util.ArrayList<>();
        for (BlockPos p : dev.radarfcs.link.LinkRegistry.linkedTo(sl, worldPosition)) {
            if (!sl.isLoaded(p) || !(sl.getBlockEntity(p) instanceof RadarMonitorBlockEntity m)) continue;
            RadarMonitorBlockEntity master = m.master();
            if (master != null && !out.contains(master)) out.add(master);
        }
        return out;
    }

    /** Луч камеры-целеуказателя виден всем: включён, пока через неё смотрят (сервер шлёт и подтверждает раз в секунду). */
    private void syncLaser() {
        if (!designator() || !(level instanceof ServerLevel sl)) return;
        boolean on = controller(sl.getGameTime()) != null;
        if (on == laserSynced && !(on && sl.getGameTime() - lastViewSync >= 20)) return;
        laserSynced = on;
        lastViewSync = sl.getGameTime();
        sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** Ручное наведение для вычислителей сети или null (никто не управляет). */
    @Nullable
    public ManualAim manualAim(long now) {
        if (designator() || controller(now) == null || aimPoint == null) return null;   // целеуказатель пушки не наводит
        return new ManualAim(new Vec(aimPoint.x, aimPoint.y, aimPoint.z), fire, displayName().getString(),
                new Vec(aimVelocity.x, aimVelocity.y, aimVelocity.z), guns, lastControl, aimHit, worldPosition);
    }

    @Nullable
    public Vec3 aimPoint() {
        return aimPoint;
    }

    /**
     * Точка взгляда: первая сущность, блок постройки Sable (корабль, поворотная часть) или блок мира на луче (только по
     * загруженным чанкам), иначе конец луча. Своя постройка (камера на ней) лучу не мешает. Для корабля и сущности
     * запоминается скорость точки - орудия ведут её с упреждением.
     */
    private Vec3 lookPoint(ServerLevel sl, @Nullable Entity viewer) {
        Vec3 eye = eye();
        Vec3 dir = Vec3.directionFromRotation(viewPitch, viewYaw);
        Vec3 end = eye.add(dir.scale(RANGE));
        BlockGetter blocks = loadedOnly(sl, worldPosition);
        BlockHitResult bh = blocks.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
        Vec3 stop = bh.getType() == HitResult.Type.MISS ? end : bh.getLocation();
        ManualAim.Hit hit = bh.getType() == HitResult.Type.MISS ? ManualAim.Hit.NONE : new ManualAim.Hit(bh.getBlockPos().immutable(), null, -1);
        Vec3 vel = Vec3.ZERO;
        UUID own = SableCompat.containingId(sl, worldPosition);
        java.util.Set<UUID> gun = ignoredShips();
        java.util.function.Predicate<UUID> skip = id -> id.equals(own) || gun.contains(id);
        SableCompat.ShipHit ship = SableCompat.clipShips(sl, eye, stop, skip, blocks, true);
        if (ship != null) {
            stop = ship.point();
            vel = ship.velocity();
            hit = new ManualAim.Hit(ship.block(), ship.ship(), -1);
        }
        aimHit = hit;
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(sl, viewer, eye, stop, new AABB(eye, stop).inflate(1.0),
                e -> e != viewer && !e.isSpectator() && e.isPickable() && !onShips(e, gun), 0.3f);
        if (eh != null) {
            Entity e = eh.getEntity();
            // скорость сущности - по её перемещению за прошлый тик (на земле - без вертикали)
            Vec3 d = e.position().subtract(e.xo, e.yo, e.zo);
            aimVelocity = e.onGround() ? new Vec3(d.x, 0, d.z) : d;
            aimHit = new ManualAim.Hit(null, SableCompat.trackingShipId(e), e.getId());
            // сущность в плоте постройки Sable (рамка на корабле) - точка в координатах плота: перевести в мир
            return SableCompat.toWorld(sl, e.getBoundingBox().getCenter());
        }
        aimVelocity = vel;
        return stop;
    }

    /** Сущность стоит или едет на одной из построек (у сущности вне построек id нет - неизменяемые наборы null не терпят). */
    private static boolean onShips(Entity e, java.util.Set<UUID> ships) {
        if (ships.isEmpty()) return false;
        UUID id = SableCompat.trackingShipId(e);
        return id != null && ships.contains(id);
    }

    /** Мир для луча: только готовые чанки (луч их не грузит и не ждёт), без надстройки Sable над трассировкой. */
    private static BlockGetter loadedOnly(ServerLevel sl, BlockPos self) {
        BlockGetter ready = SableCompat.plain(sl);
        return new BlockGetter() {
            @Nullable
            @Override
            public BlockEntity getBlockEntity(BlockPos pos) {
                return ready.getBlockEntity(pos);
            }

            @Override
            public BlockState getBlockState(BlockPos pos) {
                // луч начинается в центре своего блока - сама камера ему не помеха
                if (pos.equals(self)) return Blocks.AIR.defaultBlockState();
                return ready.getBlockState(pos);
            }

            @Override
            public FluidState getFluidState(BlockPos pos) {
                return ready.getFluidState(pos);
            }

            @Override
            public int getHeight() {
                return sl.getHeight();
            }

            @Override
            public int getMinBuildHeight() {
                return sl.getMinBuildHeight();
            }
        };
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.radar_fcs.camera").withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("    ").append(displayName().copy().withStyle(ChatFormatting.AQUA)));
        if (network != null) tooltip.add(Component.literal("    ").append(Component.translatable("radar_fcs.camera.network",
                RadarLinkBlockEntity.shortName(network)).withStyle(ChatFormatting.GRAY)));
        return true;
    }

    // ------------------------------------------------------------ своя сеть (без линка)

    @Nullable
    public UUID network() {
        return network;
    }

    public java.util.Set<Long> guns() {
        return guns;
    }

    /** Орудия камеры (с монитора камер); пустой набор - все. */
    public void setGuns(java.util.Collection<Long> keys) {
        guns = java.util.Set.copyOf(keys);
        setChanged();
        index();
    }

    public void setNetwork(@Nullable UUID net) {
        if (java.util.Objects.equals(net, network)) return;
        unregister();
        network = net;
        setChanged();
        refresh();
        index();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, CameraBlockEntity be) {
        if (be.network != null && (!be.registered || level.getGameTime() % 20 == Math.floorMod(pos.hashCode(), 20))) be.refresh();
        if (state.getBlock() instanceof DesignatorCameraBlock) be.syncLaser();
        else if (level instanceof net.minecraft.server.level.ServerLevel sl) be.tickHeadless(sl);
    }

    /**
     * Встроенный вычислитель: пока через камеру смотрят, орудия её сети слушаются её и без вычислителя. Есть в сети
     * вычислитель - не нужен: тот видит все орудия сети и сам ведёт их по камере. Не смотрят - орудия отпущены сразу.
     */
    @Nullable private FireControlBlockEntity headless;

    private void tickHeadless(net.minecraft.server.level.ServerLevel sl) {
        boolean viewed = controller(sl.getGameTime()) != null && !manualNets(sl).isEmpty();
        if (viewed) {
            if (headless == null) headless = FireControlBlockEntity.headless(sl, worldPosition);
            headless.tickHeadless(sl);
        } else {
            releaseHeadless();
        }
    }

    /** Сети камеры (своя и передатчиков на ней), если ни в одной нет вычислителя; иначе пусто. */
    private java.util.Set<UUID> manualNets(net.minecraft.server.level.ServerLevel sl) {
        java.util.Set<UUID> nets = dev.radarfcs.link.LinkRegistry.networksOf(sl, worldPosition);
        for (UUID n : nets) if (!dev.radarfcs.fcs.NetworkTargets.computers(sl, n).isEmpty()) return java.util.Set.of();
        return nets;
    }

    private void releaseHeadless() {
        if (headless == null) return;
        headless.releaseAll();
        headless = null;
    }

    /** Встроенный вычислитель камеры (для тестов) или null, если через камеру не смотрят. */
    @Nullable
    public FireControlBlockEntity headless() {
        return headless;
    }

    /** Камера сама - участник своей сети (как радарный линк на ней). */
    private void refresh() {
        if (level == null || level.isClientSide || network == null) return;
        dev.radarfcs.link.LinkRegistry.put(level, worldPosition, List.of(new dev.radarfcs.link.LinkRegistry.Member(worldPosition, worldPosition, network)));
        if (!registered) {
            registered = true;
            notifyNetwork(network);
        }
        index();
    }

    /**
     * Камера только что загружена ради просмотра (монитор открыл выгруженную): в сети - сразу, а не со следующего тика
     * (onLoad свежих блок-сущностей Minecraft зовёт позже - первые пакеты управления отклонились бы «не в сети»).
     */
    public void ensureRegistered() {
        refresh();
    }

    /** Запись в списке камер измерения - монитор видит камеру и в выгруженных чанках (на корабле Sable - нет). */
    private void index() {
        if (!(level instanceof net.minecraft.server.level.ServerLevel sl)) return;
        dev.radarfcs.link.CameraIndex idx = dev.radarfcs.link.CameraIndex.get(sl);
        if (network == null || SableCompat.containingId(sl, worldPosition) != null) {
            idx.remove(worldPosition);
            return;
        }
        long[] g = guns.stream().mapToLong(Long::longValue).sorted().toArray();
        idx.put(worldPosition, new dev.radarfcs.link.CameraIndex.Entry(network, name, designator(), g));
    }

    private void unregister() {
        if (level == null || level.isClientSide || !registered) return;
        dev.radarfcs.link.LinkRegistry.remove(level, worldPosition);
        registered = false;
        if (network != null) notifyNetwork(network);
    }

    /** Вычислители сети пересматривают аппаратуру сразу. */
    private void notifyNetwork(UUID net) {
        for (BlockPos p : dev.radarfcs.link.LinkRegistry.members(level, net)) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof FireControlBlockEntity fcs) fcs.requestDiscover();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refresh();
    }

    @Override
    public void setRemoved() {
        releaseHeadless();
        unregister();
        // блок снят (не выгрузка чанка) - из списка камер
        if (!unloading && level instanceof net.minecraft.server.level.ServerLevel sl) dev.radarfcs.link.CameraIndex.get(sl).remove(worldPosition);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        unloading = true;
        releaseHeadless();
        unregister();
        super.onChunkUnloaded();
    }

    /** Сеть камеры - в предмете при поломке (и обратно при установке). */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (network != null) {
            CompoundTag t = new CompoundTag();
            t.putUUID("RadarNetwork", network);
            components.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
        }
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        var data = input.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag t = data.copyTag();
            if (t.hasUUID("RadarNetwork")) network = t.getUUID("RadarNetwork");
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Network");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!name.isEmpty()) tag.putString("Name", name);
        if (network != null) tag.putUUID("Network", network);
        if (!guns.isEmpty()) tag.putLongArray("Guns", guns.stream().mapToLong(Long::longValue).toArray());
        if (hasView) {
            tag.putFloat("ViewYaw", viewYaw);
            tag.putFloat("ViewPitch", viewPitch);
        }
    }

    /** Схематика Create: имя и радарная сеть камеры сохраняются и ставятся пушкой схематик вместе с блоком. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        if (!name.isEmpty()) tag.putString("Name", name);
        if (network != null) tag.putUUID("Network", network);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        name = tag.getString("Name");
        network = tag.hasUUID("Network") ? tag.getUUID("Network") : null;
        java.util.Set<Long> g = new java.util.HashSet<>();
        for (long k : tag.getLongArray("Guns")) g.add(k);
        guns = java.util.Set.copyOf(g);
        boolean had = hasView;
        float[] before = level != null && level.isClientSide && had ? renderView(0) : view();
        float vy = tag.getFloat("ViewYaw"), vp = tag.getFloat("ViewPitch");
        hasView = tag.contains("ViewYaw") && Float.isFinite(vy) && Float.isFinite(vp);
        if (hasView) {
            viewYaw = vy;
            viewPitch = Math.max(-90, Math.min(90, vp));
        }
        if (level != null && level.isClientSide) {
            // постройки своего орудия, сквозь которые смотрит камера (только в данных для клиента)
            java.util.Set<UUID> ign = new java.util.HashSet<>();
            for (net.minecraft.nbt.Tag t : tag.getList("Ign", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
                try {
                    ign.add(net.minecraft.nbt.NbtUtils.loadUUID(t));
                } catch (IllegalArgumentException ignored) {
                    // чужие данные - пропустить
                }
            }
            ignoredShips = java.util.Set.copyOf(ign);
            clientLaser = tag.getBoolean("Laser");
            clientLaserTime = level.getGameTime();
            if (clientLaser) CLIENT_LASERS.add(this);
            else CLIENT_LASERS.remove(this);
            // плавный поворот от того, что видно сейчас
            float[] shown = clientViewTime == Long.MIN_VALUE / 2 ? view() : before;
            clientPrevYaw = shown[0];
            clientPrevPitch = shown[1];
            clientViewTime = level.getGameTime();
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        if (designator() && level != null && controller(level.getGameTime()) != null) tag.putBoolean("Laser", true);
        java.util.Set<UUID> ign = ignoredShips();
        if (!ign.isEmpty()) {
            net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
            for (UUID id : ign) l.add(net.minecraft.nbt.NbtUtils.createUUID(id));
            tag.put("Ign", l);
        }
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

package dev.radarfcs.net;

import dev.radarfcs.FcsMod;
import dev.radarfcs.block.CameraBlockEntity;
import dev.radarfcs.block.CameraMonitorBlockEntity;
import dev.radarfcs.link.LinkRegistry;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Камеры: список камер сети монитора (сервер -> клиент), выбор камеры и начало вида, команды взгляда и огня,
 * выход, переименование. Управлять можно, стоя у монитора камер (не дальше MAX_DIST блоков).
 */
public final class CameraPayloads {
    private CameraPayloads() {}

    public static final double MAX_DIST = 8;

    /** Сервер -> клиент: камеры сети монитора. cameras - список {p: позиция, n: имя для показа, r: заданное имя, b: занята}. */
    public record Open(BlockPos monitor, CompoundTag cameras) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_list"));
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Open::monitor, ByteBufCodecs.COMPOUND_TAG, Open::cameras, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент -> сервер: смотреть через камеру. */
    public record View(BlockPos monitor, BlockPos camera) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_view"));
        public static final StreamCodec<ByteBuf, View> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, View::monitor, BlockPos.STREAM_CODEC, View::camera, View::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Сервер -> клиент: вид разрешён - глаз камеры (x, y, z), начальный взгляд (yaw, pitch) и имя (name). */
    public record Start(BlockPos monitor, BlockPos camera, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Start> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_start"));
        public static final StreamCodec<ByteBuf, Start> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Start::monitor, BlockPos.STREAM_CODEC, Start::camera, ByteBufCodecs.COMPOUND_TAG, Start::data,
                Start::new);

        public double x() { return data.getDouble("x"); }
        public double y() { return data.getDouble("y"); }
        public double z() { return data.getDouble("z"); }
        public float yaw() { return data.getFloat("yaw"); }
        public float pitch() { return data.getFloat("pitch"); }
        public String name() { return data.getString("name"); }
        public boolean designator() { return data.getBoolean("designator"); }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент -> сервер (каждый тик вида): взгляд камеры и зажат ли огонь. */
    public record Control(BlockPos camera, float yaw, float pitch, boolean fire) implements CustomPacketPayload {
        public static final Type<Control> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_control"));
        public static final StreamCodec<ByteBuf, Control> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Control::camera, ByteBufCodecs.FLOAT, Control::yaw, ByteBufCodecs.FLOAT, Control::pitch,
                ByteBufCodecs.BOOL, Control::fire, Control::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент -> сервер: камера-целеуказатель - ЛКМ (назначить, в пустоту - снять) или нажатие колеса (исключить). */
    public record Designate(BlockPos camera, boolean exclude) implements CustomPacketPayload {
        public static final Type<Designate> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_designate"));
        public static final StreamCodec<ByteBuf, Designate> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Designate::camera, ByteBufCodecs.BOOL, Designate::exclude, Designate::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент -> сервер: выйти из камеры. */
    public record Stop(BlockPos camera) implements CustomPacketPayload {
        public static final Type<Stop> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_stop"));
        public static final StreamCodec<ByteBuf, Stop> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Stop::camera, Stop::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Сервер -> клиент: выйти из камеры (у монитора нет энергии). */
    public record Kick(BlockPos camera) implements CustomPacketPayload {
        public static final Type<Kick> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_kick"));
        public static final StreamCodec<ByteBuf, Kick> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Kick::camera, Kick::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент -> сервер: какими орудиями управляет камера (пустой список - всеми). */
    public record Guns(BlockPos monitor, BlockPos camera, List<Long> keys) implements CustomPacketPayload {
        public static final Type<Guns> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_guns"));
        public static final StreamCodec<ByteBuf, Guns> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Guns::monitor, BlockPos.STREAM_CODEC, Guns::camera,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(256)), Guns::keys, Guns::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент -> сервер: имя камеры. */
    public record Rename(BlockPos monitor, BlockPos camera, String name) implements CustomPacketPayload {
        public static final Type<Rename> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "camera_rename"));
        public static final StreamCodec<ByteBuf, Rename> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Rename::monitor, BlockPos.STREAM_CODEC, Rename::camera, ByteBufCodecs.stringUtf8(64), Rename::name,
                Rename::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToClient(Open.TYPE, Open.CODEC, (p, ctx) -> ctx.enqueueWork(() -> dev.radarfcs.client.CameraClient.openList(p)));
        r.playToClient(Start.TYPE, Start.CODEC, (p, ctx) -> ctx.enqueueWork(() -> dev.radarfcs.client.CameraClient.start(p)));
        r.playToServer(View.TYPE, View.CODEC, CameraPayloads::handleView);
        r.playToServer(Control.TYPE, Control.CODEC, CameraPayloads::handleControl);
        r.playToServer(Designate.TYPE, Designate.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            // только тот, кто сейчас смотрит через эту камеру (у монитора, в радиусе)
            if (!(ctx.player() instanceof ServerPlayer sp) || sp.isSpectator()) return;
            ServerLevel level = sp.serverLevel();
            if (!level.isLoaded(p.camera()) || !(level.getBlockEntity(p.camera()) instanceof CameraBlockEntity cam)) return;
            if (!cam.designator() || !cam.acceptsControl(sp.getUUID())) return;
            BlockPos monitor = cam.controlMonitor();
            if (monitor == null || !nearMonitor(sp, monitor)) return;
            boolean ok = cam.designate(sp, p.exclude());
            if (!p.exclude()) PacketDistributor.sendToPlayer(sp, new dev.radarfcs.net.DesignatorPayloads.Result(ok));
        }));
        r.playToServer(Stop.TYPE, Stop.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (sp.level().isLoaded(p.camera()) && sp.level().getBlockEntity(p.camera()) instanceof CameraBlockEntity cam) cam.stopControl(sp.getUUID());
            dev.radarfcs.link.CameraViews.end(sp.server, sp.getUUID(), p.camera());
        }));
        r.playToServer(Rename.TYPE, Rename.CODEC, CameraPayloads::handleRename);
        r.playToServer(Guns.TYPE, Guns.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || sp.isSpectator() || !sp.mayBuild() || !nearMonitor(sp, p.monitor())) return;
            CameraBlockEntity cam = camera(sp.serverLevel(), p.monitor(), p.camera());
            if (cam == null) return;
            cam.setGuns(p.keys());
            openList(sp, p.monitor());
        }));
        r.playToClient(Kick.TYPE, Kick.CODEC, (p, ctx) -> ctx.enqueueWork(() -> dev.radarfcs.client.CameraClient.kick(p.camera())));
    }

    /** Камеры сети монитора (через работающие линки). */
    public static List<CameraBlockEntity> cameras(ServerLevel level, BlockPos monitor) {
        List<CameraBlockEntity> out = new ArrayList<>();
        for (BlockPos p : LinkRegistry.linkedTo(level, monitor)) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof CameraBlockEntity cam) out.add(cam);
        }
        out.sort(java.util.Comparator.comparing(c -> c.displayName().getString()));
        return out;
    }

    /**
     * Камера сети монитора: загруженная - через работающие линки; выгруженная - по списку камер измерения
     * ({@link dev.radarfcs.link.CameraIndex}), её чанк загружается здесь же (просмотр, имя, орудия). null - не камера сети.
     */
    @javax.annotation.Nullable
    public static CameraBlockEntity camera(ServerLevel level, BlockPos monitor, BlockPos pos) {
        if (level.isLoaded(pos)) {
            return level.getBlockEntity(pos) instanceof CameraBlockEntity cam && LinkRegistry.linked(level, monitor, pos) ? cam : null;
        }
        dev.radarfcs.link.CameraIndex idx = dev.radarfcs.link.CameraIndex.get(level);
        dev.radarfcs.link.CameraIndex.Entry e = idx.get(pos);
        if (e == null || !LinkRegistry.networksOf(level, monitor).contains(e.network())) return null;
        if (!(level.getBlockEntity(pos) instanceof CameraBlockEntity cam)) {                 // загрузка чанка
            idx.remove(pos);                                                                  // камеры там больше нет
            return null;
        }
        cam.ensureRegistered();
        return cam;
    }

    /** Открыть игроку список камер монитора (и выгруженные камеры его сетей). */
    public static void openList(ServerPlayer sp, BlockPos monitor) {
        ServerLevel level = sp.serverLevel();
        if (!(level.getBlockEntity(monitor) instanceof CameraMonitorBlockEntity)) return;
        List<CompoundTag> entries = new ArrayList<>();
        long now = level.getGameTime();
        for (CameraBlockEntity cam : cameras(level, monitor)) {
            CompoundTag c = new CompoundTag();
            c.putLong("p", cam.getBlockPos().asLong());
            c.putString("n", cam.displayName().getString());
            c.putString("r", cam.name());
            java.util.UUID who = cam.controller(now);
            c.putBoolean("b", who != null && !who.equals(sp.getUUID()));
            c.putLongArray("g", cam.guns().stream().mapToLong(Long::longValue).toArray());
            c.putBoolean("d", cam.designator());
            entries.add(c);
        }
        java.util.Set<java.util.UUID> nets = LinkRegistry.networksOf(level, monitor);
        dev.radarfcs.link.CameraIndex.get(level).all().forEach((pos, e) -> {
            if (level.isLoaded(pos) || !nets.contains(e.network())) return;
            CompoundTag c = new CompoundTag();
            c.putLong("p", pos.asLong());
            c.putString("n", e.name().isEmpty()
                    ? Component.translatable("radar_fcs.camera.default_name", pos.getX(), pos.getY(), pos.getZ()).getString() : e.name());
            c.putString("r", e.name());
            c.putBoolean("b", false);
            c.putLongArray("g", e.guns());
            c.putBoolean("d", e.designator());
            c.putBoolean("u", true);                                                          // выгружена
            entries.add(c);
        });
        entries.sort(java.util.Comparator.comparing(c -> c.getString("n")));
        ListTag list = new ListTag();
        list.addAll(entries);
        CompoundTag t = new CompoundTag();
        t.put("c", list);
        // орудия сети монитора (через вычислители и без них) - для выбора, какими управляет каждая камера
        java.util.Map<Long, String> guns = new java.util.LinkedHashMap<>();
        for (BlockPos p : LinkRegistry.linkedTo(level, monitor)) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof dev.radarfcs.block.FireControlBlockEntity fcs) {
                fcs.gunLabels(level).forEach(guns::putIfAbsent);
            }
        }
        // и орудия сети без вычислителя: камера управляет ими сама (встроенный вычислитель)
        dev.radarfcs.block.FireControlBlockEntity.scanGuns(level, monitor).forEach(guns::putIfAbsent);
        ListTag gl = new ListTag();
        guns.forEach((k, n) -> {
            CompoundTag g = new CompoundTag();
            g.putLong("k", k);
            g.putString("n", n);
            gl.add(g);
        });
        t.put("guns", gl);
        PacketDistributor.sendToPlayer(sp, new Open(monitor, t));
    }

    private static boolean nearMonitor(ServerPlayer sp, BlockPos monitor) {
        return sp.level().isLoaded(monitor) && sp.level().getBlockEntity(monitor) instanceof CameraMonitorBlockEntity
                && sp.distanceToSqr(Vec3.atCenterOf(monitor)) <= MAX_DIST * MAX_DIST;
    }

    private static void handleView(View p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || sp.isSpectator() || !nearMonitor(sp, p.monitor())) return;
            ServerLevel level = sp.serverLevel();
            if (level.getBlockEntity(p.monitor()) instanceof CameraMonitorBlockEntity mon && !mon.powered()) {
                sp.displayClientMessage(Component.translatable("radar_fcs.camera_monitor.no_energy", mon.usage()).withStyle(ChatFormatting.RED), true);
                return;
            }
            boolean wasLoaded = level.isLoaded(p.camera());
            CameraBlockEntity cam = camera(level, p.monitor(), p.camera());               // выгруженная - загружается
            if (cam == null) {
                sp.displayClientMessage(Component.translatable("radar_fcs.camera.not_linked").withStyle(ChatFormatting.RED), true);
                return;
            }
            if (!cam.startControl(sp, p.monitor())) {
                sp.displayClientMessage(Component.translatable("radar_fcs.camera.busy").withStyle(ChatFormatting.RED), true);
                return;
            }
            // камера в выгруженных чанках или далеко: территория вокруг неё грузится и уходит игроку, как будто он там
            if (dev.radarfcs.link.CameraViews.remote(sp, cam.eye(), wasLoaded)) dev.radarfcs.link.CameraViews.begin(sp, cam);
            Vec3 eye = cam.eye();
            float[] v = cam.view();
            CompoundTag d = new CompoundTag();
            d.putDouble("x", eye.x);
            d.putDouble("y", eye.y);
            d.putDouble("z", eye.z);
            d.putFloat("yaw", v[0]);
            d.putFloat("pitch", v[1]);
            d.putString("name", cam.displayName().getString());
            d.putBoolean("designator", cam.designator());
            PacketDistributor.sendToPlayer(sp, new Start(p.monitor(), p.camera(), d));
        });
    }

    private static void handleControl(Control p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || sp.isSpectator()) return;
            ServerLevel level = sp.serverLevel();
            if (!level.isLoaded(p.camera()) || !(level.getBlockEntity(p.camera()) instanceof CameraBlockEntity cam)) return;
            // пауза в пакетах (клиент завис, лаг) управление не отнимает: отказ - только если камеру занял другой
            if (!cam.acceptsControl(sp.getUUID())) {
                PacketDistributor.sendToPlayer(sp, new Kick(p.camera()));      // вид этого клиента уже ничем не управляет
                return;
            }
            BlockPos monitor = cam.controlMonitor();
            if (monitor == null || !nearMonitor(sp, monitor) || !LinkRegistry.linked(level, monitor, p.camera())) {
                cam.stopControl(sp.getUUID());
                PacketDistributor.sendToPlayer(sp, new Kick(p.camera()));      // иначе клиент остался бы в «мёртвом» виде
                return;
            }
            if (level.getBlockEntity(monitor) instanceof CameraMonitorBlockEntity mon && !mon.powered()) {
                cam.stopControl(sp.getUUID());
                PacketDistributor.sendToPlayer(sp, new Kick(p.camera()));
                sp.displayClientMessage(Component.translatable("radar_fcs.camera_monitor.no_energy", mon.usage()).withStyle(ChatFormatting.RED), true);
                return;
            }
            if (!Float.isFinite(p.yaw()) || !Float.isFinite(p.pitch())) return;
            cam.control(sp, p.yaw(), p.pitch(), p.fire());
        });
    }

    private static void handleRename(Rename p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || sp.isSpectator() || !sp.mayBuild() || !nearMonitor(sp, p.monitor())) return;
            CameraBlockEntity cam = camera(sp.serverLevel(), p.monitor(), p.camera());
            if (cam == null) return;
            cam.setName(p.name());
            openList(sp, p.monitor());
        });
    }
}

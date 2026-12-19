package dev.radarfcs.client;

import dev.radarfcs.FcsMod;
import dev.radarfcs.block.CameraBlockEntity;
import dev.radarfcs.net.CameraPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Вид от лица камеры. Мышь поворачивает игрока, а взгляд камеры повторяет его поворот; ходьба и удары отключены,
 * зажатая ЛКМ - огонь пушек сети по точке взгляда, Shift - выход (взгляд игрока возвращается). Камера-целеуказатель:
 * ЛКМ - назначить цель под перекрестием (в пустоту - снять), нажатие колеса - исключить её из огня, пушки взгляд не
 * повторяют.
 */
@EventBusSubscriber(modid = FcsMod.MODID, value = Dist.CLIENT)
public final class CameraClient {
    @Nullable private static BlockPos camera, monitor;
    private static Vec3 eye = Vec3.ZERO;
    private static String name = "";
    @Nullable private static Marker view;
    private static float savedYaw, savedPitch;
    /** Shift отпущен после входа: только тогда Shift выводит из камеры. */
    private static boolean shiftReleased;
    /** Расстояние до точки взгляда (считается раз в тик, не в каждом кадре); NaN - луч ни во что не упёрся. */
    private static double lookDistance = Double.NaN;
    /** Смотрим через камеру-целеуказатель; что под её перекрестием (null - нет цели). */
    private static boolean designator;
    @Nullable private static Component lookTarget;
    /** Точка взгляда в мире (для луча камеры-целеуказателя), null - конец луча. */
    @Nullable private static Vec3 lookPoint;

    private CameraClient() {}

    // загрузка территории: дальняя камера (сервер грузит и шлёт чанки у неё) и возврат к себе - экран с анимацией
    @Nullable private static net.minecraft.world.level.ChunkPos loadCenter;
    private static boolean loadBack;
    private static int loadTicks, loadFade;
    private static float loadProgress;
    /** Сколько чанков вокруг центра должно прийти (квадрат 5x5), тиков ждать не дольше, тиков гаснуть. */
    private static final int LOAD_RADIUS = 2, LOAD_TIMEOUT = 400, LOAD_FADE = 10;

    /** Доля пришедших чанков вокруг центра. */
    private static float loadedFraction(Minecraft mc, net.minecraft.world.level.ChunkPos c) {
        int n = 0, ok = 0;
        for (int dx = -LOAD_RADIUS; dx <= LOAD_RADIUS; dx++) {
            for (int dz = -LOAD_RADIUS; dz <= LOAD_RADIUS; dz++) {
                n++;
                if (mc.level.getChunkSource().hasChunk(c.x + dx, c.z + dz)) ok++;
            }
        }
        return ok / (float) n;
    }

    /** Показать загрузку, если вокруг точки ещё нет чанков (иначе - сразу вид). */
    private static void beginLoading(Minecraft mc, net.minecraft.world.level.ChunkPos c, boolean back) {
        if (mc.level == null || loadedFraction(mc, c) >= 1) {
            loadCenter = null;
            return;
        }
        loadCenter = c;
        loadBack = back;
        loadTicks = 0;
        loadFade = LOAD_FADE;
        loadProgress = 0;
    }

    /** Идёт загрузка (экран загрузки ещё виден). */
    public static boolean loading() {
        return loadCenter != null;
    }

    private static void tickLoading(Minecraft mc) {
        if (loadCenter == null) return;
        if (mc.level == null) {
            loadCenter = null;
            return;
        }
        loadTicks++;
        loadProgress = Math.max(loadProgress, loadedFraction(mc, loadCenter));
        if (loadProgress >= 1 || loadTicks > LOAD_TIMEOUT) {
            if (--loadFade <= 0) loadCenter = null;                 // всё пришло - экран гаснет
        }
    }

    /** Экран загрузки: тёмный фон, крутящиеся точки, строка и полоса прогресса; пришло всё - плавно гаснет. */
    private static void drawLoading(Minecraft mc, GuiGraphics g, int w, int h, float partial) {
        boolean fading = loadProgress >= 1 || loadTicks > LOAD_TIMEOUT;
        float a = fading ? Math.max(0, (loadFade - partial) / LOAD_FADE) : 1;
        if (a <= 0) return;
        int cx = w / 2, cy = h / 2;
        g.fill(0, 0, w, h, alpha(a * 0.94f, 0x0B1016));
        // точки по кругу, яркая бежит по часовой
        long t = net.minecraft.Util.getMillis() / 70;
        for (int i = 0; i < 12; i++) {
            double ang = Math.PI * 2 * i / 12;
            int px = cx + (int) Math.round(Math.sin(ang) * 14), py = cy - 22 - (int) Math.round(Math.cos(ang) * 14);
            int age = (int) Math.floorMod(t - i, 12);
            float b = Math.max(0.15f, 1 - age / 8f);
            g.fill(px - 2, py - 2, px + 2, py + 2, alpha(a * b, 0x7FD4FF));
        }
        Component title = Component.translatable(loadBack ? "radar_fcs.camera.loading_back" : "radar_fcs.camera.loading", name);
        g.drawCenteredString(mc.font, title, cx, cy + 4, alpha(a, 0xE0E0E0));
        int bw = 160, bx = cx - bw / 2, by = cy + 18;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 5, alpha(a * 0.25f, 0xFFFFFF));
        g.fill(bx, by, bx + Math.round(bw * loadProgress), by + 4, alpha(a, 0x7FD4FF));
        g.drawCenteredString(mc.font, Math.round(loadProgress * 100) + "%", cx, by + 9, alpha(a, 0xA0A0A0));
    }

    private static int alpha(float a, int rgb) {
        return (Math.max(0, Math.min(255, Math.round(a * 255))) << 24) | (rgb & 0xFFFFFF);
    }

    /** Центр области отрисовки, пока смотрим через камеру (глаз камеры); null - обычный, у игрока. */
    @Nullable
    public static Vec3 renderCenter() {
        return active() && view != null ? view.position() : null;
    }

    public static boolean active() {
        return camera != null;
    }

    /** Расстояние до точки взгляда из оверлея (NaN - нет точки или вид не активен). */
    public static double lookDistance() {
        return active() ? lookDistance : Double.NaN;
    }

    /** Камера, через которую сейчас смотрит этот игрок, или null. */
    @Nullable
    public static BlockPos viewedCamera() {
        return camera;
    }

    public static void openList(CameraPayloads.Open p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) mc.setScreen(new CameraMonitorScreen(p));
    }

    public static void start(CameraPayloads.Start p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (active()) stop(true);
        mc.setScreen(null);
        savedYaw = mc.player.getYRot();
        savedPitch = mc.player.getXRot();
        setPlayerRot(mc, p.yaw(), p.pitch());
        camera = p.camera();
        monitor = p.monitor();
        eye = new Vec3(p.x(), p.y(), p.z());
        name = p.name();
        designator = p.designator();
        lookTarget = null;
        lookPoint = null;
        Marker m = new Marker(EntityType.MARKER, mc.level);
        m.setPos(eye.x, eye.y, eye.z);
        m.xo = m.xOld = eye.x;
        m.yo = m.yOld = eye.y;
        m.zo = m.zOld = eye.z;
        m.setYRot(p.yaw());
        m.setXRot(p.pitch());
        view = m;
        lookDistance = Double.NaN;
        mc.setCameraEntity(m);
        shiftReleased = !mc.options.keyShift.isDown();
        beginLoading(mc, new net.minecraft.world.level.ChunkPos(net.minecraft.core.BlockPos.containing(eye)), false);
    }

    private static void setPlayerRot(Minecraft mc, float yaw, float pitch) {
        if (mc.player == null) return;
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
        mc.player.setYHeadRot(yaw);
    }

    /** Сервер выкинул из камеры (у монитора нет энергии). */
    public static void kick(BlockPos cam) {
        if (cam.equals(camera)) stop(false);
    }

    /** Выйти из камеры (send - сообщить серверу). */
    public static void stop(boolean send) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos cam = camera;
        camera = null;
        monitor = null;
        view = null;
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
            setPlayerRot(mc, savedYaw, savedPitch);
            // с дальней камеры: чанки вокруг себя снова приходят с сервера
            if (cam != null) beginLoading(mc, mc.player.chunkPosition(), true);
        }
        if (send && cam != null && mc.getConnection() != null) PacketDistributor.sendToServer(new CameraPayloads.Stop(cam));
    }

    /**
     * Список камер монитора (и выбор орудий) - экран, а печатная машинка Wire Mod отпускает управление, если в её
     * обработчике конца тика открыт любой экран: при входе в камеру она отключалась. Пока идут обработчики конца
     * клиентского тика, наш экран монитора камер скрыт (первый обработчик) и возвращается последним - машинка его не
     * видит. Клавиши и мышь приходят вне тика - экран для них открыт как обычно. Только если Wire Mod установлен.
     */
    @Nullable private static net.minecraft.client.gui.screens.Screen hiddenMonitorScreen;
    private static Boolean keepControls;

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void hideMonitorScreen(ClientTickEvent.Post event) {
        if (keepControls == null) keepControls = net.neoforged.fml.ModList.get().isLoaded("wiremod");
        if (!keepControls) return;
        Minecraft mc = Minecraft.getInstance();
        if (hiddenMonitorScreen != null && mc.screen == null) mc.screen = hiddenMonitorScreen;   // прошлый тик прервался
        hiddenMonitorScreen = null;
        if (mc.screen instanceof CameraMonitorScreen || mc.screen instanceof CameraGunsScreen) {
            hiddenMonitorScreen = mc.screen;
            mc.screen = null;
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void showMonitorScreen(ClientTickEvent.Post event) {
        if (hiddenMonitorScreen == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) mc.screen = hiddenMonitorScreen;          // другой экран за тик открыли - он и остаётся
        hiddenMonitorScreen = null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        tickLoading(mc);
        if (!active()) return;
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) {
            stop(false);
            return;
        }
        // камера снята или игрок ушёл от монитора
        if (mc.level.isLoaded(camera) && !(mc.level.getBlockEntity(camera) instanceof CameraBlockEntity)) {
            stop(true);
            return;
        }
        if (monitor != null && mc.player.distanceToSqr(Vec3.atCenterOf(monitor)) > CameraPayloads.MAX_DIST * CameraPayloads.MAX_DIST) {
            stop(true);
            return;
        }
        if (mc.options.keyShift.isDown()) {
            if (shiftReleased) {
                stop(true);
                return;
            }
        } else {
            shiftReleased = true;
        }
        if (mc.getCameraEntity() != view && view != null) mc.setCameraEntity(view);
        // камера на движущейся постройке Sable: вид едет вместе с ней (плавно, между тиками)
        if (view != null && mc.level.isLoaded(camera) && mc.level.getBlockEntity(camera) instanceof CameraBlockEntity cbe) {
            Vec3 e = cbe.eye();
            view.xo = view.xOld = view.getX();
            view.yo = view.yOld = view.getY();
            view.zo = view.zOld = view.getZ();
            if (e.distanceToSqr(view.position()) > 1e-8) {
                view.setPos(e.x, e.y, e.z);
                eye = e;
            }
        }
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        if (view != null) {
            view.yRotO = view.getYRot();
            view.xRotO = view.getXRot();
            view.setYRot(yaw);
            view.setXRot(pitch);
        }
        boolean fire = !designator && mc.screen == null && mc.options.keyAttack.isDown();
        PacketDistributor.sendToServer(new CameraPayloads.Control(camera, yaw, pitch, fire));
        lookDistance = lookDistance(mc);
    }

    /**
     * Камера-целеуказатель: ЛКМ - назначить, нажатие колеса (клавиша «выбрать блок») - исключить; до обработки клавиш
     * игрой (через камеру она эти нажатия глотает).
     */
    @SubscribeEvent
    public static void designatorClicks(ClientTickEvent.Pre event) {
        if (!active() || !designator) return;
        Minecraft mc = Minecraft.getInstance();
        boolean fire = false, exclude = false;
        while (mc.options.keyAttack.consumeClick()) fire = true;
        while (mc.options.keyPickItem.consumeClick()) exclude = true;
        if (mc.screen != null || camera == null) return;
        if (fire) PacketDistributor.sendToServer(new CameraPayloads.Designate(camera, false));
        if (exclude) PacketDistributor.sendToServer(new CameraPayloads.Designate(camera, true));
    }

    /** Смотрит ли этот игрок сейчас через камеру-целеуказатель. */
    public static boolean designatorView() {
        return active() && designator;
    }

    /** Точка под перекрестием камеры (луч камеры-целеуказателя), null - не вычислена. */
    @Nullable
    public static Vec3 lookPoint() {
        return active() ? lookPoint : null;
    }

    /**
     * Расстояние до точки взгляда - как её ищет сервер: блоки мира, затем постройки Sable, кроме своей и построек своего
     * орудия (их присылает сервер). Трассировка - только через {@code SableCompat} (обёртка без надстройки Sable над
     * {@code clip}): прямой {@code level.clip} с лучом в координатах плота вешал кадр на секунды.
     */
    private static double lookDistance(Minecraft mc) {
        if (mc.player == null || mc.level == null || camera == null) return Double.NaN;
        try {
            Vec3 dir = Vec3.directionFromRotation(mc.player.getXRot(), mc.player.getYRot());
            // луч - от края своего блока (глаз в центре камеры, сам блок не помеха)
            Vec3 from = eye.add(dir.scale(0.9)), to = eye.add(dir.scale(CameraBlockEntity.RANGE));
            Vec3 stop = dev.radarfcs.compat.SableCompat.clipWorld(mc.level, from, to);
            java.util.UUID own = dev.radarfcs.compat.SableCompat.containingId(mc.level, camera);
            java.util.Set<java.util.UUID> gun = mc.level.getBlockEntity(camera) instanceof CameraBlockEntity cbe ? cbe.ignoredShips() : java.util.Set.of();
            var ship = dev.radarfcs.compat.SableCompat.clipShips(mc.level, from, stop != null ? stop : to,
                    id -> id.equals(own) || gun.contains(id), dev.radarfcs.compat.SableCompat.plain(mc.level), false);
            if (ship != null) stop = ship.point();
            if (designator) {
                // цель под перекрестием, как у лазерного целеуказателя: сущность-цель на луче, иначе корабль
                Vec3 end = stop != null ? stop : to;
                net.minecraft.world.entity.Entity best = null;
                double bestD = Double.POSITIVE_INFINITY;
                for (var e : mc.level.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(from, end).inflate(1.0),
                        dev.radarfcs.item.LaserDesignatorItem::targetable)) {
                    if (e == mc.player) continue;
                    var hit = e.getBoundingBox().inflate(0.3).clip(from, end);
                    if (hit.isPresent() && hit.get().distanceToSqr(from) < bestD) {
                        bestD = hit.get().distanceToSqr(from);
                        best = e;
                    }
                }
                if (best != null) {
                    lookTarget = best.getDisplayName().copy().withStyle(ChatFormatting.RED);
                    stop = dev.radarfcs.compat.SableCompat.toWorld(mc.level, best.getBoundingBox().getCenter());
                } else if (ship != null) {
                    var s = dev.radarfcs.compat.SableCompat.containing(mc.level, ship.block());
                    lookTarget = Component.literal(s != null ? dev.radarfcs.compat.SableCompat.name(s) : "?").withStyle(ChatFormatting.RED);
                } else {
                    lookTarget = null;
                }
                lookPoint = stop != null ? stop : to;
            }
            return stop == null ? Double.NaN : stop.distanceTo(eye);
        } catch (RuntimeException e) {
            return Double.NaN;                                           // оверлей не должен ронять или вешать вид
        }
    }

    /**
     * Камера на постройке Sable: глаз - каждый кадр по позе, в которой постройка рисуется (между тиками). По тикам
     * вид отставал от постройки и дёргался, когда орудие с камерой поворачивалось.
     */
    @SubscribeEvent
    public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || view == null || mc.level == null || !mc.level.isLoaded(camera)) return;
        if (!(mc.level.getBlockEntity(camera) instanceof CameraBlockEntity cbe)) return;
        if (dev.radarfcs.compat.SableCompat.containingId(mc.level, camera) == null) return;
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 e = dev.radarfcs.compat.SableCompat.toWorldRender(mc.level, camera, cbe.pivot(), pt);
        // xo = x: камера Minecraft берёт ровно эту точку при любой доле тика
        view.setPos(e.x, e.y, e.z);
        view.xo = view.xOld = e.x;
        view.yo = view.yOld = e.y;
        view.zo = view.zOld = e.z;
        eye = e;
    }

    /** Взгляд камеры - поворот игрока с точностью до кадра (мышь), а не по тикам. */
    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.player == null) return;
        float pt = (float) event.getPartialTick();
        event.setYaw(mc.player.getViewYRot(pt));
        event.setPitch(mc.player.getViewXRot(pt));
    }

    /** Игрок у монитора стоит на месте. */
    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (!active()) return;
        var in = event.getInput();
        in.forwardImpulse = 0;
        in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = false;
        in.jumping = false;
        in.shiftKeyDown = false;
    }

    /** Удары, использование и выбор блока через камеру не работают (ЛКМ - огонь). */
    @SubscribeEvent
    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    /** Раньше всех: иначе длиннохват Create (свой обработчик руки) успевает нарисовать руку и предметы. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void hand(RenderHandEvent event) {
        if (active()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideHud(RenderGuiLayerEvent.Pre event) {
        if (!active()) return;
        // глаз внутри своего блока: «под прицелом» была бы сама камера (подсказки, очки инженера) - ничего не выделено
        Minecraft mc = Minecraft.getInstance();
        if (eye != null && mc.hitResult instanceof BlockHitResult bh && bh.getBlockPos().equals(camera)) {
            // «промах» с точкой вне мира: оверлеи (очки инженера) смотрят только на координаты блока
            mc.hitResult = BlockHitResult.miss(eye, net.minecraft.core.Direction.UP, new BlockPos(camera.getX(), 100_000, camera.getZ()));
        }
        var n = event.getName();
        if (n.equals(VanillaGuiLayers.HOTBAR) || n.equals(VanillaGuiLayers.CROSSHAIR) || n.equals(VanillaGuiLayers.EXPERIENCE_BAR)
                || n.equals(VanillaGuiLayers.PLAYER_HEALTH) || n.equals(VanillaGuiLayers.FOOD_LEVEL) || n.equals(VanillaGuiLayers.ARMOR_LEVEL)
                || n.equals(VanillaGuiLayers.SELECTED_ITEM_NAME)) {
            event.setCanceled(true);
        }
    }

    /** Прицел камеры, имя, расстояние до точки взгляда и подсказка. */
    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), cx = w / 2, cy = h / 2;
        if (loadCenter != null) {
            drawLoading(mc, g, w, h, event.getPartialTick().getGameTimeDeltaPartialTick(false));
            if (loadProgress < 1 && loadTicks <= LOAD_TIMEOUT) return;          // пока грузится - без прицела
        }
        if (!active() || mc.options.hideGui) return;
        if (designator) {
            designatorOverlay(mc, g, w, h);
            return;
        }
        boolean fire = mc.options.keyAttack.isDown();
        int col = fire ? 0xFFFF4040 : 0xFFFFFFFF;
        g.fill(cx - 8, cy, cx - 2, cy + 1, col);
        g.fill(cx + 3, cy, cx + 9, cy + 1, col);
        g.fill(cx, cy - 8, cx + 1, cy - 2, col);
        g.fill(cx, cy + 3, cx + 1, cy + 9, col);
        g.renderOutline(4, 4, w - 8, h - 8, 0x60FFFFFF);
        String dist = Double.isNaN(lookDistance) ? "-" : String.format(java.util.Locale.ROOT, "%.0f", lookDistance);
        g.drawString(mc.font, Component.literal(name).withStyle(ChatFormatting.AQUA), 10, 10, 0xFFFFFF);
        g.drawString(mc.font, Component.translatable("radar_fcs.camera.distance", dist), 10, 22, 0xFFFFFF);
        Component hint = Component.translatable(fire ? "radar_fcs.camera.firing" : "radar_fcs.camera.hint");
        g.drawCenteredString(mc.font, hint, cx, h - 20, fire ? 0xFF6060 : 0xC0C0C0);
    }

    /** Камера-целеуказатель: прицел, имя камеры, цель под перекрестием и дальность, подсказка (назначено - красным). */
    private static void designatorOverlay(Minecraft mc, GuiGraphics g, int w, int h) {
        int cx = w / 2, cy = h / 2;
        boolean red = DesignatorClient.designatedRecently();
        int col = red ? 0xFFFF4040 : 0xFF40FF60;
        g.fill(cx - 10, cy, cx - 3, cy + 1, col);
        g.fill(cx + 4, cy, cx + 11, cy + 1, col);
        g.fill(cx, cy - 10, cx + 1, cy - 3, col);
        g.fill(cx, cy + 4, cx + 1, cy + 11, col);
        g.renderOutline(cx - 2, cy - 2, 5, 5, col);
        g.renderOutline(4, 4, w - 8, h - 8, 0x6040FF60);
        g.drawString(mc.font, Component.literal(name).withStyle(ChatFormatting.GREEN), 10, 10, 0xFFFFFF);
        String dist = Double.isNaN(lookDistance) ? "-" : String.format(java.util.Locale.ROOT, "%.0f", lookDistance);
        Component what = lookTarget != null ? lookTarget : Component.translatable("radar_fcs.designator.no_target").withStyle(ChatFormatting.GRAY);
        g.drawCenteredString(mc.font, what, cx, cy + 18, 0xFFFFFF);
        g.drawCenteredString(mc.font, Component.translatable("radar_fcs.designator_camera.range", dist), cx, cy + 30, 0xE0E0E0);
        g.drawCenteredString(mc.font, Component.translatable(red ? "radar_fcs.designator.designated_hint" : "radar_fcs.designator_camera.hint"),
                cx, h - 20, red ? 0xFF6060 : 0xC0C0C0);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        loadCenter = null;
        camera = null;
        monitor = null;
        view = null;
    }
}

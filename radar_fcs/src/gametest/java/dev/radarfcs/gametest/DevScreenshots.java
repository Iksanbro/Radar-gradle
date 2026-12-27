package dev.radarfcs.gametest;

import net.minecraft.world.phys.Vec3;

import dev.radarfcs.FcsMod;
import dev.radarfcs.compat.SableCompat;
import dev.radarfcs.block.FireControlBlock;
import dev.radarfcs.block.IffTransponderBlock;
import dev.radarfcs.registry.FcsRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import rbasamoyai.createbigcannons.cannons.ICannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;

/**
 * Dev-клиент: -Dradar_fcs.screenshot=true строит сцену в мире, ждёт наведения и делает скриншоты
 * (общий вид, вид с очками инженера на вычислитель), затем закрывает игру.
 */
@EventBusSubscriber(modid = FcsMod.MODID, value = Dist.CLIENT)
public final class DevScreenshots {
    private static int tick = -1;
    private static Mob husk;
    private static BlockPos base;

    private DevScreenshots() {}

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (Boolean.getBoolean("radar_fcs.screenshot.rocketsui")) {
            rocketsUi(Minecraft.getInstance());
            return;
        }
        if (!Boolean.getBoolean("radar_fcs.screenshot")) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        tick++;
        if (Boolean.getBoolean("radar_fcs.screenshot.ponder")) {
            ponderTour(mc);
            return;
        }
        var server = mc.getSingleplayerServer();
        // каждый запуск - на новом месте плоского мира, чтобы сцены прошлых запусков не попадали в кадр
        if (tick == 2) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            // высота - по поверхности: прошлая съёмка могла закончиться под землёй (игрок висел у экрана)
            BlockPos to = BlockPos.containing(p.getX() + 640, 0, p.getZ());
            server.overworld().getChunk(to);
            int top = server.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, to.getX(), to.getZ());
            p.teleportTo(server.overworld(), p.getX() + 640, top, p.getZ(), p.getYRot(), p.getXRot());
        });
        if (Boolean.getBoolean("radar_fcs.screenshot.noses")) {
            noseShots(mc, server);
            return;
        }
        if (Boolean.getBoolean("radar_fcs.screenshot.farcam")) {
            farCamera(mc, server);
            return;
        }
        if (Boolean.getBoolean("radar_fcs.screenshot.wire")) {
            wireTypewriter(mc, server);
            return;
        }
        if (tick == 20) server.execute(() -> build(server.overworld(), server.getPlayerList().getPlayers().get(0)));
        if (husk != null && tick > 20 && tick < 7000) {
            final int t = tick;
            server.execute(() -> {
                int ph = t % 96;
                double off = ph < 48 ? ph * 0.125 : (96 - ph) * 0.125;          // туда-обратно 6 блоков, 2.5 бл/с
                if (husk.isAlive()) husk.setPos(base.getX() + 36.5, base.getY(), base.getZ() - 6 + off);
            });
        }
        if (tick == 100) server.execute(() -> {
            // подписи имён с транспондеров на экране монитора - всегда
            if (server.overworld().getBlockEntity(base.offset(-3, 0, -3)) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) {
                mon.setLabels(dev.radarfcs.block.RadarMonitorBlockEntity.LABELS_ALWAYS);
                // метки игрока на карте (только для глаз)
                while (!mon.pins().isEmpty()) mon.removePin(0);
                mon.setPin(-1, (base.getX() + 30) + ";" + (base.getZ() + 25) + ";3;Сбор", null);
                mon.setPin(-1, (base.getX() - 20) + ";" + (base.getZ() - 40) + ";8;Мост", null);
                mon.setPin(-1, (base.getX() + 45) + ";" + (base.getZ() - 30) + ";4;", null);
            }
        });
        if (tick == 40 && radarBearing != null) server.execute(() -> {
            var be = server.overworld().getBlockEntity(radarBearing);
            try {
                if (be != null) be.getClass().getMethod("assemble").invoke(be);
            } catch (ReflectiveOperationException | RuntimeException e) {
                FcsMod.LOG.warn("[radar_fcs dev] radar bearing not assembled: {}", e.toString());
            }
        });
        if (GALLERY) galleryShots(mc, server);
        if (tick == 50) shot(mc, "fcs_aiming");
        if (tick == 200) shot(mc, "fcs_overview");
        if (tick == 240) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            // встать перед вычислителем и посмотреть на него в очках инженера
            p.teleportTo(server.overworld(), base.getX() - 2.5, base.getY(), base.getZ() + 3.0, -130f, 19f);
        });
        if (tick == 280) shot(mc, "fcs_goggles");
        if (tick == 300) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            p.teleportTo(server.overworld(), base.getX() + 12.5, base.getY() + 1.0, base.getZ() - 1.5, 140f, 14f);
        });
        if (tick == 330) shot(mc, "fcs_transponders");
        // монитор на линках с радаром Create Radars и вычислителем
        // взгляд на отметку цели - сведения о ней на экране
        if (tick == 332) server.execute(() -> {
            Vec3 pt = new Vec3(base.getX() - 3.5, base.getY() + 1.0, base.getZ() - 1.5);
            if (husk != null && husk.isAlive()
                    && server.overworld().getBlockEntity(base.offset(-3, 0, -3)) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) {
                pt = mon.master().screenPointFor(husk.getBoundingBox().getCenter());
            }
            look(server, pt, new Vec3(base.getX() - (GALLERY ? 5.6 : 7.5), base.getY() + 1.4, base.getZ() - 1.5));
        });
        if (tick == 338) shot(mc, "radar_monitor");
        if (tick == 339) shot(mc, "radar_monitor_t1");
        if (tick == 340) shot(mc, "radar_monitor_t2");
        // исключить цель из огня (как нажатием колеса): на экране - перечёркнута
        if (tick == 345) server.execute(() -> {
            if (husk != null && server.overworld().getBlockEntity(base.offset(-3, 0, -3)) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) {
                mon.toggleExclusion(husk.getUUID(), null);
            }
        });
        if (tick == 358) shot(mc, "radar_monitor_b");
        if (tick == 336 || tick == 356) {
            if (mc.level != null && mc.level.getBlockEntity(base.offset(-3, 0, -3)) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) {
                FcsMod.LOG.info("[radar_fcs dev] monitor sites at {}: {} range {}", tick, mon.sites(), mon.displayRange());
            }
            server.execute(() -> {
                var be = radarBearing == null ? null : server.overworld().getBlockEntity(radarBearing);
                if (be != null) FcsMod.LOG.info("[radar_fcs dev] bearing {} angle {} speed {} running {}", be.getClass().getSimpleName(),
                        dev.radarfcs.compat.RadarLink.angle(be), dev.radarfcs.compat.RadarLink.sweepSpeed(be), dev.radarfcs.compat.RadarLink.isRunning(be));
            });
        }
        // контроллеры наводки у станка: общий вид и очки инженера
        if (tick == 360) server.execute(() -> look(server, new Vec3(base.getX() + 4.5, base.getY() - 0.2, base.getZ() + 0.9),
                new Vec3(base.getX() + 7.8, base.getY() + 2.2, base.getZ() + 4.2)));
        if (tick == 380) shot(mc, "aim_controllers");
        if (tick == 390) server.execute(() -> look(server, base.offset(4, 0, 1).getCenter(),
                new Vec3(base.getX() + 6.9, base.getY() + 1.75, base.getZ() + 2.4)));
        if (tick == 430) shot(mc, "controller_goggles");
        // экран настроек вычислителя: все вкладки
        if (tick == 440) server.execute(() -> {
            server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(),
                    base.getX() - 2.5, base.getY(), base.getZ() + 3.0, -130f, 19f);
            // настройки меняются на сервере и доходят до клиента с обновлением блока
            if (server.overworld().getBlockEntity(base) instanceof dev.radarfcs.block.FireControlBlockEntity be) {
                var st = be.settings().copy();
                st.fireMode = dev.radarfcs.core.EngageSettings.FireMode.BURST;
                st.burstLength = 5;
                st.switchMode = dev.radarfcs.core.EngageSettings.SwitchMode.AFTER_SHOTS;
                // у первой пушки - свои цели (вкладка «Пушки»): только снаряды и ракеты, ракеты главнее
                if (!be.mountStates().isEmpty()) {
                    var mt = dev.radarfcs.core.MountTargets.from(st);
                    java.util.Arrays.fill(mt.enabled, false);
                    mt.enabled[dev.radarfcs.core.EngageSettings.Category.SHELLS.ordinal()] = true;
                    mt.enabled[dev.radarfcs.core.EngageSettings.Category.ROCKETS.ordinal()] = true;
                    mt.level[dev.radarfcs.core.EngageSettings.Category.ROCKETS.ordinal()] = 5;
                    st.mountTargets.put(be.mountStates().get(0).pos.asLong(), mt);
                }
                be.applySettings(st, null);
            }
        });
        if (tick >= 470 && tick < 560 && (tick - 470) % 10 == 0) {
            int tab = (tick - 470) / 10;
            // настройки клиентского блока (без кодов «свой-чужой» - примеры кодов подставляются для снимка)
            if (tab == 0 && mc.level != null && mc.level.getBlockEntity(base) instanceof dev.radarfcs.block.FireControlBlockEntity be) {
                dev.radarfcs.client.FcsClientHooks.openFcsSettings(base, be.settings().copy(), true);
            }
            if (mc.screen instanceof dev.radarfcs.client.FcsSettingsScreen sc) {
                if (tab == 2) sc.fillListsForScreenshot();
                sc.showTab(tab);
            }
        }
        if (tick >= 475 && tick < 565 && (tick - 475) % 10 == 0) shot(mc, "fcs_settings_" + (tick - 475) / 10);
        if (tick == 567 && Boolean.getBoolean("radar_fcs.screenshot.settings")) mc.stop();   // только экран вычислителя
        // радарный линк: настроенный на сеть сцены линк в руке, взгляд на линк станка - вся сеть подсвечена
        if (tick == 568) {
            if (mc.screen != null) mc.setScreen(null);
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                ItemStack st = new ItemStack(FcsRegistry.RADAR_LINK_ITEM.get(), 8);
                dev.radarfcs.item.RadarLinkItem.tune(st, SCENE_NET);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, st);
                BlockPos link = base.offset(4, 0, -1);
                look(server, link.getCenter().add(0, 0, 0.3), new Vec3(link.getX() + 1.5, link.getY() + 1.62, link.getZ() - 2.5));
            });
        }
        if (tick == 590) shot(mc, "radar_link");
        // окно монитора: развёртка, список целей, вид (фильтры, значки, подписи)
        if (tick == 600) dev.radarfcs.client.FcsClientHooks.openMonitor(base.offset(-3, 0, -3));
        if (tick == 608) shot(mc, "monitor_gui_0");
        // приближение карты колесом в окне (x4 к точке справа сверху от монитора)
        if (tick == 609 && mc.screen instanceof dev.radarfcs.client.RadarMonitorScreen ms) ms.zoomForShot(0.62, 0.3, 2);
        if (tick == 615) shot(mc, "monitor_gui_zoom");
        if (tick == 616 && mc.screen instanceof dev.radarfcs.client.RadarMonitorScreen ms) {
            ms.resetView();
            ms.showTab(1);
        }
        if (tick == 621) shot(mc, "monitor_gui_1");
        if (tick == 622 && mc.screen instanceof dev.radarfcs.client.RadarMonitorScreen ms) ms.showTab(2);
        if (tick == 625) shot(mc, "monitor_gui_pins");
        if (tick == 626 && mc.screen instanceof dev.radarfcs.client.RadarMonitorScreen ms) ms.showTab(3);
        if (tick == 629) shot(mc, "monitor_gui_2");
        // экран транспондера: основное и наследование
        if (tick == 630) dev.radarfcs.client.FcsClientHooks.openTransponder(new dev.radarfcs.net.TransponderPayloads.Open(
                base.offset(8, 0, -3), new dev.radarfcs.iff.TransponderSettings("2077", "Аврора", dev.radarfcs.iff.TransponderMode.SUBLEVEL_AND_DISTANCE, 16,
                        new dev.radarfcs.iff.InheritPolicy(dev.radarfcs.core.TargetCategory.ALL & ~dev.radarfcs.core.TargetCategory.HOSTILE.bit,
                                java.util.List.of("minecraft:zombie_villager"), java.util.List.of("minecraft:creeper", "#minecraft:raiders"))).write(), 3, 64));
        if (tick == 638) shot(mc, "transponder_gui_0");
        if (tick == 640 && mc.screen instanceof dev.radarfcs.client.TransponderScreen ts) ts.showTab(1);
        if (tick == 646) shot(mc, "transponder_gui_1");
        // карта монитора вблизи, на 64 и на 2048 блоков, и издалека (нет мерцания слоёв)
        if (tick == 650) {
            if (mc.screen != null) mc.setScreen(null);
            server.execute(() -> look(server, new Vec3(base.getX() - 3, base.getY() + 1.0, base.getZ() - 1.5),
                    new Vec3(base.getX() - 5.6, base.getY() + 1.0, base.getZ() - 1.5)));
        }
        if (tick == 658) shot(mc, "map_close");
        if (tick == 660) server.execute(() -> monitorScale(server, 64));
        if (tick == 668) shot(mc, "map_64");
        if (tick == 670) server.execute(() -> monitorScale(server, 2048));
        if (tick == 678) shot(mc, "map_2048");
        if (tick == 680) server.execute(() -> {
            monitorScale(server, 128);
            look(server, new Vec3(base.getX() - 3, base.getY() + 1.0, base.getZ() - 1.5),
                    new Vec3(base.getX() - 34, base.getY() + 4.0, base.getZ() - 1.5));
        });
        if (tick == 690) shot(mc, "map_far");
        // камера: вид от её лица с монитора камер
        if (tick == 692) server.execute(() -> look(server, base.offset(-1, 0, 6).getCenter(),
                new Vec3(base.getX() - 1.5, base.getY() + 1.62, base.getZ() + 8.5)));
        if (tick == 696) net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new dev.radarfcs.net.CameraPayloads.View(base.offset(-1, 0, 6), base.offset(2, 3, -1)));
        // повернуть взгляд камеры: вниз и в сторону - голова камеры должна повернуться и остаться так после выхода
        if (tick >= 699 && tick <= 703 && mc.player != null) {
            if (GALLERY && husk != null) {
                // галерея: вид из камеры - на цель
                Vec3 eye = Vec3.atCenterOf(base.offset(2, 3, -1)), d = husk.getBoundingBox().getCenter().subtract(eye);
                mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
                mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
            } else {
                mc.player.setYRot(-55f);
                mc.player.setXRot(22f);
            }
        }
        if (tick == 706) shot(mc, "camera_view");
        if (tick == 708) dev.radarfcs.client.CameraClient.stop(true);
        if (tick == 709) dev.radarfcs.client.FcsClientHooks.openCameraList(base.offset(-1, 0, 6));
        if (tick == 714) shot(mc, "camera_monitor_gui");
        if (tick == 716 && mc.screen != null) mc.setScreen(null);
        if (tick == 716) server.execute(() -> {
            cameraGallery(server.overworld());
            look(server, base.offset(-6, 2, -14).getCenter(), new Vec3(base.getX() - 5.5, base.getY() + 3.6, base.getZ() - 9.0));
        });
        if (tick == 721) shot(mc, "camera_head");
        if (Boolean.getBoolean("radar_fcs.screenshot.camera")) {
            // окно настроек орудия (Shift+ПКМ по орудийному линку)
            if (tick == 722) dev.radarfcs.client.FcsClientHooks.openGunSettings(new dev.radarfcs.net.GunPayloads.Open(base, "#3F2A",
                    new dev.radarfcs.fcs.GunSettings(dev.radarfcs.fcs.GunSettings.Type.AUTOCANNON, true, false, "Зенитка-1", 1).write()));
            if (tick == 728) shot(mc, "gun_settings");
            // витрина блоков мода (текстуры)
            if (tick == 730) {
                if (mc.screen != null) mc.setScreen(null);
                server.execute(() -> {
                    blockGallery(server.overworld());
                    look(server, base.offset(-6, 1, -32).getCenter(), new Vec3(base.getX() - 5.5, base.getY() + 3.0, base.getZ() - 23.0));
                });
            }
            if (tick == 740) shot(mc, "blocks_gallery");
            if (tick == 742) mc.stop();
            if (tick > 721) return;
        }
        // орудие на вращателях Sable: горизонтальный вращатель, на нём вертикальный, ствол из досок с прицелом
        if (tick == 60 && Boolean.getBoolean("radar_fcs.screenshot.turret")) tick = 720;   // только башня
        if (tick == 400 && Boolean.getBoolean("radar_fcs.screenshot.camera")) tick = 690;   // только камера
        if (tick == 60 && Boolean.getBoolean("radar_fcs.screenshot.swivel")) tick = 1100;  // только подшипник-шарнир
        if (tick == 60 && Boolean.getBoolean("radar_fcs.screenshot.limits")) tick = 2000;  // только пределы поворота
        if (tick == 60 && Boolean.getBoolean("radar_fcs.screenshot.bridge")) tick = 3000;  // только мост автопилота
        if (tick == 60 && Boolean.getBoolean("radar_fcs.screenshot.beyond")) tick = 7000;  // только монитор: цели за картой
        if (tick > 7000) {
            beyondMap(mc, server);
            return;
        }
        if (tick == 60 && Boolean.getBoolean("radar_fcs.screenshot.flight")) tick = 5000;  // полёт корабля Flight Control
        if (tick >= 5000) {
            flight(mc, server);
            return;
        }
        if (tick >= 3000) {
            bridgeUi(mc, server);
            return;
        }
        if (tick >= 2000) {
            limitUi(mc, server);
            return;
        }
        if (tick == 722) server.execute(() -> turretScene(server));
        if (tick == 726) server.execute(() -> look(server, base.offset(-8, 2, 10).getCenter(),
                new Vec3(base.getX() - 8.5, base.getY() + 5.5, base.getZ() + 19.5)));
        if (tick == 730) shot(mc, "rotator_before");
        if (tick == 732) server.execute(() -> {
            assembleRotator(server, base.offset(-8, 2, 10));        // вертикальный (ось север-юг) - сначала
            assembleRotator(server, base.offset(-9, 0, 10));         // горизонтальный (ось вверх)
        });
        if (Boolean.getBoolean("radar_fcs.screenshot.camview")) {
            if (tick == 738) tick = 866;
            if (tick >= 890) {
                camView(mc, server);
                return;
            }
        }
        // переход через ±180°: поворот на 170°, затем на -170° - кратчайшим путём через 180
        if (tick == 740) server.execute(() -> setRotator(server, base.offset(-9, 0, 10), 170));
        if (tick == 790) server.execute(() -> setRotator(server, base.offset(-9, 0, 10), -170));
        if (tick >= 740 && tick <= 830 && tick % 5 == 0) server.execute(() -> logRotators(server));
        if (tick == 832) server.execute(() -> setRotator(server, base.offset(-9, 0, 10), 0));
        // радарный линк на основании орудия: вычислитель сцены наводит его по прицелу на цель
        if (tick == 870) server.execute(() -> placeLink(server.overworld(), base.offset(-9, 0, 10), Direction.SOUTH, base));
        if (tick >= 880 && tick <= 1060 && tick % 10 == 0) server.execute(() -> logTurret(server));
        if (tick == 1000) shot(mc, "turret_aim");
        if (tick == 1062 && !Boolean.getBoolean("radar_fcs.screenshot.swivel")) tick = 1099;
        // привод орудия: курс - подшипник-шарнир Create Aeronautics через шестерню, наклон - вал станка CBC
        if (tick == 1102) server.execute(() -> swivelScene(server));
        if (tick == 1106) server.execute(() -> look(server, base.offset(-8, 4, 24).getCenter(),
                new Vec3(base.getX() - 8.5, base.getY() + 8.5, base.getZ() + 34.5)));
        if (tick == 1110) server.execute(() -> assembleSwivel(server));
        if (tick == 1130) server.execute(() -> placeLink(server.overworld(), base.offset(-10, 2, 24), Direction.SOUTH, base));
        if (Boolean.getBoolean("radar_fcs.screenshot.camgun") && tick >= 1150 && tick < 1450) {
            final int t = tick;
            server.execute(() -> camGun(server, t));
        }
        if (tick >= 1140 && tick <= 1500 && tick % 10 == 0) server.execute(() -> logTurret(server));
        if (tick == 1400) shot(mc, "swivel_aim");
        // крупно: приводы с выходными шестернями (курс - у шестерни подшипника, наклон - у шестерни на валу станка)
        if (tick == 1405) server.execute(() -> look(server, base.offset(-10, 2, 24).getCenter(),
                new Vec3(base.getX() - 13.5, base.getY() + 5.2, base.getZ() + 27.8)));
        if (tick == 1415) shot(mc, "swivel_drives");
        if (tick == 1502) mc.stop();
    }

    private static long lastFrame;
    private static float lastLogged = Float.NaN;

    /** Курс луча на каждом кадре (ticks 341-346): шаги между кадрами должны быть ровными - луч крутится плавно. */
    @SubscribeEvent
    public static void onFrame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        if (!Boolean.getBoolean("radar_fcs.screenshot") || tick < 341 || tick > 346) return;
        long now = System.nanoTime();
        float hd = dev.radarfcs.client.RadarMonitorRenderer.lastHeading;
        float step = Float.isFinite(lastLogged) ? (float) Math.IEEEremainder(hd - lastLogged, 360) : Float.NaN;
        FcsMod.LOG.info("[radar_fcs dev] frame tick {} dt {} ms heading {} step {} partial {}", tick,
                lastFrame == 0 ? 0 : (now - lastFrame) / 1e6, hd, step, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        lastFrame = now;
        lastLogged = hd;
    }

    /** Куда по очереди уходит назначенная цель за карту 64 блока (смещения от сцены): вверх, угол, влево, вниз, вправо. */
    private static final int[][] BEYOND = {{36, -6}, {44, -48}, {4, -60}, {-60, 6}, {2, 58}};
    /** Место за краем карты в секторе плоского радара (остальные места, кроме первого, - вне радаров: назначенная цель ведётся и там). */
    private static final int[] SEEN = {44, -30};

    /**
     * Назначенная цель за краем карты монитора: отметка со стрелкой у края экрана с каждой стороны и в углу, взгляд на
     * неё, окно монитора (карта, приближение, список, где видны и остальные цели за картой).
     */
    private static void beyondMap(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        int t = tick - 7000;
        BlockPos at = base.offset(-3, 0, -3), small = base.offset(-3, 0, -7);
        if (t == 20 && mc.screen != null) {                                   // мир ещё грузится
            tick--;
            return;
        }
        if (t == 1) server.execute(() -> {
            ServerLevel level = server.overworld();
            monitorScale(server, 64);
            // ещё монитор из одного блока: отметка у края и строка состояния на самом маленьком экране
            level.setBlock(small, FcsRegistry.RADAR_MONITOR.get().defaultBlockState()
                    .setValue(dev.radarfcs.block.RadarMonitorBlock.FACING, Direction.WEST), 3);
            placeLink(level, small, Direction.UP, base);
            if (level.getBlockEntity(small) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) mon.setSide(64);
            // соседи: две цели на карте и две за ней
            int[][] where = {{14, 8}, {-12, -14}, {52, 20}, {40, 34}};
            EntityType<?>[] types = {EntityType.ZOMBIE, EntityType.COW, EntityType.CREEPER, EntityType.PIG};
            for (int i = 0; i < where.length; i++) {
                if (!(types[i].create(level) instanceof Mob m)) continue;
                m.setNoAi(true);
                m.setPersistenceRequired();
                m.setPos(base.getX() + where[i][0] + 0.5, base.getY(), base.getZ() + where[i][1] + 0.5);
                level.addFreshEntity(m);
            }
            // взгляд - в пустое место карты: сведения - о назначенной цели
            look(server, at.getCenter().add(-0.5, 0.8, 1.55), new Vec3(at.getX() - 2.6, at.getY() + 1.0, at.getZ() + 1.5));
        });
        for (int i = 0; i < BEYOND.length; i++) {
            int[] to = BEYOND[i];
            int s = 90 + i * 30;
            if (t == s) server.execute(() -> {
                husk.setPos(base.getX() + to[0] + 0.5, base.getY(), base.getZ() + to[1] + 0.5);
                if (server.overworld().getBlockEntity(at) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) {
                    boolean ok = mon.designateTracked(husk.getUUID(), server.getPlayerList().getPlayers().get(0));
                    FcsMod.LOG.info("[radar_fcs dev] beyond: designated {} at {} {}, blips {}", ok, to[0], to[1], mon.master().blips().size());
                }
            });
            if (t == s + 25) shot(mc, "beyond_" + i);
        }
        int g = 90 + BEYOND.length * 30;
        if (t == g) server.execute(() -> {                                    // взгляд на отметку у края (цель снова наверху)
            husk.setPos(base.getX() + BEYOND[1][0] + 0.5, base.getY(), base.getZ() + BEYOND[1][1] + 0.5);
            if (server.overworld().getBlockEntity(at) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) {
                look(server, mon.master().screenPointFor(husk.getBoundingBox().getCenter()), new Vec3(at.getX() - 2.6, at.getY() + 1.0, at.getZ() + 1.5));
            }
        });
        // между действием и снимком - больше 10 тиков: столько клиент прокручивает за один кадр, когда отрисовка отстаёт
        if (t == g + 25) shot(mc, "beyond_hover");
        // монитор из одного блока: у него эта цель ещё не назначена, поэтому она должна стоять в секторе радара
        if (t == g + 26) server.execute(() -> {
            husk.setPos(base.getX() + SEEN[0] + 0.5, base.getY(), base.getZ() + SEEN[1] + 0.5);
            look(server, small.getCenter().add(-0.5, -0.25, 0.25), new Vec3(small.getX() - 1.1, small.getY() + 0.5, small.getZ() + 0.5));
        });
        if (t == g + 66) server.execute(() -> {
            if (server.overworld().getBlockEntity(small) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) {
                boolean ok = mon.designateTracked(husk.getUUID(), server.getPlayerList().getPlayers().get(0));
                FcsMod.LOG.info("[radar_fcs dev] beyond: small monitor designated {}, blips {}", ok, mon.blips().size());
            }
        });
        if (t == g + 91) shot(mc, "beyond_small");
        if (t == g + 92) server.execute(() -> husk.setPos(base.getX() + BEYOND[3][0] + 0.5, base.getY(), base.getZ() + BEYOND[3][1] + 0.5));
        if (t == g + 117) shot(mc, "beyond_small_low");
        if (t == g + 118) server.execute(() -> husk.setPos(base.getX() + BEYOND[1][0] + 0.5, base.getY(), base.getZ() + BEYOND[1][1] + 0.5));
        g += 118;
        if (t == g + 26) dev.radarfcs.client.FcsClientHooks.openMonitor(at);
        if (t == g + 41) shot(mc, "beyond_gui");
        if (mc.screen instanceof dev.radarfcs.client.RadarMonitorScreen ms) {
            if (t == g + 42) ms.zoomForShot(0.3, 0.7, 2);
            if (t == g + 57) shot(mc, "beyond_gui_zoom");
            if (t == g + 58) ms.resetView();
            if (t == g + 58) ms.showTab(1);
            if (t == g + 73) shot(mc, "beyond_gui_list");
        }
        if (t == g + 78) mc.stop();
    }

    private static void monitorScale(net.minecraft.server.MinecraftServer server, int side) {
        if (server.overworld().getBlockEntity(base.offset(-3, 0, -3)) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon) {
            mon.setSide(side);
        }
    }

    private static void turretScene(net.minecraft.server.MinecraftServer server) {
        ServerLevel level = server.overworld();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int dx = -12; dx <= -2; dx++) for (int dy = 0; dy <= 5; dy++) for (int dz = 6; dz <= 14; dz++) level.setBlock(base.offset(dx, dy, dz), air, 3);
        BlockPos y = base.offset(-9, 0, 10);                         // горизонтальный вращатель, выход вверх
        motor(level, y.below(), Direction.UP, 128);
        level.setBlock(y, FcsRegistry.GUN_DRIVE.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP), 3);
        BlockPos plat = y.above();
        level.setBlock(plat, block("create:andesite_casing").defaultBlockState(), 3);
        level.setBlock(plat.east(), block("create:andesite_casing").defaultBlockState(), 3);
        BlockPos p = plat.east().above();                            // вертикальный вращатель: выход на север
        level.setBlock(p, FcsRegistry.GUN_DRIVE.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.NORTH), 3);
        motor(level, p.south(), Direction.NORTH, 128);
        for (int i = 0; i < 4; i++) level.setBlock(p.north().east(i), block("minecraft:oak_planks").defaultBlockState(), 3);
        // прицел на стволе (смотрит вдоль ствола - на восток), орудийные линки на прицеле и обоих вращателях
        BlockPos sight = p.north().east(1).above();
        level.setBlock(sight, FcsRegistry.SIGHT.get().defaultBlockState().setValue(dev.radarfcs.block.SightBlock.FACING, Direction.EAST), 3);
        gunLink(level, sight, Direction.UP);
        gunLink(level, p, Direction.EAST);
        gunLink(level, y, Direction.WEST);
        if (Boolean.getBoolean("radar_fcs.screenshot.camview")) {
            // камера на конце ствола - на части, которая поворачивается по двум осям (уедет в её под-уровень)
            BlockPos c = p.north().east(3).above();
            level.setBlock(c, FcsRegistry.CAMERA.get().defaultBlockState().setValue(dev.radarfcs.block.CameraBlock.FACING, Direction.UP), 3);
            if (level.getBlockEntity(c) instanceof dev.radarfcs.block.CameraBlockEntity cam) {
                cam.setName("На орудии");
                cam.setNetwork(SCENE_NET);
            }
        }
        // клей: площадка + вертикальный вращатель с мотором и линком; ствол с прицелом и линком - отдельно
        level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(level,
                new net.minecraft.world.phys.AABB(plat.getX(), plat.getY(), p.getZ(), plat.getX() + 3, p.getY() + 1, p.south().getZ() + 1)));
        level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(level,
                new net.minecraft.world.phys.AABB(p.north().getX(), p.getY(), p.north().getZ(), p.north().getX() + 4, p.getY() + 3, p.north().getZ() + 1)));
    }

    /** Витрина камер у стены: по умолчанию, с повёрнутой головой, на потолке, на полу. */
    private static void cameraGallery(ServerLevel level) {
        BlockPos w = base.offset(-9, 0, -15);
        for (int dx = 0; dx < 7; dx++) for (int dy = 0; dy < 5; dy++) level.setBlock(w.offset(dx, dy, 0), block("minecraft:smooth_stone").defaultBlockState(), 3);
        for (int dx = 0; dx < 7; dx++) level.setBlock(w.offset(dx, 4, 1), block("minecraft:smooth_stone").defaultBlockState(), 3);
        cam(level, w.offset(1, 2, 1), Direction.SOUTH, Float.NaN, 0);
        cam(level, w.offset(3, 2, 1), Direction.SOUTH, -40f, 25f);
        cam(level, w.offset(5, 3, 1).below(), Direction.DOWN, 30f, 35f);
        cam(level, w.offset(5, 0, 2), Direction.UP, -20f, -20f);
        // камеры-целеуказатели (чёрные, зелёная линза)
        cam(level, w.offset(1, 0, 1), Direction.SOUTH, Float.NaN, 0, FcsRegistry.DESIGNATOR_CAMERA.get());
        cam(level, w.offset(3, 0, 1), Direction.SOUTH, 35f, 20f, FcsRegistry.DESIGNATOR_CAMERA.get());
    }

    /** Блоки мода в ряд (для снимка текстур). */
    private static void blockGallery(ServerLevel level) {
        BlockPos w = base.offset(-12, 0, -32);
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int dx = -1; dx < 14; dx++) for (int dy = 0; dy < 5; dy++) for (int dz = 0; dz < 5; dz++) level.setBlock(w.offset(dx, dy, dz), air, 3);
        for (int dx = -1; dx < 14; dx++) for (int dy = 0; dy < 5; dy++) level.setBlock(w.offset(dx, dy, -1), block("minecraft:smooth_stone").defaultBlockState(), 3);
        var S = Direction.SOUTH;
        level.setBlock(w.offset(0, 0, 0), FcsRegistry.FIRE_CONTROL.get().defaultBlockState().setValue(FireControlBlock.FACING, S), 3);
        level.setBlock(w.offset(0, 1, 0), FcsRegistry.FIRE_CONTROL.get().defaultBlockState().setValue(FireControlBlock.FACING, S)
                .setValue(FireControlBlock.ENGAGED, true), 3);
        level.setBlock(w.offset(2, 0, 0), FcsRegistry.MEMORY.get().defaultBlockState().trySetValue(BlockStateProperties.HORIZONTAL_FACING, S)
                .trySetValue(dev.radarfcs.block.MemoryBlock.POWERED, true), 3);
        level.setBlock(w.offset(2, 1, 0), FcsRegistry.MEMORY.get().defaultBlockState().trySetValue(BlockStateProperties.HORIZONTAL_FACING, S), 3);
        level.setBlock(w.offset(4, 0, 0), FcsRegistry.CAMERA_MONITOR.get().defaultBlockState().setValue(dev.radarfcs.block.CameraMonitorBlock.FACING, S), 3);
        level.setBlock(w.offset(4, 1, 0), FcsRegistry.IFF_TRANSPONDER.get().defaultBlockState().setValue(IffTransponderBlock.CHANNEL, DyeColor.LIME), 3);
        level.setBlock(w.offset(6, 0, 0), FcsRegistry.YAW_CONTROLLER.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP), 3);
        level.setBlock(w.offset(6, 1, 0), FcsRegistry.PITCH_CONTROLLER.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.EAST), 3);
        level.setBlock(w.offset(8, 0, 0), FcsRegistry.GUN_DRIVE.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP), 3);
        level.setBlock(w.offset(8, 1, 0), FcsRegistry.GUN_DRIVE.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP).setValue(dev.radarfcs.block.GunDriveBlock.PITCH, true), 3);
        level.setBlock(w.offset(10, 0, 0), FcsRegistry.GUN_DRIVE.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP), 3);
        level.setBlock(w.offset(10, 1, 0), FcsRegistry.SIGHT.get().defaultBlockState().setValue(dev.radarfcs.block.SightBlock.FACING, S), 3);
        level.setBlock(w.offset(12, 0, 0), FcsRegistry.SIGHT.get().defaultBlockState().setValue(dev.radarfcs.block.SightBlock.FACING, S)
                .setValue(dev.radarfcs.block.SightBlock.FIRING, true), 3);
        level.setBlock(w.offset(12, 1, 0), FcsRegistry.RADAR_MONITOR.get().defaultBlockState().setValue(dev.radarfcs.block.RadarMonitorBlock.FACING, Direction.EAST), 3);
        level.setBlock(w.offset(0, 2, 0), FcsRegistry.RADAR_LINK.get().defaultBlockState().setValue(dev.radarfcs.block.RadarLinkBlock.FACING, Direction.UP), 3);
        level.setBlock(w.offset(8, 2, 0), FcsRegistry.GUN_LINK.get().defaultBlockState().setValue(dev.radarfcs.block.RadarLinkBlock.FACING, Direction.UP), 3);
    }

    /**
     * Носы ракет рядом с носами CBC Enchanced Shells (-PfcsNoseOnly): стальной и управляемый нос ES, тепловая головка и
     * программируемый нос - вверх (нижний ряд) и на камеру (верхний ряд).
     */
    private static void noseShots(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        if (tick == 20) server.execute(() -> {
            ServerLevel level = server.overworld();
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            p.setGameMode(GameType.CREATIVE);
            level.setDayTime(6000);
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
            base = p.blockPosition().offset(4, 0, 0);
            var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            var stone = block("minecraft:smooth_stone").defaultBlockState();
            for (int dx = -2; dx < 10; dx++) for (int dy = 0; dy < 5; dy++) for (int dz = -2; dz < 4; dz++) level.setBlock(base.offset(dx, dy, dz), air, 3);
            for (int dx = -2; dx < 10; dx++) for (int dy = 0; dy < 5; dy++) level.setBlock(base.offset(dx, dy, -2), stone, 3);
            String[] ids = {"cbc_enhanced_shells:nose_cone_steel", "cbc_enhanced_shells:guided_nose_cone", "radar_fcs:heat_seeker_nose", "radar_fcs:network_nose"};
            for (int i = 0; i < ids.length; i++) {
                Block b = block(ids[i]);
                BlockPos at = base.offset(i * 2, 0, 0);
                level.setBlock(at, stone, 3);
                level.setBlock(at.above(), b.defaultBlockState().trySetValue(BlockStateProperties.FACING, Direction.UP), 3);
                level.setBlock(at.above(3), b.defaultBlockState().trySetValue(BlockStateProperties.FACING, Direction.SOUTH), 3);
                level.setBlock(at.above(3).north(), stone, 3);
            }
        });
        if (tick == 40) server.execute(() -> look(server, Vec3.atCenterOf(base.offset(3, 2, 0)), Vec3.atCenterOf(base.offset(3, 3, 0)).add(0.6, 0.6, 7.5)));
        if (tick == 80) shot(mc, "noses_compare");
        if (tick == 82) server.execute(() -> look(server, Vec3.atCenterOf(base.offset(5, 2, 0)), Vec3.atCenterOf(base.offset(5, 2, 0)).add(-2.4, 1.6, 4.2)));
        if (tick == 120) shot(mc, "noses_ours");
        if (tick == 124) mc.stop();
    }

    private static int uiTick = -1;

    /**
     * Вкладка «Ракеты» окна вычислителя (-PfcsRocketsUi, на титульном экране, без мира): очередь и свои цели ракет
     * (корабли и мобы), затем одиночные и общие цели вычислителя.
     */
    private static void rocketsUi(Minecraft mc) {
        if (mc.level != null || mc.getOverlay() != null) return;
        if (uiTick < 118 && !(mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen) && !(mc.screen instanceof dev.radarfcs.client.FcsSettingsScreen)) return;
        uiTick++;
        if (uiTick == 40 || uiTick == 70) {
            var st = new dev.radarfcs.core.EngageSettings();
            if (uiTick == 40) {
                st.rocketMode = dev.radarfcs.core.EngageSettings.RocketMode.QUEUE;
                st.rocketQueue = 3;
                st.rocketQueueDelayTicks = 10;
                st.rocketIntervalTicks = 60;
                st.rocketTargets = dev.radarfcs.core.MountTargets.from(st);
                java.util.Arrays.fill(st.rocketTargets.enabled, false);
                st.rocketTargets.enabled[dev.radarfcs.core.EngageSettings.Category.SHIPS.ordinal()] = true;
                st.rocketTargets.enabled[dev.radarfcs.core.EngageSettings.Category.MOBS.ordinal()] = true;
                st.rocketTargets.level[dev.radarfcs.core.EngageSettings.Category.SHIPS.ordinal()] = 4;
            }
            var sc = new dev.radarfcs.client.FcsSettingsScreen(BlockPos.ZERO, st, true);          // без мира - напрямую
            mc.setScreen(sc);
            sc.showTab(-1);                                                                      // «Ракеты» - последняя
        }
        // без CBC Enchanced Shells (-PfcsMinimal) вкладка «Ракеты» - под серой пеленой с надписью
        String suffix = dev.radarfcs.compat.Mods.ENHANCED_SHELLS ? "" : "_locked";
        if (uiTick == 60) shot(mc, "rockets_tab_own" + suffix);
        if (uiTick == 90) shot(mc, "rockets_tab_common" + suffix);
        // вкладка «Перехват» без мода перехвата (у сервера его нет)
        if (uiTick == 100 && mc.screen instanceof dev.radarfcs.client.FcsSettingsScreen sc) {
            sc.showTab(4);
            sc.previewIntercept(false);
        }
        if (uiTick == 115) shot(mc, "intercept_tab_locked");
        // вкладка «Состояние»: приоритет вычислителя в сети
        if (uiTick == 116 && mc.screen instanceof dev.radarfcs.client.FcsSettingsScreen sc) {
            sc.showTab(8);
            sc.previewPriority(2);
        }
        if (uiTick == 122) shot(mc, "status_tab_priority");
        // вкладка «Сброс»: строка на каждый тип цели
        if (uiTick == 123 && mc.screen instanceof dev.radarfcs.client.FcsSettingsScreen sc) sc.showTab(6);
        if (uiTick == 129) shot(mc, "drop_tab");
        // предметы камеры и камеры-целеуказателя крупно (модель и текстуры без мира)
        if (uiTick == 131) mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("items")) {
            @Override
            public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                g.fill(0, 0, width, height, 0xFF3A4450);
                var items = new net.minecraft.world.item.ItemStack[]{new net.minecraft.world.item.ItemStack(FcsRegistry.CAMERA_ITEM.get()),
                        new net.minecraft.world.item.ItemStack(FcsRegistry.DESIGNATOR_CAMERA_ITEM.get()),
                        new net.minecraft.world.item.ItemStack(FcsRegistry.GUN_DRIVE.get())};
                for (int i = 0; i < items.length; i++) {
                    g.pose().pushPose();
                    g.pose().translate(width / 2f - 235 + i * 170, height / 2f - 70, 0);
                    g.pose().scale(8, 8, 8);
                    g.renderItem(items[i], 0, 0);
                    g.pose().popPose();
                    g.drawCenteredString(font, items[i].getHoverName(), (int) (width / 2f - 171 + i * 170), height / 2 + 70, 0xFFFFFF);
                }
            }
        });
        if (uiTick == 139) shot(mc, "designator_camera_item");
        if (uiTick == 143) mc.stop();
    }

    private static void cam(ServerLevel level, BlockPos at, Direction facing, float yaw, float pitch) {
        cam(level, at, facing, yaw, pitch, FcsRegistry.CAMERA.get());
    }

    private static void cam(ServerLevel level, BlockPos at, Direction facing, float yaw, float pitch, net.minecraft.world.level.block.Block block) {
        level.setBlock(at, block.defaultBlockState().setValue(dev.radarfcs.block.CameraBlock.FACING, facing), 3);
        if (!Float.isNaN(yaw) && level.getBlockEntity(at) instanceof dev.radarfcs.block.CameraBlockEntity c) {
            java.util.UUID who = java.util.UUID.randomUUID();
            c.controlForTest(who, yaw, pitch, false);
            c.stopControl(who);
        }
    }

    private static final java.util.UUID TURRET_NET = java.util.UUID.randomUUID();
    private static final java.util.UUID SWIVEL_NET = java.util.UUID.randomUUID();

    /** Подшипник-шарнир (курс) на шестерне от привода, на нём автопушка; наклон - привод в вал станка. */
    private static void swivelScene(net.minecraft.server.MinecraftServer server) {
        ServerLevel level = server.overworld();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int dx = -14; dx <= -2; dx++) for (int dy = 0; dy <= 8; dy++) for (int dz = 19; dz <= 29; dz++) level.setBlock(base.offset(dx, dy, dz), air, 3);
        BlockPos b = base.offset(-9, 2, 24);                          // подшипник-шарнир, выход вверх
        level.setBlock(b, block("simulated:swivel_bearing").defaultBlockState().trySetValue(BlockStateProperties.FACING, Direction.UP), 3);
        // привод курса вплотную к подшипнику (выходная шестерня в зацеплении с шестернёй подшипника), мотор под ним - вал насквозь
        BlockPos yawDrive = b.west();
        level.setBlock(yawDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP), 3);
        motor(level, yawDrive.below(), Direction.UP, 256);
        // станок с автопушкой на подшипнике, привод наклона сбоку (вал станка), мотор за ним
        BlockPos m = b.above();
        Direction dir = Direction.EAST;
        level.setBlock(m, block("createbigcannons:cannon_mount").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, dir), 3);
        BlockPos pivot = m.above(2);
        level.setBlock(pivot.relative(dir, -1), block("createbigcannons:cast_iron_autocannon_breech").defaultBlockState()
                .setValue(BlockStateProperties.FACING, dir), 3);
        level.setBlock(pivot, block("createbigcannons:cast_iron_autocannon_recoil_spring").defaultBlockState()
                .setValue(BlockStateProperties.FACING, dir), 3);
        for (int i = 1; i <= 4; i++) level.setBlock(pivot.relative(dir, i), block("createbigcannons:cast_iron_autocannon_barrel").defaultBlockState()
                .setValue(BlockStateProperties.FACING, dir), 3);
        for (int i = -1; i < 4; i++) {
            if (level.getBlockEntity(pivot.relative(dir, i)) instanceof ICannonBlockEntity<?> x
                    && level.getBlockEntity(pivot.relative(dir, i + 1)) instanceof ICannonBlockEntity<?> y) {
                x.cannonBehavior().setConnectedFace(dir, true);
                y.cannonBehavior().setConnectedFace(dir.getOpposite(), true);
            }
        }
        if (level.getBlockEntity(pivot.relative(dir, -1)) instanceof rbasamoyai.createbigcannons.cannons.autocannon.breech.AbstractAutocannonBreechBlockEntity br) {
            var round = BuiltInRegistries.ITEM.get(ResourceLocation.parse("createbigcannons:machine_gun_round"));
            for (int i = 0; i < 200; i++) br.getInputBuffer().add(new ItemStack(round));
        }
        // наклон: шестерня на валу станка, привод рядом (его шестерня в зацеплении с ней), мотор за приводом
        level.setBlock(m.south(), block("create:cogwheel").defaultBlockState().trySetValue(BlockStateProperties.AXIS, Direction.Axis.Z), 3);
        BlockPos pitchDrive = m.south().west();
        level.setBlock(pitchDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.NORTH)
                .setValue(dev.radarfcs.block.GunDriveBlock.PITCH, true), 3);
        motor(level, pitchDrive.south(), Direction.NORTH, 64);
        swivelLink(level, m, Direction.NORTH);
        swivelLink(level, pitchDrive, Direction.UP);
        swivelLink(level, yawDrive, Direction.WEST);
        // клей: всё над подшипником (станок, пушка, привод наклона с мотором и линками)
        level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(level,
                new net.minecraft.world.phys.AABB(m.getX() - 2, m.getY(), m.getZ() - 1, m.getX() + 6, m.getY() + 4, m.getZ() + 3)));
        swivelBearing = b;
        if (Boolean.getBoolean("radar_fcs.screenshot.camgun")) {
            // камера на поворотной части орудия (уезжает вместе с ним в постройку Sable)
            BlockPos c = m.west(2);
            level.setBlock(c, block("create:andesite_casing").defaultBlockState(), 3);
            level.setBlock(c.above(), FcsRegistry.CAMERA.get().defaultBlockState()
                    .setValue(dev.radarfcs.block.CameraBlock.FACING, Direction.UP), 3);
            if (level.getBlockEntity(c.above()) instanceof dev.radarfcs.block.CameraBlockEntity cam) cam.setNetwork(SCENE_NET);
        }
    }

    private static final java.util.UUID CAM_WHO = java.util.UUID.randomUUID();

    // ---- вид из камеры на орудии настоящим клиентом (-PfcsCamView): зависания кадров и потеря управления
    private static volatile BlockPos cvCamera;
    private static volatile float cvYaw, cvPitch;
    private static volatile boolean cvHasLook;
    private static volatile String cvPhase = "";
    private static volatile long cvFrameStart = System.nanoTime();
    private static volatile Thread cvRenderThread;
    private static volatile long cvMaxFrameNs;
    private static boolean cvWatchdog;
    /** Серверное время прошлого опроса и наибольший разрыв между опросами (клиент стоял - сервер шёл). */
    private static long cvLastGameTime = -1, cvMaxServerGap;
    private static volatile double cvClientDistance = Double.NaN;

    /** Крупные ракурсы для галереи страницы мода (только с -PfcsGallery), между кадрами основного сценария. */
    private static void galleryShots(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        if (base == null) return;
        int t = tick;
        double x = base.getX(), y = base.getY(), z = base.getZ();
        // батарея целиком: вычислитель, станок с контроллерами, радар, монитор
        if (t == 140) server.execute(() -> look(server, new Vec3(x + 2, y + 1, z + 1.5), new Vec3(x - 3.2, y + 4.2, z + 8.2)));
        if (t == 165) shot(mc, "gal_battery");
        // из-за батареи - пушка наведена на цель
        if (t == 168) server.execute(() -> look(server, husk != null ? husk.getBoundingBox().getCenter() : new Vec3(x + 36, y + 1, z - 3),
                new Vec3(x + 0.5, y + 3.6, z + 2.6)));
        if (t == 190) shot(mc, "gal_aiming");
        // перед видом из камеры - пустая рука (настроенный линк в руке подсвечивает сеть)
        if (t == 650) server.execute(() -> server.getPlayerList().getPlayers().get(0)
                .setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        // орудие на вращателях Sable, наведённое на цель
        if (t == 1003) server.execute(() -> look(server, new Vec3(x - 7.5, y + 2.5, z + 10.5), new Vec3(x - 4.2, y + 4.6, z + 14.8)));
        if (t == 1012) shot(mc, "gal_rotator_turret");
        // своё орудие на подшипниках-шарнирах: приводы, станок, автопушка
        if (t == 1402) server.execute(() -> look(server, new Vec3(x - 8, y + 4.5, z + 24.5), new Vec3(x - 12.3, y + 7.2, z + 29.6)));
        if (t == 1412) shot(mc, "gal_swivel_gun");
        if (t == 1414) server.execute(() -> look(server, new Vec3(x - 7.5, y + 4.5, z + 24.5), new Vec3(x - 2.8, y + 6.6, z + 29.0)));
        if (t == 1424) shot(mc, "gal_swivel_gun_2");
    }

    /** Снимки для галереи (-PfcsGallery): без руки, хотбара, прицела и полосок; окна и подсказки очков инженера остаются. */
    private static final boolean GALLERY = Boolean.getBoolean("radar_fcs.screenshot.gallery");

    @SubscribeEvent
    public static void galleryHud(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) {
        if (!GALLERY) return;
        var n = event.getName();
        if (n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR) || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR)
                || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.EXPERIENCE_BAR) || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.EXPERIENCE_LEVEL)
                || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.PLAYER_HEALTH) || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.FOOD_LEVEL)
                || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.ARMOR_LEVEL) || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.SELECTED_ITEM_NAME)
                || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.AIR_LEVEL)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void galleryHand(net.neoforged.neoforge.client.event.RenderHandEvent event) {
        if (GALLERY) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void cvFrame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) {
        if (!Boolean.getBoolean("radar_fcs.screenshot.camview")) return;
        long now = System.nanoTime(), dt = now - cvFrameStart;
        if (dt > cvMaxFrameNs) cvMaxFrameNs = dt;
        cvFrameStart = now;
        cvRenderThread = Thread.currentThread();
    }

    /** Сторож: кадр дольше 400 мс - стек потока отрисовки в лог (и стек сервера, если стоит он). */
    private static void cvStartWatchdog(net.minecraft.server.MinecraftServer server) {
        if (cvWatchdog) return;
        cvWatchdog = true;
        Thread t = new Thread(() -> {
            int dumps = 0, lastServerTicks = -1;
            long lastDump = 0, serverSince = System.nanoTime();
            while (dumps < 14) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    return;
                }
                long now = System.nanoTime();
                int st = server.getTickCount();
                if (st != lastServerTicks) {
                    lastServerTicks = st;
                    serverSince = now;
                }
                long stall = (now - cvFrameStart) / 1_000_000, sStall = (now - serverSince) / 1_000_000;
                if (now - lastDump < 1_500_000_000L) continue;
                Thread r = cvRenderThread;
                if (stall > 400 && r != null) {
                    lastDump = now;
                    dumps++;
                    FcsMod.LOG.warn("[radar_fcs dev] camview FRAME STALL {} ms (phase {}): {}", stall, cvPhase, cvStack(r));
                } else if (sStall > 400) {
                    lastDump = now;
                    dumps++;
                    FcsMod.LOG.warn("[radar_fcs dev] camview SERVER STALL {} ms (phase {}): {}", sStall, cvPhase, cvStack(server.getRunningThread()));
                }
            }
        }, "fcs-camview-watchdog");
        t.setDaemon(true);
        t.start();
    }

    private static String cvStack(Thread t) {
        StringBuilder sb = new StringBuilder();
        StackTraceElement[] st = t.getStackTrace();
        for (int i = 0; i < Math.min(st.length, 28); i++) sb.append("\n    at ").append(st[i]);
        return sb.toString();
    }

    private static dev.radarfcs.block.CameraBlockEntity cvFindCamera(ServerLevel level) {
        for (BlockPos p : dev.radarfcs.link.LinkRegistry.members(level, SCENE_NET)) {
            if (level.getBlockEntity(p) instanceof dev.radarfcs.block.CameraBlockEntity c && SableCompat.containingId(level, p) != null) return c;
        }
        return null;
    }

    /** Тики 890+: войти в камеру на орудии пакетами клиента и смотреть на цель, на части орудия и снова на цель. */
    private static void camView(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        final int t = tick;
        BlockPos monitor = base.offset(-1, 0, 6);
        if (t == 890) server.execute(() -> look(server, monitor.getCenter(), new Vec3(base.getX() - 1.5, base.getY() + 1.62, base.getZ() + 8.5)));
        if (t == 892) cvStartWatchdog(server);
        if (t >= 892 && t < 1130) server.execute(() -> {
            ServerLevel level = server.overworld();
            dev.radarfcs.block.CameraBlockEntity cam = cvFindCamera(level);
            if (cam == null) {
                if (t % 20 == 0) FcsMod.LOG.info("[radar_fcs dev] camview t={} no camera on the gun in the network", t);
                return;
            }
            cvCamera = cam.getBlockPos();
            dev.radarfcs.fcs.MountState ms = null;
            dev.radarfcs.block.SightBlockEntity sight = null;
            if (level.getBlockEntity(base) instanceof dev.radarfcs.block.FireControlBlockEntity fcs)
                for (var x : fcs.mountStates()) if (x.turret != null) {
                    ms = x;
                    sight = x.turret.sightEntity(level);
                }
            Vec3 eye = cam.eye();
            Vec3 target;
            String phase;
            Vec3 huskC = husk != null ? husk.getBoundingBox().getCenter() : eye.add(30, 0, 0);
            if (t < 960) {
                phase = "target";
                target = huskC;
            } else if (t < 1010) {
                phase = "platform";                                    // внешняя постройка орудия (вертикальный вращатель)
                target = eye.add(-3, -2, 1);
            } else if (t < 1060) {
                phase = "barrel";                                      // своя постройка: прицел рядом с камерой
                target = sight != null ? sight.worldCenter() : eye.add(-2, -0.5, 0);
            } else {
                phase = "target2";
                target = huskC;
            }
            boolean hold = (phase.equals("platform") || phase.equals("barrel")) && phase.equals(cvPhase);
            cvPhase = phase;
            if (!hold) {
                Vec3 d = target.subtract(eye);
                cvYaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                cvPitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            }
            cvHasLook = true;
            long gt = level.getGameTime();
            if (cvLastGameTime >= 0) cvMaxServerGap = Math.max(cvMaxServerGap, gt - cvLastGameTime);
            cvLastGameTime = gt;
            if (t % 5 == 0) {
                long now = level.getGameTime();
                var ma = cam.manualAim(now);
                String err = "-";
                if (sight != null && cam.aimPoint() != null) {
                    Vec3 want = cam.aimPoint().subtract(sight.worldCenter()).normalize();
                    err = String.format(java.util.Locale.ROOT, "%.1f", Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, sight.worldDirection().dot(want))))));
                }
                FcsMod.LOG.info("[radar_fcs dev] camview t={} phase {} controller {} aim {} hit {} status {} sightErr {} maxFrame {} ms"
                                + " serverGap {} dist server {} client {}",
                        t, phase, cam.controller(now) != null, cam.aimPoint() == null ? null : fmt(cam.aimPoint()),
                        ma == null ? null : ma.hit(), ms == null ? null : ms.status, err, cvMaxFrameNs / 1_000_000, cvMaxServerGap,
                        cam.aimPoint() == null ? "-" : String.format(java.util.Locale.ROOT, "%.1f", cam.aimPoint().distanceTo(eye)),
                        String.format(java.util.Locale.ROOT, "%.1f", cvClientDistance));
                cvMaxFrameNs = 0;
                cvMaxServerGap = 0;
            }
        });
        BlockPos cam = cvCamera;
        if (t == 905 && cam != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.radarfcs.net.CameraPayloads.View(monitor, cam));
            FcsMod.LOG.info("[radar_fcs dev] camview: View sent for camera {}", cam);
        }
        if (t == 912) FcsMod.LOG.info("[radar_fcs dev] camview: client view active {}", dev.radarfcs.client.CameraClient.active());
        if (t > 908 && t < 1130 && cvHasLook && mc.player != null && dev.radarfcs.client.CameraClient.active()) {
            mc.player.setYRot(cvYaw);
            mc.player.setXRot(cvPitch);
        }
        cvClientDistance = dev.radarfcs.client.CameraClient.lookDistance();
        // пауза клиента на 1.5 с (как лаг): сервер за это время снимает управление по тайм-ауту - после паузы оно
        // должно продолжиться само, без перезахода в камеру
        if (t == 1085) {
            FcsMod.LOG.info("[radar_fcs dev] camview: client stalls for 1500 ms");
            try {
                Thread.sleep(1500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        if (t == 950) shot(mc, "camview_target");
        if (t == 1000) shot(mc, "camview_platform");
        if (t == 1050) shot(mc, "camview_barrel");
        if (t == 1120) shot(mc, "camview_target2");
        if (t == 1130) FcsMod.LOG.info("[radar_fcs dev] camview: done, client view active {}", dev.radarfcs.client.CameraClient.active());
        if (t == 1134) mc.stop();
    }

    /** Камера на орудии: смотрит на цель (phase 0), затем на ствол своего же орудия (phase 1); лог по тикам. */
    private static void camGun(net.minecraft.server.MinecraftServer server, int t) {
        ServerLevel level = server.overworld();
        dev.radarfcs.block.CameraBlockEntity cam = null;
        for (BlockPos p : dev.radarfcs.link.LinkRegistry.members(level, SCENE_NET)) {
            if (level.getBlockEntity(p) instanceof dev.radarfcs.block.CameraBlockEntity c && SableCompat.containingId(level, p) != null) cam = c;
        }
        if (cam == null) {
            if (t % 20 == 0) FcsMod.LOG.info("[radar_fcs dev] camgun t={} no camera in the network", t);
            return;
        }
        dev.radarfcs.fcs.MountState ms = null;
        if (level.getBlockEntity(base) instanceof dev.radarfcs.block.FireControlBlockEntity fcs)
            for (var x : fcs.mountStates()) if (x.turret != null) ms = x;
        Vec3 eye = cam.eye();
        Vec3 target;
        Vec3 pivotW = null, barrelW = null;
        if (ms != null && ms.mount != null && ms.mount.localBarrelDirection() != null) {
            pivotW = SableCompat.toWorld(level, ms.mount.localPivot());
            barrelW = SableCompat.dirToWorld(SableCompat.containing(level, ms.pos), ms.mount.localBarrelDirection());
        }
        if (t < 1300 || pivotW == null) target = husk != null ? husk.getBoundingBox().getCenter() : eye.add(10, 0, 0);
        else target = pivotW.add(barrelW.scale(3));                      // ствол своего орудия
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        cam.controlForTest(CAM_WHO, yaw, pitch, false);
        if (t % 2 == 0) {
            var ma = cam.manualAim(level.getGameTime());
            String drives = "";
            if (ms != null && ms.turret != null) for (BlockPos dp : ms.turret.drives)
                if (level.getBlockEntity(dp) instanceof dev.radarfcs.block.GunDriveBlockEntity g)
                    drives += String.format(java.util.Locale.ROOT, " drive%s %.2f", g.pitch() ? "P" : "Y", g.output());
            FcsMod.LOG.info("[radar_fcs dev] camgun t={} phase {} eye {} aim {} hit {} status {} barrel {}{}", t, t < 1300 ? "target" : "self",
                    fmt(eye), cam.aimPoint() == null ? null : fmt(cam.aimPoint()), ma == null ? null : ma.hit(),
                    ms == null ? null : ms.status, barrelW == null ? null : fmt(barrelW), drives);
        }
    }

    private static String fmt(Vec3 v) {
        return String.format(java.util.Locale.ROOT, "(%.2f, %.2f, %.2f)", v.x, v.y, v.z);
    }

    private static BlockPos swivelBearing;

    private static void swivelLink(ServerLevel level, BlockPos attached, Direction face) {
        BlockPos at = attached.relative(face);
        level.setBlock(at, FcsRegistry.GUN_LINK.get().defaultBlockState().setValue(dev.radarfcs.block.RadarLinkBlock.FACING, face), 3);
        if (level.getBlockEntity(at) instanceof dev.radarfcs.block.GunLinkBlockEntity be) be.setNetwork(SWIVEL_NET);
    }

    private static void assembleSwivel(net.minecraft.server.MinecraftServer server) {
        var be = server.overworld().getBlockEntity(swivelBearing);
        try {
            if (be != null) be.getClass().getMethod("assemble").invoke(be);
            FcsMod.LOG.info("[radar_fcs dev] swivel {} assembled {}", swivelBearing,
                    be == null ? null : be.getClass().getMethod("isAssembled").invoke(be));
        } catch (ReflectiveOperationException | RuntimeException e) {
            FcsMod.LOG.warn("[radar_fcs dev] swivel bearing not assembled: {}", e.toString());
        }
    }

    private static void gunLink(ServerLevel level, BlockPos attached, Direction face) {
        BlockPos at = attached.relative(face);
        level.setBlock(at, FcsRegistry.GUN_LINK.get().defaultBlockState().setValue(dev.radarfcs.block.RadarLinkBlock.FACING, face), 3);
        if (level.getBlockEntity(at) instanceof dev.radarfcs.block.GunLinkBlockEntity be) be.setNetwork(TURRET_NET);
    }

    private static void logTurret(net.minecraft.server.MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level.getBlockEntity(base) instanceof dev.radarfcs.block.FireControlBlockEntity fcs) {
            for (var m : fcs.mountStates()) {
                String sight = "";
                if (m.turret != null && m.turret.sightEntity(level) instanceof dev.radarfcs.block.SightBlockEntity s) {
                    Vec3 d = s.worldDirection();
                    Vec3 to = husk != null ? husk.getBoundingBox().getCenter().subtract(s.worldCenter()).normalize() : Vec3.ZERO;
                    sight = String.format(java.util.Locale.ROOT, "sight dir (%.3f, %.3f, %.3f) toHusk (%.3f, %.3f, %.3f) angle %.2f firing %s",
                            d.x, d.y, d.z, to.x, to.y, to.z, Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, d.dot(to))))), s.firing());
                }
                if (m.turret != null && m.mount != null && m.mount.localBarrelDirection() != null) {
                    Vec3 d = SableCompat.dirToWorld(SableCompat.containing(level, m.pos), m.mount.localBarrelDirection());
                    sight += String.format(java.util.Locale.ROOT, " barrel (%.3f, %.3f, %.3f) shots %d", d.x, d.y, d.z, m.shotsFired);
                    for (BlockPos dp : m.turret.drives) if (level.getBlockEntity(dp) instanceof dev.radarfcs.block.GunDriveBlockEntity g)
                        sight += String.format(java.util.Locale.ROOT, " drive%s out %.2f rate %.3f", g.pitch() ? "P" : "Y", g.output(), g.rate());
                }
                FcsMod.LOG.info("[radar_fcs dev] turret state {} status {} target {} err {} {}", m.pos, m.status, m.targetName,
                        String.format(java.util.Locale.ROOT, "%.2f", m.aimError), sight);
            }
        }
        logRotators(server);
    }

    // вращатель орудия убран в 1.2-Test (только подшипники Aeronautics): сцена орудия на вращателях больше не собирается
    private static void assembleRotator(net.minecraft.server.MinecraftServer server, BlockPos pos) {}

    private static void setRotator(net.minecraft.server.MinecraftServer server, BlockPos pos, double deg) {}

    private static void logRotators(net.minecraft.server.MinecraftServer server) {}

    /** Поставить игрока глазами в eye и повернуть к точке target. */
    private static void look(net.minecraft.server.MinecraftServer server, Vec3 target, Vec3 eye) {
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        p.getAbilities().flying = true;                                    // висеть в точке съёмки
        p.onUpdateAbilities();
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        p.teleportTo(server.overworld(), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    /** Пределы поворота: значки на контроллере наводки и приводе орудия, доски-ползунки обоих. */
    private static void limitUi(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        BlockPos ctrl = base.offset(-3, 5, -8), drive = ctrl.east(2);
        if (tick == 2002) server.execute(() -> {
            ServerLevel level = server.overworld();
            level.setBlock(ctrl, FcsRegistry.YAW_CONTROLLER.get().defaultBlockState()
                    .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP), 3);
            level.setBlock(drive, FcsRegistry.GUN_DRIVE.get().defaultBlockState()
                    .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP)
                    .setValue(dev.radarfcs.block.GunDriveBlock.PITCH, true), 3);
            if (level.getBlockEntity(ctrl) instanceof dev.radarfcs.block.AimControllerBlockEntity c) c.limits.set(90, 45);
            if (level.getBlockEntity(drive) instanceof dev.radarfcs.block.GunDriveBlockEntity d) d.limits.set(60, dev.radarfcs.core.AngleLimit.FREE);
            look(server, ctrl.getCenter().add(0, 0, 0.5), ctrl.getCenter().add(0.9, 0.35, 2.3));
        });
        if (tick == 2090) shot(mc, "limit_box");
        if (tick == 2094) openBoard(mc, ctrl, true);
        if (tick == 2100) shot(mc, "limit_board_yaw");
        if (tick == 2102) openBoard(mc, drive, false);
        if (tick == 2108) shot(mc, "limit_board_drive");
        if (tick == 2110) mc.setScreen(null);
        if (tick == 2114) mc.stop();
    }

    /** Полёт корабля Flight Control с мостом (-PfcsFlight): режим и оси - из свойства radar_fcs.flight. */
    private static void flight(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        String cfg = System.getProperty("radar_fcs.flight", "distance");
        dev.radarfcs.core.Autopilot.Mode mode = cfg.contains("alt") ? dev.radarfcs.core.Autopilot.Mode.DISTANCE_ALTITUDE
                : cfg.contains("off") ? dev.radarfcs.core.Autopilot.Mode.OFF : dev.radarfcs.core.Autopilot.Mode.DISTANCE;
        if (tick == 5002) server.execute(() -> FlightScene.build(server, base, mode, cfg.contains("pitch"), cfg.contains("roll"), cfg.contains("holds"), !cfg.contains("nocoupl")));
        if (tick == 5040 && !cfg.contains("nodes")) server.execute(() -> FlightScene.designate(server));
        if (tick > 5300 && tick < 5700 && cfg.contains("move")) server.execute(() -> FlightScene.move(server));
        if (tick >= 5004 && tick % 10 == 0 && tick <= 5900) {
            final int t = tick;
            server.execute(() -> {
                FlightScene.log(server, "t" + (t - 5000));
                Vec3 c = FlightScene.camera();
                look(server, c, c.add(-14, 10, 14));
            });
        }
        if (tick == 5200 || tick == 5500 || tick == 5890) shot(mc, "flight_" + (tick - 5000));
        if (tick == 5902) mc.stop();
    }

    /** Мост автопилота Flight Control: блок рядом с индикатором и компьютером FC, очки инженера, экран настроек. */
    private static void bridgeUi(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        BlockPos bridge = base.offset(-3, 5, -8);
        if (tick == 3002) server.execute(() -> {
            ServerLevel level = server.overworld();
            var b = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "flight_bridge"));
            level.setBlock(bridge, b.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.SOUTH), 3);
            level.setBlock(bridge.west(), block("create_flight_control:forward_indicator").defaultBlockState(), 3);
            level.setBlock(bridge.east(), block("create_flight_control:flight_control_computer").defaultBlockState(), 3);
            placeLink(level, bridge, Direction.UP, bridge);
            var p = server.getPlayerList().getPlayers().get(0);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                    new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:goggles"))));
            look(server, bridge.getCenter(), bridge.getCenter().add(0.6, 0.9, 2.6));
        });
        if (tick == 3080) shot(mc, "bridge_goggles");
        if (tick == 3082 && mc.level != null && mc.level.getBlockEntity(bridge) instanceof dev.radarfcs.block.AutopilotBlockEntity be) {
            be.mode = dev.radarfcs.core.Autopilot.Mode.DISTANCE_ALTITUDE;
            dev.radarfcs.client.FcsClientHooks.openAutopilot(new dev.radarfcs.net.AutopilotPayloads.Open(bridge, be.writeSettings()));
        }
        if (tick == 3090) shot(mc, "bridge_screen");
        if (tick == 3092 && mc.screen instanceof dev.radarfcs.client.AutopilotScreen as) as.showTab(1);
        if (tick == 3098) shot(mc, "bridge_screen_idle");
        if (tick == 3100) mc.setScreen(null);
        // стыковочный контроллер с двумя портами Simulated, маяк орбиты; пистолет Flight Control в руке
        BlockPos dock = bridge.offset(5, 0, 0), beacon = bridge.offset(5, 0, 4);
        if (tick == 3102) server.execute(() -> {
            ServerLevel level = server.overworld();
            level.setBlock(dock, block("radar_fcs:docking_controller").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.SOUTH), 3);
            var con = block("simulated:docking_connector").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.UP);
            level.setBlock(dock.offset(2, 0, -1), con, 3);
            level.setBlock(dock.offset(2, 0, 1), con, 3);
            level.setBlock(dock.offset(-2, 0, 0), con, 3);
            if (level.getBlockEntity(dock) instanceof dev.radarfcs.block.DockingControllerBlockEntity d) {
                d.toggleConnector(dock.offset(2, 0, -1));
                d.toggleConnector(dock.offset(2, 0, 1));
            }
            level.setBlock(beacon, block("radar_fcs:orbit_beacon").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.SOUTH), 3);
            if (level.getBlockEntity(beacon) instanceof dev.radarfcs.block.OrbitBeaconBlockEntity b) b.setCode("ALPHA");
            var p = server.getPlayerList().getPlayers().get(0);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create_flight_control:flight_control_tool_gun"))));
            // взгляд на порт без связи (под прицелом - белый)
            look(server, dock.offset(-2, 0, 0).getCenter(), dock.getCenter().add(-1.0, 3.2, 5.5));
        });
        if (tick == 3110 && mc.player != null) dev.radarfcs.compat.flight.DockingToolLink.clientSelect(mc.player, dock);
        if (tick == 3125) shot(mc, "docking_highlight");
        if (tick == 3127 && mc.level != null && mc.level.getBlockEntity(dock) instanceof dev.radarfcs.block.DockingControllerBlockEntity d) {
            net.minecraft.nbt.CompoundTag t = d.writeSettings();
            t.putInt("Connectors", d.connectorCount());
            t.putString("Status", d.status().name());
            dev.radarfcs.client.FcsClientHooks.openDocking(new dev.radarfcs.net.DockingPayloads.Open(dock, t));
        }
        if (tick == 3133) shot(mc, "docking_screen");
        if (tick == 3135) dev.radarfcs.client.FcsClientHooks.openBeacon(new dev.radarfcs.net.BeaconPayloads.Open(beacon, "ALPHA"));
        if (tick == 3141) shot(mc, "beacon_screen");
        if (tick == 3143) mc.setScreen(null);
        if (tick == 3146) mc.stop();
    }

    private static void openBoard(Minecraft mc, BlockPos pos, boolean second) {
        dev.radarfcs.block.AngleLimits all = mc.level == null ? null
                : mc.level.getBlockEntity(pos) instanceof dev.radarfcs.block.AimControllerBlockEntity c ? c.limits
                : mc.level.getBlockEntity(pos) instanceof dev.radarfcs.block.GunDriveBlockEntity d ? d.limits : null;
        dev.radarfcs.block.AngleLimitBehaviour lim = all == null ? null : second ? all.secondBox : all.firstBox;
        if (lim == null || mc.player == null) {
            FcsMod.LOG.info("[radar_fcs dev] limits: nothing at {}", pos);
            return;
        }
        FcsMod.LOG.info("[radar_fcs dev] limits client {}: {}", pos, all.formatValue());
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false);
        mc.setScreen(new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen(pos,
                lim.createBoard(mc.player, hit), lim.getValueSettings(), s -> { }, lim.netId()));
    }

    private static BlockPos farCam, farMon;
    private static java.util.UUID farZombie;

    /**
     * Дальняя камера (-PfcsFarCamera): камера за 1200 блоков в выгруженных чанках, монитор камер у игрока. Список
     * монитора видит выгруженную камеру; просмотр грузит территорию у неё (экран загрузки), сервер считает чанки игрока
     * от камеры, зомби у камеры виден и не исчезает; выход - снова чанки у игрока.
     */
    private static void farCamera(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        if (tick == 20) server.execute(() -> {
            dev.radarfcs.FcsConfig.REQUIRE_POWER.set(false);                 // сцена без генераторов
            ServerLevel level = server.overworld();
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            BlockPos at = p.blockPosition();
            farMon = at.offset(2, 0, 0);
            level.setBlock(farMon, FcsRegistry.CAMERA_MONITOR.get().defaultBlockState()
                    .setValue(dev.radarfcs.block.CameraMonitorBlock.FACING, Direction.WEST), 3);
            placeLink(level, farMon, Direction.UP, farMon);
            farCam = at.offset(1200, 4, 0);
            for (int dy = -4; dy < 0; dy++) level.setBlock(farCam.above(dy), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(), 3);
            for (int dx = 4; dx <= 8; dx++) for (int dz = -2; dz <= 2; dz++) level.setBlock(farCam.offset(dx, -4 + (dx + dz) % 3, dz), net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            level.setBlock(farCam, FcsRegistry.CAMERA.get().defaultBlockState().setValue(dev.radarfcs.block.CameraBlock.FACING, Direction.EAST), 3);
            if (level.getBlockEntity(farCam) instanceof dev.radarfcs.block.CameraBlockEntity c) {
                c.setNetwork(SCENE_NET);
                c.setName("Дальняя");
            }
            net.minecraft.world.entity.monster.Zombie z = EntityType.ZOMBIE.create(level);
            if (z != null) {
                z.moveTo(farCam.getX() + 6.5, farCam.getY() - 3, farCam.getZ() + 0.5, 90, 0);
                z.setNoAi(true);
                level.addFreshEntity(z);
                farZombie = z.getUUID();
            }
            look(server, farMon.getCenter(), new Vec3(at.getX() + 0.5, at.getY() + 1.62, at.getZ() + 0.5));
        });
        if (tick == 200 || tick == 300) server.execute(() -> FcsMod.LOG.info("[radar_fcs dev] farcam: before view, far chunk loaded {}, indexed {}",
                server.overworld().isLoaded(farCam), dev.radarfcs.link.CameraIndex.get(server.overworld()).get(farCam) != null));
        if (tick == 310) dev.radarfcs.client.FcsClientHooks.openCameraList(farMon);
        if (tick == 318) shot(mc, "farcam_list");
        if (tick == 320 && mc.screen != null) mc.setScreen(null);
        if (tick == 322) net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.radarfcs.net.CameraPayloads.View(farMon, farCam));
        if (tick == 324 && mc.player != null) {
            mc.player.setYRot(-90f);                                             // на восток, к золоту и зомби
            mc.player.setXRot(25f);
        }
        if (tick == 326) shot(mc, "farcam_loading");
        if (tick == 326 || tick == 360 || tick == 420) {
            final int t = tick;
            boolean onClient = mc.level != null && mc.level.getChunkSource().hasChunk(farCam.getX() >> 4, farCam.getZ() >> 4);
            int seen = mc.level == null ? 0 : mc.level.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class,
                    new net.minecraft.world.phys.AABB(farCam).inflate(24)).size();
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                Object center = p.getChunkTrackingView() instanceof net.minecraft.server.level.ChunkTrackingView.Positioned pv ? pv.center() : p.getChunkTrackingView();
                var z = farZombie == null ? null : server.overworld().getEntity(farZombie);
                FcsMod.LOG.info("[radar_fcs dev] farcam t={}: viewers {}, far chunk loaded {}, tracking center {} (camera chunk {}), "
                                + "client has camera chunk {}, zombies seen by client {}, zombie alive {}, loading screen {}", t,
                        dev.radarfcs.link.CameraViews.viewers().size(), server.overworld().isLoaded(farCam), center,
                        new net.minecraft.world.level.ChunkPos(farCam), onClient, seen, z != null && z.isAlive(),
                        dev.radarfcs.client.CameraClient.loading());
            });
        }
        if (tick == 360 || tick == 420) {
            int cx = farCam.getX() >> 4, cz = farCam.getZ() >> 4, r3 = 0, r6 = 0, r11 = 0;
            for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++) {
                if (!mc.level.getChunkSource().hasChunk(cx + dx, cz + dz)) continue;
                int d = Math.max(Math.abs(dx), Math.abs(dz));
                if (d <= 1) r3++;
                if (d <= 5) r6++;
                r11++;
            }
            FcsMod.LOG.info("[radar_fcs dev] farcam client t={}: block under camera {}, camera entity {}, rendered sections {}, render distance {}, "
                            + "chunks at client around camera 3x3 {}/9, 11x11 {}/121, 23x23 {}/529",
                    tick, mc.level.getBlockState(farCam.below()), mc.getCameraEntity() == null ? null : mc.getCameraEntity().position(),
                    mc.levelRenderer.countRenderedSections(), mc.options.getEffectiveRenderDistance(), r3, r6, r11);
        }
        if (tick == 420) shot(mc, "farcam_view");
        if (tick == 430) dev.radarfcs.client.CameraClient.stop(true);
        if (tick == 433) shot(mc, "farcam_return");
        if (tick == 520) {
            boolean home = mc.player != null && mc.level.getChunkSource().hasChunk(mc.player.chunkPosition().x, mc.player.chunkPosition().z);
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                Object center = p.getChunkTrackingView() instanceof net.minecraft.server.level.ChunkTrackingView.Positioned pv ? pv.center() : p.getChunkTrackingView();
                FcsMod.LOG.info("[radar_fcs dev] farcam after: viewers {}, tracking center {} (player chunk {}), client has own chunk {}, loading screen {}",
                        dev.radarfcs.link.CameraViews.viewers().size(), center, p.chunkPosition(), home, dev.radarfcs.client.CameraClient.loading());
            });
        }
        if (tick == 522) shot(mc, "farcam_back");
        if (tick == 530) mc.stop();
    }

    /**
     * Совместимость с Wire Mod (-PfcsWire, jar мода - в -PfcsExtraMods): печатная машинка включена, открывается список
     * камер монитора, вход в камеру, выход - машинка всё время включена; затем обычный экран (чат) - машинка отключается
     * (её собственное правило, проверка, что сценарий его видит). Итог - в журнале «wire t=...: typing ...».
     */
    private static void wireTypewriter(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        if (tick == 20) server.execute(() -> {
            dev.radarfcs.FcsConfig.REQUIRE_POWER.set(false);
            ServerLevel level = server.overworld();
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            BlockPos at = p.blockPosition();
            farMon = at.offset(2, 0, 0);
            level.setBlock(farMon, FcsRegistry.CAMERA_MONITOR.get().defaultBlockState()
                    .setValue(dev.radarfcs.block.CameraMonitorBlock.FACING, Direction.WEST), 3);
            placeLink(level, farMon, Direction.UP, farMon);
            farCam = at.offset(6, 3, 0);
            level.setBlock(farCam, FcsRegistry.CAMERA.get().defaultBlockState().setValue(dev.radarfcs.block.CameraBlock.FACING, Direction.EAST), 3);
            if (level.getBlockEntity(farCam) instanceof dev.radarfcs.block.CameraBlockEntity c) {
                c.setNetwork(SCENE_NET);
                c.setName("Wire");
            }
            wirePos = at.offset(0, 0, 2);
            level.setBlock(wirePos, block("wiremod:typewriter").defaultBlockState(), 3);
            FcsMod.LOG.info("[radar_fcs dev] wire: typewriter block {}", level.getBlockState(wirePos));
        });
        // мир уже загружен (экран загрузки закрыт) - иначе машинка отключилась бы сразу
        if (tick == 200) wireCall("start", wirePos);
        if (tick == 205 || tick == 230 || tick == 270 || tick == 300 || tick == 330) {
            FcsMod.LOG.info("[radar_fcs dev] wire t={}: typing {}, screen {}, camera view {}", tick, wireCall("isTyping", null),
                    mc.screen == null ? null : mc.screen.getClass().getSimpleName(), dev.radarfcs.client.CameraClient.active());
        }
        if (tick == 210) dev.radarfcs.client.FcsClientHooks.openCameraList(farMon);     // список камер - экран
        if (tick == 228) shot(mc, "wire_list");                                         // список виден, хотя в тике скрыт
        if (tick == 240 && mc.screen != null) mc.setScreen(null);
        if (tick == 242) net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.radarfcs.net.CameraPayloads.View(farMon, farCam));
        if (tick == 280) dev.radarfcs.client.CameraClient.stop(true);
        if (tick == 310) mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));   // обычный экран
        if (tick == 335) mc.stop();
    }

    @org.jetbrains.annotations.Nullable private static BlockPos wirePos;

    /** Метод клиента машинки Wire Mod рефлексией (класс есть только с модом). */
    @org.jetbrains.annotations.Nullable
    private static Object wireCall(String name, @org.jetbrains.annotations.Nullable BlockPos pos) {
        try {
            Class<?> c = Class.forName("dev.wiremod.client.ConsoleClient");
            var m = pos == null ? c.getDeclaredMethod(name) : c.getDeclaredMethod(name, BlockPos.class);
            m.setAccessible(true);
            return pos == null ? m.invoke(null) : m.invoke(null, pos);
        } catch (ReflectiveOperationException | RuntimeException e) {
            FcsMod.LOG.warn("[radar_fcs dev] wire: {} failed: {}", name, e.toString());
            return null;
        }
    }

    /** Все линки сцены - в одной радарной сети, своей у каждого запуска (сцены прошлых запусков стоят в том же мире). */
    private static final java.util.UUID SCENE_NET = java.util.UUID.randomUUID();

    private static void placeLink(ServerLevel level, BlockPos attached, Direction face, BlockPos other) {
        BlockPos at = attached.relative(face);
        level.setBlock(at, FcsRegistry.RADAR_LINK.get().defaultBlockState().setValue(dev.radarfcs.block.RadarLinkBlock.FACING, face), 3);
        if (level.getBlockEntity(at) instanceof dev.radarfcs.block.RadarLinkBlockEntity be) be.setNetwork(SCENE_NET);
    }

    private static void motor(ServerLevel level, BlockPos pos, Direction facing, int rpm) {
        level.setBlock(pos, block("create:creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, facing), 3);
        if (level.getBlockEntity(pos) instanceof com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity m) {
            m.generatedSpeed.setValue(rpm);
        }
    }

    private static BlockPos radarBearing;

    /** Сцены Ponder: по предмету каждой сцены - окно Ponder, перемотка и три кадра (-PfcsPonderOnly). */
    private static final String[][] PONDER = {
            {"fire_control_computer", "battery", "0"}, {"fire_control_computer", "computer_settings", "1"},
            {"yaw_controller", "aim_controllers", "0"}, {"radar_link", "network", "0"},
            {"radar_monitor", "radar_monitor", "0"}, {"iff_transponder", "transponder", "0"}, {"camera", "camera", "0"},
            {"sight", "swivel_turret", "0"}, {"gun_bearing", "gun_bearing", "0"}, {"gun_drive", "gun_drive", "1"},
            {"flight_bridge", "flight_bridge", "0"}, {"docking_controller", "docking", "0"}, {"orbit_beacon", "orbit_beacon", "0"},
            {"laser_designator", "designator", "0"}, {"heat_seeker_nose", "rocket_noses", "0"}};

    private static void ponderTour(Minecraft mc) {
        int start = 60, step = 70;
        int i = (tick - start) / step, t = (tick - start) % step;
        if (tick < start) return;
        if (i >= PONDER.length) {
            if (t == 2) mc.stop();
            return;
        }
        String item = PONDER[i][0], name = PONDER[i][1];
        int scrolls = Integer.parseInt(PONDER[i][2]);
        try {
            if (t == 0) {
                mc.setScreen(net.createmod.ponder.foundation.ui.PonderUI.of(new net.minecraft.world.item.ItemStack(
                        BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, item)))));
            }
            if (!(mc.screen instanceof net.createmod.ponder.foundation.ui.PonderUI ui)) {
                if (t == 5) FcsMod.LOG.warn("[radar_fcs dev] ponder {}: no PonderUI ({})", name, mc.screen);
                return;
            }
            if (t >= 3 && t < 3 + scrolls) {
                var m = net.createmod.ponder.foundation.ui.PonderUI.class.getDeclaredMethod("scroll", boolean.class);
                m.setAccessible(true);
                m.invoke(ui, true);
            }
            var scene = ponderScene(ui);
            if (t == 20 && scene != null) FcsMod.LOG.info("[radar_fcs dev] ponder {}: '{}' {} ticks", name, scene.getTitle(), scene.getTotalTime());
            int total = scene != null ? scene.getTotalTime() : 600;
            if (t == 21) ui.seekToTime(Math.min(total - 5, 130));
            if (t == 31) shot(mc, "ponder_" + name + "_1");
            if (t == 33) ui.seekToTime(total * 55 / 100);
            if (t == 43) shot(mc, "ponder_" + name + "_2");
            if (t == 45) ui.seekToTime(total - 40);
            if (t == 55) shot(mc, "ponder_" + name + "_3");
        } catch (Throwable e) {
            FcsMod.LOG.error("[radar_fcs dev] ponder {} failed", name, e);
        }
    }

    @org.jetbrains.annotations.Nullable
    private static net.createmod.ponder.foundation.PonderScene ponderScene(net.createmod.ponder.foundation.ui.PonderUI ui) {
        try {
            var f = net.createmod.ponder.foundation.ui.PonderUI.class.getDeclaredField("scenes");
            f.setAccessible(true);
            var idx = net.createmod.ponder.foundation.ui.PonderUI.class.getDeclaredField("index");
            idx.setAccessible(true);
            java.util.List<?> list = (java.util.List<?>) f.get(ui);
            Object o = list.get(idx.getInt(ui));
            return (net.createmod.ponder.foundation.PonderScene) o;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(),
                c -> FcsMod.LOG.info("[radar_fcs dev] screenshot {}: {}", name, c.getString()));
    }

    private static void build(ServerLevel level, ServerPlayer player) {
        player.setGameMode(GameType.CREATIVE);
        level.setDayTime(6000);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        base = player.blockPosition().offset(4, 0, 0);
        // слизни плоского мира - тоже цели; для снимков оставляем только свою цель
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.monster.Slime.class, player.getBoundingBox().inflate(160))) e.discard();
        int y = base.getY();
        BlockPos mount = base.offset(4, 0, 0);
        level.setBlock(mount, block("createbigcannons:cannon_mount").defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), 3);
        BlockPos pivot = mount.above(2);
        Direction dir = Direction.EAST, facing = Direction.WEST;
        level.setBlock(pivot.relative(dir, -2), block("createbigcannons:cast_iron_cannon_end").defaultBlockState()
                .setValue(BlockStateProperties.FACING, facing), 3);
        for (int i = 0; i < 2; i++) level.setBlock(pivot.relative(dir, -i), block("createbigcannons:cast_iron_cannon_chamber")
                .defaultBlockState().setValue(BlockStateProperties.FACING, facing), 3);
        for (int i = 1; i <= 4; i++) level.setBlock(pivot.relative(dir, i), block("createbigcannons:cast_iron_cannon_barrel")
                .defaultBlockState().setValue(BlockStateProperties.FACING, facing), 3);
        for (int i = -2; i < 4; i++) {
            if (level.getBlockEntity(pivot.relative(dir, i)) instanceof ICannonBlockEntity<?> a
                    && level.getBlockEntity(pivot.relative(dir, i + 1)) instanceof ICannonBlockEntity<?> b) {
                a.cannonBehavior().setConnectedFace(dir, true);
                b.cannonBehavior().setConnectedFace(dir.getOpposite(), true);
            }
        }
        var powder = block("createbigcannons:powder_charge").defaultBlockState().setValue(BlockStateProperties.AXIS, dir.getAxis());
        for (int i = 0; i < 2; i++) if (level.getBlockEntity(pivot.relative(dir, -i)) instanceof IBigCannonBlockEntity c)
            c.cannonBehavior().loadBlock(new StructureBlockInfo(pivot.relative(dir, -i), powder, new CompoundTag()));
        if (level.getBlockEntity(pivot.relative(dir, 1)) instanceof IBigCannonBlockEntity c)
            c.cannonBehavior().loadBlock(new StructureBlockInfo(pivot.relative(dir, 1), block("createbigcannons:solid_shot")
                    .defaultBlockState().setValue(BlockStateProperties.FACING, dir), new CompoundTag()));
        // контроллеры наводки: горизонтальной под станком (вокруг - яма, чтобы было видно), вертикальной сбоку; моторы
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.setBlock(mount.offset(dx, -1, dz),
                net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(mount.below(), FcsRegistry.YAW_CONTROLLER.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP), 3);
        motor(level, mount.below(2), Direction.UP, 128);
        level.setBlock(mount.south(), FcsRegistry.PITCH_CONTROLLER.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.NORTH), 3);
        motor(level, mount.south(2), Direction.NORTH, 128);
        // вычислитель, радар Create Radars, линки, транспондеры разных каналов
        level.setBlock(base, FcsRegistry.FIRE_CONTROL.get().defaultBlockState().setValue(FireControlBlock.FACING, Direction.WEST), 3);
        level.setBlock(base.offset(0, 0, 3), block("create_radar:plane_radar").defaultBlockState()
                .trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST), 3);
        placeLink(level, mount, Direction.NORTH, base);
        placeLink(level, base.offset(0, 0, 3), Direction.UP, base);
        // радарный подшипник Create Radars с антенной: вращающийся луч на мониторе (собирается позже - assembleRadarBearing)
        BlockPos rb = base.offset(-1, 0, 7);
        motor(level, rb.below(), Direction.UP, 256);              // 256 об/мин - проверка луча на мониторе
        level.setBlock(rb, block("create_radar:radar_bearing").defaultBlockState()
                .trySetValue(BlockStateProperties.FACING, Direction.UP), 3);
        level.setBlock(rb.above(), block("create_radar:radar_receiver_block").defaultBlockState(), 3);
        level.setBlock(rb.above().north(), block("create_radar:radar_dish_block").defaultBlockState(), 3);
        level.setBlock(rb.above().south(), block("create_radar:radar_dish_block").defaultBlockState(), 3);
        placeLink(level, rb, Direction.EAST, base);
        radarBearing = rb;
        // монитор 3x2 экраном на запад: линки с радаром и вычислителем
        var mon = FcsRegistry.RADAR_MONITOR.get().defaultBlockState().setValue(dev.radarfcs.block.RadarMonitorBlock.FACING, Direction.WEST);
        for (int dz = -3; dz <= -1; dz++) for (int dy = 0; dy < 2; dy++) level.setBlock(base.offset(-3, dy, dz), mon, 3);
        placeLink(level, base.offset(-3, 1, -2), Direction.UP, base);
        // камера над вычислителем (смотрит на восток, к цели) и монитор камер; оба в сети сцены
        BlockPos cam = base.offset(2, 3, -1);
        level.setBlock(cam, FcsRegistry.CAMERA.get().defaultBlockState().setValue(dev.radarfcs.block.CameraBlock.FACING, Direction.EAST), 3);
        if (level.getBlockEntity(cam) instanceof dev.radarfcs.block.CameraBlockEntity c) c.setName("Батарея-1");
        placeLink(level, cam, Direction.WEST, base);
        BlockPos camMon = base.offset(-1, 0, 6);
        level.setBlock(camMon, FcsRegistry.CAMERA_MONITOR.get().defaultBlockState()
                .setValue(dev.radarfcs.block.CameraMonitorBlock.FACING, Direction.SOUTH), 3);
        placeLink(level, camMon, Direction.UP, base);
        placeLink(level, base, Direction.NORTH, base);
        DyeColor[] colors = {DyeColor.WHITE, DyeColor.RED, DyeColor.LIME, DyeColor.BLUE};
        String[] names = {"База", "Склад", "Ангар", "Порт"};
        for (int i = 0; i < colors.length; i++) {
            BlockPos tp = base.offset(8, 0, -3 - i * 2);
            level.setBlock(tp, FcsRegistry.IFF_TRANSPONDER.get().defaultBlockState().setValue(IffTransponderBlock.CHANNEL, colors[i]), 3);
            if (level.getBlockEntity(tp) instanceof dev.radarfcs.block.IffTransponderBlockEntity t) {
                t.apply(new dev.radarfcs.iff.TransponderSettings("", names[i], dev.radarfcs.iff.TransponderMode.RADIUS, 3,
                        dev.radarfcs.iff.InheritPolicy.ALL), null);
            }
        }
        husk = EntityType.HUSK.create(level);
        if (husk != null) {
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            var hp = husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(1000);                         // живёт до конца съёмки
            husk.setHealth(husk.getMaxHealth());
            husk.setPos(base.getX() + 36.5, y, base.getZ() - 6);
            level.addFreshEntity(husk);
        }
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:goggles"))));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);     // линк из прошлой съёмки
        dev.radarfcs.FcsConfig.REQUIRE_POWER.set(false);                 // сцена без генераторов
        player.teleportTo(level, base.getX() - 6.5, y + 3, base.getZ() + 7.5, -120f, 15f);
        FcsMod.LOG.info("[radar_fcs dev] scene built at {}", base);
    }
}

package dev.radarfcs;

import com.mojang.logging.LogUtils;
import dev.radarfcs.compat.ShotObserver;
import dev.radarfcs.iff.IffRegistry;
import dev.radarfcs.registry.FcsRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

@Mod(FcsMod.MODID)
public final class FcsMod {
    public static final String MODID = "radar_fcs";
    public static final Logger LOG = LogUtils.getLogger();

    public FcsMod(IEventBus modBus, ModContainer container) {
        FcsRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, FcsConfig.SPEC);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(FcsRegistry::bindCreate));
        modBus.addListener(FcsRegistry::registerCapabilities);
        modBus.addListener(dev.radarfcs.net.FcsSettingsPayload::register);
        modBus.addListener(dev.radarfcs.net.FcsCommandPayload::register);
        modBus.addListener(dev.radarfcs.net.MonitorCommandPayload::register);
        modBus.addListener(dev.radarfcs.net.FcsOpenPayload::register);
        modBus.addListener(dev.radarfcs.net.TransponderPayloads::register);
        modBus.addListener(dev.radarfcs.net.CameraPayloads::register);
        modBus.addListener(dev.radarfcs.net.GunPayloads::register);
        modBus.addListener(dev.radarfcs.net.AutopilotPayloads::register);
        modBus.addListener(dev.radarfcs.net.DockingPayloads::register);
        modBus.addListener(dev.radarfcs.net.BeaconPayloads::register);
        modBus.addListener(dev.radarfcs.net.DesignatorPayloads::register);
        modBus.addListener(dev.radarfcs.net.RocketNosePayloads::register);
        // обучающие сцены Ponder (как в Create) - только на клиенте
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) dev.radarfcs.client.ponder.FcsPonderPlugin.init();
        // подшипник орудия есть только с Create Aeronautics: без него класс рендера (ссылки на его API) не грузить
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient() && dev.radarfcs.compat.Mods.SIMULATED) dev.radarfcs.client.GunBearingRenderer.init();
        // подшипник орудия в виде поворотного подшипника Aeronautics (чёрный, жёлто-чёрная разметка): пакет ресурсов
        // собирается при запуске клиента из ассетов установленного Aeronautics (в наш jar они не копируются)
        modBus.addListener(net.neoforged.neoforge.event.AddPackFindersEvent.class, e -> {
            if (e.getPackType() != net.minecraft.server.packs.PackType.CLIENT_RESOURCES || !dev.radarfcs.compat.Mods.SIMULATED) return;
            java.nio.file.Path dir = dev.radarfcs.client.AeroBearingLook.build();
            if (dir == null) return;
            e.addRepositorySource(consumer -> {
                var pack = net.minecraft.server.packs.repository.Pack.readMetaAndCreate(
                        new net.minecraft.server.packs.PackLocationInfo("radar_fcs_aero_bearing",
                                net.minecraft.network.chat.Component.literal("Radar FCS: gun bearing (Aeronautics look)"),
                                net.minecraft.server.packs.repository.PackSource.BUILT_IN, java.util.Optional.empty()),
                        new net.minecraft.server.packs.PathPackResources.PathResourcesSupplier(dir),
                        net.minecraft.server.packs.PackType.CLIENT_RESOURCES,
                        new net.minecraft.server.packs.PackSelectionConfig(true, net.minecraft.server.packs.repository.Pack.Position.TOP, false));
                if (pack != null) consumer.accept(pack);
            });
        });
        // подшипники орудия: сервопривод шарнира на каждом шаге физики Sable
        if (dev.radarfcs.compat.Mods.SABLE && dev.radarfcs.compat.Mods.SIMULATED) dev.radarfcs.compat.sable.SableRotor.init(dev.radarfcs.block.GunBearingBlockEntity::physicsStepAll);
        // раскол постройки Sable: собранные пушки CBC на отколовшейся части едут вместе со станком, а не пропадают
        if (dev.radarfcs.compat.Mods.SABLE) {
            dev.radarfcs.compat.sable.SableCannonSplit.register();
            // сборка пушки CBC на постройке не должна «откалывать» саму постройку (и терять суперклей)
            dev.radarfcs.compat.sable.SableHeatRoot.register();
        }
        // правка рикошета CBC (миксины): включилась ли - в журнал при запуске сервера
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStartedEvent.class, e -> dev.radarfcs.compat.Ricochet.logStatus());
        NeoForge.EVENT_BUS.addListener(ShotObserver::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(ShotObserver::onLevelTick);
        // после ShotObserver: снаряд своей пушки уже помечен вычислителем, здесь - только точка запуска чужих
        NeoForge.EVENT_BUS.addListener(dev.radarfcs.fcs.ProjectileTracking::onEntityJoin);
        // радарный линк в руке: ПКМ по аппаратуре - работа предмета (выбор, установка), а не блока (экран, назначение цели)
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class, e -> {
            if (e.getItemStack().getItem() instanceof dev.radarfcs.item.RadarLinkItem
                    && (dev.radarfcs.link.LinkKind.at(e.getLevel(), e.getPos()) != null
                    || e.getLevel().getBlockState(e.getPos()).getBlock() instanceof dev.radarfcs.block.RadarLinkBlock)) {
                e.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
            }
            // камера в руке по радарному линку или по камере в сети - настроить предмет на сеть
            if (e.getItemStack().getItem() instanceof dev.radarfcs.item.CameraItem
                    && dev.radarfcs.item.CameraItem.tunableNetwork(e.getLevel(), e.getPos()) != null) {
                e.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
            }
            if (e.getItemStack().getItem() instanceof dev.radarfcs.item.GunLinkItem
                    && (dev.radarfcs.block.GunLinkBlockEntity.isGunPart(e.getLevel().getBlockEntity(e.getPos()))
                    || e.getLevel().getBlockState(e.getPos()).getBlock() instanceof dev.radarfcs.block.GunLinkBlock)) {
                e.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            ShotObserver.clear();
            dev.radarfcs.fcs.ProjectileTracking.clear();
            dev.radarfcs.fcs.InterceptSpread.clear();
            IffRegistry.clear();
            dev.radarfcs.fcs.FcsControl.clearClaims();
            dev.radarfcs.link.LinkRegistry.clear();
            dev.radarfcs.link.GunLinks.clear();
            dev.radarfcs.dock.DockingRegistry.clear();
            dev.radarfcs.compat.DockingPorts.clear();
            dev.radarfcs.dock.DockHold.clear();
            dev.radarfcs.link.CameraViews.clear();
        });
        // дальние камеры: просмотр грузит территорию у камеры, мобы у неё не исчезают «без игрока рядом»
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,
                e -> dev.radarfcs.link.CameraViews.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.MobDespawnEvent.class, e -> {
            if (dev.radarfcs.link.CameraViews.nearView(e.getEntity().level(), e.getEntity().position())) {
                e.setResult(net.neoforged.neoforge.event.entity.living.MobDespawnEvent.Result.DENY);
            }
        });
        NeoForge.EVENT_BUS.addListener(dev.radarfcs.compat.DockingPorts::onLevelTick);
        NeoForge.EVENT_BUS.addListener(dev.radarfcs.compat.DockingPorts::onLevelTickEnd);
        // носы ракет CBC Enchanced Shells: наведение ракет в полёте
        if (dev.radarfcs.compat.Mods.ENHANCED_SHELLS) dev.radarfcs.compat.rocket.RocketGuidance.init();
        // стыковочный контроллер: связь с портом Simulated инструментальным пистолетом Flight Control
        if (dev.radarfcs.compat.Mods.FLIGHT_CONTROL) {
            dev.radarfcs.compat.flight.DockingToolLink.init();
            // подсветка связей стыковочного контроллера с пистолетом Flight Control в руке - только на клиенте
            if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class,
                        dev.radarfcs.compat.flight.DockingToolClient::onTick);
                NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderLevelStageEvent.class,
                        dev.radarfcs.compat.flight.DockingToolClient::onRender);
            }
        }
    }
}

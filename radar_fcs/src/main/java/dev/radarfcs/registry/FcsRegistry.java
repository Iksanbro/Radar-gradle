package dev.radarfcs.registry;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.api.stress.BlockStressValues;
import dev.radarfcs.FcsConfig;
import dev.radarfcs.FcsMod;
import dev.radarfcs.block.AimControllerBlock;
import dev.radarfcs.block.AimControllerBlockEntity;
import dev.radarfcs.block.FireControlBlock;
import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.block.IffTransponderBlock;
import dev.radarfcs.block.IffTransponderBlockEntity;
import dev.radarfcs.block.MemoryBlock;
import dev.radarfcs.block.MemoryBlockEntity;
import dev.radarfcs.block.RadarMonitorBlock;
import dev.radarfcs.block.RadarMonitorBlockEntity;
import dev.radarfcs.block.RadarLinkBlock;
import dev.radarfcs.block.RadarLinkBlockEntity;
import dev.radarfcs.item.RadarLinkItem;
import dev.radarfcs.compat.FcsDisplaySource;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FcsRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(FcsMod.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FcsMod.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, FcsMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FcsMod.MODID);
    public static final DeferredRegister<DisplaySource> DISPLAY_SOURCES =
            DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, FcsMod.MODID);
    public static final net.neoforged.neoforge.registries.DeferredRegister.DataComponents DATA_COMPONENTS =
            net.neoforged.neoforge.registries.DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, FcsMod.MODID);
    /** Топливо жидкостного ракетного заряда (в предмете). */
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>,
            net.minecraft.core.component.DataComponentType<net.neoforged.neoforge.fluids.SimpleFluidContent>> ROCKET_FUEL =
            DATA_COMPONENTS.registerComponentType("rocket_fuel", b -> b.persistent(net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC)
                    .networkSynchronized(net.neoforged.neoforge.fluids.SimpleFluidContent.STREAM_CODEC));
    /** Особые рецепты (копирование настроек носов ракет - только с CBC Enchanced Shells). */
    public static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, FcsMod.MODID);

    public static final DeferredBlock<FireControlBlock> FIRE_CONTROL = BLOCKS.register("fire_control_computer",
            () -> new FireControlBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(3.5f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(s -> s.getValue(FireControlBlock.ENGAGED) ? 7 : 3)));
    public static final DeferredBlock<IffTransponderBlock> IFF_TRANSPONDER = BLOCKS.register("iff_transponder",
            () -> new IffTransponderBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(2.5f).requiresCorrectToolForDrops().sound(SoundType.COPPER).lightLevel(s -> 5)));

    public static final DeferredBlock<RadarMonitorBlock> RADAR_MONITOR = BLOCKS.register("radar_monitor",
            () -> new RadarMonitorBlock(metal(MapColor.COLOR_BLACK, 2.0f).lightLevel(s -> 6)));

    // контроллеры наводки: горизонтальной (поворот станка) и вертикальной (наклон ствола)
    public static final DeferredBlock<AimControllerBlock> YAW_CONTROLLER = BLOCKS.register("yaw_controller",
            () -> new AimControllerBlock(metal(MapColor.STONE, 2.5f).noOcclusion(), false));
    public static final DeferredBlock<AimControllerBlock> PITCH_CONTROLLER = BLOCKS.register("pitch_controller",
            () -> new AimControllerBlock(metal(MapColor.STONE, 2.5f).noOcclusion(), true));

    public static final DeferredBlock<RadarLinkBlock> RADAR_LINK = BLOCKS.register("radar_link",
            () -> new RadarLinkBlock(metal(MapColor.COLOR_LIGHT_BLUE, 1.5f).noOcclusion().lightLevel(s -> 4)));

    /** Мост сети: передатчики разных радарных сетей на его гранях объединяют эти сети. */
    public static final DeferredBlock<dev.radarfcs.block.NetworkBridgeBlock> NETWORK_BRIDGE = BLOCKS.register("network_bridge",
            () -> new dev.radarfcs.block.NetworkBridgeBlock(metal(MapColor.COLOR_LIGHT_BLUE, 2.5f)));

    public static final DeferredBlock<MemoryBlock> MEMORY = BLOCKS.register("memory_block",
            () -> new MemoryBlock(metal(MapColor.TERRACOTTA_BROWN, 2.5f).lightLevel(s -> s.getValue(MemoryBlock.POWERED) ? 5 : 0)));

    public static final DeferredBlock<dev.radarfcs.block.CameraBlock> CAMERA = BLOCKS.register("camera",
            () -> new dev.radarfcs.block.CameraBlock(metal(MapColor.COLOR_GRAY, 1.5f).noOcclusion()));
    /** Камера-целеуказатель: через неё назначают цели сети, пушками не управляют. */
    public static final DeferredBlock<dev.radarfcs.block.DesignatorCameraBlock> DESIGNATOR_CAMERA = BLOCKS.register("designator_camera",
            () -> new dev.radarfcs.block.DesignatorCameraBlock(metal(MapColor.COLOR_GREEN, 1.5f).noOcclusion()));
    public static final DeferredBlock<dev.radarfcs.block.CameraMonitorBlock> CAMERA_MONITOR = BLOCKS.register("camera_monitor",
            () -> new dev.radarfcs.block.CameraMonitorBlock(metal(MapColor.COLOR_BLACK, 2.5f).lightLevel(s -> 6)));

    public static final DeferredBlock<dev.radarfcs.block.SightBlock> SIGHT = BLOCKS.register("sight",
            () -> new dev.radarfcs.block.SightBlock(metal(MapColor.COLOR_GRAY, 2.0f).noOcclusion()
                    .lightLevel(s -> s.getValue(dev.radarfcs.block.SightBlock.FIRING) ? 7 : 0)));
    public static final DeferredBlock<dev.radarfcs.block.GunLinkBlock> GUN_LINK = BLOCKS.register("gun_link",
            () -> new dev.radarfcs.block.GunLinkBlock(metal(MapColor.COLOR_ORANGE, 1.5f).noOcclusion().lightLevel(s -> 4)));

    /** Привод орудия: при Simulated - вал насквозь и выходная шестерня, иначе - вход сзади, выход валом спереди. */
    public static final DeferredBlock<dev.radarfcs.block.GunDriveBlock> GUN_DRIVE = BLOCKS.register("gun_drive",
            () -> dev.radarfcs.compat.Mods.SIMULATED
                    ? dev.radarfcs.compat.sim.SimGunDrives.block(metal(MapColor.COLOR_ORANGE, 3.0f).noOcclusion())
                    : new dev.radarfcs.block.GunDriveBlock(metal(MapColor.COLOR_ORANGE, 3.0f).noOcclusion()));
    /**
     * Привод орудия с выходом валом (вход с одной стороны, выход с другой - как привод 1.4). Регистрируется всегда (без
     * Aeronautics таков и основной привод), в творческой вкладке и в рецептах перекрафта - только с Aeronautics.
     */
    public static final DeferredBlock<dev.radarfcs.block.GunDriveInlineBlock> GUN_DRIVE_INLINE = BLOCKS.register("gun_drive_inline",
            () -> new dev.radarfcs.block.GunDriveInlineBlock(metal(MapColor.COLOR_ORANGE, 3.0f).noOcclusion()));

    public static final DeferredItem<BlockItem> FIRE_CONTROL_ITEM = ITEMS.registerSimpleBlockItem(FIRE_CONTROL);
    public static final DeferredItem<dev.radarfcs.item.CameraItem> CAMERA_ITEM = ITEMS.register("camera",
            () -> new dev.radarfcs.item.CameraItem(CAMERA.get(), new net.minecraft.world.item.Item.Properties()));
    public static final DeferredItem<dev.radarfcs.item.CameraItem> DESIGNATOR_CAMERA_ITEM = ITEMS.register("designator_camera",
            () -> new dev.radarfcs.item.CameraItem(DESIGNATOR_CAMERA.get(), new net.minecraft.world.item.Item.Properties()));
    public static final DeferredItem<BlockItem> CAMERA_MONITOR_ITEM = ITEMS.registerSimpleBlockItem(CAMERA_MONITOR);
    public static final DeferredItem<BlockItem> MEMORY_ITEM = ITEMS.registerSimpleBlockItem(MEMORY);
    public static final DeferredItem<BlockItem> NETWORK_BRIDGE_ITEM = ITEMS.registerSimpleBlockItem(NETWORK_BRIDGE);
    public static final DeferredItem<BlockItem> YAW_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(YAW_CONTROLLER);
    public static final DeferredItem<BlockItem> PITCH_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(PITCH_CONTROLLER);
    public static final DeferredItem<RadarLinkItem> RADAR_LINK_ITEM = ITEMS.register("radar_link",
            () -> new RadarLinkItem(RADAR_LINK.get(), new net.minecraft.world.item.Item.Properties()));
    public static final DeferredItem<BlockItem> GUN_DRIVE_ITEM = ITEMS.registerSimpleBlockItem(GUN_DRIVE);
    public static final DeferredItem<BlockItem> GUN_DRIVE_INLINE_ITEM = ITEMS.registerSimpleBlockItem(GUN_DRIVE_INLINE);
    public static final DeferredItem<BlockItem> SIGHT_ITEM = ITEMS.registerSimpleBlockItem(SIGHT);
    public static final DeferredItem<dev.radarfcs.item.GunLinkItem> GUN_LINK_ITEM = ITEMS.register("gun_link",
            () -> new dev.radarfcs.item.GunLinkItem(GUN_LINK.get(), new net.minecraft.world.item.Item.Properties()));
    public static final DeferredItem<BlockItem> IFF_TRANSPONDER_ITEM = ITEMS.registerSimpleBlockItem(IFF_TRANSPONDER);
    public static final DeferredItem<dev.radarfcs.item.LaserDesignatorItem> LASER_DESIGNATOR = ITEMS.register("laser_designator",
            () -> new dev.radarfcs.item.LaserDesignatorItem(new net.minecraft.world.item.Item.Properties()));
    public static final DeferredItem<BlockItem> RADAR_MONITOR_ITEM = ITEMS.registerSimpleBlockItem(RADAR_MONITOR);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FireControlBlockEntity>> FIRE_CONTROL_BE =
            BLOCK_ENTITIES.register("fire_control_computer",
                    () -> BlockEntityType.Builder.of(FireControlBlockEntity::new, FIRE_CONTROL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IffTransponderBlockEntity>> IFF_BE =
            BLOCK_ENTITIES.register("iff_transponder",
                    () -> BlockEntityType.Builder.of(IffTransponderBlockEntity::new, IFF_TRANSPONDER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RadarMonitorBlockEntity>> RADAR_MONITOR_BE =
            BLOCK_ENTITIES.register("radar_monitor",
                    () -> BlockEntityType.Builder.of(RadarMonitorBlockEntity::new, RADAR_MONITOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AimControllerBlockEntity>> AIM_CONTROLLER_BE =
            BLOCK_ENTITIES.register("aim_controller", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new AimControllerBlockEntity(FcsRegistry.AIM_CONTROLLER_BE.get(), pos, state),
                    YAW_CONTROLLER.get(), PITCH_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RadarLinkBlockEntity>> RADAR_LINK_BE =
            BLOCK_ENTITIES.register("radar_link",
                    () -> BlockEntityType.Builder.of(RadarLinkBlockEntity::new, RADAR_LINK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MemoryBlockEntity>> MEMORY_BE =
            BLOCK_ENTITIES.register("memory_block",
                    () -> BlockEntityType.Builder.of(MemoryBlockEntity::new, MEMORY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.radarfcs.block.NetworkBridgeBlockEntity>> NETWORK_BRIDGE_BE =
            BLOCK_ENTITIES.register("network_bridge",
                    () -> BlockEntityType.Builder.of(dev.radarfcs.block.NetworkBridgeBlockEntity::new, NETWORK_BRIDGE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.radarfcs.block.CameraBlockEntity>> CAMERA_BE =
            BLOCK_ENTITIES.register("camera",
                    () -> BlockEntityType.Builder.of(dev.radarfcs.block.CameraBlockEntity::new, CAMERA.get(), DESIGNATOR_CAMERA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.radarfcs.block.CameraMonitorBlockEntity>> CAMERA_MONITOR_BE =
            BLOCK_ENTITIES.register("camera_monitor",
                    () -> BlockEntityType.Builder.of(dev.radarfcs.block.CameraMonitorBlockEntity::new, CAMERA_MONITOR.get()).build(null));


    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.radarfcs.block.GunDriveBlockEntity>> GUN_DRIVE_BE =
            BLOCK_ENTITIES.register("gun_drive", () -> BlockEntityType.Builder.of(
                    (pos, state) -> dev.radarfcs.compat.Mods.SIMULATED
                            ? dev.radarfcs.compat.sim.SimGunDrives.blockEntity(FcsRegistry.GUN_DRIVE_BE.get(), pos, state)
                            : new dev.radarfcs.block.GunDriveBlockEntity(FcsRegistry.GUN_DRIVE_BE.get(), pos, state),
                    GUN_DRIVE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.radarfcs.block.GunDriveBlockEntity>> GUN_DRIVE_INLINE_BE =
            BLOCK_ENTITIES.register("gun_drive_inline", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new dev.radarfcs.block.GunDriveBlockEntity(FcsRegistry.GUN_DRIVE_INLINE_BE.get(), pos, state),
                    GUN_DRIVE_INLINE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.radarfcs.block.SightBlockEntity>> SIGHT_BE =
            BLOCK_ENTITIES.register("sight",
                    () -> BlockEntityType.Builder.of(dev.radarfcs.block.SightBlockEntity::new, SIGHT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.radarfcs.block.GunLinkBlockEntity>> GUN_LINK_BE =
            BLOCK_ENTITIES.register("gun_link",
                    () -> BlockEntityType.Builder.of(dev.radarfcs.block.GunLinkBlockEntity::new, GUN_LINK.get()).build(null));

    public static final DeferredHolder<DisplaySource, FcsDisplaySource> FCS_DISPLAY_SOURCE =
            DISPLAY_SOURCES.register("fire_control", FcsDisplaySource::new);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.radar_fcs"))
                    .icon(() -> new ItemStack(FIRE_CONTROL_ITEM.get()))
                    .displayItems((params, out) -> {
                        out.accept(FIRE_CONTROL_ITEM.get());
                        out.accept(MEMORY_ITEM.get());
                        out.accept(RADAR_LINK_ITEM.get());
                        out.accept(NETWORK_BRIDGE_ITEM.get());
                        out.accept(YAW_CONTROLLER_ITEM.get());
                        out.accept(PITCH_CONTROLLER_ITEM.get());
                        out.accept(IFF_TRANSPONDER_ITEM.get());
                        out.accept(RADAR_MONITOR_ITEM.get());
                        out.accept(CAMERA_ITEM.get());
                        out.accept(DESIGNATOR_CAMERA_ITEM.get());
                        out.accept(CAMERA_MONITOR_ITEM.get());
                        out.accept(LASER_DESIGNATOR.get());
                        out.accept(GUN_DRIVE_ITEM.get());
                        if (dev.radarfcs.compat.Mods.SIMULATED) out.accept(GUN_DRIVE_INLINE_ITEM.get());
                        if (dev.radarfcs.compat.Mods.SIMULATED) out.accept(dev.radarfcs.block.GunBearings.ITEM.get());
                        out.accept(SIGHT_ITEM.get());
                        out.accept(GUN_LINK_ITEM.get());
                        if (dev.radarfcs.compat.Mods.FLIGHT_CONTROL) {
                            out.accept(dev.radarfcs.compat.flight.FlightBridge.ITEM.get());
                            out.accept(dev.radarfcs.block.DockingBlocks.ITEM.get());
                            out.accept(dev.radarfcs.block.DockingBlocks.BEACON_ITEM.get());
                        }
                        if (dev.radarfcs.compat.Mods.ENHANCED_SHELLS) {
                            out.accept(dev.radarfcs.compat.rocket.RocketNoses.HEAT_ITEM.get());
                            out.accept(dev.radarfcs.compat.rocket.RocketNoses.NET_ITEM.get());
                            out.accept(dev.radarfcs.compat.rocket.RocketNoses.LIQUID_ITEM.get());
                        }
                    })
                    .build());

    public static void register(IEventBus bus) {
        // мост автопилота - только с Create: Flight Control
        if (dev.radarfcs.compat.Mods.FLIGHT_CONTROL) {
            dev.radarfcs.compat.flight.FlightBridge.register();
            dev.radarfcs.block.DockingBlocks.register();                    // стыковочный контроллер - тоже только с FC
        }
        // подшипник орудия - только с Create Aeronautics (Simulated)
        if (dev.radarfcs.compat.Mods.SIMULATED) dev.radarfcs.block.GunBearings.register();
        // носы ракет - только с CBC Enchanced Shells
        if (dev.radarfcs.compat.Mods.ENHANCED_SHELLS) dev.radarfcs.compat.rocket.RocketNoses.register();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        DISPLAY_SOURCES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
        DATA_COMPONENTS.register(bus);
    }

    /** Приём электричества (FE) блоками мода. */
    public static void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        var cap = net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK;
        event.registerBlockEntity(cap, FIRE_CONTROL_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(cap, MEMORY_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(cap, RADAR_MONITOR_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(cap, IFF_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(cap, CAMERA_MONITOR_BE.get(), (be, side) -> be.energy());
        // жидкостный ракетный заряд: помпа и трубы (блок), дозатор и вёдра (предмет)
        if (dev.radarfcs.compat.Mods.ENHANCED_SHELLS) {
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                    dev.radarfcs.compat.rocket.RocketNoses.LIQUID_BE.get(), (be, side) -> be.tank());
            event.registerItem(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM,
                    (stack, ctx) -> new dev.radarfcs.compat.rocket.LiquidChargeItem.Handler(stack),
                    dev.radarfcs.compat.rocket.RocketNoses.LIQUID_ITEM.get());
        }
    }

    private static BlockBehaviour.Properties metal(MapColor color, float strength) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(strength).requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    /** Привязки к API Create после регистрации: источник Display Link, нагрузка на кинетику. */
    public static void bindCreate() {
        DisplaySource.BY_BLOCK.add(FIRE_CONTROL.get(), FCS_DISPLAY_SOURCE.get());
        BlockStressValues.IMPACTS.register(YAW_CONTROLLER.get(), () -> FcsConfig.safe(FcsConfig.CONTROLLER_STRESS));
        BlockStressValues.IMPACTS.register(PITCH_CONTROLLER.get(), () -> FcsConfig.safe(FcsConfig.CONTROLLER_STRESS));
        BlockStressValues.IMPACTS.register(GUN_DRIVE.get(), () -> FcsConfig.safe(FcsConfig.CONTROLLER_STRESS));
        BlockStressValues.IMPACTS.register(GUN_DRIVE_INLINE.get(), () -> FcsConfig.safe(FcsConfig.CONTROLLER_STRESS));
        // подшипник орудия, как поворотный подшипник Aeronautics, нагрузки на сеть не даёт
    }

    private FcsRegistry() {}
}

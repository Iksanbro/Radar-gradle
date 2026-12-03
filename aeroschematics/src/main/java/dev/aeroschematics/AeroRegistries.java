package dev.aeroschematics;

import dev.aeroschematics.ship.ShipData;
import dev.aeroschematics.ship.ShipSchematicItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AeroRegistries {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AeroSchematics.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(net.minecraft.core.registries.Registries.DATA_COMPONENT_TYPE, AeroSchematics.MOD_ID);

    /** The ship a filled ship schematic holds. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ShipData>> SHIP = COMPONENTS.registerComponentType("ship",
            builder -> builder.persistent(ShipData.CODEC).networkSynchronized(ShipData.STREAM_CODEC));

    public static final DeferredItem<ShipSchematicItem> SHIP_SCHEMATIC = ITEMS.registerItem("ship_schematic", ShipSchematicItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    private AeroRegistries() {
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(SHIP_SCHEMATIC.get());
            }
        });
    }
}

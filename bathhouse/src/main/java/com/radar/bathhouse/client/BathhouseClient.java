package com.radar.bathhouse.client;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModItems;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** The part of the mod that only a game client loads. */
@Mod(value = Bathhouse.MOD_ID, dist = Dist.CLIENT)
public final class BathhouseClient {
    private static final int PLAIN_WATER = 0x3F76E4;

    public BathhouseClient(IEventBus modBus) {
        modBus.addListener(BathhouseClient::setup);
        modBus.addListener(BathhouseClient::blockColors);
    }

    private static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(ModItems.LADLE.get(), Bathhouse.id("filled"),
                    (stack, level, entity, seed) -> LadleItem.water(stack) <= 0 ? 0.0F : LadleItem.isHot(stack) ? 1.0F : 0.5F);
            ItemProperties.register(ModItems.BATH_BROOM.get(), Bathhouse.id("soaked"),
                    (stack, level, entity, seed) -> BathBroomItem.soaked(stack) > 0 ? 1.0F : 0.0F);
        });
    }

    /** Water in barrels and basins has the colour of the biome. */
    private static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level != null && pos != null ? BiomeColors.getAverageWaterColor(level, pos) : PLAIN_WATER,
                ModBlocks.WATER_BARREL.get(), ModBlocks.WOODEN_BASIN.get(), ModBlocks.COPPER_BASIN.get());
    }
}

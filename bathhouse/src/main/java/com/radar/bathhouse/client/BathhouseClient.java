package com.radar.bathhouse.client;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.registry.ModItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** The part of the mod that only a game client loads. */
@Mod(value = Bathhouse.MOD_ID, dist = Dist.CLIENT)
public final class BathhouseClient {
    public BathhouseClient(IEventBus modBus) {
        modBus.addListener(BathhouseClient::setup);
    }

    private static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(ModItems.LADLE.get(), Bathhouse.id("filled"),
                (stack, level, entity, seed) -> LadleItem.water(stack) <= 0 ? 0.0F : LadleItem.isHot(stack) ? 1.0F : 0.5F));
    }
}

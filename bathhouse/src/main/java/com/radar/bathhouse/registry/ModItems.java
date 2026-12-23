package com.radar.bathhouse.registry;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.item.BathToolItem;
import com.radar.bathhouse.item.HandThermometerItem;
import com.radar.bathhouse.item.LadleItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Bathhouse.MOD_ID);

    static {
        for (DeferredBlock<?> block : ModBlocks.BLOCKS.getEntries().stream()
                .map(holder -> (DeferredBlock<?>) holder).toList()) {
            ITEMS.registerSimpleBlockItem(block);
        }
    }

    public static final DeferredItem<LadleItem> LADLE = ITEMS.register("ladle",
            () -> new LadleItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BathBroomItem> BATH_BROOM = ITEMS.register("bath_broom",
            () -> new BathBroomItem(new Item.Properties().durability(64)));
    /** Coarse scrubbing mitt for the mist hall. */
    public static final DeferredItem<BathToolItem> SCRUB_MITT = ITEMS.register("scrub_mitt",
            () -> new BathToolItem(new Item.Properties().durability(96), BathType.MIST, null,
                    SoundEvents.WOOL_HIT, ParticleTypes.BUBBLE_POP));

    public static final DeferredItem<HandThermometerItem> HAND_THERMOMETER = ITEMS.register("hand_thermometer",
            () -> new HandThermometerItem(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}

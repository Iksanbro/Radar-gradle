package com.radar.bathhouse.client;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.client.ponder.BathPonders;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.item.HandThermometerItem;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.network.CluesPayload;
import com.radar.bathhouse.network.ReadingPayload;
import com.radar.bathhouse.registry.ModBlockEntities;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.registry.ModParticles;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The part of the mod that only a game client loads. */
@Mod(value = Bathhouse.MOD_ID, dist = Dist.CLIENT)
public final class BathhouseClient {
    private static final int PLAIN_WATER = 0x3F76E4;

    public BathhouseClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        modBus.addListener(BathhouseClient::setup);
        modBus.addListener(BathhouseClient::blockColors);
        modBus.addListener(BathhouseClient::particles);
        modBus.addListener(BathhouseClient::renderers);
        NeoForge.EVENT_BUS.addListener(RoomAir::tick);
        NeoForge.EVENT_BUS.addListener(RoomAir::fog);
        NeoForge.EVENT_BUS.addListener(RoomAir::fogColor);
        NeoForge.EVENT_BUS.addListener(ReadingLabels::render);
        NeoForge.EVENT_BUS.addListener(ClueLabels::render);
        ReadingPayload.receiveWith(ReadingLabels::show);
        CluesPayload.receiveWith(ClueLabels::show);
    }

    private static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.SMOKE.get(), HazeParticle::smoke);
        event.registerSpriteSet(ModParticles.STEAM.get(), HazeParticle::steam);
        event.registerSpriteSet(ModParticles.WISP.get(), HazeParticle::wisp);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.BATH_GAUGE.get(), GaugeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BATH_BOARD.get(), BoardRenderer::new);
    }

    private static void setup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded("ponder")) {
            BathPonders.register();
        }
        event.enqueueWork(() -> {
            ItemProperties.register(ModItems.LADLE.get(), Bathhouse.id("filled"),
                    (stack, level, entity, seed) -> LadleItem.water(stack) <= 0 ? 0.0F : LadleItem.isHot(stack) ? 1.0F : 0.5F);
            ItemProperties.register(ModItems.BATH_BROOM.get(), Bathhouse.id("soaked"),
                    (stack, level, entity, seed) -> BathBroomItem.soaked(stack) > 0 ? 1.0F : 0.0F);
            ItemProperties.register(ModItems.HAND_THERMOMETER.get(), Bathhouse.id("reading"),
                    (stack, level, entity, seed) -> HandThermometerItem.column(stack) / 10.0F);
        });
    }

    /** Water in barrels and basins has the colour of the biome. */
    private static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level != null && pos != null ? BiomeColors.getAverageWaterColor(level, pos) : PLAIN_WATER,
                ModBlocks.WATER_BARREL.get(), ModBlocks.WOODEN_BASIN.get(), ModBlocks.COPPER_BASIN.get());
    }
}

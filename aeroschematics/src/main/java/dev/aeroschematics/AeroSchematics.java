package dev.aeroschematics;

import com.mojang.logging.LogUtils;
import dev.aeroschematics.config.AeroConfig;
import dev.aeroschematics.nbt.AeroSanitizer;
import dev.aeroschematics.place.FreedPlots;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

@Mod(AeroSchematics.MOD_ID)
public final class AeroSchematics {
    public static final String MOD_ID = "aeroschematics";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AeroSchematics(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, AeroConfig.SPEC);
        modBus.addListener(ModConfigEvent.Loading.class, e -> AeroSanitizer.reload());
        modBus.addListener(ModConfigEvent.Reloading.class, e -> AeroSanitizer.reload());
        AeroRegistries.register(modBus);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            dev.aeroschematics.ship.client.ShipSchematicClient.register(modBus);
        }
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient() && dev.aeroschematics.gametest.ClientRepro.enabled()) {
            dev.aeroschematics.gametest.ClientReproClient.register();
        }
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Pre.class, e -> {
            if (e.getLevel() instanceof ServerLevel level) {
                FreedPlots.watch(level);
            }
        });
    }
}

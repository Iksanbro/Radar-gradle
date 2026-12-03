package dev.aeroschematics.gametest;

import com.simibubi.create.content.schematics.SchematicExport;
import com.simibubi.create.foundation.utility.CreatePaths;
import dev.aeroschematics.AeroSchematics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of {@link ClientRepro}: creates a flat creative world, starts the test, saves when asked, quits. */
public final class ClientReproClient {
    private static int stage;
    private static int ticks;

    private ClientReproClient() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        try {
            switch (stage) {
                case 0 -> {
                    if (mc.screen instanceof TitleScreen) {
                        AeroSchematics.LOGGER.info("[client repro] creating world");
                        mc.createWorldOpenFlows().createFreshLevel("repro" + System.currentTimeMillis(),
                                new LevelSettings("repro", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                                new WorldOptions(0L, false, false),
                                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                                mc.screen);
                        stage = 1;
                    }
                }
                case 1 -> {
                    if (mc.player != null && mc.level != null && mc.screen == null) {
                        stage = 2;
                        ticks = 0;
                    }
                }
                case 2 -> {
                    if (ticks == 40) {
                        // Ship Schematic client smoke test: filled item model and placement outline.
                        mc.player.connection.sendCommand("give @s aeroschematics:ship_schematic[aeroschematics:ship={id:[I;1,2,3,4],name:\"Preview\","
                                + "blocks:42,structures:1,size_x:5,size_y:4,size_z:7,facing:0}]");
                        mc.player.setXRot(50);
                    }
                    if (ticks == 80) {
                        net.minecraft.client.Screenshot.grab(mc.gameDirectory, "ship_preview.png", mc.getMainRenderTarget(),
                                message -> AeroSchematics.LOGGER.info("[client repro] screenshot: {}", message.getString()));
                    }
                    if (ticks > 100) {
                        String name = GameTestRegistry.getAllTestFunctions().stream().map(TestFunction::testName)
                                .filter(n -> n.contains("clientsaved")).findFirst().orElse(null);
                        AeroSchematics.LOGGER.info("[client repro] running test {} at {}", name, mc.player.blockPosition());
                        mc.player.connection.sendCommand("test run " + name);
                        stage = 3;
                        ticks = 0;
                    }
                }
                case 3 -> {
                    BlockPos[] box = ClientRepro.SAVE_REQUEST.getAndSet(null);
                    if (box != null) {
                        // Exactly what SchematicAndQuillHandler.saveSchematic does.
                        SchematicExport.SchematicExportResult result = SchematicExport.saveSchematic(CreatePaths.SCHEMATICS_DIR,
                                "client_repro_" + System.nanoTime() + ".nbt", false, mc.level, box[0], box[1]);
                        AeroSchematics.LOGGER.info("[client repro] client saved {} -> {}", box, result == null ? null : result.file());
                        ClientRepro.SAVED_FILE.set(result == null ? "FAILED" : result.file().toAbsolutePath().toString());
                    }
                    String verdict = ClientRepro.RESULT.get();
                    if (verdict != null || ticks > 20 * 240) {
                        AeroSchematics.LOGGER.info("[client repro] RESULT: {}", verdict == null ? "TIMEOUT" : verdict);
                        stage = 4;
                        mc.stop();
                    }
                }
                default -> {
                }
            }
        } catch (RuntimeException e) {
            AeroSchematics.LOGGER.error("[client repro] harness failed", e);
            ClientRepro.RESULT.set("HARNESS ERROR " + e);
            stage = 4;
            mc.stop();
        }
    }
}

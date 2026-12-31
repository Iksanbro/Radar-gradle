package com.radar.bathhouse.client.ponder;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModItems;
import java.util.List;
import net.createmod.ponder.api.registration.MultiTagBuilder;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

/**
 * The teaching scenes: hold W over an item of the mod to see how it is used. This class is only loaded when Ponder is
 * there; the stages are written by tools/gen_ponder.py.
 */
public final class BathPonders implements PonderPlugin {
    private static final List<ItemLike> FIREBOXES = List.of(ModBlocks.STEEL_FIREBOX, ModBlocks.CAST_IRON_FIREBOX, ModBlocks.BRICK_FIREBOX);
    private static final List<ItemLike> PARTS = List.of(ModBlocks.ASH_PIT, ModBlocks.CLOSED_HEATER, ModBlocks.OPEN_HEATER, ModBlocks.BOILER);
    private static final List<ItemLike> EXTRAS = List.of(ModBlocks.STOVE_CLADDING, ModBlocks.DAMPER, ModBlocks.WATER_TANK, ModBlocks.FUEL_TUNNEL);
    private static final List<ItemLike> FLUES = List.of(ModBlocks.CHIMNEY, ModBlocks.STOVE_PIPE);
    /** Everything that decides whether a bath is heated white, gray or black. */
    private static final List<ItemLike> SMOKE = List.of(ModBlocks.BATH_GAUGE, ModBlocks.SMOKE_VENT, ModBlocks.CHIMNEY, ModBlocks.STEEL_FIREBOX,
            ModBlocks.CAST_IRON_FIREBOX, ModBlocks.BRICK_FIREBOX);
    /** What makes a room warm, or tells how warm it is. */
    private static final List<ItemLike> HEAT = List.of(ModBlocks.BATH_GAUGE, ModBlocks.BATH_BOARD, ModBlocks.STEEL_FIREBOX, ModBlocks.CAST_IRON_FIREBOX,
            ModBlocks.BRICK_FIREBOX, ModBlocks.HEATING_ELEMENT);
    private static final List<ItemLike> VESSELS = List.of(ModBlocks.WATER_BARREL, ModBlocks.WOODEN_BASIN, ModBlocks.COPPER_BASIN);
    private static final List<ItemLike> BASIN = List.of(ModBlocks.PLUNGE_WALL_WOOD, ModBlocks.PLUNGE_WALL_COMPOSITE, ModBlocks.PLUNGE_WALL_TILE,
            ModBlocks.PLUNGE_THERMOMETER);

    public static void register() {
        PonderIndex.addPlugin(new BathPonders());
    }

    @Override
    public String getModId() {
        return Bathhouse.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> byId) {
        PonderSceneRegistrationHelper<ItemLike> scenes = byId.withKeyFunction(BathPonders::id);
        scenes.forComponents(FIREBOXES).addStoryBoard("stove", StoveScenes::stove).addStoryBoard("stove_parts", StoveScenes::extras);
        scenes.forComponents(PARTS).addStoryBoard("stove", StoveScenes::stove);
        scenes.forComponents(EXTRAS).addStoryBoard("stove_parts", StoveScenes::extras);
        scenes.forComponents(ModBlocks.HEATING_ELEMENT).addStoryBoard("electric", StoveScenes::electric);
        scenes.forComponents(ModBlocks.OPEN_HEATER).addStoryBoard("outer_heater", StoveScenes::outerHeater);
        scenes.forComponents(FLUES).addStoryBoard("flue", StoveScenes::flue);
        scenes.forComponents(ModBlocks.STOVE_PIPE).addStoryBoard("outer_heater", StoveScenes::outerHeater);

        scenes.forComponents(ModBlocks.BATH_GAUGE).addStoryBoard("room", RoomScenes::room).addStoryBoard("two_baths", RoomScenes::twoBaths)
                .addStoryBoard("room", RoomScenes::levels);
        scenes.forComponents(ModBlocks.CLOSED_HEATER, ModBlocks.OPEN_HEATER).addStoryBoard("two_baths", RoomScenes::twoBaths);
        scenes.forComponents(ModBlocks.BATH_GAUGE, ModBlocks.BATH_BOARD).addStoryBoard("board", RoomScenes::board);
        scenes.forComponents(HEAT).addStoryBoard("insulation", RoomScenes::insulation);
        scenes.forComponents(SMOKE).addStoryBoard("smoke", RoomScenes::smoke).addStoryBoard("gray", RoomScenes::gray).addStoryBoard("black", RoomScenes::black);
        scenes.forComponents(ModItems.LADLE, ModBlocks.CLOSED_HEATER, ModBlocks.OPEN_HEATER).addStoryBoard("steam", RoomScenes::steam);
        scenes.forComponents(VESSELS).addStoryBoard("steam", RoomScenes::steam).addStoryBoard("broom", RoomScenes::broom);
        scenes.forComponents(ModItems.BATH_BROOM).addStoryBoard("broom", RoomScenes::broom);
        scenes.forComponents(ModBlocks.STEAM_GENERATOR, ModBlocks.BOILER, ModBlocks.WARM_LOUNGER, ModItems.SCRUB_MITT).addStoryBoard("mist", RoomScenes::mist);
        scenes.forComponents(ModItems.HAND_THERMOMETER).addStoryBoard("steam", RoomScenes::thermometer).addStoryBoard("insulation", RoomScenes::insulation);

        scenes.forComponents(BASIN).addStoryBoard("plunge_cold", PlungeScenes::cold).addStoryBoard("plunge_hot", PlungeScenes::hot);
        scenes.forComponents(ModBlocks.PLUNGE_CHILLER).addStoryBoard("plunge_cold", PlungeScenes::cold);
        scenes.forComponents(ModBlocks.PLUNGE_STOVE, ModBlocks.PLUNGE_BENCH, ModBlocks.SAWDUST).addStoryBoard("plunge_hot", PlungeScenes::hot);
        scenes.forComponents(ModBlocks.SAWDUST).addStoryBoard("insulation", RoomScenes::insulation);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> byId) {
        PonderTagRegistrationHelper<ItemLike> tags = byId.withKeyFunction(BathPonders::id);
        tag(tags, "stoves", ModBlocks.BRICK_FIREBOX, "Stoves and Flues", "Fireboxes, heaters, flues and all the rest a stove is built of",
                List.of(FIREBOXES, List.of(ModBlocks.HEATING_ELEMENT), PARTS, EXTRAS, FLUES));
        tag(tags, "baths", ModBlocks.BATH_GAUGE, "Baths", "The steam room, its instruments, and what one does in it",
                List.of(List.of(ModBlocks.BATH_GAUGE, ModBlocks.BATH_BOARD, ModBlocks.SMOKE_VENT, ModBlocks.STEAM_GENERATOR, ModBlocks.WARM_LOUNGER), VESSELS,
                        List.of(ModItems.LADLE, ModItems.BATH_BROOM, ModItems.SCRUB_MITT, ModItems.HAND_THERMOMETER)));
        tag(tags, "plunges", ModBlocks.PLUNGE_THERMOMETER, "Plunges", "Cold and hot water, and warm sawdust",
                List.of(BASIN, List.of(ModBlocks.PLUNGE_CHILLER, ModBlocks.PLUNGE_STOVE, ModBlocks.PLUNGE_BENCH, ModBlocks.SAWDUST)));
    }

    private static void tag(PonderTagRegistrationHelper<ItemLike> tags, String id, ItemLike icon, String title, String description,
                            List<List<ItemLike>> members) {
        tags.registerTag(id).addToIndex().item(icon, true, false).title(title).description(description).register();
        MultiTagBuilder.Tag<ItemLike> tag = tags.addToTag(ResourceLocation.fromNamespaceAndPath(Bathhouse.MOD_ID, id));
        members.forEach(items -> items.forEach(tag::add));
    }

    private static ResourceLocation id(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem());
    }
}

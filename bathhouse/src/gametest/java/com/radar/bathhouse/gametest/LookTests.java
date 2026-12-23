package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.FIREBOX;
import static com.radar.bathhouse.gametest.TestWorld.GAUGE;
import static com.radar.bathhouse.gametest.TestWorld.basin;
import static com.radar.bathhouse.gametest.TestWorld.expect;
import static com.radar.bathhouse.gametest.TestWorld.gauge;
import static com.radar.bathhouse.gametest.TestWorld.shell;
import static com.radar.bathhouse.gametest.TestWorld.stove;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.block.SmokeVentBlock;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.RoomScanner;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.plunge.PlungeChillerBlock;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeMaterial;
import com.radar.bathhouse.plunge.PlungeThermometerBlock;
import com.radar.bathhouse.plunge.SawdustBlock;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModEffects;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StoveLook;
import com.radar.bathhouse.stove.StovePartBlock;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** How the blocks fit in with what is around them, and whether there is a picture for everything that can be seen. */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class LookTests {

    // ------------------------------------------------------------------------------------------------ stove

    @GameTest(template = EMPTY)
    public static void partsTakeTheLookOfTheFirebox(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        helper.setBlock(FIREBOX.north(), ModBlocks.FUEL_TUNNEL.get());
        BlockPos[] parts = {FIREBOX.below(), FIREBOX.above(), FIREBOX.north()};
        stove.refresh();
        for (BlockPos part : parts) {
            helper.assertBlockProperty(part, StovePartBlock.LOOK, StoveLook.BRICK);
        }

        // Another firebox in the same place: a builder's, so the parts change at once. A click with a part in hand builds,
        // without sneaking, though the ash pit answers clicks itself.
        helper.setBlock(FIREBOX, Blocks.AIR);
        Bot bot = Bot.join(helper, new BlockPos(2, 2, 2));
        bot.hold(new ItemStack(ModBlocks.CAST_IRON_FIREBOX.get()));
        bot.click(helper, FIREBOX.below(), Direction.UP);
        helper.assertBlockPresent(ModBlocks.CAST_IRON_FIREBOX.get(), FIREBOX);
        helper.assertBlockProperty(FIREBOX.below(), StovePartBlock.LOOK, StoveLook.CAST_IRON);
        helper.assertBlockProperty(FIREBOX.above(), StovePartBlock.LOOK, StoveLook.CAST_IRON);

        // A part added to a finished stove looks right from the first moment and turns like the firebox.
        helper.setBlock(FIREBOX.above(), Blocks.AIR);
        bot.hold(new ItemStack(ModBlocks.CLOSED_HEATER.get()));
        bot.click(helper, FIREBOX, Direction.UP);
        helper.assertBlockPresent(ModBlocks.CLOSED_HEATER.get(), FIREBOX.above());
        helper.assertBlockProperty(FIREBOX.above(), StovePartBlock.LOOK, StoveLook.CAST_IRON);
        expect(helper, helper.getBlockState(FIREBOX.above()).getValue(StovePartBlock.FACING)
                == helper.getBlockState(FIREBOX).getValue(StovePartBlock.FACING), "the heater faces the way the firebox does");
        bot.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void chimneyFitsItsSurroundings(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, null, false);
        Bot bot = Bot.join(helper, new BlockPos(2, 2, 2));
        bot.hold(new ItemStack(ModBlocks.CHIMNEY.get(), 8));
        BlockPos inCeiling = new BlockPos(FIREBOX.getX(), 5, FIREBOX.getZ());
        helper.setBlock(inCeiling, Blocks.AIR);
        for (int y = FIREBOX.getY(); y <= 5; y++) {
            bot.click(helper, new BlockPos(FIREBOX.getX(), y, FIREBOX.getZ()), Direction.UP);
        }
        chimney(helper, inCeiling.below(), false, false);
        chimney(helper, inCeiling, true, false);
        chimney(helper, inCeiling.above(), false, true);
        BlockPos abs = helper.absolutePos(inCeiling);
        expect(helper, helper.getBlockState(inCeiling).isCollisionShapeFullBlock(helper.getLevel(), abs), "built in it fills the hole in the ceiling");

        helper.setBlock(inCeiling.above(), Blocks.AIR);
        helper.setBlock(inCeiling.north(), Blocks.AIR);
        chimney(helper, inCeiling, true, false); // three sides hold it
        helper.setBlock(inCeiling.south(), Blocks.AIR);
        chimney(helper, inCeiling, false, true);
        helper.setBlock(inCeiling.south(), Blocks.OAK_PLANKS);
        helper.setBlock(inCeiling.north(), Blocks.OAK_PLANKS);
        chimney(helper, inCeiling, true, false);

        // In a wall it is held from both sides, above and below; standing before a wall it is just a pillar.
        BlockPos inWall = new BlockPos(3, 3, 5);
        helper.setBlock(inWall, Blocks.AIR);
        bot.click(helper, inWall.below(), Direction.UP);
        chimney(helper, inWall, true, false);
        bot.click(helper, new BlockPos(2, 1, 4), Direction.UP);
        chimney(helper, new BlockPos(2, 2, 4), false, true);
        bot.leave();
        helper.succeed();
    }

    private static void chimney(GameTestHelper helper, BlockPos pos, boolean builtIn, boolean top) {
        BlockState state = helper.getBlockState(pos);
        expect(helper, state.is(ModBlocks.CHIMNEY.get()) && state.getValue(ChimneyBlock.BUILT_IN) == builtIn && state.getValue(ChimneyBlock.TOP) == top,
                "chimney at " + pos.toShortString() + " should be built_in=" + builtIn + " top=" + top + ", is " + state);
    }

    /** The chimney opening in the ceiling makes a bath "gray" whatever shape the block takes. */
    @GameTest(template = EMPTY)
    public static void builtInChimneyStillDrawsTheSmoke(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        stove.refresh();
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.reassess();
        expect(helper, gauge.assessment().variant() == SmokeVariant.BLACK, "without any chimney the bath is black: " + gauge.assessment().variant());
        BlockPos hole = new BlockPos(2, 5, 2);
        helper.setBlock(hole, ModBlocks.CHIMNEY.get());
        helper.setBlock(hole.above(), ModBlocks.CHIMNEY.get()); // its neighbour changes: the one in the ceiling takes its shape
        chimney(helper, hole, true, false);
        RoomScan scan = RoomScanner.scan(helper.getLevel(), helper.absolutePos(GAUGE), 300);
        expect(helper, scan.enclosed() && scan.draftFlues().equals(List.of(helper.absolutePos(hole))), "the room is closed and has a flue: " + scan.draftFlues());
        gauge.rescan();
        gauge.reassess();
        expect(helper, gauge.assessment().variant() == SmokeVariant.GRAY, "with a chimney in the ceiling it is gray: " + gauge.assessment().variant());
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ devices

    @GameTest(template = EMPTY)
    public static void ventAndChillerFaceTheBuilder(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        Bot bot = Bot.join(helper, new BlockPos(3, 2, 3));
        BlockPos ceiling = new BlockPos(3, 5, 3);
        BlockPos wall = new BlockPos(3, 3, 1);
        helper.setBlock(ceiling, Blocks.AIR);
        helper.setBlock(wall, Blocks.AIR);
        bot.hold(new ItemStack(ModBlocks.SMOKE_VENT.get(), 2));
        bot.click(helper, ceiling.west(), Direction.EAST);
        helper.assertBlockProperty(ceiling, SmokeVentBlock.FACING, Direction.DOWN);
        bot.click(helper, wall.above(), Direction.DOWN);
        helper.assertBlockProperty(wall, SmokeVentBlock.FACING, Direction.SOUTH);

        BlockState vent = helper.getBlockState(wall);
        expect(helper, vent.rotate(helper.getLevel(), helper.absolutePos(wall), Rotation.CLOCKWISE_90).getValue(SmokeVentBlock.FACING) == Direction.WEST
                && vent.mirror(Mirror.LEFT_RIGHT).getValue(SmokeVentBlock.FACING) == Direction.NORTH, "it turns with its building");
        BlockPos abs = helper.absolutePos(wall);
        expect(helper, vent.getLightBlock(helper.getLevel(), abs) == 15, "a closed window lets no light in");
        bot.hold(ItemStack.EMPTY);
        bot.click(helper, wall, Direction.SOUTH);
        vent = helper.getBlockState(wall);
        expect(helper, vent.getValue(SmokeVentBlock.OPEN) && vent.getValue(SmokeVentBlock.FACING) == Direction.SOUTH
                && vent.getLightBlock(helper.getLevel(), abs) == 0, "an open one does");

        bot.hold(new ItemStack(ModBlocks.PLUNGE_CHILLER.get()));
        bot.click(helper, new BlockPos(3, 1, 2), Direction.UP);
        helper.assertBlockProperty(new BlockPos(3, 2, 2), PlungeChillerBlock.FACING, Direction.SOUTH);
        bot.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void needlesFollowTheTemperature(GameTestHelper helper) {
        expect(helper, Climate.needle(3, 7, 52.6, 15.0) == 3 && Climate.needle(4, 7, 52.6, 15.0) == 4, "between two marks the needle stays where it is");
        expect(helper, Climate.needle(3, 7, 54.5, 15.0) == 4 && Climate.needle(4, 7, 50.0, 15.0) == 3, "and moves on when the value does");
        expect(helper, Climate.needle(0, 7, -40.0, 15.0) == 0 && Climate.needle(2, 7, 500.0, 15.0) == 7, "it ends at the last mark");

        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.HEATING_ELEMENT.get(), false, ModBlocks.OPEN_HEATER.get(), false);
        BathGaugeBlockEntity gauge = gauge(helper);
        helper.setBlock(GAUGE.west(), ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.SOUTH));
        TestWorld.everyTick(helper, tick -> gauge.mainGauge().setClimate(90.0, 10.0, 0.0));
        helper.runAfterDelay(65, () -> {
            BathGaugeBlockEntity spare = helper.getBlockEntity(GAUGE.west());
            for (BathGaugeBlockEntity one : new BathGaugeBlockEntity[]{gauge, spare}) { // each second the air cools a little before it is shown
                expect(helper, Math.abs(one.reading().temperature() - 90) <= 3 && Math.abs(one.reading().humidity() - 10) <= 2, "the dials show the air: " + one.reading());
            }
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ plunge

    @GameTest(template = EMPTY)
    public static void thermometerFitsItsWall(GameTestHelper helper) {
        BlockPos thermometer = basin(helper, 2, 2, ModBlocks.PLUNGE_WALL_TILE.get());
        TestWorld.fill(helper, 2, 2, false);
        helper.setBlock(thermometer, Blocks.AIR);
        Bot bot = Bot.join(helper, new BlockPos(5, 4, 2));
        bot.hold(new ItemStack(ModBlocks.PLUNGE_THERMOMETER.get()));
        bot.click(helper, thermometer.below(), Direction.UP);
        helper.assertBlockProperty(thermometer, PlungeThermometerBlock.WALL, PlungeMaterial.TILE);
        for (BlockPos side : new BlockPos[]{thermometer.north(), thermometer.south(), thermometer.below(), thermometer.above()}) {
            helper.setBlock(side, ModBlocks.PLUNGE_WALL_COMPOSITE.get());
        }
        helper.assertBlockProperty(thermometer, PlungeThermometerBlock.WALL, PlungeMaterial.COMPOSITE);
        helper.setBlock(thermometer.above(), Blocks.AIR);

        PlungeControllerBlockEntity plunge = helper.getBlockEntity(thermometer);
        TestWorld.everyTick(helper, tick -> plunge.setTemperature(tick < 40 ? 8.0 : 40.0));
        helper.runAfterDelay(35, () -> helper.assertBlockProperty(thermometer, PlungeThermometerBlock.HEAT, 1));
        helper.runAfterDelay(75, () -> {
            helper.assertBlockProperty(thermometer, PlungeThermometerBlock.HEAT, 5);
            helper.assertBlockProperty(thermometer, PlungeThermometerBlock.WALL, PlungeMaterial.COMPOSITE);
            bot.leave();
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void sawdustKnowsWhatLiesOnIt(GameTestHelper helper) {
        BlockPos lower = new BlockPos(3, 2, 3);
        helper.setBlock(lower.below(), Blocks.STONE);
        Bot bot = Bot.join(helper, new BlockPos(1, 2, 1));
        bot.hold(new ItemStack(ModBlocks.SAWDUST.get(), 3));
        bot.click(helper, lower.below(), Direction.UP);
        helper.assertBlockProperty(lower, SawdustBlock.COVERED, false);
        bot.click(helper, lower, Direction.UP);
        helper.assertBlockProperty(lower, SawdustBlock.COVERED, true);
        helper.assertBlockProperty(lower.above(), SawdustBlock.COVERED, false);
        helper.setBlock(lower.above(), Blocks.AIR);
        helper.assertBlockProperty(lower, SawdustBlock.COVERED, false);
        bot.leave();
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ pictures

    /** Every state of every block has exactly one model (or a set of parts), every model its textures, every item and effect its icon. */
    @GameTest(template = EMPTY)
    public static void everythingHasAPicture(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        Map<String, Boolean> models = new HashMap<>();
        for (var holder : ModBlocks.BLOCKS.getEntries()) {
            String id = holder.getId().getPath();
            JsonObject json = read("blockstates/" + id + ".json");
            if (json == null) {
                missing.add("blockstates/" + id);
                continue;
            }
            for (BlockState state : holder.get().getStateDefinition().getPossibleStates()) {
                List<String> used = modelsOf(json, state);
                if (used.isEmpty()) {
                    missing.add("model of " + state);
                }
                used.forEach(model -> checkModel(model, models, missing));
            }
        }
        for (var holder : ModItems.ITEMS.getEntries()) {
            checkModel(Bathhouse.MOD_ID + ":item/" + holder.getId().getPath(), models, missing);
        }
        for (var holder : ModEffects.EFFECTS.getEntries()) {
            if (!exists("textures/mob_effect/" + holder.getId().getPath() + ".png")) {
                missing.add("icon of " + holder.getId());
            }
        }
        expect(helper, missing.isEmpty(), missing.size() + " missing: " + missing.subList(0, Math.min(10, missing.size())));
        expect(helper, models.size() > 60, "the check has looked at all models, not only at " + models.size());
        helper.succeed();
    }

    /** Both languages have the same texts, and every block, item, effect and tooltip has its own. */
    @GameTest(template = EMPTY)
    public static void everythingHasAName(GameTestHelper helper) {
        JsonObject russian = read("lang/ru_ru.json");
        JsonObject english = read("lang/en_us.json");
        Set<String> different = new TreeSet<>(russian.keySet());
        different.removeAll(english.keySet());
        Set<String> onlyEnglish = new TreeSet<>(english.keySet());
        onlyEnglish.removeAll(russian.keySet());
        different.addAll(onlyEnglish);
        expect(helper, different.isEmpty(), "in one language only: " + different);
        List<String> missing = new ArrayList<>();
        List<Block> blocks = new ArrayList<>();
        ModBlocks.BLOCKS.getEntries().forEach(holder -> blocks.add(holder.get()));
        blocks.stream().map(Block::getDescriptionId).filter(key -> !russian.has(key)).forEach(missing::add);
        ModItems.ITEMS.getEntries().stream().map(holder -> holder.get().getDescriptionId()).filter(key -> !russian.has(key)).forEach(missing::add);
        ModEffects.EFFECTS.getEntries().stream().map(holder -> holder.get().getDescriptionId()).filter(key -> !russian.has(key)).forEach(missing::add);
        expect(helper, missing.isEmpty(), "without a name: " + missing);
        for (String key : russian.keySet()) {
            int args = placeholders(russian.get(key).getAsString());
            expect(helper, args == placeholders(english.get(key).getAsString()), "different numbers of arguments in " + key);
        }
        helper.succeed();
    }

    private static int placeholders(String text) {
        return text.replace("%%", "").split("%(\\d+\\$)?[sd]", -1).length - 1;
    }

    private static List<String> modelsOf(JsonObject json, BlockState state) {
        List<String> models = new ArrayList<>();
        if (json.has("variants")) {
            for (Map.Entry<String, JsonElement> variant : json.getAsJsonObject("variants").entrySet()) {
                if (matches(variant.getKey(), state)) {
                    if (!models.isEmpty()) {
                        return List.of(); // two variants for one state: the game would refuse the file
                    }
                    addModels(variant.getValue(), models);
                }
            }
        } else {
            for (JsonElement part : json.getAsJsonArray("multipart")) {
                JsonObject object = part.getAsJsonObject();
                if (!object.has("when") || object.getAsJsonObject("when").entrySet().stream()
                        .allMatch(e -> has(state, e.getKey(), e.getValue().getAsString()))) {
                    addModels(object.get("apply"), models);
                }
            }
        }
        return models;
    }

    private static void addModels(JsonElement variant, List<String> models) {
        if (variant instanceof JsonArray choices) {
            choices.forEach(choice -> addModels(choice, models));
        } else {
            models.add(variant.getAsJsonObject().get("model").getAsString());
        }
    }

    private static boolean matches(String key, BlockState state) {
        if (key.isEmpty()) {
            return true;
        }
        for (String condition : key.split(",")) {
            int split = condition.indexOf('=');
            if (!has(state, condition.substring(0, split), condition.substring(split + 1))) {
                return false;
            }
        }
        return true;
    }

    /** A property the block does not have is a mistake in the file, not just another state. */
    private static boolean has(BlockState state, String name, String values) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        if (property == null) {
            throw new IllegalStateException(state.getBlock() + " has no property " + name);
        }
        String actual = valueName(state, property);
        for (String value : values.split("\\|")) {
            if (property.getValue(value).isEmpty()) {
                throw new IllegalStateException(state.getBlock() + ": " + name + " cannot be " + value);
            }
            if (value.equals(actual)) {
                return true;
            }
        }
        return false;
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static void checkModel(String id, Map<String, Boolean> seen, List<String> missing) {
        ResourceLocation location = ResourceLocation.parse(id);
        if (!location.getNamespace().equals(Bathhouse.MOD_ID) || seen.putIfAbsent(id, true) != null) {
            return;
        }
        JsonObject json = read("models/" + location.getPath() + ".json");
        if (json == null) {
            missing.add("model " + id);
            return;
        }
        checkModel(id, json, seen, missing);
        if (json.has("base")) { // one model for the hand, another for the inventory
            checkModel(id + " in the hand", json.getAsJsonObject("base"), seen, missing);
            json.getAsJsonObject("perspectives").entrySet().forEach(view -> checkModel(id + " in " + view.getKey(), view.getValue().getAsJsonObject(), seen, missing));
        }
    }

    private static void checkModel(String id, JsonObject json, Map<String, Boolean> seen, List<String> missing) {
        if (json.has("parent")) {
            checkModel(json.get("parent").getAsString(), seen, missing);
        }
        Set<String> names = new TreeSet<>();
        if (json.has("textures")) {
            for (Map.Entry<String, JsonElement> texture : json.getAsJsonObject("textures").entrySet()) {
                names.add(texture.getKey());
                String value = texture.getValue().getAsString();
                if (value.startsWith(Bathhouse.MOD_ID + ":") && !exists("textures/" + value.substring(Bathhouse.MOD_ID.length() + 1) + ".png")) {
                    missing.add("texture " + value + " of " + id);
                }
            }
        }
        if (json.has("elements")) {
            List<Side> sides = new ArrayList<>();
            for (JsonElement element : json.getAsJsonArray("elements")) {
                checkElement(id, element.getAsJsonObject(), names, missing);
                Side.collect(element.getAsJsonObject(), sides);
            }
            for (int i = 0; i < sides.size(); i++) {
                for (int j = 0; j < i; j++) {
                    if (sides.get(i).flickersWith(sides.get(j))) {
                        missing.add("one side in the same place as another: " + sides.get(i) + " and " + sides.get(j) + " of " + id);
                    }
                }
            }
        }
        if (json.has("overrides")) {
            json.getAsJsonArray("overrides").forEach(override -> checkModel(override.getAsJsonObject().get("model").getAsString(), seen, missing));
        }
    }

    /** One mistake in one part, and the game shows a purple cube instead of the whole model. */
    private static void checkElement(String id, JsonObject element, Set<String> textures, List<String> missing) {
        JsonObject faces = element.getAsJsonObject("faces");
        if (faces.isEmpty() || faces.size() > 6) {
            missing.add("sides of a part of " + id);
        }
        for (Map.Entry<String, JsonElement> face : faces.entrySet()) {
            JsonObject side = face.getValue().getAsJsonObject();
            String texture = side.get("texture").getAsString().substring(1);
            if (!textures.contains(texture)) {
                missing.add("texture #" + texture + " of " + id);
            }
            if (Direction.byName(face.getKey()) == null) {
                missing.add("side " + face.getKey() + " of " + id);
            }
            for (JsonElement uv : side.getAsJsonArray("uv")) {
                if (uv.getAsFloat() < 0.0F || uv.getAsFloat() > 16.0F) {
                    missing.add("place in the texture, " + uv + ", of " + id);
                }
            }
        }
        for (String corner : new String[]{"from", "to"}) {
            for (JsonElement at : element.getAsJsonArray(corner)) {
                if (at.getAsFloat() < -16.0F || at.getAsFloat() > 32.0F) {
                    missing.add("place of a part, " + at + ", of " + id);
                }
            }
        }
        if (element.has("rotation")) {
            float angle = Math.abs(element.getAsJsonObject("rotation").get("angle").getAsFloat());
            if (angle != 0.0F && angle != 22.5F && angle != 45.0F) {
                missing.add("turn of a part by " + angle + " of " + id);
            }
        }
    }

    /** One side of a straight part of a model: a rectangle in a plane. a and b are the two axes along the plane. */
    private record Side(Direction direction, String texture, float plane, float a0, float b0, float a1, float b1, float[] uv, int rotation) {
        /** Overlaps smaller than this, in pixels, nobody sees. */
        private static final float SEEN = 0.3F;

        static void collect(JsonObject element, List<Side> out) {
            if (element.has("rotation")) {
                return;
            }
            float[] from = floats(element.getAsJsonArray("from"));
            float[] to = floats(element.getAsJsonArray("to"));
            for (Map.Entry<String, JsonElement> face : element.getAsJsonObject("faces").entrySet()) {
                Direction direction = Direction.byName(face.getKey());
                JsonObject side = face.getValue().getAsJsonObject();
                int across = direction.getAxis().ordinal();
                int a = across == 0 ? 2 : 0;
                int b = across == 1 ? 2 : 1;
                out.add(new Side(direction, side.get("texture").getAsString(), (direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? to : from)[across],
                        from[a], from[b], to[a], to[b], floats(side.getAsJsonArray("uv")), side.has("rotation") ? side.get("rotation").getAsInt() / 90 : 0));
            }
        }

        private static float[] floats(com.google.gson.JsonArray array) {
            float[] out = new float[array.size()];
            for (int i = 0; i < out.length; i++) {
                out[i] = array.get(i).getAsFloat();
            }
            return out;
        }

        /** The place in the texture that is shown at (a, b), the way the game lays it out. */
        private float[] at(float a, float b) {
            float s = (a - a0) / (a1 - a0);
            float t = (b - b0) / (b1 - b0);
            switch (direction) { // s along the picture, t down it
                case NORTH, EAST -> {
                    s = 1 - s;
                    t = 1 - t;
                }
                case SOUTH, WEST, DOWN -> t = 1 - t;
                default -> {
                }
            }
            float u = 0;
            float v = 0;
            float[] weight = {(1 - s) * (1 - t), (1 - s) * t, s * t, s * (1 - t)};
            for (int corner = 0; corner < 4; corner++) {
                int turned = (corner + rotation) % 4;
                u += weight[corner] * uv[turned < 2 ? 0 : 2];
                v += weight[corner] * uv[turned == 0 || turned == 3 ? 1 : 3];
            }
            return new float[]{u, v};
        }

        /** Two sides in one plane that show different pixels: the game cannot decide which one is in front. */
        boolean flickersWith(Side other) {
            if (direction != other.direction || Math.abs(plane - other.plane) > 0.01F) {
                return false;
            }
            float left = Math.max(a0, other.a0);
            float right = Math.min(a1, other.a1);
            float low = Math.max(b0, other.b0);
            float high = Math.min(b1, other.b1);
            if (right - left < SEEN || high - low < SEEN) {
                return false;
            }
            if (!texture.equals(other.texture)) {
                return true;
            }
            for (float a : new float[]{left, right}) {
                for (float b : new float[]{low, high}) {
                    float[] mine = at(a, b);
                    float[] theirs = other.at(a, b);
                    if (Math.abs(mine[0] - theirs[0]) > 0.05F || Math.abs(mine[1] - theirs[1]) > 0.05F) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public String toString() {
            return direction + " " + texture + " at " + plane + ", " + a0 + ".." + a1 + " x " + b0 + ".." + b1;
        }
    }

    private static boolean exists(String path) {
        return Bathhouse.class.getResource("/assets/" + Bathhouse.MOD_ID + "/" + path) != null;
    }

    private static JsonObject read(String path) {
        try (InputStream in = Bathhouse.class.getResourceAsStream("/assets/" + Bathhouse.MOD_ID + "/" + path)) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}

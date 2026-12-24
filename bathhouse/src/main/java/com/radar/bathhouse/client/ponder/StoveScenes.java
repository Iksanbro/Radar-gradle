package com.radar.bathhouse.client.ponder;

import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StoveLook;
import com.radar.bathhouse.stove.StovePartBlock;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Stoves and flues. */
final class StoveScenes {
    static void stove(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "stove", "Building a Stove", 0, 5).begin(0.9F, -0.3F);
        BlockPos ash = s.at(2, 1, 2);
        BlockPos firebox = s.at(2, 2, 2);
        BlockPos chamber = s.at(2, 3, 2);

        s.show(ash).tell(s.side(ash), "A stove is a column of blocks. At the bottom goes the ash pit: without it the fire burns poorly.");

        s.next().set(ash, StovePartBlock.LOOK, StoveLook.STEEL).set(firebox, ModBlocks.STEEL_FIREBOX.get().defaultBlockState()).show(firebox);
        s.tell(s.side(firebox), "On it goes the firebox, the heart of the stove: steel, cast iron or brick.");
        s.idle(30).set(ash, StovePartBlock.LOOK, StoveLook.CAST_IRON).swap(firebox, ModBlocks.CAST_IRON_FIREBOX.get().defaultBlockState());
        s.idle(30).set(ash, StovePartBlock.LOOK, StoveLook.BRICK).swap(firebox, ModBlocks.BRICK_FIREBOX.get().defaultBlockState());

        s.next().show(chamber).tell(s.side(chamber), "The block on the firebox sets the heat. An inner heater keeps the room at about 72 degrees, right for a Steam Lodge.");
        s.next().swap(chamber, part(ModBlocks.OPEN_HEATER.get(), StoveLook.BRICK));
        s.tell(s.side(chamber), "An outer heater keeps it at about 97 degrees. An Ember Room is that hot.");
        s.next().swap(chamber, part(ModBlocks.BOILER.get(), StoveLook.BRICK));
        s.tell(s.side(chamber), "And a boiler keeps it at about 45 degrees and makes steam by itself, as a Mist Hall needs it.");

        s.next().swap(chamber, part(ModBlocks.CLOSED_HEATER.get(), StoveLook.BRICK)).idle(10).click(s.top(chamber), Items.SMOOTH_BASALT);
        s.set(chamber, StovePartBlock.ACTIVE, true);
        s.tell(s.side(chamber), "Fill the heater with stones. Basalt and blackstone are the best. Sneak to put in the whole stack.");

        s.next().show(s.at(2, 4, 2), s.at(2, 5, 2), s.at(2, 6, 2));
        s.tell(s.side(s.at(2, 5, 2)), "Chimney blocks take the smoke outside.");

        s.next().click(s.front(firebox).add(0, 0.4, 0), Items.OAK_LOG).burn(firebox, s.at(2, 6, 2));
        s.tell(s.side(firebox), "Put in any fuel, and the fire lights by itself.");

        s.next().click(s.front(ash).add(0, 0.4, 0), Items.BONE_MEAL);
        s.tell(s.side(ash), "Now and then take out the ash with a bare hand: it is bone meal. A full ash pit chokes the fire.");
        s.end();
    }

    static void extras(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "stove_parts", "Stove Extras", 0, 5).begin(0.9F, -0.3F);
        BlockPos firebox = s.at(2, 2, 2);
        BlockPos damper = s.at(2, 4, 2);
        BlockPos tank = s.at(2, 5, 2);
        BlockState upright = Script.flue(ModBlocks.CHIMNEY.get(), true, true);
        s.set(damper, upright).set(tank, upright).burn(firebox, s.at(2, 6, 2));
        s.show(s.box(2, 1, 2, 2, 6, 2), Direction.DOWN);

        s.show(s.box(2, 1, 3, 2, 3, 3), Direction.NORTH).show(s.box(3, 1, 2, 3, 3, 2), Direction.WEST).show(s.box(1, 1, 2, 1, 3, 2), Direction.EAST);
        s.tell(s.side(s.at(1, 3, 2)), "Soapstone cladding beside the firebox and the heater stores the heat and makes it softer. Up to 8 blocks count.");

        s.next().build(damper).idle(5).burnOut(firebox).idle(20);
        s.click(s.top(damper), 30);
        s.idle(12).set(damper, StovePartBlock.ACTIVE, false);
        s.tell(s.side(damper), "A damper sits in the flue. Shut it when the wood has burnt down, and the stove stays warm for longer.");

        s.next().light(firebox).blow("smoke", s.front(firebox).add(0, 0.35, -0.1), Script.around(ParticleTypes.LARGE_SMOKE, 0.2, 0.1, 0.05, 0.03), 0.6F);
        s.warn(s.front(firebox), "Shut over a burning fire, it lets the smoke and the fumes out into the room!");

        s.next().calm("smoke").set(damper, StovePartBlock.ACTIVE, true).burn(firebox, s.at(2, 6, 2));
        s.idle(10).build(tank).idle(10).click(s.top(tank), Items.WATER_BUCKET);
        s.set(tank, StovePartBlock.ACTIVE, true);
        s.tell(s.side(tank), "The smoke warms the water in a tank. Hot water makes light steam, and no stone cracks from it.");

        s.next().show(s.box(0, 1, 1, 4, 3, 1), Direction.SOUTH).click(s.front(s.at(2, 2, 1)).add(0, 0.4, 0), Items.OAK_LOG);
        s.tell(s.front(s.at(2, 2, 1)), "A fuel tunnel before the door goes through the wall. The stove is fed from the next room, and the bath stays clean.");
        s.end();
    }

    static void electric(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "electric", "Electric Stove", 0, 5).begin(1.2F, 0);
        BlockPos element = s.at(2, 1, 2);
        BlockPos heater = s.at(2, 2, 2);
        BlockPos lever = s.at(1, 1, 2);
        s.show(element).tell(s.side(element), "A heating element takes the place of the firebox. It needs no ash pit, no fuel and no chimney.");
        s.next().show(heater).tell(s.side(heater), "With an outer heater on top it keeps the room at about 97 degrees.");
        s.next().show(lever).idle(5).power(lever).set(element, FireboxBlock.LIT, true);
        s.blow("heat", s.top(heater), Script.around(ParticleTypes.SMALL_FLAME, 0.3, 0.02, 0.3, 0.01), 0.1F);
        s.tell(s.top(lever), "It runs on redstone: the stronger the signal, the hotter it gets.");
        s.tell(s.side(heater), "It is weaker than a wood fire. Give a large room two of them.");
        s.end();
    }

    static void flue(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "flue", "Leading the Smoke Out", 0, 5).begin(0.9F, -0.3F);
        BlockPos firebox = s.at(3, 2, 2);
        BlockPos bend = s.at(3, 4, 2);
        BlockPos middle = s.at(2, 4, 2);
        BlockPos turn = s.at(1, 4, 2);
        BlockPos riser = s.at(1, 5, 2);
        BlockPos end = s.at(1, 6, 2);
        s.show(s.box(3, 1, 2, 3, 3, 2), Direction.DOWN);

        ChimneyBlock chimney = ModBlocks.CHIMNEY.get();
        ChimneyBlock pipe = ModBlocks.STOVE_PIPE.get();
        s.set(bend, Script.flue(chimney, false, true)).show(bend);
        s.tell(s.side(bend), "Flue blocks standing on each other or on a stove join by themselves.");

        s.next().click(s.side(bend), chimney);
        s.set(bend, Script.flue(chimney, false, true, Direction.WEST));
        s.set(middle, Script.flue(chimney, false, false, Direction.EAST)).show(util.select().position(middle), Direction.EAST);
        s.tell(s.side(middle), "Put a block against the side of the flue, and it goes that way. Sneak, and they stay apart.");
        s.idle(20).set(middle, Script.flue(chimney, false, false, Direction.EAST, Direction.WEST)).show(util.select().position(turn), Direction.EAST);
        s.show(riser, end);

        s.next().burn(firebox, end);
        s.tell(s.side(riser), "For every block sideways the flue has to rise by one, or the stove draws poorly.");

        s.next();
        for (BlockPos pos : new BlockPos[]{bend, middle, turn, riser, end}) {
            steel(s, pos);
            s.idle(3);
        }
        s.tell(s.side(riser), "A steel pipe does the same, only it is thinner.");

        Selection old = s.box(1, 4, 2, 3, 6, 2);
        Selection side = s.box(2, 2, 2, 2, 6, 2);
        s.next().burnOut(firebox).hide(old, Direction.UP).clear(old);
        s.set(s.at(2, 2, 2), Script.flue(pipe, true, false, Direction.EAST));
        for (int y = 3; y <= 6; y++) {
            s.set(s.at(2, y, 2), Script.flue(pipe, y < 6, true));
        }
        s.show(side, Direction.EAST).burn(firebox, s.at(2, 6, 2));
        s.tell(s.side(s.at(2, 2, 2)), "A flue may also leave at the side or the back: of the firebox, or of the heater on it.");

        s.next();
        s.warn(s.top(s.at(2, 6, 2)), "The end has to be open, and outside. A flue that ends in the bath fills it with smoke.");
        s.end();
    }

    static void outerHeater(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "outer_heater", "Stones in the Next Room", 0, 7).begin(0.9F, 0);
        BlockPos firebox = s.at(5, 2, 3);
        BlockPos heater = s.at(1, 2, 3);
        BlockPos gauge = s.at(0, 2, 4);
        s.set(heater, StovePartBlock.PIPED, false);
        s.show(s.box(5, 1, 3, 5, 2, 3), Direction.DOWN).show(s.box(3, 1, 4, 3, 3, 5).add(s.box(3, 1, 3, 3, 1, 3)).add(s.box(3, 3, 3, 3, 3, 3)).add(s.box(0, 1, 5, 2, 3, 5)), Direction.DOWN);
        s.show(s.box(1, 1, 3, 1, 2, 3).add(util.select().position(gauge)), Direction.DOWN);
        s.tell(s.side(heater), "An outer heater need not stand on a firebox. Here the fire burns on the other side of the wall.");

        s.next().show(util.select().position(4, 2, 3), Direction.EAST).show(util.select().position(3, 2, 3), Direction.EAST).show(util.select().position(2, 2, 3), Direction.EAST);
        s.aside().tell(s.top(s.at(2, 2, 3)).add(0, -0.3, 0), "A steel pipe leads from the side or the back of the firebox to the heater.");

        s.next().set(heater, StovePartBlock.PIPED, true).show(s.at(1, 3, 3), s.at(1, 4, 3), s.at(1, 5, 3));
        s.tell(s.side(s.at(1, 4, 3)), "From the heater the flue goes on: the smoke still has to get outside.");

        s.next().click(s.front(firebox).add(0, 0.4, 0), Items.OAK_LOG).burn(firebox, s.at(1, 5, 3)).reading(gauge, 96, 9, 0, 0);
        s.tell(s.side(heater), "The stones and the bath get hot, while the wood and the ash stay next door.");
        s.aside().tell(s.top(s.at(4, 2, 3)).add(0, -0.3, 0), "Every block of pipe before the heater takes 4% of the heat.");
        s.end();
    }

    // ------------------------------------------------------------------------------------------------

    private static BlockState part(Block block, StoveLook look) {
        return block.defaultBlockState().setValue(StovePartBlock.LOOK, look);
    }

    /** The same piece of flue, of steel. */
    private static void steel(Script s, BlockPos pos) {
        s.scene.world().modifyBlock(pos, state -> ModBlocks.STOVE_PIPE.get().withPropertiesOf(state), true);
    }

    private StoveScenes() {
    }
}

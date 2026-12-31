package com.radar.bathhouse.client.ponder;

import com.radar.bathhouse.block.ApplianceBlock;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.SmokeVentBlock;
import com.radar.bathhouse.board.BoardPage;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.plunge.SawdustBlock;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.registry.ModParticles;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StovePartBlock;
import com.radar.bathhouse.water.WaterVesselBlock;
import java.util.List;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.ParrotElement;
import net.createmod.ponder.api.element.ParrotPose;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The steam room and what one does in it. */
final class RoomScenes {
    static void room(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "room", "The Steam Room", 1, 5).begin(0.88F, -0.4F);
        BlockPos firebox = s.at(4, 2, 4);
        BlockPos heater = s.at(4, 3, 4);
        BlockPos hole = s.at(4, 4, 4);
        BlockPos gauge = s.at(2, 2, 4);
        Selection front = s.box(1, 1, 1, 4, 3, 1).add(s.box(1, 1, 2, 1, 3, 4));
        Selection roof = s.box(1, 4, 1, 4, 4, 4);
        s.set(hole, Blocks.SPRUCE_PLANKS.defaultBlockState());
        s.show(back(s, 4), Direction.DOWN).show(front, Direction.DOWN).show(roof, Direction.DOWN);
        s.tell(s.side(s.at(1, 2, 3)), "A steam room is a closed room, from 6 to 300 blocks large. Holes and open doors let the heat out.");
        s.tell(s.top(s.at(2, 4, 3)), "At least half of the walls, the floor and the ceiling must be wood. Only a Mist Hall wants stone.");

        s.next().hide(roof, Direction.UP).hide(front, Direction.UP).set(hole, chimney());
        s.show(s.box(4, 1, 4, 4, 5, 4), Direction.DOWN).show(s.box(2, 1, 2, 2, 1, 4), Direction.DOWN).burn(firebox, s.at(4, 5, 4));
        s.tell(s.side(firebox), "The stove heats the air. One wood stove is enough for a room of 6 by 6 blocks.");

        s.next().show(util.select().position(gauge), Direction.SOUTH);
        s.tell(s.side(gauge), "Hang a thermo-hygrometer on the wall. The left dial shows the temperature, the right one the humidity.");
        s.idle(20).reading(gauge, 45, 30, 0, 0).idle(40).reading(gauge, 71, 34, 0, 0);
        s.tell(s.side(gauge), "The coloured arcs are the ranges of the three baths. Heat and humidity decide which bath it is, not the stove.");

        s.next().click(s.top(gauge), 30);
        s.idle(12).mark(heater, 110);
        s.tell(s.side(heater), "Tap the glass with a right-click, and what the bath lacks lights up in the room itself. Here the air is too dry.");

        s.next().click(s.top(heater), LadleItem.filled(ModItems.LADLE.get())).steam(heater).reading(gauge, 71, 55, 0, 0);
        s.idle(15).set(gauge, BathGaugeBlock.ACTIVE, true);
        ElementLink<ParrotElement> guest = builder.special().createBirb(util.vector().of(2.5, 1.5, 3.3), ParrotPose.DancePose::new);
        s.praise(s.side(gauge), "The lamp turns green: the bath is ready. Stay for 60 seconds, and its effect lasts for 40 minutes.");

        s.next().set(gauge, BathGaugeBlock.ACTIVE, false).reading(gauge, 74, 18, 0, 0);
        builder.special().changeBirbPose(guest, ParrotPose.FacePointOfInterestPose::new);
        s.warn(s.side(gauge), "30 seconds in a hot bath that is not right, and its effects turn against you for 20 minutes.");
        s.end();
    }

    static void twoBaths(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "two_baths", "One Room, Two Baths", 1, 5).begin(0.83F, -1.0F);
        BlockPos firebox = s.at(4, 2, 4);
        BlockPos inner = s.at(4, 3, 4);
        BlockPos outer = s.at(4, 4, 4);
        BlockPos gauge = s.at(2, 2, 4);
        BlockPos vent = s.at(2, 4, 5);
        s.set(s.at(4, 5, 4), chimney()).show(back(s, 5), Direction.DOWN).show(s.box(4, 1, 4, 4, 6, 4), Direction.DOWN);
        s.show(util.select().position(gauge), Direction.SOUTH).burn(firebox, s.at(4, 6, 4));
        s.tell(s.side(gauge), "Heat and humidity make the bath, not the stove. So one room can be two different baths.");
        s.tell(s.side(outer), "Here one fire heats an inner and an outer heater. A stove for each of them does as well.");

        s.next().closeUp(gauge).idle(10).sneakClick(s.top(gauge)).reading(gauge, 41, 13, 0, 0, 95);
        s.tell(s.side(gauge), "Sneak and right-click the left dial at 95 degrees: the heat mark goes there, and all stoves of the room keep up this heat.");
        s.idle(30).reading(gauge, 70, 6, 0, 0, 95).idle(40).reading(gauge, 95, 3, 0, 0, 95);
        s.next().click(s.top(outer), LadleItem.filled(ModItems.LADLE.get())).steam(outer).reading(gauge, 95, 6, 0, 0, 95);
        s.idle(15).set(gauge, BathGaugeBlock.ACTIVE, true);
        ElementLink<ParrotElement> guest = builder.special().createBirb(util.vector().of(2.5, 1, 2.7), ParrotPose.DancePose::new);
        s.praise(s.side(gauge), "Very hot and dry, with 5 to 15% humidity: that is an Ember Room. A ladle of water is enough.");

        s.next().sneakClick(s.top(gauge)).reading(gauge, 94, 6, 0, 0, 70).idle(10);
        s.set(vent, SmokeVentBlock.OPEN, true).reading(gauge, 79, 8, 0, 0, 70).idle(20).set(gauge, BathGaugeBlock.ACTIVE, false);
        builder.special().changeBirbPose(guest, ParrotPose.FacePointOfInterestPose::new);
        s.tell(s.side(vent), "Now put the mark at 70 degrees. The room cools down by itself, and faster with an open smoke window.");
        s.idle(50).reading(gauge, 71, 9, 0, 0, 70);
        s.next().set(vent, SmokeVentBlock.OPEN, false);
        for (int humidity = 17; humidity <= 41; humidity += 8) {
            s.click(s.front(inner).add(0, 0.4, 0), LadleItem.filled(ModItems.LADLE.get())).steamInFront(inner).reading(gauge, 70, humidity, 0, 0, 70).idle(22);
        }
        s.set(gauge, BathGaugeBlock.ACTIVE, true);
        builder.special().changeBirbPose(guest, ParrotPose.DancePose::new);
        s.praise(s.side(gauge), "Milder, and with 40 to 70% humidity: the same room is a Steam Lodge now.");

        s.next().tell(s.side(inner), "The hotter the air, the more water it takes. In this room a ladle adds 24% at 45 degrees, 8% at 70 and only 3% at 97.");
        s.tell(s.side(gauge), "Click the mark in the same way to take it off. Then every stove keeps its own heat: 72 degrees with an inner heater, 97 with an outer one.");
        s.end();
    }

    /** A house seen from outside: what lies against its walls decides how hot the same stove makes it. */
    static void insulation(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "insulation", "Insulation", 0, 12).begin(0.56F, -1.5F);
        BlockPos firebox = s.at(9, 2, 9);
        BlockPos gauge = s.at(6, 2, 9);
        Selection inRoof = util.select().position(9, 4, 9);
        Selection inWool = util.select().position(9, 5, 9);
        Selection inner = s.box(2, 1, 2, 2, 4, 10); // the wall in the west, and what may stand before it
        Selection first = s.box(1, 1, 2, 1, 4, 10);
        Selection second = s.box(0, 1, 2, 0, 4, 10);
        Vec3 wall = s.side(s.at(2, 3, 5));
        Vec3 cover = s.side(s.at(1, 3, 5));
        s.set(s.at(9, 4, 9), chimney()).set(s.at(9, 5, 9), chimney());
        s.show(s.box(3, 1, 10, 10, 4, 10).add(s.box(10, 1, 3, 10, 4, 9)), Direction.DOWN).show(s.box(9, 1, 9, 9, 6, 9), Direction.DOWN);
        s.show(util.select().position(gauge), Direction.SOUTH).burn(firebox, s.at(9, 6, 9)).closeUp(gauge).idle(10).reading(gauge, 72, 9, 0, 0);
        s.tell(s.side(firebox), "This room of 7 by 7 blocks is too much for one steel stove. At 72 degrees the walls let out all the heat it gives.");

        s.next().restore(inRoof).show(s.box(2, 1, 2, 10, 4, 2).add(inner), Direction.DOWN).show(s.box(3, 4, 3, 9, 4, 9).substract(inRoof), Direction.DOWN).idle(10);
        s.click(wall, Blocks.WHITE_WOOL).show(first, Direction.EAST).reading(gauge, 77, 8, 0, 0);
        s.show(s.box(2, 1, 1, 10, 4, 1).add(s.box(11, 1, 2, 11, 4, 10)).add(s.box(2, 1, 11, 10, 4, 11)), Direction.SOUTH).reading(gauge, 95, 6, 0, 0);
        s.tell(cover, "Lay insulation against the walls from outside, such as wool. The more of them it covers, the hotter the same stove makes the room.");

        s.next().restore(inWool).show(s.box(2, 5, 2, 10, 5, 10).substract(inWool), Direction.DOWN).reading(gauge, 97, 6, 0, 0).idle(10).set(gauge, BathGaugeBlock.ACTIVE, true);
        s.praise(s.top(s.at(5, 5, 4)), "Do not forget the roof. With the same single stove this is an Ember Room now, at 97 degrees.");

        s.next();
        fill(s, 1, 2, 3, Blocks.HAY_BLOCK);
        fill(s, 1, 4, 5, Blocks.MOSS_BLOCK);
        fill(s, 1, 6, 7, Blocks.DRIED_KELP_BLOCK);
        fill(s, 1, 8, 10, ModBlocks.SAWDUST.get());
        s.tell(cover, "Wool is best: a wooden wall with wool lets out only a third of the heat. Hay, moss, dried kelp and sawdust halve the loss.");
        s.next();
        fill(s, 1, 2, 4, Blocks.SPRUCE_LEAVES);
        fill(s, 1, 5, 7, Blocks.SNOW_BLOCK);
        fill(s, 1, 8, 10, Blocks.PACKED_MUD);
        s.tell(cover, "Leaves, snow blocks and packed mud are weaker, but they still save a third.");

        s.next();
        fill(s, 1, 2, 10, ModBlocks.SAWDUST.get());
        for (BlockPos pos : second) {
            s.set(pos, Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        s.show(second, Direction.EAST).tell(s.top(s.at(1, 4, 4)), "Layers add up, and insulation may hide in the wall: a double wall filled with sawdust keeps the heat in just as well.");
        s.next().hide(first, Direction.UP);
        s.warn(s.top(s.at(1, 3, 4)), "But the blocks must touch each other. Behind a gap insulation is of no use.");

        s.next().hide(second, Direction.WEST).click(wall, ModItems.HAND_THERMOMETER);
        s.tell(wall, "The warmer a wall is outside, the more heat it lets out: compare them with the hand thermometer. The page Heat of the bath board has the figures.");
        s.next().restore(first).show(first, Direction.EAST);
        s.praise(cover, "In an insulated bath it gets hot sooner, the stove burns less wood, and the heat stays longer once the fire is out.");
        s.end();
    }

    /** Fills a part of the layer before the wall in the west. */
    private static void fill(Script s, int x, int from, int to, Block block) {
        for (int z = from; z <= to; z++) {
            for (int y = 1; y <= 4; y++) {
                BlockState state = block.defaultBlockState();
                s.swap(s.at(x, y, z), state.hasProperty(SawdustBlock.COVERED) ? state.setValue(SawdustBlock.COVERED, y < 4) : state);
            }
        }
    }

    static void levels(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "levels", "Steam Levels", 1, 5).begin(0.88F, -0.4F);
        BlockPos firebox = s.at(4, 2, 4);
        BlockPos heater = s.at(4, 3, 4);
        BlockPos gauge = s.at(2, 2, 4);
        Vec3 guest = util.vector().of(2.5, 1.5, 3.3);
        s.set(s.at(4, 4, 4), chimney()).reading(gauge, 71, 55, 0, 0).set(gauge, BathGaugeBlock.ACTIVE, true);
        s.show(back(s, 4), Direction.DOWN).show(s.box(4, 1, 4, 4, 5, 4).add(s.box(2, 1, 2, 2, 1, 4)).add(util.select().position(gauge)), Direction.DOWN);
        s.burn(firebox, s.at(4, 5, 4));
        builder.special().createBirb(guest, ParrotPose.DancePose::new);
        s.tell(s.side(gauge), "Steaming has three levels. Every level adds a part of the effect.");
        s.tell(s.side(firebox), "The bath itself gives up to 3 points: a traditional stove, the right walls for 80% and more, a heater full of good stones.");
        s.tell(s.side(s.at(4, 1, 4)), "The traditional stove of a Steam Lodge is massive: an inner heater, an ash pit, and a brick firebox or two blocks of cladding.");
        s.tell(guest.add(-0.3, 0.5, 0), "Three more points are up to you: a steady heat, the ritual of the bath, and no breaks.");

        s.next().steam(heater);
        s.tell(s.side(heater), "The ritual: 3 strokes with a broom in a Steam Lodge, 2 ladles on the stones in an Ember Room, a mitt in a Mist Hall.");
        s.idle(40).steam(heater);
        s.praise(s.side(gauge), "3 points make level two, and 5 make level three. A bath heated black gets one point more.");
        s.end();
    }

    static void steam(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "steam", "Water and Steam", 0, 5).begin(0.95F, -0.2F);
        BlockPos firebox = s.at(1, 2, 3);
        BlockPos heater = s.at(1, 3, 3);
        BlockPos gauge = s.at(3, 2, 3);
        BlockPos barrel = s.at(3, 1, 3);
        BlockPos copper = s.at(3, 1, 1);
        BlockPos wooden = s.at(1, 1, 1);
        s.show(s.box(0, 1, 4, 4, 3, 4), Direction.DOWN).show(s.box(1, 1, 3, 1, 5, 3).add(util.select().position(gauge)), Direction.DOWN).burn(firebox, s.at(1, 5, 3));

        s.show(barrel, copper, wooden).click(s.top(barrel), Items.WATER_BUCKET);
        s.set(barrel, WaterVesselBlock.WATER, 8).set(copper, WaterVesselBlock.WATER, 8).set(wooden, WaterVesselBlock.WATER, 8);
        s.tell(s.side(barrel), "Keep water at hand. A barrel holds 8 buckets, a copper basin 2 and a wooden one 1.");
        s.next().click(s.top(barrel), ModItems.LADLE).set(barrel, WaterVesselBlock.WATER, 7);
        s.tell(s.side(barrel), "A ladle takes a single portion.");

        s.next().click(s.top(heater), LadleItem.filled(ModItems.LADLE.get())).steam(heater).reading(gauge, 71, 34, 0, 0);
        s.tell(s.side(heater), "Throw it on the hot stones: the steam makes the air more humid.");
        s.idle(30).steam(heater).reading(gauge, 70, 48, 0, 0);
        s.tell(s.side(gauge), "A Steam Lodge needs 40 to 70% humidity, an Ember Room only 5 to 15%. The hotter the air, the less a ladle adds.");
        s.tell(s.side(heater), "Stones below 100 degrees only get wet. They steam best from 250 degrees on.");
        s.warn(s.side(heater), "Cobblestone, granite and diorite crack from cold water.");
        s.end();
    }

    static void broom(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "broom", "The Bath Broom", 0, 5).begin(1.2F, 0);
        BlockPos cold = s.at(3, 1, 2);
        BlockPos hot = s.at(1, 1, 2);
        Vec3 coldTop = s.top(cold).add(0, -0.5, 0);
        Vec3 hotTop = s.top(hot).add(0, -0.5, 0);
        s.show(cold).click(coldTop, ModItems.BATH_BROOM).set(cold, WaterVesselBlock.BROOM, true);
        s.tell(coldTop.add(-0.4, 0, 0), "A dry broom is nearly useless. Let it soak in a basin or a barrel with water.");

        s.next().show(hot).blow("hot", hotTop, Script.around(ModParticles.WISP.get(), 0.2, 0, 0.2, 0), 0.12F);
        s.click(hotTop, ModItems.BATH_BROOM).set(hot, WaterVesselBlock.BROOM, true);
        s.tell(hotTop, "In cold water it takes 60 seconds, in hot water only 20.");
        s.tell(hotTop, "Hot water comes from the tank of a stove. In a hot bath the water also warms up by itself, fastest in copper.");

        s.next().click(coldTop, 30);
        s.idle(12).set(cold, WaterVesselBlock.BROOM, false);
        ElementLink<EntityElement> broom = builder.world().createItemEntity(coldTop.add(0, 0.2, 0), new Vec3(0, 0.15, 0), BathBroomItem.soaked(ModItems.BATH_BROOM.get()));
        s.tell(coldTop.add(-0.4, 0, 0), "Take it out with a bare hand. Now it is good for 12 strokes.");

        s.next();
        builder.world().modifyEntity(broom, Entity::discard);
        Vec3 guest = util.vector().of(2.5, 1, 1.5);
        builder.special().createBirb(guest, ParrotPose.DancePose::new);
        s.idle(15).click(guest.add(0, 1, 0), BathBroomItem.soaked(ModItems.BATH_BROOM.get()));
        for (int i = 0; i < 3; i++) {
            s.puff(guest.add(0, 0.5, 0), leaves(), 10).idle(10);
        }
        s.praise(guest.add(-0.2, 0.5, 0), "Use it on yourself in a ready Steam Lodge: it heals, and the session gets shorter.");
        s.idle(20).puff(guest.add(0, 0.5, 0), leaves(), 10);
        s.warn(guest.add(-0.2, 0.5, 0), "In the dry heat of an Ember Room it falls apart and burns you.");
        s.end();
    }

    static void smoke(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "smoke", "Baths and Smoke", 1, 5).begin(0.82F, -0.9F);
        BlockPos firebox = s.at(4, 2, 4);
        BlockPos flue = s.at(4, 4, 4);
        BlockPos hole = s.at(4, 5, 4);
        BlockPos end = s.at(4, 6, 4);
        BlockPos gauge = s.at(2, 2, 4);
        BlockPos vent = s.at(2, 3, 5);
        Vec3 ceiling = util.vector().of(3.5, 4.1, 3.5);
        Vec3 room = util.vector().of(3.5, 3.5, 3.5);
        // Only a strip of the ceiling is shown, or it would hide what comes out of the stove.
        s.set(hole, chimney()).show(back(s, 5).add(s.box(2, 5, 4, 3, 5, 4)), Direction.DOWN);
        s.show(s.box(4, 1, 4, 4, 6, 4).add(util.select().position(gauge)), Direction.DOWN).burn(firebox, end);
        s.tell(s.side(flue), "White: the stove has a flue of its own. The air in the bath stays clean.");

        s.next().hide(util.select().position(flue), Direction.WEST).clear(util.select().position(flue)).set(hole, Script.flue(ModBlocks.CHIMNEY.get(), true, false));
        s.puff(ceiling, haze(0.5), 12).blow("haze", ceiling, haze(0.5), 0.4F).blow("rising", s.top(s.at(4, 3, 4)), rising(), 0.3F).reading(gauge, 70, 50, 28, 12);
        s.tell(s.side(flue), "Gray: the flue starts at the ceiling, and the smoke crosses the bath. The effect lasts one and a half times as long.");

        s.next().hide(util.select().position(end), Direction.UP).swap(hole, Blocks.SPRUCE_PLANKS.defaultBlockState()).calm("flue");
        s.puff(room, haze(1.2), 30).blow("haze", room, haze(1.2), 1.1F).reading(gauge, 72, 50, 85, 60);
        s.tell(s.side(flue), "Black: there is no flue at all, and the smoke stays inside. But such a bath gets a point more.");
        s.tell(s.side(gauge), "A bath is ready once there is little smoke left: up to 20% heated white, 35% gray and 10% black.");
        s.end();
    }

    static void gray(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "gray", "Heated Gray", 1, 5).begin(0.83F, -1.0F);
        BlockPos ashPit = s.at(4, 1, 4);
        BlockPos firebox = s.at(4, 2, 4);
        BlockPos heater = s.at(4, 3, 4);
        BlockPos gap = s.at(4, 4, 4);
        BlockPos hole = s.at(4, 5, 4);
        BlockPos end = s.at(4, 6, 4);
        BlockPos gauge = s.at(2, 2, 4);
        BlockPos vent = s.at(2, 4, 5);
        Vec3 ceiling = util.vector().of(3.5, 4.1, 3.5);
        s.show(back(s, 5), Direction.DOWN).show(s.box(4, 1, 4, 4, 3, 4), Direction.DOWN);
        s.tell(s.side(heater), "In a bath heated gray the stove has no flue of its own. Its smoke goes through the stones and into the room.");

        s.next().show(s.box(3, 5, 4, 3, 5, 4), Direction.DOWN).show(s.box(4, 5, 4, 4, 6, 4), Direction.DOWN);
        s.tell(s.side(hole), "Build a chimney into the ceiling instead: open to the room below, and outside above.");
        s.next().set(gap, chimney()).set(hole, chimney()).show(util.select().position(gap), Direction.EAST);
        s.warn(s.side(gap), "Leave a gap between the two. A chimney that stands on the stove makes it a bath heated white.");

        s.next().hide(util.select().position(gap), Direction.WEST).clear(util.select().position(gap)).set(hole, Script.flue(ModBlocks.CHIMNEY.get(), true, false));
        s.show(util.select().position(gauge), Direction.SOUTH).burn(firebox, end).blow("rising", s.top(heater), rising(), 0.3F).idle(20);
        s.blow("haze", ceiling, haze(0.5), 0.35F).reading(gauge, 46, 38, 20, 12);
        s.tell(s.side(gap), "Light the stove. The smoke gathers under the ceiling and leaves through the chimney.");
        s.next().reading(gauge, 71, 50, 26, 16).idle(15).set(gauge, BathGaugeBlock.ACTIVE, true);
        builder.special().createBirb(util.vector().of(2.5, 1, 2.7), ParrotPose.DancePose::new);
        s.praise(s.side(gauge), "Up to 35% of smoke does this bath no harm: once the lamp is green you can steam, even while the wood burns.");

        s.next().mark(ashPit, 120);
        s.tell(s.side(ashPit), "Do not forget the ash pit. Without it there is half as much smoke again, and in a small room that is too much.");
        s.next().click(s.top(vent).add(0, 0, -0.5), 30);
        s.idle(12).set(vent, SmokeVentBlock.OPEN, true).blow("out", outside(vent), drift(), 0.15F).blow("haze", ceiling, haze(0.4), 0.15F).reading(gauge, 70, 48, 10, 6);
        s.tell(s.side(vent), "Still too much smoke? Open a smoke window, or build a second chimney into the ceiling.");

        s.next().praise(s.side(gauge), "It is worth it: the effect lasts one and a half times as long, 60 minutes instead of 40.");
        s.tell(s.side(heater), "Steam Lodges and Ember Rooms can be heated gray. A Mist Hall can not.");
        s.end();
    }

    static void black(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "black", "Heated Black", 1, 5).begin(0.9F, -0.7F);
        BlockPos firebox = s.at(4, 2, 4);
        BlockPos heater = s.at(4, 3, 4);
        BlockPos gauge = s.at(2, 2, 4);
        BlockPos vent = s.at(2, 4, 5);
        BlockPos sill = s.at(5, 1, 2);
        Vec3 ceiling = util.vector().of(3.5, 4.1, 3.5);
        Vec3 room = util.vector().of(3.5, 3.5, 3.5);
        s.set(vent, Blocks.SPRUCE_PLANKS.defaultBlockState()).show(back(s, 5).add(s.box(3, 5, 4, 4, 5, 4)), Direction.DOWN);
        s.show(s.box(4, 1, 4, 4, 3, 4), Direction.DOWN);
        s.tell(s.side(heater), "A bath heated black has no chimney at all. All the smoke of its stove stays in the room.");
        s.next().build(vent);
        s.tell(s.side(vent), "It gets out by the door and by a smoke window. Build one in, under the ceiling.");

        s.next().click(s.top(vent).add(0, 0, -0.5), 30);
        s.idle(12).set(vent, SmokeVentBlock.OPEN, true).show(util.select().position(gauge), Direction.SOUTH).light(firebox).blow("rising", s.top(heater), rising(), 0.3F).idle(15);
        s.blow("haze", ceiling, haze(0.5), 0.35F).blow("out", outside(vent), drift(), 0.25F).reading(gauge, 45, 34, 19, 12);
        s.tell(s.side(firebox), "Open the window, light the stove, and wait outside.");
        s.next().set(vent, SmokeVentBlock.OPEN, false).calm("out").puff(room, haze(1.2), 30).blow("haze", room, haze(1.2), 1.1F).reading(gauge, 58, 36, 92, 72);
        s.warn(s.side(gauge), "In a closed room fumes gather. After half a minute you feel sick, then weak, and in little more than a minute they are poison.");

        s.next().set(vent, SmokeVentBlock.OPEN, true).blow("out", outside(vent), drift(), 0.25F).blow("haze", ceiling, haze(0.5), 0.35F).reading(gauge, 72, 40, 19, 12);
        s.tell(s.side(firebox), "Even with an open window there is too much smoke for steaming while the wood burns. Let it burn down.");
        s.next().burnOut(firebox).calm("rising").mark(heater, 90).reading(gauge, 72, 40, 14, 9);
        s.tell(s.side(heater), "The stones keep the heat. The bath stays hot for minutes after the fire is out.");

        s.next().set(sill, DoorBlock.OPEN, true).set(sill.above(), DoorBlock.OPEN, true).blow("door", util.vector().of(6.2, 2.4, 2.5), drift(), 0.2F);
        s.tell(s.side(sill.above()), "Let the last of the smoke out. With an open window it takes 20 seconds, with the door open even less.");
        s.idle(60).calm("haze").calm("out").calm("door").reading(gauge, 70, 38, 4, 2);
        s.next().set(sill, DoorBlock.OPEN, false).set(sill.above(), DoorBlock.OPEN, false).set(vent, SmokeVentBlock.OPEN, false);
        s.tell(s.side(vent), "Now shut the door and the window, or the heat follows the smoke.");

        s.next().click(s.top(heater), LadleItem.filled(ModItems.LADLE.get())).steam(heater).reading(gauge, 71, 55, 3, 1);
        s.idle(15).set(gauge, BathGaugeBlock.ACTIVE, true);
        builder.special().createBirb(util.vector().of(2.5, 1, 2.7), ParrotPose.DancePose::new);
        s.praise(s.side(gauge), "No more than 10% of smoke is left, and the lamp is green: throw water on the stones and steam.");
        s.praise(s.side(gauge), "It is worth it: such a bath gets one point more for its steam level.");
        s.tell(s.side(heater), "Steam Lodges and Ember Rooms can be heated black. A Mist Hall can not.");
        s.end();
    }

    static void board(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "board", "The Bath Board", 1, 5).begin(0.9F, -0.7F);
        BlockPos left = s.at(3, 2, 4);
        BlockPos right = s.at(2, 2, 4);
        BlockPos gauge = s.at(4, 2, 2);
        List<BoardPage> pages = BoardPage.samples();
        s.set(s.at(4, 4, 4), chimney()).show(back(s, 4), Direction.DOWN).show(s.box(4, 1, 4, 4, 5, 4), Direction.DOWN).burn(s.at(4, 2, 4), s.at(4, 5, 4));
        s.show(util.select().position(gauge), Direction.EAST);

        s.next().click(s.top(right).add(0.5, 0, 0), ModBlocks.BATH_BOARD).write(left, pages.get(0));
        s.show(util.select().position(left).add(util.select().position(right)), Direction.SOUTH).closeUp(left);
        s.tell(s.side(right), "A bath board tells in chalk how the bath is doing. It is two blocks wide.");
        s.tell(s.side(gauge), "Hang it in the steam room or in the room before it, no more than 12 blocks from the gauge.");

        s.next().click(s.side(right).add(0.4, 0.2, 0.3), 30);
        s.idle(12).write(left, pages.get(1));
        s.tell(s.side(right), "Click its right half to turn the page, and its left half to go back. This page names everything the bath lacks.");
        s.next().write(left, pages.get(2)).idle(40);
        s.tell(s.side(right), "Every stove has a page: how long its wood will last, its stones, its ash, and where the smoke goes.");
        s.next().write(left, pages.get(3)).idle(40);
        s.tell(s.side(right), "Others tell about the room, the points for the steam level, and who is steaming how well.");
        s.tell(s.side(right), "A plunge gets its own page, too, if it is no more than 12 blocks away.");
        s.end();
    }

    static void mist(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "mist", "The Mist Hall", 1, 5).begin(0.88F, -0.4F);
        BlockPos generator = s.at(4, 1, 4);
        BlockPos lever = s.at(3, 1, 4);
        BlockPos lounger = s.at(2, 1, 4);
        BlockPos gauge = s.at(3, 2, 4);
        BlockPos firebox = s.at(4, 2, 2);
        s.set(s.at(4, 4, 2), chimney()).show(back(s, 4), Direction.DOWN).show(util.select().position(gauge), Direction.SOUTH);
        s.tell(s.side(gauge), "A Mist Hall is built of stone. It needs 35 to 50 degrees and 90 to 100% humidity.");

        s.next().show(generator, lever).click(s.top(generator), Items.WATER_BUCKET).power(lever).set(generator, ApplianceBlock.LIT, true);
        s.blow("steam", s.top(generator), Script.around(ModParticles.WISP.get(), 0.05, 0, 0.05, 0.03), 0.25F);
        s.blow("mist", util.vector().of(3.5, 2.4, 3.5), Script.around(ModParticles.STEAM.get(), 1.2, 0.9, 1.2, 0.002), 0.25F).reading(gauge, 44, 96, 0, 0);
        s.tell(s.side(generator), "A steam generator makes the steam. Fill it with water and give it a redstone signal.");

        s.next().show(s.box(4, 1, 2, 4, 5, 2), Direction.DOWN).click(s.top(s.at(4, 3, 2)), Items.WATER_BUCKET).set(firebox, FireboxBlock.LIT, true);
        s.set(s.at(4, 3, 2), StovePartBlock.ACTIVE, true).blow("flue", s.top(s.at(4, 5, 2)), Script.around(ParticleTypes.CAMPFIRE_COSY_SMOKE, 0.08, 0, 0.08, 0.035), 0.12F);
        s.tell(s.side(s.at(4, 3, 2)), "A wood stove with a boiler full of water does the same.");

        s.next().show(lounger).set(lounger, ApplianceBlock.LIT, true).set(gauge, BathGaugeBlock.ACTIVE, true);
        ElementLink<ParrotElement> guest = builder.special().createBirb(s.top(lounger), ParrotPose.DancePose::new);
        s.praise(s.side(lounger), "On a warm marble lounger you steam twice as fast. It runs on redstone, too.");

        s.next().click(s.top(lounger).add(0, 1, 0), ModItems.SCRUB_MITT).puff(s.top(lounger).add(0, 0.5, 0), Script.around(ParticleTypes.CLOUD, 0.25, 0.25, 0.25, 0.01), 8);
        s.tell(s.top(lounger).add(-0.3, 0.4, 0), "The ritual of this bath is a rub with the scrub mitt, twice.");
        s.end();
    }

    static void thermometer(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "thermometer", "The Hand Thermometer", 0, 5).begin(0.95F, -0.2F);
        BlockPos firebox = s.at(1, 2, 3);
        BlockPos heater = s.at(1, 3, 3);
        BlockPos copper = s.at(3, 1, 1);
        s.show(s.box(0, 1, 4, 4, 3, 4), Direction.DOWN).show(s.box(1, 1, 3, 1, 5, 3), Direction.DOWN).burn(firebox, s.at(1, 5, 3));
        s.set(copper, WaterVesselBlock.WATER, 8).show(copper);

        s.click(s.side(firebox), ModItems.HAND_THERMOMETER);
        s.tell(s.side(firebox), "Click on any block with the thermometer, and it shows how warm that block is.");
        s.next().click(s.top(heater), ModItems.HAND_THERMOMETER);
        s.tell(s.side(heater), "Of stones it also says whether it is time to throw water on them.");
        s.next().click(s.top(copper).add(0, -0.5, 0), ModItems.HAND_THERMOMETER);
        s.tell(s.side(copper).add(0, -0.2, 0), "Water, walls and flues can be measured, too.");
        s.end();
    }

    // ------------------------------------------------------------------------------------------------

    /** The two walls behind the bath. */
    private static Selection back(Script s, int height) {
        return s.box(1, 1, 5, 5, height, 5).add(s.box(5, 1, 1, 5, height, 4));
    }

    /** Where the ceiling is not shown, a flue must not look like the hole it is in a ceiling. */
    private static BlockState chimney() {
        return Script.flue(ModBlocks.CHIMNEY.get(), true, true);
    }

    /** Smoke that hangs in the room, up to so far above and below the place. */
    private static ParticleEmitter haze(double height) {
        return Script.around(ModParticles.SMOKE.get(), 1.2, height, 1.2, 0.002);
    }

    /** Behind a window in the wall at the back. */
    private static Vec3 outside(BlockPos vent) {
        return Vec3.atCenterOf(vent).add(0, 0.1, 0.8);
    }

    /** Smoke on its way out through a window or a door. */
    private static ParticleEmitter drift() {
        return Script.around(ParticleTypes.CAMPFIRE_COSY_SMOKE, 0.2, 0.1, 0.1, 0.05);
    }

    /** Smoke that comes out of a stove without a flue. */
    private static ParticleEmitter rising() {
        return Script.around(ParticleTypes.CAMPFIRE_COSY_SMOKE, 0.15, 0, 0.15, 0.02);
    }

    private static ParticleEmitter leaves() {
        return Script.around(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BIRCH_LEAVES.defaultBlockState()), 0.3, 0.3, 0.3, 0.05);
    }

    private RoomScenes() {
    }
}

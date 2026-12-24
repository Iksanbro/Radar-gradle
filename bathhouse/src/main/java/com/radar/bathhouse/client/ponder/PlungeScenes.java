package com.radar.bathhouse.client.ponder;

import com.radar.bathhouse.plunge.PlungeBenchBlock;
import com.radar.bathhouse.plunge.PlungeChillerBlock;
import com.radar.bathhouse.plunge.PlungeStoveBlock;
import com.radar.bathhouse.plunge.PlungeThermometerBlock;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModParticles;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.ParrotElement;
import net.createmod.ponder.api.element.ParrotPose;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Cold and hot plunges. Both basins have the same shape: 2x2x2 blocks of water between walls. */
final class PlungeScenes {
    static void cold(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "plunge_cold", "The Cold Plunge", 0, 6).begin(0.95F, 0.1F);
        BlockPos thermometer = s.at(1, 3, 2);
        BlockPos chiller = s.at(1, 2, 3);
        BlockPos lever = s.at(0, 2, 2);
        BlockState wall = ModBlocks.PLUNGE_WALL_WOOD.get().defaultBlockState();
        s.set(thermometer, wall).set(chiller, wall);
        basin(s);
        s.tell(s.side(s.at(1, 2, 1)), "Build a basin of plunge walls: a floor, and sides without gaps. Inside there may be 2 to 48 blocks.");

        s.next().build(thermometer);
        s.tell(s.side(thermometer), "Set a thermometer into the rim. It turns the basin into a plunge.");
        s.next().click(util.vector().of(3, 4, 3), Items.WATER_BUCKET).show(s.box(2, 2, 2, 3, 2, 3), Direction.UP).show(s.box(2, 3, 2, 3, 3, 3), Direction.UP);
        s.tell(util.vector().of(2.3, 3.9, 2.6), "Fill at least half of it with water.");

        s.next().build(chiller).idle(10).show(util.select().position(lever), Direction.EAST).power(lever);
        s.set(chiller, PlungeChillerBlock.POWERED, true).set(thermometer, PlungeThermometerBlock.HEAT, 1);
        s.tell(s.side(chiller), "The water needs 4 to 12 degrees. A chiller with a redstone signal keeps it cold.");
        s.next().click(s.top(thermometer), Items.ICE).puff(util.vector().of(3, 4, 3), Script.around(ParticleTypes.SNOWFLAKE, 0.8, 0.1, 0.8, 0.02), 14);
        s.set(thermometer, PlungeThermometerBlock.ACTIVE, true);
        s.tell(s.side(thermometer), "Ice or snow put into the thermometer cools it as well.");

        s.next();
        Vec3 water = util.vector().of(3, 3.4, 3);
        builder.special().createBirb(water, ParrotPose.DancePose::new);
        s.puff(water.add(0, 0.6, 0), Script.around(ParticleTypes.SPLASH, 0.4, 0, 0.4, 0.1), 20);
        s.praise(water, "Come straight from a Steam Lodge or an Ember Room, and stay in for 10 to 30 seconds.");
        s.warn(water, "Do not jump in at a run, and keep your head above the water.");
        s.end();
    }

    static void hot(SceneBuilder builder, SceneBuildingUtil util) {
        Script s = new Script(builder, util, "plunge_hot", "The Hot Plunge", 0, 6).begin(0.95F, 0.1F);
        BlockPos thermometer = s.at(1, 3, 2);
        BlockPos stove = s.at(3, 3, 1);
        Selection benches = s.box(2, 2, 3, 3, 2, 3);
        Selection water = s.box(2, 2, 2, 3, 3, 3);
        s.set(stove, ModBlocks.PLUNGE_WALL_COMPOSITE.get().defaultBlockState());
        for (int x = 2; x <= 3; x++) {
            s.set(s.at(x, 2, 3), PlungeBenchBlock.WATERLOGGED, false);
        }
        basin(s);
        s.build(stove).idle(10).show(benches, Direction.DOWN);
        s.tell(s.front(stove), "For a hot plunge set a stove into the wall, and a bench inside.");

        s.next().restore(benches).show(s.box(2, 2, 2, 3, 2, 2).add(s.box(2, 3, 2, 3, 3, 3)), Direction.UP).click(s.front(stove).add(0, 0.4, 0), Items.OAK_LOG);
        s.set(stove, PlungeStoveBlock.LIT, true).blow("flue", s.top(stove), Script.around(ParticleTypes.SMOKE, 0.05, 0, 0.05, 0.04), 0.5F);
        s.blow("warm", util.vector().of(3, 4, 3), Script.around(ModParticles.WISP.get(), 0.7, 0, 0.7, 0), 0.25F);
        for (int heat = 3; heat <= 5; heat++) {
            s.set(thermometer, PlungeThermometerBlock.HEAT, heat).idle(8);
        }
        s.set(thermometer, PlungeThermometerBlock.ACTIVE, true);
        s.tell(s.side(thermometer), "Fed with wood, it keeps the water at 38 to 42 degrees by itself.");

        s.next();
        Vec3 seat = util.vector().of(2.7, 3.4, 3.4);
        ElementLink<ParrotElement> guest = builder.special().createBirb(seat, ParrotPose.FacePointOfInterestPose::new);
        s.idle(10).tell(seat.add(-0.2, 0.6, 0), "The water must not be higher than your chest. That is what the bench is for: stand or sit on it.");
        s.next().click(s.top(thermometer), Items.POPPY);
        s.tell(s.side(thermometer), "A small flower put into the thermometer makes a herbal brew. That raises the level of the effect.");
        builder.special().changeBirbPose(guest, ParrotPose.DancePose::new);
        s.praise(seat.add(-0.2, 0.6, 0), "Stay for 45 seconds, but not longer than 150: too long a soak makes you dizzy.");

        s.next();
        builder.special().hideElement(guest, Direction.UP);
        s.hide(water, Direction.UP).clear(water);
        for (BlockPos pos : BlockPos.betweenClosed(2, 2, 2, 3, 2, 3)) {
            s.set(pos.immutable(), ModBlocks.SAWDUST.get().defaultBlockState());
        }
        s.show(s.box(2, 2, 2, 3, 2, 3), Direction.DOWN).set(thermometer, PlungeThermometerBlock.HEAT, 6);
        s.tell(util.vector().of(2.4, 3, 3), "Sawdust works, too: 45 to 50 degrees. One layer is enough, and it needs no bench.");
        s.end();
    }

    /** Floor and sides. */
    private static void basin(Script s) {
        s.show(s.box(1, 1, 1, 4, 1, 4), Direction.DOWN).show(s.box(1, 2, 1, 4, 3, 4).substract(s.box(2, 2, 2, 3, 3, 3)), Direction.DOWN);
    }

    private PlungeScenes() {
    }
}

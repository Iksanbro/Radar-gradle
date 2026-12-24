package com.radar.bathhouse.client.ponder;

import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.board.BathBoardBlockEntity;
import com.radar.bathhouse.board.BoardPage;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.HeatMark;
import com.radar.bathhouse.registry.ModParticles;
import com.radar.bathhouse.stove.FireboxBlock;
import java.util.LinkedHashMap;
import java.util.Map;
import net.createmod.catnip.math.Pointing;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.element.PonderSceneElement;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;

/**
 * A teaching scene being written, in short words. A text stays for as long as it takes to read it; meanwhile the scene can
 * go on, and {@link #next} waits for whatever time the text has left.
 * <p>The English texts stand in the scenes, tools/gen_lang.py takes them from there; the Russian ones are in
 * tools/ponder_ru.py, in the same order.</p>
 */
final class Script {
    /** Ticks a text stays, and how many more for every letter. */
    private static final int LEAST_TIME = 40;
    private static final float TICKS_PER_LETTER = 0.75F;
    private static final int PAUSE = 10;
    /** A section fades in for so long. */
    private static final int FADE = 15;
    /** The scenes are made for an interface of this height, that of 1080p on "auto". Where it is lower, they shrink along. */
    private static final float HEIGHT = 270.0F;
    private static final float LEAST_SIZE = 0.6F;

    final SceneBuilder scene;
    final SceneBuildingUtil util;
    /** What is in the air for as long as the scene goes on: smoke over a chimney, steam over hot water. */
    private final Map<String, Air> air = new LinkedHashMap<>();
    private int left;
    private boolean aside;
    private float scale = 1.0F;

    private record Air(Vec3 at, ParticleEmitter emitter, float perTick) {
    }

    /**
     * @param from  where the ground begins, in x and z; what lies before it is not shown
     * @param plate length of a side of the ground
     */
    Script(SceneBuilder scene, SceneBuildingUtil util, String id, String title, int from, int plate) {
        this.scene = scene;
        this.util = util;
        scene.title(id, title);
        scene.configureBasePlate(from, from, plate);
        scene.addInstruction(stage -> stage.addElement(new BlocksFirst()));
    }

    /**
     * The ground comes up; the scene begins. There is room for about 9 blocks of height and depth.
     *
     * @param up how much higher than usual the scene is on the screen, blocks
     */
    Script begin(float scale, float up) {
        Minecraft game = Minecraft.getInstance(); // null where only the texts of the scenes are gathered
        float fit = game == null ? 1.0F : Mth.clamp(game.getWindow().getGuiScaledHeight() / HEIGHT, LEAST_SIZE, 1.0F);
        this.scale = scale * fit;
        scene.scaleSceneView(this.scale);
        scene.setSceneOffsetY(up);
        scene.showBasePlate();
        return idle(PAUSE);
    }

    /** Waits until the last text has been read. */
    Script next() {
        if (left > 0) {
            idle(left);
        }
        left = 0;
        return this;
    }

    void end() {
        next();
        scene.markAsFinished();
    }

    // ------------------------------------------------------------------------------------------------ texts

    Script tell(Vec3 at, String text) {
        return say(at, PonderPalette.WHITE, text);
    }

    /** Something to beware of. */
    Script warn(Vec3 at, String text) {
        return say(at, PonderPalette.RED, text);
    }

    /** Something to be glad of. */
    Script praise(Vec3 at, String text) {
        return say(at, PonderPalette.GREEN, text);
    }

    /** The next text stands at the edge of the screen: near its place it would hide something. */
    Script aside() {
        aside = true;
        return this;
    }

    private Script say(Vec3 at, PonderPalette color, String text) {
        next();
        int ticks = LEAST_TIME + Math.round(text.length() * TICKS_PER_LETTER);
        TextElementBuilder box = scene.overlay().showText(ticks).colored(color).text(text).pointAt(at);
        if (!aside) {
            box.placeNearTarget();
        }
        box.attachKeyFrame();
        aside = false;
        left = ticks + PAUSE;
        return this;
    }

    // ------------------------------------------------------------------------------------------------ what happens

    Script idle(int ticks) {
        for (Air some : air.values()) {
            scene.effects().emitParticles(some.at(), some.emitter(), some.perTick(), ticks);
        }
        scene.idle(ticks);
        left -= ticks;
        return this;
    }

    Script show(Selection blocks, Direction moving) {
        scene.world().showSection(blocks, moving);
        return idle(FADE);
    }

    Script show(BlockPos... blocks) {
        for (BlockPos pos : blocks) {
            scene.world().showSection(util.select().position(pos), Direction.DOWN);
            idle(4);
        }
        return idle(FADE - 4);
    }

    Script hide(Selection blocks, Direction moving) {
        scene.world().hideSection(blocks, moving);
        return idle(FADE);
    }

    Script set(BlockPos pos, BlockState state) {
        scene.world().setBlock(pos, state, false);
        return this;
    }

    /** The same, with splinters of what was there. */
    Script swap(BlockPos pos, BlockState state) {
        scene.world().setBlock(pos, state, true);
        return this;
    }

    /** Puts there what belongs there at the end, with splinters of what stood there. */
    Script build(BlockPos pos) {
        scene.world().destroyBlock(pos);
        return restore(util.select().position(pos));
    }

    Script restore(Selection blocks) {
        scene.world().restoreBlocks(blocks);
        return this;
    }

    Script clear(Selection blocks) {
        scene.world().setBlocks(blocks, Blocks.AIR.defaultBlockState(), false);
        return this;
    }

    <T extends Comparable<T>> Script set(BlockPos pos, Property<T> property, T value) {
        scene.world().modifyBlock(pos, state -> state.hasProperty(property) ? state.setValue(property, value) : state, false);
        return this;
    }

    /** Lets a lever, and what it feeds, go on or off. */
    Script power(BlockPos lever) {
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        return this;
    }

    /**
     * A piece of flue.
     *
     * @param above whether it goes on above
     */
    static BlockState flue(ChimneyBlock block, boolean above, boolean below, Direction... sides) {
        BlockState state = block.defaultBlockState().setValue(ChimneyBlock.TOP, !above).setValue(ChimneyBlock.DOWN, below);
        for (Direction side : sides) {
            state = state.setValue(ChimneyBlock.joint(side), true);
        }
        return state;
    }

    /** A frame around a block, like the one a tap on the gauge puts there. */
    Script mark(BlockPos pos, int ticks) {
        scene.overlay().showOutline(PonderPalette.BLUE, pos, util.select().position(pos), ticks);
        return this;
    }

    /** What stands on the board from now on. */
    Script write(BlockPos board, BoardPage page) {
        scene.world().modifyBlockEntity(board, BathBoardBlockEntity.class, written -> written.show(page));
        return this;
    }

    /** Shows a board or a gauge a second time, large enough to read. */
    Script closeUp(BlockPos pos) {
        scene.addInstruction(stage -> stage.addElement(new CloseUp(pos, scale)));
        return this;
    }

    // ------------------------------------------------------------------------------------------------ hands

    /** A right click, shown above a place. */
    InputElementBuilder click(Vec3 at, int ticks) {
        return scene.overlay().showControls(at, Pointing.DOWN, ticks).rightClick();
    }

    /** The same while sneaking. */
    Script sneakClick(Vec3 at) {
        click(at, 40).whileSneaking();
        return idle(12);
    }

    Script click(Vec3 at, ItemLike item) {
        return click(at, new ItemStack(item));
    }

    Script click(Vec3 at, ItemStack stack) {
        click(at, 30).withItem(stack);
        return idle(12);
    }

    // ------------------------------------------------------------------------------------------------ the air

    /** From now on something is in the air. */
    Script blow(String name, Vec3 at, ParticleEmitter emitter, float perTick) {
        air.put(name, new Air(at, emitter, perTick));
        return this;
    }

    Script calm(String name) {
        air.remove(name);
        return this;
    }

    Script puff(Vec3 at, ParticleEmitter emitter, int count) {
        scene.effects().emitParticles(at, emitter, count, 1);
        return this;
    }

    /** Particles around a place, up to so far away from it. */
    static ParticleEmitter around(ParticleOptions particle, double x, double y, double z, double rise) {
        return (level, px, py, pz) -> level.addParticle(particle, px + (level.random.nextDouble() * 2 - 1) * x,
                py + (level.random.nextDouble() * 2 - 1) * y, pz + (level.random.nextDouble() * 2 - 1) * z, 0, rise, 0);
    }

    /** The fire in a stove, with smoke over its flue. */
    Script burn(BlockPos firebox, BlockPos outlet) {
        return light(firebox).blow("flue", util.vector().topOf(outlet), around(ParticleTypes.CAMPFIRE_COSY_SMOKE, 0.08, 0, 0.08, 0.035), 0.12F);
    }

    Script light(BlockPos firebox) {
        set(firebox, FireboxBlock.LIT, true);
        return blow("fire", front(firebox).add(0, -0.1, 0), around(ParticleTypes.SMALL_FLAME, 0.15, 0.08, 0.02, 0.004), 0.2F);
    }

    Script burnOut(BlockPos firebox) {
        set(firebox, FireboxBlock.LIT, false);
        return calm("fire").calm("flue");
    }

    /** Steam from the stones. */
    Script steam(BlockPos heater) {
        return puff(top(heater).add(0, 0.2, 0), around(ModParticles.STEAM.get(), 0.3, 0.15, 0.3, 0.02), 9);
    }

    /** The same if there is another heater on it. */
    Script steamInFront(BlockPos heater) {
        return puff(front(heater).add(0, 0.1, -0.2), around(ModParticles.STEAM.get(), 0.3, 0.15, 0.3, 0.02), 9);
    }

    /** What the gauge on the wall shows. */
    Script reading(BlockPos gauge, int temperature, int humidity, int smoke, int monoxide) {
        return reading(gauge, temperature, humidity, smoke, monoxide, HeatMark.NONE);
    }

    /** @param mark the heat mark on the thermometer, °C */
    Script reading(BlockPos gauge, int temperature, int humidity, int smoke, int monoxide, int mark) {
        GaugeReading reading = new GaugeReading(temperature, humidity, smoke, monoxide, mark);
        scene.world().modifyBlockEntityNBT(util.select().position(gauge), BathGaugeBlockEntity.class, reading::write);
        return this;
    }

    // ------------------------------------------------------------------------------------------------ places

    Vec3 front(BlockPos pos) {
        return util.vector().blockSurface(pos, Direction.NORTH);
    }

    Vec3 side(BlockPos pos) {
        return util.vector().blockSurface(pos, Direction.WEST);
    }

    Vec3 top(BlockPos pos) {
        return util.vector().topOf(pos);
    }

    BlockPos at(int x, int y, int z) {
        return util.grid().at(x, y, z);
    }

    Selection box(int x, int y, int z, int x2, int y2, int z2) {
        return util.select().fromTo(x, y, z, x2, y2, z2);
    }

    /**
     * Ponder draws particles at once but keeps back some of the blocks: a stove would be painted over the smoke before it.
     * This puts all blocks on the screen before the particles come.
     */
    private static final class BlocksFirst extends PonderElementBase implements PonderSceneElement {
        @Override
        public void renderFirst(PonderLevel level, MultiBufferSource buffer, GuiGraphics graphics, float partialTick) {
        }

        @Override
        public void renderLayer(PonderLevel level, MultiBufferSource buffer, RenderType type, GuiGraphics graphics, float partialTick) {
        }

        @Override
        public void renderLast(PonderLevel level, MultiBufferSource buffer, GuiGraphics graphics, float partialTick) {
            if (buffer instanceof SuperRenderTypeBuffer all) {
                all.draw();
            }
        }
    }
}

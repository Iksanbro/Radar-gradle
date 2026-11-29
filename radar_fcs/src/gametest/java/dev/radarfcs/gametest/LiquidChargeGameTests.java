package dev.radarfcs.gametest;

import dev.radarfcs.FcsMod;
import dev.radarfcs.compat.Mods;
import dev.radarfcs.compat.rocket.LiquidChargeBlock;
import dev.radarfcs.compat.rocket.LiquidChargeBlockEntity;
import dev.radarfcs.compat.rocket.LiquidChargeItem;
import dev.radarfcs.compat.rocket.LiquidCharges;
import dev.radarfcs.compat.rocket.RocketFuels;
import dev.radarfcs.compat.rocket.RocketNoses;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Жидкостный ракетный заряд (CBC Enchanced Shells): заправка дозатором Create (заряд на депо) и помпой (заряд в мире),
 * тяга ракеты по топливу заряда.
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class LiquidChargeGameTests {
    private static final String ARENA = "arena";

    @AfterBatch(batch = "liquid_spout") public static void a1(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "liquid_pump") public static void a2(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "liquid_thrust") public static void b3(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "liquid_thrust") public static void a3(ServerLevel l) { FcsGameTests.cleanup(l); }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    /** Доступ к ракете ES - отдельным классом: грузится только с установленным модом. */
    private static final class Es {
        static boolean isRocket(Entity e) {
            return e instanceof com.example.cbcenhancedshells.rocket.RocketEntity;
        }

        static int total(Entity e) {
            return ((com.example.cbcenhancedshells.rocket.RocketEntity) e).getThrustTotal();
        }
    }

    private static IFluidHandler fluids(GameTestHelper h, BlockPos rel, Direction side) {
        return h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(rel), side);
    }

    private static ItemStack depotItem(GameTestHelper h, BlockPos rel) {
        IItemHandler items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(rel), null);
        if (items == null) return ItemStack.EMPTY;
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (s.is(RocketNoses.LIQUID_ITEM.get())) return s;
        }
        return ItemStack.EMPTY;
    }

    /**
     * Дозатор Create над депо (на 2 блока выше) заливает пустой заряд лавой - 1000 мБ в предмете; дозатор с водой заряд
     * не заливает (не топливо).
     */
    @GameTest(template = ARENA, batch = "liquid_spout", timeoutTicks = 300)
    public static void spoutFillsLiquidCharge(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        BlockPos depot = new BlockPos(4, 1, 4), depotWater = new BlockPos(8, 1, 4);
        for (BlockPos d : new BlockPos[]{depot, depotWater}) {
            h.setBlock(d, block("create:depot").defaultBlockState());
            h.setBlock(d.above(2), block("create:spout").defaultBlockState());
            IItemHandler items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(d), null);
            if (items == null) {
                h.fail("depot has no item handler");
                return;
            }
            items.insertItem(0, new ItemStack(RocketNoses.LIQUID_ITEM.get()), false);
        }
        IFluidHandler lava = fluids(h, depot.above(2), Direction.UP), water = fluids(h, depotWater.above(2), Direction.UP);
        if (lava == null || water == null) {
            h.fail("spout has no fluid handler");
            return;
        }
        if (lava.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) != 1000) h.fail("spout did not take lava");
        water.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            FluidStack got = LiquidChargeItem.fuel(depotItem(h, depot));
            if (got.getAmount() == RocketFuels.CAPACITY && got.getFluid().isSame(Fluids.LAVA)) {
                if (!LiquidChargeItem.fuel(depotItem(h, depotWater)).isEmpty()) h.fail("spout filled the charge with water");
                if (depotItem(h, depotWater).isEmpty()) h.fail("charge under the water spout is gone");
                FcsMod.LOG.info("[radar_fcs test] liquid_spout: charge filled with 1000 mB of lava after {} ticks, water refused", t);
                h.succeed();
            } else if (t > 260) {
                h.fail("spout did not fill the charge: " + got.getAmount() + " mB");
            }
        });
    }

    /**
     * Помпа Create (64 об/мин, от шестерни) перекачивает лаву из бака Create в заряд, стоящий в мире; ёмкость блока
     * берёт только топливо и не больше 1000 мБ, сломанный заряд падает с топливом; в большую пушку CBC заряд не
     * заряжается (ракетный, не пороховой).
     */
    @GameTest(template = ARENA, batch = "liquid_pump", timeoutTicks = 500)
    public static void pumpFillsLiquidChargeInWorld(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        BlockState charge = RocketNoses.LIQUID.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        // ёмкость блока (через неё заливают помпа и трубы)
        BlockPos probe = new BlockPos(10, 1, 4);
        h.setBlock(probe, charge);
        IFluidHandler cap = fluids(h, probe, Direction.UP);
        if (cap == null) {
            h.fail("charge has no fluid handler");
            return;
        }
        if (cap.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE) != 0) h.fail("charge took water");
        if (cap.fill(new FluidStack(Fluids.LAVA, 400), IFluidHandler.FluidAction.EXECUTE) != 400) h.fail("charge did not take 400 mB of lava");
        if (h.getBlockState(probe).getValue(LiquidChargeBlock.LEVEL) != 2) h.fail("400 mB is not level 2: " + h.getBlockState(probe));
        if (cap.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) != 600) h.fail("charge overfilled");
        if (h.getBlockState(probe).getValue(LiquidChargeBlock.LEVEL) != 4) h.fail("full charge is not level 4");
        // ракетный, не пороховой: большая пушка CBC (заряжатель, казённые части) его не берёт, пороховой - берёт
        var cannonInfo = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(BlockPos.ZERO,
                charge.setValue(BlockStateProperties.AXIS, Direction.Axis.X), null);
        var powderInfo = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(BlockPos.ZERO,
                block("createbigcannons:powder_charge").defaultBlockState().trySetValue(BlockStateProperties.AXIS, Direction.Axis.X), null);
        if (rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity.isValidMunitionState(Direction.Axis.X, cannonInfo)) {
            h.fail("liquid rocket charge can be loaded into a big cannon");
        }
        if (!rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity.isValidMunitionState(Direction.Axis.X, powderInfo)) {
            h.fail("control: powder charge is not loadable");
        }
        List<ItemStack> drops = Block.getDrops(h.getBlockState(probe), h.getLevel(), h.absolutePos(probe), h.getLevel().getBlockEntity(h.absolutePos(probe)));
        if (drops.size() != 1 || LiquidChargeItem.fuel(drops.get(0)).getAmount() != 1000) h.fail("broken charge does not keep its fuel: " + drops);

        // бак с лавой - помпа (поток на восток) - заряд; помпу крутит шестерня от мотора
        BlockPos tank = new BlockPos(4, 1, 8), pump = tank.east(), target = pump.east(), cog = pump.north(), motor = cog.west();
        h.setBlock(tank, block("create:fluid_tank").defaultBlockState());
        IFluidHandler tankCap = fluids(h, tank, Direction.UP);
        if (tankCap == null || tankCap.fill(new FluidStack(Fluids.LAVA, 4000), IFluidHandler.FluidAction.EXECUTE) < 1000) {
            h.fail("tank did not take lava");
            return;
        }
        h.setBlock(pump, block("create:mechanical_pump").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(target, charge);
        h.setBlock(cog, block("create:cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        h.setBlock(motor, block("create:creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        int[] speed = {64};
        Runnable spin = () -> {
            if (h.getLevel().getBlockEntity(h.absolutePos(motor)) instanceof com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity m) {
                m.generatedSpeed.setValue(speed[0]);
            }
        };
        spin.run();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (!(h.getLevel().getBlockEntity(h.absolutePos(target)) instanceof LiquidChargeBlockEntity be)) {
                h.fail("charge is gone");
                return;
            }
            int amount = be.fuel().getAmount();
            if (t == 200 && amount == 0) {                                   // помпа гонит в другую сторону - развернуть
                speed[0] = -speed[0];
                spin.run();
            }
            if (t % 40 == 0) FcsMod.LOG.info("[radar_fcs test] liquid_pump t {} charge {} mB speed {}", t, amount, speed[0]);
            if (amount == RocketFuels.CAPACITY) {
                if (h.getBlockState(target).getValue(LiquidChargeBlock.LEVEL) != 4) h.fail("pumped charge is not level 4");
                FcsMod.LOG.info("[radar_fcs test] liquid_pump: pump filled the charge with 1000 mB of lava after {} ticks", t);
                h.succeed();
            } else if (t > 460) {
                h.fail("pump did not fill the charge: " + amount + " mB");
            }
        });
    }

    /**
     * Пушка схематик Create: заряд с лавой требует заряд с лавой не меньше 1000 мБ (пустой, с 500 мБ - нет), пустой -
     * только пустой; напечатанный заряд - с топливом схематики и уровнем в окошке.
     */
    @GameTest(template = ARENA, batch = "liquid_spout", timeoutTicks = 100)
    public static void liquidChargeInSchematics(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        ServerLevel level = h.getLevel();
        BlockState charge = RocketNoses.LIQUID.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        BlockPos full = new BlockPos(14, 1, 4), empty = new BlockPos(16, 1, 4), printed = new BlockPos(14, 1, 8), printedEmpty = new BlockPos(16, 1, 8);
        h.setBlock(full, charge);
        h.setBlock(empty, charge);
        if (!(level.getBlockEntity(h.absolutePos(full)) instanceof LiquidChargeBlockEntity be)) {
            h.fail("charge not placed");
            return;
        }
        be.tank().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        ItemStack lava1000 = LiquidCharges.itemWith(new FluidStack(Fluids.LAVA, 1000)), lava500 = LiquidCharges.itemWith(new FluidStack(Fluids.LAVA, 500));
        ItemStack blank = new ItemStack(RocketNoses.LIQUID_ITEM.get());
        var req = com.simibubi.create.content.schematics.requirement.ItemRequirement.of(h.getBlockState(full), be).getRequiredItems();
        if (req.size() != 1) {
            h.fail("schematic requirement: " + req.size() + " items");
            return;
        }
        var r = req.get(0);
        if (!LiquidChargeItem.fuel(r.stack).getFluid().isSame(Fluids.LAVA) || LiquidChargeItem.fuel(r.stack).getAmount() != 1000) {
            h.fail("schematic asks for " + LiquidChargeItem.fuel(r.stack).getAmount() + " mB of " + LiquidChargeItem.fuel(r.stack).getHoverName().getString());
        }
        if (!r.matches(lava1000)) h.fail("a lava charge does not satisfy the schematic");
        if (r.matches(blank) || r.matches(lava500)) h.fail("an empty or half charge satisfies a full lava charge");
        var reqEmpty = com.simibubi.create.content.schematics.requirement.ItemRequirement.of(h.getBlockState(empty),
                level.getBlockEntity(h.absolutePos(empty))).getRequiredItems().get(0);
        if (!reqEmpty.matches(blank) || reqEmpty.matches(lava1000)) h.fail("empty charge requirement is wrong");
        // печать, как пушкой схематик
        for (BlockPos[] pair : new BlockPos[][]{{full, printed}, {empty, printedEmpty}}) {
            BlockState st = h.getBlockState(pair[0]);
            CompoundTag data = com.simibubi.create.foundation.utility.BlockHelper.prepareBlockEntityData(level, st, level.getBlockEntity(h.absolutePos(pair[0])));
            com.simibubi.create.foundation.utility.BlockHelper.placeSchematicBlock(level, st, h.absolutePos(pair[1]), r.stack.copy(), data);
        }
        if (!(level.getBlockEntity(h.absolutePos(printed)) instanceof LiquidChargeBlockEntity p) || p.fuel().getAmount() != 1000
                || !p.fuel().getFluid().isSame(Fluids.LAVA) || h.getBlockState(printed).getValue(LiquidChargeBlock.LEVEL) != 4) {
            h.fail("printed charge is not full of lava");
            return;
        }
        if (!(level.getBlockEntity(h.absolutePos(printedEmpty)) instanceof LiquidChargeBlockEntity pe) || !pe.fuel().isEmpty()) {
            h.fail("printed empty charge has fuel");
            return;
        }
        FcsMod.LOG.info("[radar_fcs test] liquid_schematic: needs a lava charge, printed full of lava");
        h.succeed();
    }

    /** Площадка ES вдоль востока: заряды (каждый - настройка блока), ядро. */
    private static void pad(GameTestHelper h, BlockPos base, List<java.util.function.Function<BlockPos, Boolean>> charges) {
        for (int y = 1; y < base.getY(); y++) h.setBlock(new BlockPos(base.getX(), y, base.getZ()), Blocks.STONE.defaultBlockState());
        h.setBlock(base, block("cbc_enhanced_shells:rocket_base").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        BlockPos p = base;
        for (var c : charges) {
            p = p.east();
            if (!c.apply(p)) h.fail("charge at " + p + " not filled");
        }
        h.setBlock(p.east(), block("createbigcannons:solid_shot").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
    }

    private static java.util.function.Function<BlockPos, Boolean> liquid(GameTestHelper h, Fluid fluid, int amount) {
        return p -> {
            h.setBlock(p, RocketNoses.LIQUID.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            if (fluid == Fluids.EMPTY) return true;
            return h.getLevel().getBlockEntity(h.absolutePos(p)) instanceof LiquidChargeBlockEntity be
                    && be.tank().fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE) == amount;
        };
    }

    private static java.util.function.Function<BlockPos, Boolean> powder(GameTestHelper h) {
        return p -> {
            h.setBlock(p, block("createbigcannons:powder_charge").defaultBlockState().trySetValue(BlockStateProperties.AXIS, Direction.Axis.X));
            return true;
        };
    }

    /**
     * Тяга ракет с жидкостными зарядами: лава 1000 мБ - 20 тиков; лава 500 мБ + пороховой - 10 + 30; пустой +
     * пороховой - 30; с модами топлива - керосин TFMG + очищенный керосин Petrochem + керосин TFMG - 300 (максимум,
     * 15 с), биодизель Diesel Generators + нафта TFMG + тяжёлая нафта Petrochem - 37 + 10 + 10.
     */
    @GameTest(template = ARENA, batch = "liquid_thrust", timeoutTicks = 200)
    public static void liquidChargesSetRocketThrust(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        Map<BlockPos, Integer> expect = new LinkedHashMap<>();
        Map<BlockPos, List<java.util.function.Function<BlockPos, Boolean>>> pads = new LinkedHashMap<>();
        pads.put(new BlockPos(6, 16, 4), List.of(liquid(h, Fluids.LAVA, 1000)));
        expect.put(new BlockPos(6, 16, 4), 20);
        pads.put(new BlockPos(6, 16, 10), List.of(liquid(h, Fluids.LAVA, 500), powder(h)));
        expect.put(new BlockPos(6, 16, 10), 40);
        pads.put(new BlockPos(6, 16, 16), List.of(liquid(h, Fluids.EMPTY, 0), powder(h)));
        expect.put(new BlockPos(6, 16, 16), 30);
        Fluid tfmgKero = fluid("tfmg:kerosene"), petroKero = fluid("petrochem:desulfurized_kerosene"), dg = fluid("createdieselgenerators:biodiesel");
        Fluid naphtha = fluid("tfmg:naphtha"), heavyNaphta = fluid("petrochem:heavy_naphta");
        boolean mods = tfmgKero != Fluids.EMPTY && petroKero != Fluids.EMPTY && dg != Fluids.EMPTY;
        if (mods) {
            // максимум: три полных заряда керосина - 3 x 100 = 300 тиков (15 с)
            pads.put(new BlockPos(6, 16, 22), List.of(liquid(h, tfmgKero, 1000), liquid(h, petroKero, 1000), liquid(h, tfmgKero, 1000)));
            expect.put(new BlockPos(6, 16, 22), 300);
            // готовое Diesel Generators и неготовое (нафты) - 37 + 10 + 10
            pads.put(new BlockPos(6, 16, 28), List.of(liquid(h, dg, 1000), liquid(h, naphtha, 1000), liquid(h, heavyNaphta, 1000)));
            expect.put(new BlockPos(6, 16, 28), 57);
        }
        for (var e : pads.entrySet()) pad(h, e.getKey(), e.getValue());
        Map<BlockPos, Integer> got = new LinkedHashMap<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (t == 10) for (BlockPos b : pads.keySet()) h.setBlock(b.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            if (t < 10) return;
            for (BlockPos b : pads.keySet()) {
                if (got.containsKey(b)) continue;
                Vec3 c = h.absoluteVec(Vec3.atBottomCenterOf(b));
                for (Entity e : h.getLevel().getEntities((Entity) null, new AABB(c, c).inflate(2.5), Es::isRocket)) {
                    got.put(b, Es.total(e));
                    break;
                }
            }
            if (got.size() == pads.size()) {
                for (BlockPos b : pads.keySet()) {
                    if (!expect.get(b).equals(got.get(b))) h.fail("rocket at " + b + ": thrust " + got.get(b) + " ticks, expected " + expect.get(b));
                }
                FcsMod.LOG.info("[radar_fcs test] liquid_thrust: thrust {} (fuel mods {})", got.values(), mods ? "on" : "off");
                // ракеты с долгой тягой улетели бы за загруженные чанки и «ожили» бы в соседних тестах
                for (BlockPos b : pads.keySet()) {
                    Vec3 c = h.absoluteVec(Vec3.atBottomCenterOf(b));
                    h.getLevel().getEntities((Entity) null, new AABB(c, c).inflate(40), Es::isRocket).forEach(Entity::discard);
                }
                h.succeed();
            } else if (t > 30) {
                h.fail("rockets did not launch: " + got);
            }
        });
    }

    private static Fluid fluid(String id) {
        return BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(id)).orElse(Fluids.EMPTY);
    }
}

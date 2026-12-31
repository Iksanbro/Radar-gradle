package com.radar.bathhouse.stove;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.Ambient;
import com.radar.bathhouse.climate.HeatMark;
import com.radar.bathhouse.climate.HeatSource;
import com.radar.bathhouse.climate.RoomLink;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.Rooms;
import com.radar.bathhouse.climate.SourceInfo;
import com.radar.bathhouse.registry.ModBlockEntities;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModParticles;
import com.radar.bathhouse.session.BathSessionTracker;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The firebox of a multiblock stove: burns fuel (or draws redstone power), keeps the temperature of the stove's
 * core (firebox + chamber + stones + cladding) and hands heat, steam and smoke to the room's gauge.
 */
public class StoveBlockEntity extends BlockEntity implements HeatSource {
    public static final int FUEL_EFFICIENCY = FuelBin.EFFICIENCY;
    public static final int MAX_FUEL = 24000;
    /** Fuel ticks that leave one portion of ash in the ash pit. */
    public static final int ASH_INTERVAL = 2400;
    public static final double STONE_MASS = 1.0;
    public static final double CLADDING_MASS = 4.0;
    public static final double CLADDING_SOFTENING = 0.03;
    /** Draft without an ash pit (or with a full one) — and with the damper shut while burning. */
    public static final double POOR_DRAFT = 0.6;
    public static final double SMOKE_RATE = 2.0;
    /** Carbon monoxide of a fire whose smoke stays in the room; with the damper shut the fire chokes and gives more. */
    public static final double MONOXIDE_RATE = 1.2;
    private static final double CHOKED_MONOXIDE = 1.5;
    /** With the damper closed a stove burns only so much of the wood. */
    private static final double DAMPED = 0.25;
    /** From this share of its highest temperature on a stove counts as full of heat. */
    private static final double NEARLY_FULL = 0.95;
    /** Heat lost on the way to a heater that stands away from the firebox, for every block of pipe. */
    private static final double PIPE_LOSS = 0.04;
    private static final double MAX_PIPE_LOSS = 0.5;
    /** Core cooling per gram of water thrown on the stones, kJ. */
    public static final double LATENT_HEAT = 0.6;
    /** A boiler steams the harder the hotter the stove is: grams per second for every degree above boiling. */
    private static final double BOILING = 100.0;
    private static final double BOILER_STEAM_PER_DEGREE = 0.25;
    private static final double BOILER_MAX_STEAM = 14.0;
    /** Heat the steam carries away from the boiler, kJ/g: most of the fire goes into steam, not into the room. */
    private static final double BOILER_LATENT_HEAT = 1.7;
    /** Grams of steam per millibucket of boiler water. */
    private static final double GRAMS_PER_MB = 2.0;
    /** The stove is written to disk again after it has changed this much, not every second. */
    private static final double SAVED_CORE_TOLERANCE = 5.0;
    private static final int SAVED_FUEL_TOLERANCE = 600;

    private final int phase;
    private final FuelBin fuel = new FuelBin(MAX_FUEL, this::setChanged);
    private final RoomLink link = new RoomLink();
    private final Ambient ambient = new Ambient();
    private double core = Double.NaN;
    private int ashProgress;
    private boolean running;
    private double savedCore = Double.NaN;
    private int savedFuel;
    @Nullable
    private StoveStructure.Assembly assembly;

    public StoveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STOVE.get(), pos, state);
        this.phase = Math.floorMod(pos.hashCode(), 20);
    }

    public FireboxType firebox() {
        return getBlockState().getBlock() instanceof FireboxBlock block ? block.type() : FireboxType.STEEL;
    }

    public StoveStructure.Assembly assembly() {
        if (assembly == null && level != null) {
            assembly = StoveStructure.assemble(level, worldPosition);
        }
        return assembly;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StoveBlockEntity stove) {
        if ((level.getGameTime() + stove.phase) % 20 == 0) {
            stove.advanceSecond();
        }
    }

    /** Everything happens once a second: the fire, the heat, the smoke. */
    public void advanceSecond() {
        if (level != null) {
            refresh();
            core += link.takeBack() / mass(); // before the fire is looked at: a stove full of heat burns less wood
            burnFuel(20);
            step(1.0);
        }
    }

    private boolean burning() {
        return firebox().burnsFuel() && !fuel.isEmpty();
    }

    private void burnFuel(int ticks) {
        if (!burning()) {
            return;
        }
        boolean damped = !Double.isNaN(core) && core >= firebox().maxCore();
        ashProgress += fuel.burn(damped ? (int) (ticks * DAMPED) : ticks);
        if (ashProgress >= ASH_INTERVAL) {
            ashProgress -= ASH_INTERVAL;
            StovePartBlockEntity ashPit = part(assembly().ashPit());
            if (ashPit != null) {
                ashPit.addAsh();
            }
        }
    }

    @Nullable
    private StovePartBlockEntity part(@Nullable BlockPos pos) {
        return pos != null && level != null && level.getBlockEntity(pos) instanceof StovePartBlockEntity part ? part : null;
    }

    /**
     * How long the wood lasts, ticks. A stove that is full of heat, because the room takes less than the fire gives, closes
     * its damper for a part of the time and burns a quarter then.
     */
    public int fuelLasts() {
        FireboxType type = firebox();
        if (!isLinked() || Double.isNaN(core) || core < type.maxCore() * NEARLY_FULL) {
            return fuel.ticks();
        }
        double open = Mth.clamp(link.taken() / (type.power() * draft() * BathConfig.SIMULATION_SPEED.get()), 0.0, 1.0);
        return Mth.floor(fuel.ticks() / (open + (1.0 - open) * DAMPED));
    }

    /** Draft factor: an ash pit that is not full lets the fire breathe. */
    public double draft() {
        if (!firebox().burnsFuel()) {
            return 1.0;
        }
        StoveStructure.Assembly asm = assembly();
        StovePartBlockEntity ashPit = part(asm.ashPit());
        double draft = ashPit != null && !ashPit.ashFull() ? 1.0 : POOR_DRAFT;
        Flue.Opening exit = asm.flue().exit(room());
        if (burning() && (exit == null ? !asm.flue().damperOpen() : !exit.open())) {
            draft *= 0.5;
        }
        return exit == null ? draft : draft * exit.pull();
    }

    /** The room the stove heats, or null. */
    @Nullable
    private RoomScan room() {
        return isLinked() ? link.room() : null;
    }

    /** The part of the heat that gets to a heater standing away from the firebox; 1 for an ordinary stove. */
    private double share() {
        return behind(assembly().pipe());
    }

    /** The part of the heat that is left behind so many blocks of pipe. */
    private static double behind(int pipe) {
        return 1.0 - Math.min(MAX_PIPE_LOSS, PIPE_LOSS * pipe);
    }

    public double mass() {
        StoveStructure.Assembly asm = assembly();
        double mass = firebox().mass() + asm.chamber().mass() + stones(asm.chamberPos()) * STONE_MASS + asm.cladding() * CLADDING_MASS;
        return asm.second() == null ? mass : mass + ChamberType.OPEN.mass() + stones(asm.second()) * STONE_MASS;
    }

    private int stones(@Nullable BlockPos heater) {
        StovePartBlockEntity part = part(heater);
        return part == null ? 0 : part.stoneCount();
    }

    public double transfer() {
        StoveStructure.Assembly asm = assembly();
        return firebox().transfer() * asm.chamber().transferFactor() * (1.0 - CLADDING_SOFTENING * asm.cladding());
    }

    private void step(double seconds) {
        StoveStructure.Assembly asm = assembly();
        FireboxType type = firebox();
        double dt = seconds * BathConfig.SIMULATION_SPEED.get();
        boolean linked = isLinked();
        double outside = ambient.temperature(level, worldPosition);
        double environment = linked ? link.roomTemperature() : outside;
        if (Double.isNaN(core)) {
            core = environment;
        }

        boolean burning = burning();
        double draft = draft();
        double power;
        if (type.burnsFuel()) {
            power = burning ? type.power() * draft : 0.0;
        } else {
            power = type.power() * level.getBestNeighborSignal(worldPosition) / 15.0;
        }
        boolean on = type.burnsFuel() ? burning : power > 0.0;
        if (core >= type.maxCore()) {
            power = 0.0;
        }

        Flue.Opening exit = asm.flue().exit(room());
        boolean draws = exit != null && exit.open();
        double toRoom = transfer() * (core - environment);
        double flueLoss = !burning && type.burnsFuel() && draws ? 0.02 * (core - outside) : 0.0;
        double steam = asm.chamber() == ChamberType.BOILER ? boil(part(asm.chamberPos()), !linked || link.demand().steam(), dt) : 0.0;
        core += ((power - toRoom - flueLoss) * dt - steam * BOILER_LATENT_HEAT) / mass();

        for (BlockPos tankPos : asm.flue().tanks()) {
            StovePartBlockEntity tank = part(tankPos);
            if (tank != null) {
                tank.heatWater(burning && core > 150.0, outside, dt);
            }
        }

        if (linked) {
            double fumes = burning && !draws ? (draft < 1.0 ? 1.5 : 1.0) * dt : 0.0;
            boolean choked = !asm.flue().damperOpen();
            link.give(toRoom * share() * dt, steam, SMOKE_RATE * fumes, MONOXIDE_RATE * (choked ? CHOKED_MONOXIDE : 1.0) * fumes);
        } else {
            link.clear();
        }

        running = on; // also while the core is at its limit
        BlockState state = getBlockState();
        if (state.getValue(FireboxBlock.LIT) != running) {
            level.setBlock(worldPosition, state.setValue(FireboxBlock.LIT, running), Block.UPDATE_ALL);
        }
        saveIfChanged();
    }

    @Override
    public double holds() {
        int mark = isLinked() ? link.demand().heat() : HeatMark.NONE;
        return mark == HeatMark.NONE ? assembly().chamber().holds() : mark;
    }

    @Override
    public boolean working() {
        return firebox().burnsFuel() ? !fuel.isEmpty() : level != null && level.getBestNeighborSignal(worldPosition) > 0;
    }

    @Override
    public boolean heating() {
        return working() || core > holds() + WARMER;
    }

    @Override
    public double output(double roomTemperature, double steam) {
        return share() * transfer() * (hottest(roomTemperature, steam) - roomTemperature);
    }

    @Override
    public double steam(double roomTemperature) {
        StovePartBlockEntity boiler = assembly().chamber() == ChamberType.BOILER ? part(assembly().chamberPos()) : null;
        return boiler == null || boiler.waterAmount() == 0 ? 0.0 : boiling(hottest(roomTemperature, Double.POSITIVE_INFINITY));
    }

    /** What the core comes to with a good fire in a room of this temperature that takes so much steam, °C. */
    private double hottest(double roomTemperature, double steam) {
        double power = firebox().power() * draft();
        double transfer = transfer();
        double hottest = roomTemperature + power / transfer;
        if (assembly().chamber() == ChamberType.BOILER && hottest > BOILING) {
            // The water takes its share, up to what it can boil away.
            double perDegree = BOILER_STEAM_PER_DEGREE * BOILER_LATENT_HEAT;
            hottest = Math.max(roomTemperature + (power - Math.min(steam, BOILER_MAX_STEAM) * BOILER_LATENT_HEAT) / transfer,
                    (power + transfer * roomTemperature + perDegree * BOILING) / (transfer + perDegree));
        }
        return Math.min(hottest, firebox().maxCore());
    }

    /** Steam of a boiler on so hot a stove, g/s. */
    private static double boiling(double core) {
        return Mth.clamp((core - BOILING) * BOILER_STEAM_PER_DEGREE, 0.0, BOILER_MAX_STEAM);
    }

    /** Turns boiler water into steam as long as the room wants any; returns grams. */
    private double boil(@Nullable StovePartBlockEntity boiler, boolean wanted, double dt) {
        if (boiler == null) {
            return 0.0;
        }
        double rate = wanted ? boiling(core) : 0.0;
        boolean boiling = rate > 0.0 && boiler.boilOff(rate * dt / GRAMS_PER_MB);
        boiler.setActive(boiling);
        return boiling ? rate * dt : 0.0;
    }

    /** Marks the chunk for saving only now and then: a stove at work changes a little every second. */
    private void saveIfChanged() {
        boolean burntOut = fuel.isEmpty() && savedFuel > 0;
        if (Math.abs(core - savedCore) < SAVED_CORE_TOLERANCE && savedFuel - fuel.ticks() < SAVED_FUEL_TOLERANCE && !burntOut) {
            return;
        }
        savedCore = core;
        savedFuel = fuel.ticks();
        setChanged();
    }

    // ------------------------------------------------------------------------------------------- HeatSource

    @Override
    public RoomLink link() {
        return link;
    }

    public boolean isLinked() {
        return level != null && link.isActive(level.getGameTime());
    }

    @Override
    public double drying() {
        return burning() ? firebox().drying() : 0.0;
    }

    @Override
    public void refresh() {
        if (level != null) {
            assembly = StoveStructure.assemble(level, worldPosition);
            if (!assembly.dressed() && !level.isClientSide) {
                dress(level, assembly);
            }
        }
    }

    /** Gives the parts the look of the firebox, and lets those in the flue fit in with it. */
    private static void dress(Level level, StoveStructure.Assembly asm) {
        StoveLook look = StoveLook.of(asm.firebox());
        for (BlockPos pos : new BlockPos[]{asm.ashPit(), asm.chamberPos(), asm.second(), asm.tunnel()}) {
            if (pos != null) {
                StovePartBlock.dress(level, pos, look);
            }
        }
        if (asm.flue().damper() != null) {
            StovePartBlock.dress(level, asm.flue().damper(), null);
        }
    }

    @Override
    public SourceInfo info(@Nullable RoomScan room) {
        StoveStructure.Assembly asm = assembly();
        Flue.Opening exit = asm.flue().exit(room);
        StovePartBlockEntity heater = part(asm.chamberPos());
        StovePartBlockEntity second = part(asm.second());
        if (second != null && (heater == null || filling(second) > filling(heater))) {
            heater = second;
        }
        return new SourceInfo(SourceInfo.Kind.STOVE, firebox(), asm.chamber(), asm.second() != null, asm.ashPit() != null, asm.flue().way(room),
                exit == null ? 1.0 : exit.pull(), asm.cladding(), heater == null ? 0 : heater.stoneCount(), heater == null ? 0 : heater.stoneCapacity(),
                heater == null ? 0.0 : heater.stoneQuality(), holds(), heating(), running, firebox().burnsFuel() && exit == null);
    }

    /** How good the filling of a heater is, to tell which of two is the better one; less than nothing for a boiler. */
    private static double filling(StovePartBlockEntity heater) {
        return heater.stoneCapacity() == 0 ? -1.0 : Math.min(0.75, (double) heater.stoneCount() / heater.stoneCapacity()) * heater.stoneQuality();
    }

    /** The heaters whose stones this stove makes hot: none, one or two. */
    public List<BlockPos> heaters() {
        StoveStructure.Assembly asm = assembly();
        return Stream.of(asm.chamber().hasStones() ? asm.chamberPos() : null, asm.second()).filter(pos -> pos != null).toList();
    }

    // ------------------------------------------------------------------------------------------- interaction

    /** Loads fuel; directly through the door (not through a fuel tunnel) a puff of smoke enters the room. */
    public void addFuel(ItemStack stack, Player player, InteractionHand hand, boolean viaTunnel) {
        if (level == null || !firebox().burnsFuel() || FuelBin.burnTicks(stack) <= 0) {
            return;
        }
        boolean wasCold = fuel.isEmpty();
        if (fuel.load(stack, player, hand) == 0) {
            player.displayClientMessage(Component.translatable("bathhouse.appliance.fuel_full").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!viaTunnel && isLinked() && !assembly().apart()) {
            link.give(0.0, 0.0, 1.5, 0.0);
        }
        level.playSound(null, worldPosition, wasCold ? SoundEvents.FIRECHARGE_USE : SoundEvents.WOOD_PLACE, SoundSource.BLOCKS,
                0.7F, 0.9F + level.random.nextFloat() * 0.2F);
        player.displayClientMessage(statusLine(), true);
    }

    /** The stove is taken down: charcoal is all that is left of its fuel. */
    public void dropContents(Level level, BlockPos pos) {
        fuel.drop(level, pos);
    }

    /** Temperature of the air around the stove. */
    private double environment() {
        return isLinked() ? link.roomTemperature() : level == null ? 15.0 : ambient.temperature(level, worldPosition);
    }

    /** Temperature of the stones of this stove's heater. */
    public double stoneTemperature() {
        return warmth(assembly().chamber().stoneHeat() * share());
    }

    /** Temperature of the stones of one of its {@link #heaters()}: the second one only gets what the smoke still has. */
    public double stoneTemperature(BlockPos heater) {
        StoveStructure.Assembly asm = assembly();
        return heater.equals(asm.second()) ? warmth(ChamberType.OPEN.stoneHeat() * behind(asm.flue().heaterDistance())) : stoneTemperature();
    }

    /** A part that is only this much of the way from the air's temperature to that of the fire. */
    private double warmth(double share) {
        double environment = environment();
        return environment + share * ((Double.isNaN(core) ? environment : core) - environment);
    }

    /** How warm one of the stove's blocks is. */
    public double temperatureOf(BlockPos pos) {
        StoveStructure.Assembly asm = assembly();
        if (pos.equals(worldPosition)) {
            return warmth(1.0);
        }
        if (pos.equals(asm.chamberPos())) {
            StovePartBlockEntity boiler = asm.chamber() == ChamberType.BOILER ? part(pos) : null;
            return boiler != null && boiler.waterAmount() > 0 ? Math.min(BOILING, warmth(1.0)) : stoneTemperature();
        }
        if (pos.equals(asm.second())) {
            return stoneTemperature(pos);
        }
        StovePartBlockEntity part = part(pos);
        if (part != null && part.waterAmount() > 0) {
            return part.waterTemperature();
        }
        int distance = asm.flue().distance(pos);
        if (distance >= 0) { // smoke cools down on its way; a brick flue is cooler outside than a steel one
            double skin = level != null && level.getBlockState(pos).is(ModBlocks.CHIMNEY.get()) ? 0.35 : 0.65;
            return warmth((burning() ? skin : skin * 0.3) * Math.pow(0.93, distance));
        }
        return warmth(0.3); // ash pit, fuel tunnel, cladding
    }

    /** How much of the water thrown on stones of this temperature becomes steam, 0..1. */
    public static double steaming(double stones, boolean hotWater) {
        return Mth.clamp((stones - 100.0) / 150.0 + (hotWater ? 0.25 : 0.0), 0.0, 1.0);
    }

    /**
     * Throws water on the heater stones.
     *
     * @return whether the water was used
     */
    public boolean throwWater(ServerLevel level, StovePartBlockEntity heater, int grams, boolean hot, Player player) {
        if (heater.stoneCount() == 0) {
            player.displayClientMessage(Component.translatable("bathhouse.stove.no_stones").withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        if (Double.isNaN(core)) {
            core = ambient.temperature(level, worldPosition);
        }
        BlockPos at = heater.getBlockPos();
        double stones = stoneTemperature(at);
        double efficiency = steaming(stones, hot);
        double x = at.getX() + 0.5;
        double y = at.getY() + 1.0;
        double z = at.getZ() + 0.5;
        if (level.getBlockState(at.above()).isFaceSturdy(level, at.above(), Direction.DOWN)) { // another heater: it comes out at the front
            Direction front = heater.getBlockState().getValue(StovePartBlock.FACING);
            x += front.getStepX() * 0.7;
            y -= 0.6;
            z += front.getStepZ() * 0.7;
        }
        if (efficiency < 0.05) {
            level.playSound(null, at, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.2F);
            level.sendParticles(ParticleTypes.SPLASH, x, y, z, 10, 0.25, 0.05, 0.25, 0.1);
            player.displayClientMessage(Component.translatable("bathhouse.appliance.stones_cold", Math.round(stones))
                    .withStyle(ChatFormatting.AQUA), true);
            return true;
        }
        double steam = grams * efficiency;
        core -= steam * LATENT_HEAT * (hot ? 0.6 : 1.0) / mass();
        RoomScan room = room();
        if (room != null && (!at.equals(assembly().second()) || room.borders(at))) {
            link.give(0.0, steam, 0.0, 0.0);
        } else if (Rooms.at(level, at) instanceof BathGaugeBlockEntity gauge) { // the second heater may stand in another room than the stove
            gauge.addVapour(steam);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            BathSessionTracker.recordThrow(serverPlayer, efficiency >= 0.95);
        }
        level.playSound(null, at, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6F + (float) efficiency * 0.4F,
                0.8F + level.random.nextFloat() * 0.4F);
        level.sendParticles(ModParticles.STEAM.get(), x, y + 0.2, z, 3 + (int) (steam / 50.0), 0.25, 0.15, 0.25, 0.025);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, x, y, z, 6, 0.3, 0.1, 0.3, 0.02);
        if (!hot && heater.crackPoorStone(level.random)) {
            level.playSound(null, at, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0F, 0.7F);
            player.displayClientMessage(Component.translatable("bathhouse.stove.stone_cracked").withStyle(ChatFormatting.RED), false);
        }
        setChanged();
        return true;
    }

    public Component statusLine() {
        refresh();
        StoveStructure.Assembly asm = assembly();
        FireboxType type = firebox();
        MutableComponent line = Component.translatable(type.translationKey()).withStyle(ChatFormatting.GOLD);
        if (asm.chamber() != ChamberType.NONE) {
            line.append(Component.literal(" + ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable(asm.chamber().translationKey()).withStyle(ChatFormatting.GOLD));
        }
        if (asm.second() != null) {
            line.append(Component.literal(" + ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable(ChamberType.OPEN.translationKey()).withStyle(ChatFormatting.GOLD));
        }
        line.append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
        line.append(Component.translatable("bathhouse.appliance.core", Math.round(Double.isNaN(core) ? 0 : core)));
        sep(line);
        if (type.burnsFuel()) {
            line.append(!fuel.isEmpty()
                    ? Component.translatable("bathhouse.appliance.fuel", StringUtil.formatTickDuration(fuel.ticks(), 20f))
                    : Component.translatable("bathhouse.appliance.no_fuel").withStyle(ChatFormatting.RED));
            sep(line);
            StovePartBlockEntity ashPit = part(asm.ashPit());
            line.append(ashPit == null
                    ? Component.translatable("bathhouse.stove.no_ash_pit").withStyle(ChatFormatting.RED)
                    : Component.translatable("bathhouse.stove.ash", ashPit.ash(), StovePartBlockEntity.MAX_ASH)
                    .withStyle(ashPit.ashFull() ? ChatFormatting.RED : ChatFormatting.GRAY));
            sep(line);
            Flue.Way way = asm.flue().way(room());
            line.append(Component.translatable(way.translationKey()).withStyle(switch (way) {
                case OUT -> ChatFormatting.GRAY;
                case NONE -> ChatFormatting.DARK_GRAY;
                case INSIDE, BLOCKED -> ChatFormatting.RED;
            }));
            Flue.Opening exit = asm.flue().exit(room());
            if (exit != null && exit.pull() < 1.0) {
                sep(line);
                line.append(Component.translatable("bathhouse.flue.pull", Math.round(exit.pull() * 100)).withStyle(ChatFormatting.YELLOW));
            }
            if (!asm.flue().damperOpen()) {
                sep(line);
                line.append(Component.translatable("bathhouse.stove.damper_closed").withStyle(burning() ? ChatFormatting.RED : ChatFormatting.YELLOW));
            }
        } else {
            int signal = level == null ? 0 : level.getBestNeighborSignal(worldPosition);
            line.append(signal > 0
                    ? Component.translatable("bathhouse.appliance.power", Math.round(signal * 100 / 15.0))
                    : Component.translatable("bathhouse.appliance.no_power").withStyle(ChatFormatting.RED));
        }
        if (asm.apart()) {
            sep(line);
            line.append(Component.translatable("bathhouse.stove.apart", asm.pipe()).withStyle(ChatFormatting.GRAY));
        }
        if (asm.cladding() > 0) {
            sep(line);
            line.append(Component.translatable("bathhouse.stove.cladding", asm.cladding()).withStyle(ChatFormatting.GRAY));
        }
        sep(line);
        line.append(!isLinked()
                ? Component.translatable("bathhouse.appliance.unlinked").withStyle(ChatFormatting.DARK_GRAY)
                : link.roomTemperature() >= holds() - 1.0
                ? Component.translatable("bathhouse.stove.holds", Math.round(holds())).withStyle(ChatFormatting.GREEN)
                : Component.translatable("bathhouse.appliance.linked").withStyle(ChatFormatting.GREEN));
        return line;
    }

    private static void sep(MutableComponent line) {
        line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
    }

    // ------------------------------------------------------------------------------------------- accessors

    public double coreTemperature() {
        return core;
    }

    public void setCoreTemperature(double core) {
        this.core = core;
    }

    public int fuel() {
        return fuel.ticks();
    }

    public void setFuel(int ticks) {
        fuel.set(ticks);
        setChanged();
    }

    public boolean running() {
        return running;
    }

    @Nullable
    public IItemHandler fuelHandler() {
        return firebox().burnsFuel() ? fuel : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!Double.isNaN(core)) {
            tag.putDouble("Core", core);
        }
        tag.putInt("Fuel", fuel.ticks());
        tag.putInt("AshProgress", ashProgress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        double savedCore = tag.contains("Core", Tag.TAG_DOUBLE) ? tag.getDouble("Core") : Double.NaN;
        core = Double.isFinite(savedCore) ? Mth.clamp(savedCore, -50.0, 1000.0) : Double.NaN;
        fuel.set(tag.getInt("Fuel"));
        ashProgress = Mth.clamp(tag.getInt("AshProgress"), 0, ASH_INTERVAL);
    }
}

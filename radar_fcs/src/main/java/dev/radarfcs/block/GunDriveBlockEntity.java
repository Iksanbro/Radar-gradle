package dev.radarfcs.block;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.radarfcs.compat.SableCompat;
import dev.radarfcs.core.AngleLimit;
import dev.radarfcs.core.Aim;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import rbasamoyai.createbigcannons.base.multiple_kinetic_interface.HasMultipleKineticInterfaces;

/**
 * Привод орудия: выход = вход x {@link #output()} (от -1 до 1). Вычислитель задаёт выход каждый тик; без команды
 * дольше {@link #HOLD_TICKS} выход останавливается сам. Передаточное число до орудия (подшипник, станок CBC, шестерни)
 * неизвестно - его знак и величина выучиваются по движению прицела (ствола): {@link #learn}.
 */
public class GunDriveBlockEntity extends SplitShaftBlockEntity implements IHaveGoggleInformation {
    public static final int HOLD_TICKS = 2;
    protected float output;
    private long commandUntil = Long.MIN_VALUE / 2;
    /** Выученный отклик орудия на выход привода (знак и величина передаточного числа). */
    private final dev.radarfcs.core.DriveResponse response = new dev.radarfcs.core.DriveResponse();
    /**
     * Пределы поворота (ползунок на боковой грани): курс - влево/вправо от «нуля» (направления орудия в момент, когда
     * ограничение включили), наклон - вверх/вниз от горизонта основания.
     */
    public AngleLimits limits;
    /** Ноль курса: угол направления орудия в осях основания (против часовой от юга), NaN - не задан. */
    private double zero = Double.NaN;
    /** Курс от нуля, накопительно (+ влево, против часовой сверху); NaN - не считали. */
    private double turned = Double.NaN;

    public GunDriveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Скорость выхода (значок на боковой грани): наибольшая доля входа 1..100 % и реверс. Вычислитель задаёт выход в
     * пределах этой доли; реверс крутит выход в обратную сторону - выученный отклик переворачивается вместе с ним.
     */
    public DriveSpeedBehaviour speed;
    /** Реверс, уже учтённый в выученном отклике (смена с доски - переворот отклика и перестройка кинетики). */
    private boolean appliedReverse;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        limits = new AngleLimits(this, this::pitch, this::limitsChanged, true);
        limits.addTo(behaviours);
        speed = new DriveSpeedBehaviour(this, this::pitch);
        speed.withCallback(v -> speedChanged());
        behaviours.add(speed);
    }

    private void speedChanged() {
        boolean r = speed.reversed();
        if (r != appliedReverse) {
            appliedReverse = r;
            response.invert();
            if (level != null && !level.isClientSide) changeOutput(output);     // выход крутится в другую сторону
        }
        float cap = speed.fraction();
        if (Math.abs(output) > cap && level != null && !level.isClientSide) changeOutput(Math.copySign(cap, output));
        setChanged();
    }

    /** Выход в кинетике: с реверсом - обратный (вычислитель и обучение работают с {@link #output}). */
    public float kineticOutput() {
        return speed != null && speed.reversed() ? -output : output;
    }

    /** Ограничение сняли совсем - ноль забывается; включат снова - ноль там, куда смотрит орудие в тот момент. */
    private void limitsChanged() {
        if (!limits.limited()) {
            zero = Double.NaN;
            turned = Double.NaN;
        }
    }

    /**
     * Курс орудия от нуля по его направлению наведения aim (мир), накопительно; + - влево (против часовой сверху),
     * как поворот вокруг «верха» основания. Ноль задаётся при первом вызове.
     */
    public double trackYaw(Vec3 aim) {
        if (level == null) return 0;
        Vec3 l = SableCompat.dirToLocal(SableCompat.containing(level, worldPosition), aim);
        if (l.x * l.x + l.z * l.z < 1e-8) return Double.isNaN(turned) ? 0 : turned;      // смотрит отвесно - курс не определён
        double h = Math.toDegrees(Math.atan2(l.x, l.z));
        if (Double.isNaN(zero)) {
            zero = h;
            turned = 0;
            setChanged();
        }
        double t = Double.isNaN(turned) ? Aim.wrap180(h - zero) : AngleLimit.unwrap(turned, h - zero);
        if (t != turned) {
            turned = t;
            setChanged();
        }
        return t;
    }

    /** Курс направления dir от нуля (без накопления: для проверки, достижимо ли оно), + влево. */
    public double yawOf(Vec3 dir) {
        if (level == null || Double.isNaN(zero)) return Double.NaN;
        Vec3 l = SableCompat.dirToLocal(SableCompat.containing(level, worldPosition), dir);
        if (l.x * l.x + l.z * l.z < 1e-8) return Double.NaN;
        return Aim.wrap180(Math.toDegrees(Math.atan2(l.x, l.z)) - zero);
    }

    public double turned() {
        return turned;
    }

    public Direction facing() {
        return getBlockState().getValue(DirectionalKineticBlock.FACING);
    }

    public boolean pitch() {
        return getBlockState().getValue(GunDriveBlock.PITCH);
    }

    public float output() {
        return output;
    }

    @Override
    public float getRotationSpeedModifier(Direction face) {
        if (hasSource() && face != getSourceFacing()) return kineticOutput();
        return 1;
    }

    /** Скорость входа, об/мин (0 - нет вращения, перегрузка или вращение пришло через выход). */
    public double inputRpm() {
        return isOverStressed() || fedThroughOutput() ? 0 : Math.abs(getSpeed());
    }

    /**
     * Вращение пришло со стороны выхода: свой вход стоит, а вал выхода крутит сцепленный привод. Это не питание - иначе
     * привод без мотора считался главным, и тот, что с мотором, уступал ему. У привода с шестернёй вал насквозь: можно с обеих сторон.
     */
    private boolean fedThroughOutput() {
        return outputCog() == null && worldPosition.relative(facing()).equals(source);
    }

    /** Оценка отклика: градусов/тик на единицу выхода при текущем входе (со знаком). */
    public double rate() {
        return response.rate(inputRpm());
    }

    /** Выученный отклик со знаком: градусов/тик на 1 об/мин выхода. */
    public double gain() {
        return response.gain();
    }

    /** Сколько раз выученный знак сменился. */
    public int signFlips() {
        return response.signFlips();
    }

    /** В направлении dir (знак выхода) орудие упёрлось в предел - туда не крутить. */
    public boolean blocked(int dir) {
        return level != null && response.blocked(dir, level.getGameTime());
    }

    /** Выход на этот тик (вычислитель). */
    public void command(float out) {
        if (level == null) return;
        commandUntil = level.getGameTime() + HOLD_TICKS;
        float cap = speed == null ? 1 : speed.fraction();                  // скорость выхода (значок на грани)
        apply(Math.max(-cap, Math.min(cap, out)));
    }

    /**
     * Перестройка кинетической сети при смене выхода проводит блоки за приводом через ноль и обратно: Create прибавляет
     * им «мерцание» (+5 за каждый переход через ноль, -1 за тик) и ломает блок, который передаёт вращение дальше (станок
     * CBC с валом к другим станкам, вал, редуктор), если у него оно больше 128 (защита от быстрых часов). Если выход
     * привода идёт не в кольцо подшипника (там поправки нужны часто, а шестерня у кольца дальше вращение не передаёт),
     * мелкие поправки - не чаще раза в {@link #MIN_GAP} тиков (крупные, смена направления и остановка - сразу), и привод
     * не превышает запас «мерцания».
     */
    private static final int FLICKER_COST = 10, FLICKER_LIMIT = 100, FLICKER_STOP_LIMIT = 120, MIN_GAP = 5;
    /** Смена выхода не меньше этой - сразу (иначе - не чаще раза в MIN_GAP тиков). */
    public static final float BIG_STEP = 0.1f;
    private int flicker;
    private long flickerTick, lastChange = Long.MIN_VALUE / 2;
    private boolean feedsBearing;
    private long bearingCheck = Long.MIN_VALUE / 2;

    private void apply(float out) {
        float q = Math.max(-1, Math.min(1, Math.round(out * 200) / 200f));
        if (q == output) return;
        boolean stop = q == 0, sameDir = q != 0 && output != 0 && Math.signum(q) == Math.signum(output);
        float step = Math.abs(q - output);
        // мелкие изменения в ту же сторону не перестраивают кинетическую сеть
        if (sameDir && step < 0.02f) return;
        long now = level == null ? 0 : level.getGameTime();
        flicker = (int) Math.max(0, flicker - Math.max(0, now - flickerTick));
        flickerTick = now;
        if (!feedsBearing(now)) {
            // мелкая поправка (в ту же сторону, с места или разворот на малом ходу): не чаще раза в MIN_GAP тиков и
            // только пока израсходовано меньше половины запаса «мерцания» - остальное бережётся для манёвров (цель
            // перескочила - без запаса привод не развернётся; толчки туда-обратно у цели съедали весь запас за 20 тиков).
            // Остановка - сразу: иначе привод ползёт мимо цели
            if (!stop && step < BIG_STEP && (now - lastChange < MIN_GAP || flicker + FLICKER_COST > FLICKER_LIMIT / 2)) return;
            // запас исчерпан: выход пока прежний (остановка - с меньшим запасом, она нужнее). Но если нужно в обратную
            // сторону или вдвое медленнее - остановиться: иначе привод так и крутит полным ходом мимо цели
            // (подшипник за валом мотало туда-обратно на полной скорости)
            if (flicker + FLICKER_COST > (stop ? FLICKER_STOP_LIMIT : FLICKER_LIMIT)) {
                boolean overshoot = output != 0 && (!sameDir || Math.abs(q) < 0.5f * Math.abs(output));
                if (stop || !overshoot || flicker + FLICKER_COST > FLICKER_STOP_LIMIT) return;
                q = 0;
            }
        }
        flicker += FLICKER_COST;
        lastChange = now;
        changeOutput(q);
    }

    /** Сменить выход и перестроить кинетику за приводом (здесь - вал выхода спереди: отсоединить и подсоединить заново). */
    protected void changeOutput(float q) {
        detachKinetics();
        output = q;
        attachKinetics();
        sendData();
    }

    /** Встроенная выходная шестерня (привод с Simulated) или null - выход валом спереди. */
    @org.jetbrains.annotations.Nullable
    public com.simibubi.create.content.kinetics.base.KineticBlockEntity outputCog() {
        return null;
    }

    /**
     * Выход привода крутит кольцо подшипника (орудия или Aeronautics) - прямо, через шестерню у кольца (малую вплотную
     * сбоку или большую по диагонали) или через прямые валы до неё. Create ломает блок за частыми поправками, только когда
     * вращение приходит в него, а он уже крутится от другого источника (станок CBC на двух приводах); в такой цепочке
     * источник один - вал и шестерня целы и при «мерцании» в тысячу (тест `gunBearingTurretThroughIdlerAndLargeCog`; с Aeronautics выход - шестерня привода, см. `GunDriveCogBlockEntity`).
     */
    private boolean feedsBearing(long now) {
        if (now - bearingCheck < 40 || level == null) return feedsBearing;
        bearingCheck = now;
        feedsBearing = outputFeedsBearing();
        return feedsBearing;
    }

    /** Выход крутит кольцо подшипника (см. {@link #feedsBearing}); переопределяет привод с выходной шестернёй. */
    protected boolean outputFeedsBearing() {
        BlockPos out = worldPosition.relative(facing());
        // прямые валы вдоль выхода
        for (int i = 0; i < 8 && level.isLoaded(out) && isShaft(level.getBlockState(out)); i++) out = out.relative(facing());
        boolean f = isBearing(out);
        if (!f && level.isLoaded(out)) {
            BlockState st = level.getBlockState(out);
            if (com.simibubi.create.content.kinetics.simpleRelays.ICogWheel.isSmallCog(st)) {
                for (Direction d : Direction.values()) {
                    if (isBearing(out.relative(d))) {
                        f = true;
                        break;
                    }
                }
            } else if (com.simibubi.create.content.kinetics.simpleRelays.ICogWheel.isLargeCog(st)) {
                // по диагонали в плоскости шестерни
                for (int dx = -1; dx <= 1 && !f; dx++) for (int dy = -1; dy <= 1 && !f; dy++) for (int dz = -1; dz <= 1 && !f; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 2 && isBearing(out.offset(dx, dy, dz))) f = true;
                }
            }
        }
        return f;
    }

    /**
     * Сколько тиков, скорее всего, продержится следующий выход: в кольцо подшипника - тик (поправки сразу), иначе -
     * не меньше {@link #MIN_GAP} и сколько нужно, чтобы запас «мерцания» снова позволил смену. Турель рассчитывает
     * команду на это время: выход, рассчитанный на тик и простоявший 10, - перелёт в разы.
     */
    public int holdTicks() {
        if (level == null) return 1;
        long now = level.getGameTime();
        if (feedsBearing(now)) return 1;
        int f = (int) Math.max(0, flicker - Math.max(0, now - flickerTick)) + FLICKER_COST;
        return Math.max(MIN_GAP, f + FLICKER_COST - FLICKER_LIMIT);
    }

    /** Наименьший выход, с которого привод трогается при скудном запасе «мерцания» (мелкие поправки тогда не проходят). */
    public static final float MIN_START = BIG_STEP + 0.01f;

    /**
     * Запас «мерцания» скуден: мелкие поправки не проходят, выход меняется только крупно - тронуться и остановиться
     * (кольцо подшипника - никогда). Турель тогда не подстраивает выход на ходу: трогается, катится и останавливается у
     * цели - иначе после бурного манёвра привод дёргался импульсами по тику (тронулся - вычислитель, пересчитав команду
     * на выросшее время удержания, просил «вдвое медленнее» - привод останавливался) и полз к цели минутами.
     */
    public boolean tight() {
        if (level == null) return false;
        long now = level.getGameTime();
        if (feedsBearing(now)) return false;
        int f = (int) Math.max(0, flicker - Math.max(0, now - flickerTick));
        return f + FLICKER_COST > FLICKER_LIMIT / 2;
    }

    // ---- приводы, сцепленные выходами ----

    /** Выходная шестерня привода с Simulated -> её привод (ставит {@code GunDriveCogBlockEntity}; без Simulated их нет). */
    public static Function<KineticBlockEntity, GunDriveBlockEntity> cogOwner = n -> null;
    /**
     * Соседи блока в кинетике Create - по её открытому API. С Simulated поиск ставит {@code GunDriveCogBlockEntity}:
     * кольцо подшипника и шестерня привода - вторая кинетика блока, по позиции соседа их не найти.
     */
    public static Function<KineticBlockEntity, List<KineticBlockEntity>> neighbourLookup = GunDriveBlockEntity::plainNeighbours;

    private Set<BlockPos> coupled = Set.of();
    private long coupledCheck = Long.MIN_VALUE / 2;

    /**
     * Приводы, выход которых сцеплен с выходом этого (шестерни, валы, кольцо подшипника - одна связка Create): два таких
     * привода с разными выходами - два источника в одном кольце сети, и Create ломает блок, как только они на долю тика
     * разойдутся (стресс-тест: два привода курса на одном кольце подшипника). Обход сети - раз в 2 с.
     */
    public Set<BlockPos> coupledDrives() {
        if (level == null || level.isClientSide) return Set.of();
        long now = level.getGameTime();
        if (now - coupledCheck < 40) return coupled;
        coupledCheck = now;
        coupled = findCoupled();
        return coupled;
    }

    /** Блоки выхода, с которых обходится сеть Create: вал спереди (с шестернёй - сама шестерня). */
    protected List<KineticBlockEntity> outputStarts() {
        KineticBlockEntity n = kineticAt(level, worldPosition.relative(facing()), worldPosition);
        return n != null && hasShaft(n, facing().getOpposite()) ? List.of(n) : List.of();
    }

    /** Своя кинетика привода (вал, шестерня) - обход через неё не идёт. */
    protected boolean ownPart(KineticBlockEntity n) {
        return n == this;
    }

    private Set<BlockPos> findCoupled() {
        Set<BlockPos> out = new HashSet<>();
        ArrayDeque<KineticBlockEntity> queue = new ArrayDeque<>();
        Set<KineticBlockEntity> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (KineticBlockEntity s : outputStarts()) {
            // своя шестерня - начало обхода; спереди может стоять и другой привод, выходом к этому
            if (seen.add(s) && (ownPart(s) || !reachedDrive(s, out))) queue.add(s);
        }
        while (!queue.isEmpty() && seen.size() < 512) {
            KineticBlockEntity be = queue.poll();
            shaftDrivesAt(be, out);
            for (KineticBlockEntity n : neighbourLookup.apply(be)) {
                if (!ownPart(n) && seen.add(n) && !reachedDrive(n, out)) queue.add(n);
            }
        }
        return Set.copyOf(out);
    }

    /** Обход дошёл до другого привода (через него не идёт); его выходная шестерня - сцепка. true - n это привод. */
    private boolean reachedDrive(KineticBlockEntity n, Set<BlockPos> out) {
        GunDriveBlockEntity owner = cogOwner.apply(n);
        if (owner != null && owner != this) out.add(owner.getBlockPos());
        if (n instanceof GunDriveBlockEntity d && d != this && d.outputCog() == null
                && d.getBlockPos().relative(d.facing()).equals(worldPosition)) out.add(d.getBlockPos());
        return owner != null || n instanceof GunDriveBlockEntity;
    }

    /**
     * Приводы с выходом валом, упёртым в блок be. По положению, а не по связям Create: у стоящего привода передаточное
     * число выхода 0, и Create не считает его связанным с валом перед ним. Вал должен быть у самой be: у шестерни
     * привода и кольца подшипника (вторые кинетики блока) валов нет, у станка CBC курс и наклон не сцеплены.
     */
    private void shaftDrivesAt(KineticBlockEntity be, Set<BlockPos> out) {
        for (Direction d : Direction.values()) {
            BlockPos p = be.getBlockPos().relative(d);
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof GunDriveBlockEntity o && o != this && o.outputCog() == null
                    && o.facing() == d.getOpposite() && kineticAt(level, be.getBlockPos(), p) == be && hasShaft(be, d)) out.add(o.getBlockPos());
        }
    }

    /** Кинетика блока at со стороны соседа from: у станка CBC их две (валы курса и наклона), у остальных - сам блок. */
    private static KineticBlockEntity kineticAt(Level level, BlockPos at, BlockPos from) {
        BlockEntity be = level.isLoaded(at) ? level.getBlockEntity(at) : null;
        if (be instanceof HasMultipleKineticInterfaces m) return m.getInterfacingBlockEntity(from);
        return be instanceof KineticBlockEntity k ? k : null;
    }

    private static boolean hasShaft(KineticBlockEntity be, Direction side) {
        BlockState st = be.getBlockState();
        return st.getBlock() instanceof IRotate r && r.hasShaftTowards(be.getLevel(), be.getBlockPos(), st, side);
    }

    protected static List<KineticBlockEntity> plainNeighbours(KineticBlockEntity be) {
        if (be.getLevel() == null || !(be.getBlockState().getBlock() instanceof IRotate block)) return List.of();
        List<BlockPos> at = new ArrayList<>();
        for (Direction d : Direction.values()) at.add(be.getBlockPos().relative(d));
        List<KineticBlockEntity> out = new ArrayList<>();
        for (BlockPos p : be.addPropagationLocations(block, be.getBlockState(), at)) {
            KineticBlockEntity n = kineticAt(be.getLevel(), p, be.getBlockPos());
            if (n != null && (RotationPropagator.isConnected(be, n) || RotationPropagator.isConnected(n, be))) out.add(n);
        }
        return out;
    }

    /** Простой вал (открытый или в корпусе); шестерня - тоже наследник вала в Create, но она не вал. */
    private boolean isShaft(BlockState st) {
        if (com.simibubi.create.content.kinetics.simpleRelays.ICogWheel.isSmallCog(st)
                || com.simibubi.create.content.kinetics.simpleRelays.ICogWheel.isLargeCog(st)) return false;
        return st.getBlock() instanceof com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock
                || st.getBlock() instanceof com.simibubi.create.content.kinetics.base.AbstractEncasedShaftBlock;
    }

    protected boolean isBearing(BlockPos p) {
        if (level == null || !level.isLoaded(p)) return false;
        var be = level.getBlockEntity(p);
        // по имени класса: класс подшипника орудия без Simulated не загружается
        String n = be == null ? "" : be.getClass().getSimpleName();
        return n.equals("GunBearingBlockEntity") || n.contains("SwivelBearing");
    }

    /** Наблюдение: за прошлый тик орудие повернулось вокруг оси этого привода на observedDeg. */
    public void learn(double observedDeg) {
        followInputDirection();
        response.learn(observedDeg, output, inputRpm(), level == null ? 0 : level.getGameTime());
    }

    /** Прошлый тик орудие не наводилось: наблюдения нет. */
    public void skipLearn() {
        followInputDirection();
        response.skip(output);
    }

    /** Направление входа - знак скорости вала питания (последний ненулевой); 0 - ещё не известно. */
    private int inputSign;

    /**
     * Вход крутится в обратную сторону (игрок развернул мотор, перещёлкнул реверсивный редуктор перед приводом): тот же
     * выход теперь крутит орудие в другую сторону - выученный знак отклика переворачивается сразу, как при реверсе
     * выхода. Раньше отклик учился по модулю входа, и знак переучивался только после нескольких несогласных
     * наблюдений; если цель была почти позади, кратчайший путь менял сторону каждый тик, наблюдения сразу после смены
     * направления не учитываются - орудие качалось на месте (стресс-тест: моторы развернули и разогнали).
     */
    private void followInputDirection() {
        if (isOverStressed() || fedThroughOutput()) return;
        int s = (int) Math.signum(getSpeed());
        if (s == 0) return;
        if (inputSign != 0 && s != inputSign) {
            response.invert();
            setChanged();
        }
        inputSign = s;
    }

    /** Без вычислителя (ушёл, выгружен, орудие простаивает) - выход останавливается. */
    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        followInputDirection();
        if (output != 0 && level.getGameTime() > commandUntil) {
            apply(0);
            response.skip(0);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.radar_fcs.gun_drive").withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("    ").append(Component.translatable(pitch() ? "radar_fcs.drive.mode_pitch" : "radar_fcs.drive.mode_yaw")
                .withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("    ").append(Component.translatable("radar_fcs.drive.output",
                String.format(Locale.ROOT, "%.0f", output * 100)).withStyle(ChatFormatting.GRAY)));
        if (inputRpm() <= 0) tooltip.add(Component.literal("    ").append(Component.translatable("radar_fcs.controller.no_rotation")
                .withStyle(ChatFormatting.GOLD)));
        if (limits.limited()) tooltip.add(Component.literal("    ").append(Component.translatable("radar_fcs.angle_limit.goggles",
                limits.formatValue()).withStyle(ChatFormatting.GRAY)));
        if (speed.reversed() || speed.fraction() < 1) tooltip.add(Component.literal("    ").append(Component.translatable(
                "radar_fcs.drive.speed.goggles", speed.formatValue()).withStyle(ChatFormatting.GRAY)));
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putFloat("Output", output);
        if (!clientPacket) {
            tag.putDouble("Gain", response.magnitude());
            tag.putInt("GainSign", response.sign());
            tag.putInt("GainAgree", response.agreement());
            if (inputSign != 0) tag.putInt("InputSign", inputSign);
            if (!Double.isNaN(zero)) tag.putDouble("YawZero", zero);
            if (!Double.isNaN(turned)) tag.putDouble("Turned", turned);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        float out = tag.getFloat("Output");
        output = Float.isFinite(out) ? Math.max(-1, Math.min(1, out)) : 0;
        appliedReverse = speed != null && speed.reversed();          // сохранённый отклик - уже с этим реверсом
        if (!clientPacket && tag.contains("Gain")) {
            response.restore(tag.getDouble("Gain"), tag.getInt("GainSign"), tag.getInt("GainAgree"));
        }
        if (!clientPacket) inputSign = Integer.signum(tag.getInt("InputSign"));
        if (!clientPacket) {
            zero = AngleLimits.savedAngle(tag, "YawZero");
            turned = AngleLimits.savedAngle(tag, "Turned");
        }
    }
}

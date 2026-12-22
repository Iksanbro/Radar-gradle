package dev.radarfcs.compat.sim;

import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.radarfcs.FcsMod;
import dev.radarfcs.block.GunDriveBlockEntity;
import dev.simulated_team.simulated.util.extra_kinetics.ExtraBlockPos;
import dev.simulated_team.simulated.util.extra_kinetics.ExtraKinetics;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Привод орудия при Simulated: вал насквозь (вход идёт дальше без изменений - на нём можно ставить следующий привод) и
 * выходная шестерня, скорость которой = скорость вала x выход привода. Вал и шестерня - две кинетики блока, связанные
 * между собой (Simulated): вал -> шестерня с передаточным числом «выход», обратно - 1/выход, так что нагрузка за
 * шестернёй честно ложится на вал. При смене выхода перестраивается только сторона шестерни: вал насквозь и всё, что на
 * нём дальше, не проходят через ноль (стандартный сброс второй кинетики задел бы и их - её позиция совпадает с позицией
 * блока).
 */
public class GunDriveCogBlockEntity extends GunDriveBlockEntity implements ExtraKinetics {
    /** Обход сети от выхода любого привода узнаёт выходные шестерни этих приводов и кольца подшипников (вторые кинетики). */
    static void initLookup() {
        GunDriveBlockEntity.cogOwner = n -> n instanceof OutputCog oc ? oc.parent : null;
        GunDriveBlockEntity.neighbourLookup = GunDriveCogBlockEntity::connected;
    }

    @SuppressWarnings("unchecked")
    private static List<KineticBlockEntity> connected(KineticBlockEntity be) {
        if (be.getLevel() == null) return List.of();
        if (!reflectionFailed) {
            try {
                if (neighbours == null) initReflection();
                return (List<KineticBlockEntity>) neighbours.invoke(null, be);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // метода нет - предупреждение напишет resetCogSide при первой смене выхода; разовая ошибка - только этот поиск
            }
        }
        return plainNeighbours(be);                                         // валы и шестерни, без колец подшипников
    }

    /** Выходная шестерня - вторая кинетика блока. */
    public static class OutputCog extends KineticBlockEntity implements ExtraKinetics.ExtraKineticsBlockEntity {
        private final GunDriveCogBlockEntity parent;

        OutputCog(BlockEntityType<?> type, BlockPos pos, BlockState state, GunDriveCogBlockEntity parent) {
            // позиция - ExtraBlockPos: по ней Simulated отличает вторую кинетику блока
            super(type, new ExtraBlockPos(pos), state);
            this.parent = parent;
        }

        @Override
        public KineticBlockEntity getParentBlockEntity() {
            return parent;
        }

        /** Обратно - к валу привода: 1/выход (выход 0 - шестерня от вала отсоединена). */
        @Override
        public float propagateRotationTo(KineticBlockEntity target, BlockState stateFrom, BlockState stateTo, BlockPos diff,
                                         boolean connectedViaAxes, boolean connectedViaCogs) {
            if (target == parent) return parent.kineticOutput() == 0 ? 0 : 1 / parent.kineticOutput();
            return super.propagateRotationTo(target, stateFrom, stateTo, diff, connectedViaAxes, connectedViaCogs);
        }

        /** Большие шестерни - по диагонали. */
        @Override
        protected boolean canPropagateDiagonally(IRotate block, BlockState state) {
            return true;
        }

        /** Своей нагрузки у шестерни нет (нагрузка привода - на валу). */
        @Override
        public float calculateStressApplied() {
            return 0;
        }
    }

    private final OutputCog cog;

    public GunDriveCogBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        cog = new OutputCog(type, pos, state, this);
    }

    @Override
    public KineticBlockEntity getExtraKinetics() {
        return cog;
    }

    /** Шестерня связана с валом (передаточное число - выход привода). */
    @Override
    public boolean shouldConnectExtraKinetics() {
        return true;
    }

    @Override
    public String getExtraKineticsSaveName() {
        return "OutputCog";
    }

    @Override
    public KineticBlockEntity outputCog() {
        return cog;
    }

    /** Вал проходит насквозь: обе стороны - со скоростью входа. */
    @Override
    public float getRotationSpeedModifier(Direction face) {
        return 1;
    }

    /** Вал -> шестерня: передаточное число - выход привода (0 - шестерня стоит, от вала отсоединена). */
    @Override
    public float propagateRotationTo(KineticBlockEntity target, BlockState stateFrom, BlockState stateTo, BlockPos diff,
                                     boolean connectedViaAxes, boolean connectedViaCogs) {
        if (target == cog) return kineticOutput();
        return super.propagateRotationTo(target, stateFrom, stateTo, diff, connectedViaAxes, connectedViaCogs);
    }

    /**
     * Частые поправки безопасны, если в том, что крутится от шестерни, нет станка CBC: Create ломает блок за частыми
     * сменами скорости, только когда вращение приходит в него от второго источника - так бывает со станком на двух
     * приводах (курс и наклон). Кольцо подшипника, шестерни, валы за шестернёй - один источник.
     */
    @Override
    protected boolean outputFeedsBearing() {
        if (level == null || cog.getSpeed() == 0) return !drivesMountNearby();
        try {
            if (neighbours == null) initReflection();
            java.util.ArrayDeque<KineticBlockEntity> queue = new java.util.ArrayDeque<>();
            java.util.Set<KineticBlockEntity> seen = new java.util.HashSet<>();
            queue.add(cog);
            seen.add(cog);
            while (!queue.isEmpty() && seen.size() < 64) {
                KineticBlockEntity be = queue.poll();
                @SuppressWarnings("unchecked")
                List<KineticBlockEntity> list = (List<KineticBlockEntity>) neighbours.invoke(null, be);
                for (KineticBlockEntity n : list) {
                    if (n == this || !seen.add(n)) continue;
                    // только то, что крутится от этой шестерни (источник - предыдущий блок цепочки)
                    if (!n.hasSource() || !n.source.equals(be.getBlockPos())) continue;
                    if (isMount(n)) return false;
                    queue.add(n);
                }
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return !drivesMountNearby();
        }
    }

    private static boolean isMount(KineticBlockEntity be) {
        String n = be.getClass().getName();
        return n.startsWith("rbasamoyai.createbigcannons") && n.toLowerCase(java.util.Locale.ROOT).contains("mount");
    }

    /** Без обхода сети: станок CBC через одну шестерню от привода. */
    private boolean drivesMountNearby() {
        Direction.Axis ax = facing().getAxis();
        for (Direction d : Direction.values()) {
            if (d.getAxis() == ax) continue;
            BlockPos p = worldPosition.relative(d);
            for (Direction e : Direction.values()) {
                if (level.isLoaded(p.relative(e)) && level.getBlockEntity(p.relative(e)) instanceof KineticBlockEntity k && isMount(k)) return true;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        cog.tick();
    }

    /** Выход - шестерня: обход сети идёт от неё. */
    @Override
    protected List<KineticBlockEntity> outputStarts() {
        return List.of(cog);
    }

    @Override
    protected boolean ownPart(KineticBlockEntity n) {
        return n == this || n == cog;
    }

    /**
     * Сменить выход: перестраивается только сторона шестерни - всё, что крутится от неё, сбрасывается (как Create при
     * снятии источника), шестерня теряет скорость и снова получает её от вала уже с новым передаточным числом.
     */
    @Override
    protected void changeOutput(float q) {
        output = q;
        if (level == null || level.isClientSide) return;
        if (!resetCogSide()) {
            // нет доступа к сбросу Create - как раньше: весь привод отсоединить и подсоединить
            cog.detachKinetics();
            detachKinetics();
            cog.removeSource();
            attachKinetics();
            cog.attachKinetics();
        } else {
            cog.removeSource();
            cog.attachKinetics();
        }
        sendData();
    }

    private static Method neighbours, missing;
    private static boolean reflectionFailed;

    private static void initReflection() throws ReflectiveOperationException {
        Method n = RotationPropagator.class.getDeclaredMethod("getConnectedNeighbours", KineticBlockEntity.class);
        Method m = RotationPropagator.class.getDeclaredMethod("propagateMissingSource", KineticBlockEntity.class);
        n.setAccessible(true);
        m.setAccessible(true);
        missing = m;
        neighbours = n;
    }

    /** Сбросить то, что крутится от шестерни (не трогая вал насквозь); false - не удалось. */
    private boolean resetCogSide() {
        if (reflectionFailed) return false;
        try {
            if (neighbours == null) initReflection();
            @SuppressWarnings("unchecked")
            List<KineticBlockEntity> list = (List<KineticBlockEntity>) neighbours.invoke(null, cog);
            for (KineticBlockEntity n : list) {
                if (n == this || n == cog || !n.hasSource()) continue;
                // источник соседа - шестерня (её позиция совпадает с позицией блока, а вал к соседям сбоку не подходит)
                if (n.source.equals(worldPosition)) missing.invoke(null, n);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            reflectionFailed = true;
            FcsMod.LOG.warn("[radar_fcs] gun drive: Create kinetics reset not available, the whole drive is rebuilt on output change: {}", e.toString());
            return false;
        }
    }
}

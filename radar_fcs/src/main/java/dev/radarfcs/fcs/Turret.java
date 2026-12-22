package dev.radarfcs.fcs;

import dev.radarfcs.core.Aim;

import dev.radarfcs.core.AngleLimit;

import dev.radarfcs.block.GunDriveBlockEntity;
import dev.radarfcs.block.SightBlockEntity;
import dev.radarfcs.compat.SableCompat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Сборное орудие: прицел, приводы и станки CBC одной орудийной сети. Вычислитель наводит не станок, а всю постройку:
 * приводы (на подшипники Aeronautics, валы станка) поворачивают её так, чтобы направление прицела совпало с решением. Огонь - станками CBC орудия
 * или, если их нет, сигналом редстоуна от прицела.
 */
public final class Turret {
    /** Прицел орудия или null: тогда направление наведения - ствол ведущего станка. */
    @Nullable public final BlockPos sight;
    /** Ключ орудия: прицел или (без прицела) первый станок. */
    public final BlockPos key;
    public List<BlockPos> drives = List.of();
    public List<BlockPos> mounts = List.of();
    /** Орудийные сети орудия - по ним настройки (тип, автоприцел, стрельба, имя). */
    public java.util.Set<UUID> networks = java.util.Set.of();

    public GunSettings settings(Level level) {
        return dev.radarfcs.link.GunLinks.settingsOf(level, networks);
    }
    /** Направление наведения прошлого тика - по нему приводы учат свой отклик. */
    @Nullable private Vec3 prevAim;
    private long prevTick = Long.MIN_VALUE / 2;
    /** Нужное направление прошлого тика и сглаженная скорость его поворота (курс, наклон), градусов/тик. */
    @Nullable private Vec3 prevWant;
    private double ffYaw, ffPitch;
    /** Основная пушка из настроек орудия (станок орудия) или null. */
    @Nullable public BlockPos main;
    /** Состояние, которое наводит орудие (остальные станки орудия только стреляют вместе с ним). */
    @Nullable public BlockPos leader;

    // решение ведущего на этот тик - для остальных станков орудия
    public boolean fire;
    /** Последний расчёт приводов: нужное направление за пределами поворота приводов (стоят у предела). */
    public boolean outOfArc;
    /** Последний расчёт приводов: привод упёрся (предел наклона станка, препятствие) и туда не крутит. */
    public boolean atStop;
    public long fireTick = Long.MIN_VALUE / 2;

    public Turret(@Nullable BlockPos sight, BlockPos key) {
        this.sight = sight == null ? null : sight.immutable();
        this.key = key.immutable();
    }

    @Nullable
    public SightBlockEntity sightEntity(Level level) {
        return sight != null && level.isLoaded(sight) && level.getBlockEntity(sight) instanceof SightBlockEntity s && !s.isRemoved() ? s : null;
    }

    public List<GunDriveBlockEntity> driveEntities(Level level) {
        List<GunDriveBlockEntity> out = new ArrayList<>();
        for (BlockPos p : drives) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof GunDriveBlockEntity d && !d.isRemoved()) out.add(d);
        }
        return out;
    }

    /**
     * Приводы орудия (выдают вращение - на подшипник, вал станка CBC...): курс - вокруг «верха» основания привода
     * курса, наклон - вокруг горизонтали, перпендикулярной направлению наведения. Выход привода пропорционален
     * нужному повороту (дойти примерно за {@link #DRIVE_TICKS} тиков) по выученному отклику; отклик учится по тому,
     * как на самом деле повернулось направление наведения за прошлый тик.
     *
     * @param aim   фактическое направление наведения (прицел или ствол)
     * @param after направление наведения для команды (обычно то же aim)
     * @return true - нужному приводу не подано вращение
     */
    public boolean drive(Level level, List<GunDriveBlockEntity> list, Vec3 aim, Vec3 after, Vec3 want, double deadband, long now) {
        if (list.isEmpty()) return false;
        Vec3 a = aim.normalize(), d = want.normalize();
        Vec3 up = new Vec3(0, 1, 0);
        for (GunDriveBlockEntity dr : list) {
            if (!dr.pitch()) {
                up = SableCompat.dirToWorld(SableCompat.containing(level, dr.getBlockPos()), up).normalize();
                break;
            }
        }
        Vec3 pitchAxis = a.cross(up);
        boolean fresh = prevAim != null && prevTick == now - 1;
        // обучение: поворот за прошлый тик вокруг оси каждого привода
        for (GunDriveBlockEntity dr : list) {
            if (!fresh) {
                dr.skipLearn();
                continue;
            }
            Vec3 axis = dr.pitch() ? pitchAxis : up;
            if (axis.lengthSqr() >= 1e-6) dr.learn(Math.toDegrees(signedAngle(prevAim, a, axis.normalize())));
            // ствол вертикально: ось наклона не определена - наклон по изменению высоты ствола (иначе привод, давящий в
            // предел станка в зените, не узнавал, что крутит не туда, и орудие так и стояло стволом вверх)
            else if (dr.pitch()) dr.learn(elevationDeg(a) - elevationDeg(prevAim));
            else dr.skipLearn();
        }
        // упреждение: нужное направление само поворачивается (цель движется) - приводы ведут его с той же скоростью,
        // а не догоняют с отставанием; скачок (смена цели) - не скорость
        double fy = 0, fp = 0;
        boolean ff = fresh && prevWant != null;
        if (ff) {
            fy = Math.toDegrees(signedAngle(prevWant, d, up));
            fp = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, d.dot(up)))) - Math.asin(Math.max(-1, Math.min(1, prevWant.dot(up)))));
            ff = Math.abs(fy) <= FF_MAX && Math.abs(fp) <= FF_MAX;
        }
        if (ff) {
            ffYaw += 0.5 * (fy - ffYaw);
            ffPitch += 0.5 * (fp - ffPitch);
        } else {
            ffYaw = ffPitch = 0;
        }
        prevWant = d;
        prevAim = a;
        prevTick = now;
        // команда: сначала курс, затем наклон уже повёрнутого направления
        Vec3 s = after.normalize();
        double yaw = Math.toDegrees(signedAngle(s, d, up));
        outOfArc = false;
        atStop = false;
        // пределы курса (ползунок привода): не через запретный сектор, за пределом - стоять у предела
        GunDriveBlockEntity yawLimit = limitedDrive(list, false);
        if (yawLimit != null) {
            double t = yawLimit.trackYaw(a);
            AngleLimit.Plan p = AngleLimit.plan(t, yaw, yawLimit.limits.second(), yawLimit.limits.first());
            yaw = p.delta();
            if (!p.reachable()) outOfArc = true;
        }
        // около 180° кратчайший путь меняет сторону от шага к шагу: привод, уже крутящий в одну сторону, продолжает её
        // (иначе разворот каждый тик - орудие качалось у противоположной цели стороны, а отклик не переучивался:
        // наблюдения сразу после смены направления не учитываются)
        if (yawLimit == null && Math.abs(yaw) > WRAP_KEEP) {
            int moving = yawMotion(list);
            if (moving != 0 && Math.signum(yaw) != moving) yaw -= 360 * Math.signum(yaw);
        }
        Vec3 s2 = rotate(s, up, Math.toRadians(yaw));
        Vec3 k = s2.cross(up);
        // ствол вертикально (зенит, надир): ось наклона не определена, курс тоже - раньше оба нужных поворота были 0, и
        // орудие, задравшее ствол в зенит, так и стояло (стресс-тест, минимальная сборка). Наклон - к высоте цели
        double pitch = k.lengthSqr() < 1e-6
                ? Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, d.dot(up)))) - Math.asin(Math.max(-1, Math.min(1, s2.dot(up)))))
                : Math.toDegrees(signedAngle(s2, d, k.normalize()));
        // пределы наклона - от горизонта основания
        GunDriveBlockEntity pitchLimit = limitedDrive(list, true);
        if (pitchLimit != null) {
            double e = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, s2.dot(up)))));
            AngleLimit.Plan p = AngleLimit.planLinear(e, pitch, pitchLimit.limits.second(), pitchLimit.limits.first());
            pitch = p.delta();
            if (!p.reachable()) outOfArc = true;
        }
        boolean noPower = false;
        // сначала резерв: выход в ноль (шестерня свободно идёт за сцепленным приводом) - до того, как крутящий сменит свой
        java.util.Set<GunDriveBlockEntity> spares = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (GunDriveBlockEntity dr : list) {
            if (spare(dr, list)) {
                spares.add(dr);
                dr.command(0);
            }
        }
        for (GunDriveBlockEntity dr : list) {
            if (spares.contains(dr)) continue;
            // сцепленный привод ещё крутит (только что был главным, остановка не прошла) - не трогаться: два выхода
            // в одной связке Create
            if (dr.output() == 0 && coupledRunning(dr, list)) continue;
            double need = dr.pitch() ? pitch : yaw;
            double lead = outOfArc ? 0 : dr.pitch() ? ffPitch : ffYaw;            // у предела сектора упреждение не толкает
            double rate = dr.rate();
            float out = 0;
            if (dr.tight() && Math.abs(rate) >= 1e-6) {
                // запас смен скуден: тронуться, катиться без поправок и остановиться у цели
                out = coast(dr.output(), need, lead, rate, deadband);
            } else {
                // привод с ограничением частоты смен держит выход несколько тиков: доводить на это время, а не за DRIVE_TICKS
                double step = (Math.abs(need) > deadband ? need / Math.max(DRIVE_TICKS, dr.holdTicks()) : 0) + lead;
                if (Math.abs(need) > deadband || Math.abs(lead) > FF_MIN) {
                    if (Math.abs(rate) < 1e-6) noPower = true;
                    else out = (float) Math.max(-1, Math.min(1, step / rate));
                }
            }
            // упор (предел наклона станка CBC, препятствие): туда не давить - стоять у предела
            if (out != 0 && dr.blocked((int) Math.signum(out))) {
                out = 0;
                atStop = true;
            }
            dr.command(out);
        }
        return noPower;
    }

    /**
     * Привод в резерве: его выход сцеплен (одна связка Create: шестерни, валы, кольцо подшипника) с выходом привода,
     * стоящего раньше в списке и с вращением на входе. Два выхода в одной связке Create ломает при малейшем
     * расхождении - крутит один, остальные стоят (выход 0 - шестерня от их вала отсоединена и идёт за кольцом); у
     * первого пропало вращение - крутит следующий.
     */
    static boolean spare(GunDriveBlockEntity dr, List<GunDriveBlockEntity> list) {
        java.util.Set<BlockPos> mine = dr.coupledDrives();
        boolean powered = dr.inputRpm() > 0, before = true;
        for (GunDriveBlockEntity o : list) {
            if (o == dr) {
                before = false;
                continue;
            }
            if (o.inputRpm() <= 0 || !(mine.contains(o.getBlockPos()) || o.coupledDrives().contains(dr.getBlockPos()))) continue;
            // сцепленный привод с вращением: крутит он, если он раньше в списке или у этого вращения нет
            if (before || !powered) return true;
        }
        return false;
    }

    /** Высота направления над горизонтом (вверх - +90), градусы. */
    private static double elevationDeg(Vec3 v) {
        return Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, v.normalize().y))));
    }

    /** Другой привод из списка, сцепленный с этим выходами, крутит (выход не 0). */
    private static boolean coupledRunning(GunDriveBlockEntity dr, List<GunDriveBlockEntity> list) {
        java.util.Set<BlockPos> mine = dr.coupledDrives();
        for (GunDriveBlockEntity o : list) {
            if (o != dr && o.output() != 0 && (mine.contains(o.getBlockPos()) || o.coupledDrives().contains(dr.getBlockPos()))) return true;
        }
        return false;
    }

    /** Нужный поворот курса больше этого (градусов) - не разворачиваться, если привод уже крутит в другую сторону. */
    private static final double WRAP_KEEP = 150;

    /** Куда сейчас поворачивает курс по выходу его привода и выученному отклику: +1, -1 или 0 (стоит). */
    private static int yawMotion(List<GunDriveBlockEntity> list) {
        for (GunDriveBlockEntity dr : list) {
            if (dr.pitch() || dr.output() == 0) continue;
            double v = dr.output() * dr.rate();
            if (v != 0) return (int) Math.signum(v);
        }
        return 0;
    }

    /** Катиться, пока до цели больше стольких тиков хода; ближе - остановиться. */
    private static final double COAST_TICKS = 1.5;
    /** Трогаясь при скудном запасе - доехать примерно за столько тиков (быстрее - больше недолёт/перелёт при остановке). */
    private static final double START_TICKS = 6;

    /**
     * Выход привода при скудном запасе смен (привод принимает только крупные смены и остановку): сближается с целью и до
     * неё больше {@link #COAST_TICKS} тиков хода - тот же выход (смены нет); рядом, проскочил или отстаёт - выход «догнать
     * за {@link #START_TICKS} тиков и идти с целью» (lead - её собственный ход, градусов/тик), если он отличается от
     * текущего крупно, иначе прежний; меньше {@link GunDriveBlockEntity#MIN_START} - стоп. Стоит - тронуться не меньше
     * MIN_START (меньший выход привод с места не примет).
     */
    static float coast(float cur, double need, double lead, double rate, double deadband) {
        double want = (Math.abs(need) > deadband ? need / START_TICKS : 0) + lead;   // градусов/тик
        float o = (float) Math.max(-1, Math.min(1, want / rate));
        if (cur == 0) {
            if (Math.abs(need) <= deadband && Math.abs(o) < GunDriveBlockEntity.MIN_START) return 0;
            return Math.copySign(Math.max(GunDriveBlockEntity.MIN_START, Math.abs(o)), o);
        }
        double close = cur * rate - lead;                               // скорость сближения с целью, градусов/тик
        boolean coasting = Math.abs(need) > deadband && Math.signum(close) == Math.signum(need)
                && Math.abs(need) > Math.abs(close) * COAST_TICKS;
        if (coasting) return cur;
        if (Math.abs(o) < GunDriveBlockEntity.MIN_START) return 0;
        return Math.signum(o) == Math.signum(cur) && Math.abs(o - cur) < GunDriveBlockEntity.BIG_STEP ? cur : o;
    }

    /** Привод курса (pitch = false) или наклона с включёнными пределами, или null. */
    @Nullable
    private static GunDriveBlockEntity limitedDrive(List<GunDriveBlockEntity> list, boolean pitch) {
        for (GunDriveBlockEntity dr : list) if (dr.pitch() == pitch && dr.limits != null && dr.limits.limited()) return dr;
        return null;
    }

    /** Направление want в пределах поворота приводов (курс - от их нуля, наклон - от горизонта основания). */
    public static boolean inArc(Level level, List<GunDriveBlockEntity> list, Vec3 want) {
        if (list == null || list.isEmpty()) return true;
        Vec3 d = want.normalize();
        GunDriveBlockEntity y = limitedDrive(list, false);
        if (y != null) {
            double rel = y.yawOf(d), t = y.turned();
            if (!Double.isNaN(rel) && !Double.isNaN(t)
                    && !AngleLimit.plan(t, Aim.wrap180(rel - t), y.limits.second(), y.limits.first()).reachable()) return false;
        }
        GunDriveBlockEntity p = limitedDrive(list, true);
        if (p != null) {
            Vec3 up = new Vec3(0, 1, 0);
            for (GunDriveBlockEntity dr : list) {
                if (!dr.pitch()) {
                    up = SableCompat.dirToWorld(SableCompat.containing(level, dr.getBlockPos()), up).normalize();
                    break;
                }
            }
            double e = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, d.dot(up)))));
            if (!AngleLimit.planLinear(0, e, p.limits.second(), p.limits.first()).reachable()) return false;
        }
        return true;
    }

    /** За сколько тиков привод старается довернуть: меньше - быстрее, но с перерегулированием (отклик запаздывает на тик). */
    private static final double DRIVE_TICKS = 3;
    /** Упреждение по скорости поворота нужного направления: не больше (иначе это скачок), не меньше, градусов/тик. */
    private static final double FF_MAX = 6, FF_MIN = 0.01;

    /** Угол поворота вокруг оси a от u к v по их проекциям на плоскость, перпендикулярную a (правый винт). */
    static double signedAngle(Vec3 u, Vec3 v, Vec3 a) {
        Vec3 pu = u.subtract(a.scale(a.dot(u))), pv = v.subtract(a.scale(a.dot(v)));
        if (pu.lengthSqr() < 1e-8 || pv.lengthSqr() < 1e-8) return 0;
        return Math.atan2(a.dot(pu.cross(pv)), pu.dot(pv));
    }

    /** Поворот вектора v вокруг единичной оси k на угол t (формула Родрига). */
    static Vec3 rotate(Vec3 v, Vec3 k, double t) {
        double c = Math.cos(t), sn = Math.sin(t);
        return v.scale(c).add(k.cross(v).scale(sn)).add(k.scale(k.dot(v) * (1 - c)));
    }
}

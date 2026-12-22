package dev.radarfcs.core;

/**
 * Отклик привода орудия: сколько градусов за тик поворачивается орудие на 1 об/мин выхода привода, со знаком.
 * Передаточное число до орудия (подшипник, валы станка CBC, шестерни) заранее неизвестно - знак и величина
 * выучиваются по тому, как на самом деле повернулось направление наведения.
 *
 * <p>Наблюдение относится к выходу позапрошлого тика (кинетика Create и подшипник отвечают с запаздыванием). Чтобы
 * запаздывание и толчки не переучивали знак:
 * <ul>
 *   <li>сразу после смены направления выхода ({@link #SETTLE_TICKS} тика) орудие ещё доезжает по-старому - эти
 *       наблюдения не учитываются;</li>
 *   <li>знак, подтверждённый {@link #CONFIRMED} согласными наблюдениями, меняется только после
 *       {@link #AGAINST_CONFIRMED} несогласных подряд (толчок отдачи, удар - не повод);</li>
 *   <li>упор (выход есть, движения нет) меняет знак, только пока он не подтверждён: при подтверждённом знаке это
 *       механический предел (наклон станка CBC) - привод запоминает упор и не давит в него, пока нужное направление
 *       не сменится.</li>
 * </ul>
 */
public final class DriveResponse {
    /** Начальная оценка: градусов/тик на 1 об/мин выхода - как у подшипника Create (0.3). */
    public static final double DEFAULT_GAIN = 0.3;
    /** Тиков упора, после которых неподтверждённый знак пробуется обратный (или подтверждённый - упор запоминается). */
    static final int STALL_TICKS = 12;
    /** Согласных наблюдений, после которых знак считается подтверждённым. */
    static final int CONFIRMED = 8;
    /** Несогласных наблюдений подряд, чтобы сменить подтверждённый знак (неподтверждённый - 2). */
    static final int AGAINST_CONFIRMED = 6;
    /** Тиков после смены направления выхода, в которые наблюдение не учитывается (орудие ещё доезжает). */
    static final int SETTLE_TICKS = 3;
    /** Доля нового наблюдения в оценке величины отклика. */
    static final double LEARN_RATE = 0.3;
    /** Выход, начиная с которого привод считается на пределе (величину отклика по нему не учим). */
    static final double SATURATED = 0.95;
    /** Упор забывается через столько тиков (вдруг орудие освободили). */
    static final int STOP_MEMORY = 100;
    /**
     * Выход, об/мин, при котором стоящее орудие - уже упор, даже если доля выхода меньше 0.3: на быстром входе малая доля -
     * это десятки об/мин (стресс-тест: ствол в зените, привод давил в предел станка долей 0.225 от 256 об/мин, упор не
     * признавался, и знак не переучивался - орудие так и стояло стволом вверх).
     */
    static final double STALL_RPM = 16;

    private double gainMag = DEFAULT_GAIN;
    private int gainSign = 1, against, stall, agree, steady, flips;
    /** Выход, к которому относится следующее наблюдение, и выход наблюдения перед ним. */
    private float assoc, prevAssoc;
    /** Направление упора (+1/-1) или 0; тик, когда упор найден. */
    private int stop;
    private long stopTick;

    /** Оценка: градусов/тик на единицу выхода при входе rpm (со знаком). */
    public double rate(double rpm) {
        return gainSign * gainMag * rpm;
    }

    /** Выученный отклик со знаком: градусов/тик на 1 об/мин выхода. */
    public double gain() {
        return gainSign * gainMag;
    }

    public int signFlips() {
        return flips;
    }

    public boolean confirmed() {
        return agree >= CONFIRMED;
    }

    /** Для сохранения: величина отклика, знак, число согласных наблюдений. */
    public double magnitude() {
        return gainMag;
    }

    public int sign() {
        return gainSign;
    }

    public int agreement() {
        return agree;
    }

    /**
     * Выход привода перевёрнут (реверс): тот же выход теперь крутит орудие в другую сторону - выученный знак и
     * направление упора меняются местами, вычислитель наводит без переучивания.
     */
    public void invert() {
        gainSign = -gainSign;
        stop = -stop;
    }

    /** Восстановить сохранённый отклик. */
    public void restore(double magnitude, int sign, int agreement) {
        gainMag = Math.max(0.002, Math.min(3, Double.isFinite(magnitude) && magnitude > 0 ? magnitude : DEFAULT_GAIN));
        gainSign = sign < 0 ? -1 : 1;
        agree = Math.max(0, Math.min(1000, agreement));
    }

    /**
     * Упор в направлении dir (знак нужного выхода): привод туда не крутит. Упор снимается, если нужно в обратную
     * сторону, или по времени.
     */
    public boolean blocked(int dir, long now) {
        if (stop == 0) return false;
        if (now - stopTick > STOP_MEMORY || (dir != 0 && dir != stop)) {
            stop = 0;
            return false;
        }
        return dir == stop;
    }

    /** Наблюдения не было (орудие не наводилось прошлый тик): только запомнить выход. */
    public void skip(float currentOutput) {
        prevAssoc = 0;
        assoc = currentOutput;
        steady = 0;
        against = 0;
        stall = 0;
    }

    /**
     * Наблюдение: за прошлый тик орудие повернулось вокруг оси привода на observedDeg.
     *
     * @param currentOutput выход, действующий сейчас (к нему отнесётся следующее наблюдение)
     * @param rpm           скорость входа привода, об/мин
     * @param now           тик
     */
    public void learn(double observedDeg, float currentOutput, double rpm, long now) {
        float out = assoc;
        boolean sameDir = out != 0 && prevAssoc != 0 && Math.signum(out) == Math.signum(prevAssoc);
        steady = sameDir ? steady + 1 : out != 0 ? 1 : 0;
        prevAssoc = out;
        assoc = currentOutput;
        double drive = out * rpm;
        if (Math.abs(drive) < 0.5) {
            stall = 0;
            return;
        }
        if (Math.abs(observedDeg) < 0.02) {
            // крутим, а орудие стоит
            if ((Math.abs(out) >= 0.3 || Math.abs(drive) >= STALL_RPM) && steady >= SETTLE_TICKS && ++stall >= STALL_TICKS) {
                stall = 0;
                if (confirmed()) {
                    // знак проверен движением - это предел (наклон станка, препятствие): туда больше не давить
                    stop = (int) Math.signum(out);
                    stopTick = now;
                } else {
                    // знак не проверен: видимо, неверный - пробуем обратный
                    flip();
                }
            }
            return;
        }
        stall = 0;
        if (steady < SETTLE_TICKS) return;                    // орудие ещё доезжает после смены направления
        double sample = observedDeg / drive;
        if (Math.signum(sample) != gainSign) {
            if (Math.abs(observedDeg) > 0.05 && ++against >= (confirmed() ? AGAINST_CONFIRMED : 2)) {
                flip();
                gainMag = Math.max(0.002, Math.min(3, Math.abs(sample)));
            }
            return;
        }
        against = 0;
        if (agree < 1000) agree++;
        // на полном выходе скорость ограничивает само орудие (подшипник не уходит от постройки дальше 10°, тяжёлая
        // постройка не успевает) - величину отклика учим только на неполном выходе, иначе она занижается и у цели
        // привод перерегулирует
        if (Math.abs(out) < SATURATED) gainMag = Math.max(0.002, Math.min(3, gainMag + LEARN_RATE * (Math.abs(sample) - gainMag)));
    }

    private void flip() {
        gainSign = -gainSign;
        against = 0;
        agree = 0;
        stop = 0;
        flips++;
    }
}

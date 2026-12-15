package dev.radarfcs.core;

/**
 * Настройки вычислителя (у каждого блока свои): режим огня, какие цели брать, когда сбрасывать цель,
 * как выбирать и когда переключать. Без зависимостей от Minecraft - проверяется офлайн-тестом.
 */
public final class EngageSettings {

    /** Режим огня. */
    public enum FireMode {
        /** Один выстрел, затем пауза. */
        SINGLE,
        /** Непрерывно, пока выстрел попадёт. */
        AUTO,
        /** Очередь заданной длины, затем пауза. */
        BURST
    }

    /**
     * Автопуск ракет программируемыми носами сети (CBC Enchanced Shells). Одиночные - время между пусками; очередь -
     * задержка между ракетами внутри очереди и пауза между очередями (то же время между пусками).
     */
    public enum RocketMode {
        /** По цели одна ракета: пока ракета сети к ней в полёте, новые по ней не пускаются (промах - следующая). */
        SINGLE,
        /**
         * Очередь: по цели подряд заданное число ракет с задержкой между ними; новая очередь - когда ракеты прошлой
         * долетели, а цель жива, и прошла пауза между очередями.
         */
        QUEUE
    }

    /** Типы целей. */
    public enum Category {
        /** Корабли Sable / Create Aeronautics (сублевелы). */
        SHIPS,
        PLAYERS,
        MOBS,
        /** Прочие сущности: контрапшены Create, лодки, вагонетки... */
        ENTITIES,
        /** Перехват: снаряды больших пушек. */
        SHELLS,
        /** Перехват: ракеты. */
        ROCKETS;

        public static Category of(Track.Kind kind) {
            return switch (kind) {
                case SHIP -> SHIPS;
                case PLAYER -> PLAYERS;
                case MOB -> MOBS;
                case CONTRAPTION, EXTERNAL -> ENTITIES;
                case PROJECTILE -> SHELLS;
            };
        }

        public static Category of(Track t) {
            return t.kind == Track.Kind.PROJECTILE && t.munition == ProjectileType.ROCKET ? ROCKETS : of(t.kind);
        }

        public boolean intercept() { return this == SHELLS || this == ROCKETS; }

        /** Цель для ракет (носов ракет и целей ракет вычислителя): всё, кроме снарядов и ракет - их ракеты не перехватывают. */
        public boolean rocketTarget() { return !intercept(); }
    }

    /** Какие снаряды и ракеты перехватывать. */
    public enum Threat {
        /** Только угрожающие: прогноз полёта проходит ближе threatRadius от батареи или своих зон. */
        THREATENING,
        /** Все, что приближается к вычислителю. */
        APPROACHING,
        /** Все чужие. */
        ALL
    }

    /** Какая цель главнее при равном уровне приоритета. */
    public enum Priority { NEAREST, EARLIEST, FARTHEST, LARGEST, SMALLEST, FASTEST, SLOWEST }

    /** Когда переключаться на другую цель. */
    public enum SwitchMode {
        /** Не переключаться: держать цель, пока она подходит. */
        NONE,
        /** После заданного числа выстрелов по ней. */
        AFTER_SHOTS,
        /** Через заданное время. */
        AFTER_TIME,
        /** Когда цель остановилась. */
        ON_STOP
    }

    public static final int CATEGORIES = Category.values().length;
    public static final int MAX_LEVEL = 5;

    public FireMode fireMode = FireMode.AUTO;
    /**
     * Автопуск ракет для носов сети: режим, ракет в очереди, задержка между ракетами очереди (тики), время между пусками
     * (тики; у очереди - пауза между очередями).
     */
    public RocketMode rocketMode = RocketMode.SINGLE;
    public int rocketQueue = 3;
    public int rocketQueueDelayTicks = 10;
    public int rocketIntervalTicks = 20;
    /** Выстрелов в очереди (BURST). */
    public int burstLength = 5;
    /** Пауза после одиночного выстрела или очереди, тиков. */
    public int pauseTicks = 20;

    public final boolean[] enabled = {true, false, true, true, true, true};
    /** Уровень приоритета типа цели: 1..MAX_LEVEL, выше - главнее (летящие снаряды - угроза прямо сейчас). */
    public final int[] level = {2, 3, 1, 1, 4, 4};
    /**
     * Свои цели отдельных пушек (ключ - позиция станка, BlockPos.asLong): разрешённые типы и уровни вместо общих.
     * Пушки без записи берут общие настройки.
     */
    public final java.util.LinkedHashMap<Long, MountTargets> mountTargets = new java.util.LinkedHashMap<>();
    public static final int MAX_MOUNT_TARGETS = 64;
    /**
     * Свои цели ракет (вкладка «Ракеты»): разрешённые типы и уровни для ракет программируемых носов сети вместо общих
     * настроек вычислителя; null - общие.
     */
    @org.jetbrains.annotations.Nullable public MountTargets rocketTargets;
    /** Перехват: какие снаряды и ракеты брать. */
    public Threat threat = Threat.THREATENING;
    /** Перехват: «угрожающий» - проходит ближе стольких блоков от батареи или своей зоны. */
    public int threatRadius = 16;
    public static final int MAX_THREAT_RADIUS = 128;
    /** Перехват: при равном уровне первым - снаряд, который раньше долетит до своих (иначе - по режиму приоритета). */
    public boolean impactFirst = true;
    /** Мобы: только враждебные (зомби, скелеты...), мирные и нейтральные - не цели. */
    public boolean hostileOnly = true;
    /**
     * Белый список: всегда цели, даже если их тип выключен или моб мирный. Чёрный список: никогда не цели.
     * Записи: ID типа (minecraft:zombie), тег типа (#minecraft:undead), мод целиком (minecraft:*), имя игрока (Steve).
     */
    public final java.util.List<String> whitelist = new java.util.ArrayList<>(), blacklist = new java.util.ArrayList<>();
    /** Наибольшее число хранимых записей списка; действуют первые столько, сколько позволяет память вычислителя. */
    public static final int MAX_LIST = 256, MAX_ENTRY = 64;
    /**
     * Свой-чужой по кодам транспондеров: true - белый список (свои только коды из списка), false - чёрный (свои все,
     * кроме кодов из списка). Код - от 1 до CODE_LENGTH цифр.
     */
    public boolean iffWhitelist = false;
    public final java.util.List<String> iffCodes = new java.util.ArrayList<>();
    public static final int MAX_IFF_CODES = 256, CODE_LENGTH = 8;
    /** Скорость цели от и до, м/с, у каждого типа цели своя; 0 - без ограничения. Шаг настройки - 0.1 м/с. */
    public final double[] speedMin = new double[CATEGORIES], speedMax = new double[CATEGORIES];
    public static final double MAX_SPEED = 1000;

    /**
     * Сброс целей - у каждого типа цели свой (индекс - {@link Category#ordinal()}): сбрасывать (не брать) стоящие;
     * корабли по умолчанию - нет (висящий или стоящий корабль - такая же цель). Снарядов и ракет сброс по движению не
     * касается (летят всегда).
     */
    public final boolean[] dropStatic = {false, true, true, true, false, false};
    /**
     * Сколько цель, которая двигалась, должна простоять на месте, чтобы считаться статичной (сброс, переключение
     * «при остановке»), тиков - у каждого типа своё. Короткая остановка (разворот) - ещё не статичная. Не двигавшаяся ни
     * разу - статичная сразу.
     */
    public final int[] staticTicks = {20, 20, 20, 20, 20, 20};
    /** Сбрасывать цели, которые движутся (у каждого типа своё). */
    public final boolean[] dropMoving = new boolean[CATEGORIES];
    /** После скольких выстрелов цель уходит в конец своей группы приоритета (0 - нет), у каждого типа своё. */
    public final int[] dropAfterShots = new int[CATEGORIES];

    /** Сбрасывать статичные - для всех типов целей, кроме кораблей (как одна общая настройка до 1.5). */
    public void setDropStatic(boolean on) {
        for (Category c : Category.values()) dropStatic[c.ordinal()] = on && c != Category.SHIPS && !c.intercept();
    }

    /** Сбрасывать движущиеся - для всех типов целей, кроме снарядов и ракет. */
    public void setDropMoving(boolean on) {
        for (Category c : Category.values()) dropMoving[c.ordinal()] = on && !c.intercept();
    }

    /** Сброс после N выстрелов - для всех типов. */
    public void setDropAfterShots(int n) {
        java.util.Arrays.fill(dropAfterShots, n);
    }

    /** Время стояния до статичности - для всех типов. */
    public void setStaticTicks(int ticks) {
        java.util.Arrays.fill(staticTicks, ticks);
    }

    /** Сброс после N выстрелов для цели (по её типу; 0 - нет). */
    public int dropAfterShots(Track t) {
        return dropAfterShots[Category.of(t).ordinal()];
    }

    public Priority priority = Priority.NEAREST;
    /** Переключаться на цель с более высоким приоритетом, как только она появилась. */
    public boolean switchByPriority = true;
    public SwitchMode switchMode = SwitchMode.NONE;
    public int switchShots = 10;
    /** Переключение через время, тиков (в настройках - секунды с шагом 0.1 с = 2 тика). */
    public int switchTicks = 100;

    public boolean enabled(Category c) { return enabled[c.ordinal()]; }

    /** Настройки для пушки key: со своими целями пушки (типы и уровни), если они заданы, иначе - эти же. */
    public EngageSettings forMount(long key) {
        MountTargets mt = mountTargets.get(key);
        if (mt == null) return this;
        EngageSettings s = copy();
        System.arraycopy(mt.enabled, 0, s.enabled, 0, CATEGORIES);
        System.arraycopy(mt.level, 0, s.level, 0, CATEGORIES);
        return s;
    }

    /** Настройки выбора цели для ракет: со своими целями ракет (типы и уровни), если они заданы, иначе - эти же. */
    public EngageSettings forRockets() {
        if (rocketTargets == null) return this;
        EngageSettings s = copy();
        System.arraycopy(rocketTargets.enabled, 0, s.enabled, 0, CATEGORIES);
        System.arraycopy(rocketTargets.level, 0, s.level, 0, CATEGORIES);
        return s;
    }

    /**
     * Для сенсора: тип цели разрешён, если он разрешён вычислителю, хотя бы одной пушке со своими целями или ракетам
     * со своими целями.
     */
    public EngageSettings sensorUnion() {
        if (mountTargets.isEmpty() && rocketTargets == null) return this;
        EngageSettings s = copy();
        for (MountTargets mt : mountTargets.values()) for (int i = 0; i < CATEGORIES; i++) s.enabled[i] |= mt.enabled[i];
        if (rocketTargets != null) for (int i = 0; i < CATEGORIES; i++) s.enabled[i] |= rocketTargets.enabled[i];
        return s;
    }

    /** Уровень приоритета цели по её типу (снаряд большой пушки и ракета - свои уровни). */
    public int level(Track t) { return level[Category.of(t).ordinal()]; }

    public int level(Category c) { return level[c.ordinal()]; }

    /** Скорость цели в окне «от-до» её типа (м/с). */
    public boolean speedAllowed(Category c, double metersPerSecond) {
        double lo = speedMin[c.ordinal()], hi = speedMax[c.ordinal()];
        if (lo > 0 && metersPerSecond < lo) return false;
        return !(hi > 0 && metersPerSecond > hi);
    }

    /** Цель статична: стоит на месте не меньше времени стояния её типа (или не двигалась ни разу). */
    public boolean isStatic(Track t) {
        if (t.moving) return false;
        return t.lastMovingTick == Long.MIN_VALUE || t.lastTick - t.lastMovingTick >= staticTicks[Category.of(t).ordinal()];
    }

    /**
     * Подходит ли цель по движению: статичные и движущиеся сбрасываются по настройкам её типа (корабли статичными по
     * умолчанию не сбрасываются - висящий или стоящий корабль такая же цель). Снаряды и ракеты летят всегда - сброс по
     * движению их не касается (иначе «сбрасывать движущиеся» выключал перехват целиком); что перехватывать, задаёт
     * вкладка «Перехват».
     */
    public boolean motionAllowed(Track t) {
        if (t.kind == Track.Kind.PROJECTILE) return true;
        int i = Category.of(t).ordinal();
        return isStatic(t) ? !dropStatic[i] : !dropMoving[i];
    }

    /** Выстрелов подряд до паузы: 1 у одиночного, длина очереди у очереди, без ограничения у автоматического. */
    public int roundsPerSalvo() {
        return switch (fireMode) {
            case SINGLE -> 1;
            case BURST -> burstLength;
            case AUTO -> Integer.MAX_VALUE;
        };
    }

    /** Привести значения в допустимые пределы (после приёма от клиента). */
    public EngageSettings sanitize() {
        burstLength = clamp(burstLength, 2, 100);
        pauseTicks = clamp(pauseTicks, 0, 1200);
        rocketQueue = clamp(rocketQueue, 2, 16);
        rocketIntervalTicks = clamp(rocketIntervalTicks, 0, 1200);
        rocketQueueDelayTicks = clamp(rocketQueueDelayTicks, 0, 1200);
        if (rocketMode == null) rocketMode = RocketMode.SINGLE;
        for (int i = 0; i < CATEGORIES; i++) level[i] = clamp(level[i], 1, MAX_LEVEL);
        for (int i = 0; i < CATEGORIES; i++) {
            speedMin[i] = cleanSpeed(speedMin[i]);
            speedMax[i] = cleanSpeed(speedMax[i]);
        }
        for (int i = 0; i < CATEGORIES; i++) {
            dropAfterShots[i] = clamp(dropAfterShots[i], 0, 10000);
            staticTicks[i] = clamp(staticTicks[i], 0, 1200);
            if (Category.values()[i].intercept()) dropStatic[i] = dropMoving[i] = false;     // снаряды летят всегда
        }
        cleanList(whitelist);
        cleanList(blacklist);
        cleanCodes(iffCodes);
        switchShots = clamp(switchShots, 1, 10000);
        switchTicks = clamp(switchTicks, 2, 72000);
        if (fireMode == null) fireMode = FireMode.AUTO;
        if (priority == null) priority = Priority.NEAREST;
        if (switchMode == null) switchMode = SwitchMode.NONE;
        if (threat == null) threat = Threat.THREATENING;
        threatRadius = clamp(threatRadius, 1, MAX_THREAT_RADIUS);
        mountTargets.values().removeIf(java.util.Objects::isNull);
        while (mountTargets.size() > MAX_MOUNT_TARGETS) mountTargets.remove(mountTargets.keySet().iterator().next());
        for (MountTargets mt : mountTargets.values()) for (int i = 0; i < CATEGORIES; i++) mt.level[i] = clamp(mt.level[i], 1, MAX_LEVEL);
        if (rocketTargets != null) for (Category c : Category.values()) {
            rocketTargets.level[c.ordinal()] = clamp(rocketTargets.level[c.ordinal()], 1, MAX_LEVEL);
            if (!c.rocketTarget()) rocketTargets.enabled[c.ordinal()] = false;         // ракеты не перехватывают
        }
        return this;
    }

    public EngageSettings copy() {
        EngageSettings s = new EngageSettings();
        s.fireMode = fireMode;
        s.burstLength = burstLength;
        s.pauseTicks = pauseTicks;
        s.rocketMode = rocketMode;
        s.rocketQueue = rocketQueue;
        s.rocketIntervalTicks = rocketIntervalTicks;
        s.rocketQueueDelayTicks = rocketQueueDelayTicks;
        System.arraycopy(enabled, 0, s.enabled, 0, CATEGORIES);
        System.arraycopy(level, 0, s.level, 0, CATEGORIES);
        System.arraycopy(speedMin, 0, s.speedMin, 0, CATEGORIES);
        System.arraycopy(speedMax, 0, s.speedMax, 0, CATEGORIES);
        System.arraycopy(dropStatic, 0, s.dropStatic, 0, CATEGORIES);
        System.arraycopy(staticTicks, 0, s.staticTicks, 0, CATEGORIES);
        s.hostileOnly = hostileOnly;
        s.whitelist.addAll(whitelist);
        s.blacklist.addAll(blacklist);
        s.iffWhitelist = iffWhitelist;
        s.iffCodes.addAll(iffCodes);
        System.arraycopy(dropMoving, 0, s.dropMoving, 0, CATEGORIES);
        System.arraycopy(dropAfterShots, 0, s.dropAfterShots, 0, CATEGORIES);
        s.priority = priority;
        s.switchByPriority = switchByPriority;
        s.switchMode = switchMode;
        s.switchShots = switchShots;
        s.switchTicks = switchTicks;
        s.threat = threat;
        s.threatRadius = threatRadius;
        s.impactFirst = impactFirst;
        mountTargets.forEach((k, v) -> s.mountTargets.put(k, v.copy()));
        s.rocketTargets = rocketTargets == null ? null : rocketTargets.copy();
        return s;
    }

    /** Копия, в которой у каждого списка действуют только первые capacity записей (память вычислителя). */
    public EngageSettings limited(int capacity) {
        EngageSettings s = copy();
        truncate(s.whitelist, capacity);
        truncate(s.blacklist, capacity);
        truncate(s.iffCodes, capacity);
        return s;
    }

    private static void truncate(java.util.List<String> l, int n) {
        while (l.size() > Math.max(0, n)) l.remove(l.size() - 1);
    }

    /** Правило «свой-чужой» по кодам транспондеров. */
    public IffRule iffRule() {
        return new IffRule(iffWhitelist, new java.util.HashSet<>(iffCodes));
    }

    /** Код транспондера: только цифры, не длиннее CODE_LENGTH; иначе "" (без кода). */
    public static String cleanCode(String code) {
        if (code == null) return "";
        String t = code.trim();
        return t.length() <= CODE_LENGTH && t.chars().allMatch(ch -> ch >= '0' && ch <= '9') ? t : "";
    }

    /** Коды: только допустимые, без повторов, не больше MAX_IFF_CODES. */
    static void cleanCodes(java.util.List<String> list) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (String e : list) {
            String c = cleanCode(e);
            if (!c.isEmpty() && out.size() < MAX_IFF_CODES) out.add(c);
        }
        list.clear();
        list.addAll(out);
    }

    /** Обрезать пробелы, убрать пустые и повторы, не больше MAX_LIST записей по MAX_ENTRY символов. */
    static void cleanList(java.util.List<String> list) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (String e : list) {
            if (e == null) continue;
            String t = e.trim();
            if (t.isEmpty() || t.length() > MAX_ENTRY) continue;
            if (out.size() < MAX_LIST) out.add(t);
        }
        list.clear();
        list.addAll(out);
    }

    /** Скорость окна: 0..MAX_SPEED с шагом 0.1 м/с; меньше 0.1 - без ограничения. */
    static double cleanSpeed(double v) {
        if (!Double.isFinite(v) || v < 0.05) return 0;
        return Math.round(Math.min(MAX_SPEED, v) * 10) / 10.0;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}

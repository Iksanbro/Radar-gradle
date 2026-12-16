package dev.radarfcs.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import dev.radarfcs.registry.FcsRegistry;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Сцены Ponder. Тексты берутся из файлов перевода по порядку вызова {@link #say}: radar_fcs.ponder.&lt;сцена&gt;.text_1,
 * text_2... (devtools/ponder_lang.py - там тексты на русском и английском; число вызовов say в сцене должно совпадать).
 * Камера Ponder смотрит с северо-запада: видны грани на север и запад.
 */
final class FcsScenes {
    private FcsScenes() {}

    /** Подпись (текст - из перевода по порядку); время показа - по длине реплики задаётся вызывающим. */
    private static TextElementBuilder say(SceneBuilder s, int ticks) {
        return s.overlay().showText(ticks).text("");
    }

    /** Реплика и пауза на её чтение. */
    private static void sayAt(SceneBuilder s, int ticks, Vec3 at, boolean key) {
        TextElementBuilder t = say(s, ticks).pointAt(at).placeNearTarget();
        if (key) t.attachKeyFrame();
        s.idle(ticks + 10);
    }

    private static void show(SceneBuilder s, Selection sel, Direction from, int idle) {
        s.world().showSection(sel, from);
        s.idle(idle);
    }

    private static ItemStack stack(net.minecraft.world.level.ItemLike item) {
        return new ItemStack(item);
    }

    private static Vec3 face(SceneBuildingUtil u, int x, int y, int z, Direction d) {
        return u.vector().blockSurface(new BlockPos(x, y, z), d);
    }

    // ------------------------------------------------------------------ батарея
    static void battery(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("battery", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(2, 2, 3), Direction.DOWN, 5);
        show(s, u.select().fromTo(1, 4, 3, 5, 4, 3), Direction.DOWN, 10);
        sayAt(s, 90, u.vector().topOf(3, 4, 3), true);                                            // 1 пушка
        show(s, u.select().position(2, 1, 3), Direction.EAST, 5);
        show(s, u.select().fromTo(2, 2, 4, 2, 2, 5), Direction.NORTH, 5);
        s.world().setKineticSpeed(u.select().position(2, 0, 3).add(u.select().position(2, 1, 3)), 64);
        s.world().setKineticSpeed(u.select().fromTo(2, 2, 4, 2, 2, 5), 64);
        sayAt(s, 100, face(u, 2, 2, 4, Direction.WEST), true);                                    // 2 контроллеры
        show(s, u.select().position(5, 1, 5), Direction.DOWN, 10);
        sayAt(s, 80, u.vector().topOf(5, 1, 5), true);                                            // 3 радар
        show(s, u.select().position(5, 1, 1), Direction.DOWN, 10);
        sayAt(s, 90, face(u, 5, 1, 1, Direction.NORTH), true);                                    // 4 вычислитель
        show(s, u.select().position(1, 2, 3), Direction.EAST, 3);
        show(s, u.select().position(5, 2, 1), Direction.DOWN, 3);
        show(s, u.select().position(5, 2, 5), Direction.DOWN, 5);
        s.overlay().showOutline(PonderPalette.GREEN, "net", u.select().position(1, 2, 3)
                .add(u.select().position(5, 2, 1)).add(u.select().position(5, 2, 5)), 100);
        sayAt(s, 100, u.vector().topOf(5, 2, 1), true);                                           // 5 линки
        ElementLink<WorldSectionElement> cannon = s.world().makeSectionIndependent(u.select().fromTo(1, 4, 3, 5, 4, 3));
        s.world().configureCenterOfRotation(cannon, u.vector().centerOf(2, 4, 3));
        s.world().rotateSection(cannon, 0, 35, 0, 25);
        sayAt(s, 100, u.vector().topOf(4, 4, 3), true);                                           // 6 наведение и огонь
        sayAt(s, 100, u.vector().topOf(4, 4, 3), false);                                          // 7 точность огня
        s.overlay().showControls(u.vector().topOf(5, 2, 1), Pointing.DOWN, 50).rightClick();
        sayAt(s, 100, face(u, 5, 1, 1, Direction.NORTH), true);                                   // 8 ПКМ и Shift+ПКМ
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ настройки вычислителя
    static void computerSettings(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("computer_settings", "");
        s.configureBasePlate(0, 0, 5);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().fromTo(2, 1, 2, 2, 2, 2), Direction.DOWN, 10);
        Vec3 front = face(u, 2, 1, 2, Direction.NORTH);
        s.overlay().showControls(u.vector().topOf(2, 2, 2), Pointing.DOWN, 60).rightClick();
        sayAt(s, 100, front, true);                                                               // 1 экран настроек
        sayAt(s, 140, front, true);                                                               // 2 Огонь
        sayAt(s, 150, front, true);                                                               // 3 Цели
        sayAt(s, 150, front, true);                                                               // 4 Списки
        sayAt(s, 150, front, true);                                                               // 5 Сброс
        sayAt(s, 150, front, true);                                                               // 6 Выбор
        sayAt(s, 120, front, true);                                                               // 7 Свой-чужой
        sayAt(s, 150, front, true);                                                               // 8 Перехват
        sayAt(s, 120, front, true);                                                               // 9 Пушки
        sayAt(s, 130, front, true);                                                               // 10 Состояние
        s.overlay().showControls(u.vector().topOf(2, 2, 2), Pointing.DOWN, 60).rightClick().whileSneaking();
        sayAt(s, 130, front, true);                                                               // 11 Shift+ПКМ, очки, Display Link
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ контроллеры наводки
    static void aimControllers(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("aim_controllers", "");
        s.configureBasePlate(0, 0, 5);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(2, 2, 2), Direction.DOWN, 5);
        show(s, u.select().fromTo(1, 4, 2, 4, 4, 2), Direction.DOWN, 10);
        show(s, u.select().position(2, 1, 2), Direction.EAST, 10);
        sayAt(s, 90, face(u, 2, 1, 2, Direction.WEST), true);                                     // 1 горизонтальный
        show(s, u.select().fromTo(2, 2, 3, 2, 2, 4), Direction.NORTH, 10);
        sayAt(s, 90, face(u, 2, 2, 3, Direction.WEST), true);                                     // 2 вертикальный
        Selection kin = u.select().position(2, 0, 2).add(u.select().position(2, 1, 2)).add(u.select().fromTo(2, 2, 3, 2, 2, 4));
        s.world().setKineticSpeed(kin, 32);
        sayAt(s, 90, u.vector().topOf(2, 0, 2), true);                                            // 3 скорость
        s.world().setKineticSpeed(kin, 256);
        ElementLink<WorldSectionElement> cannon = s.world().makeSectionIndependent(u.select().fromTo(1, 4, 2, 4, 4, 2));
        s.world().configureCenterOfRotation(cannon, u.vector().centerOf(2, 4, 2));
        s.world().rotateSection(cannon, 0, 60, 0, 7);
        sayAt(s, 100, u.vector().topOf(3, 4, 2), false);                                          // 4 256 об/мин
        sayAt(s, 100, face(u, 2, 2, 3, Direction.WEST), false);                                   // 5 нагрузка, станок не крутить валами
        s.world().setKineticSpeed(kin, 0);
        sayAt(s, 90, face(u, 2, 2, 3, Direction.WEST), true);                                     // 6 без вращения
        s.overlay().showControls(face(u, 2, 1, 2, Direction.WEST), Pointing.LEFT, 60).rightClick();
        sayAt(s, 130, face(u, 2, 1, 2, Direction.WEST), true);                                    // 7 пределы поворота
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ радарная сеть
    static void network(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("network", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(1, 1, 1), Direction.DOWN, 3);
        show(s, u.select().position(5, 1, 1), Direction.DOWN, 3);
        show(s, u.select().position(5, 1, 5), Direction.DOWN, 10);
        sayAt(s, 90, u.vector().topOf(1, 1, 1), true);                                            // 1 линки как передатчики
        s.overlay().showControls(u.vector().topOf(1, 1, 1), Pointing.DOWN, 40).rightClick()
                .withItem(stack(FcsRegistry.RADAR_LINK_ITEM.get()));
        s.idle(10);
        show(s, u.select().position(1, 2, 1), Direction.DOWN, 10);
        sayAt(s, 90, u.vector().topOf(1, 2, 1), true);                                            // 2 новая сеть
        s.overlay().showControls(u.vector().topOf(1, 2, 1), Pointing.DOWN, 40).rightClick()
                .withItem(stack(FcsRegistry.RADAR_LINK_ITEM.get()));
        sayAt(s, 90, u.vector().topOf(1, 2, 1), false);                                           // 3 настроить предмет
        show(s, u.select().position(4, 1, 1), Direction.EAST, 3);
        show(s, u.select().position(5, 2, 5), Direction.DOWN, 10);
        s.overlay().showOutline(PonderPalette.GREEN, "net", u.select().position(1, 2, 1)
                .add(u.select().position(4, 1, 1)).add(u.select().position(5, 2, 5)), 100);
        sayAt(s, 100, u.vector().topOf(5, 2, 5), true);                                           // 4 сеть без дальности
        sayAt(s, 100, u.vector().topOf(5, 2, 5), false);                                          // 5 очки инженера, несколько сетей
        show(s, u.select().fromTo(1, 1, 5, 1, 2, 5), Direction.DOWN, 10);
        sayAt(s, 110, face(u, 1, 1, 5, Direction.NORTH), true);                                   // 6 лимит и память
        show(s, u.select().position(2, 2, 1), Direction.DOWN, 5);
        s.effects().indicateRedstone(new BlockPos(1, 2, 1));
        sayAt(s, 80, u.vector().topOf(1, 2, 1), true);                                            // 7 сигнал 15
        s.world().hideSection(u.select().position(2, 2, 1), Direction.UP);
        s.idle(10);
        sayAt(s, 80, u.vector().topOf(1, 2, 1), false);                                           // 8 сброс предмета
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ радарный монитор
    static void radarMonitor(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("radar_monitor", "");
        s.configureBasePlate(0, 0, 5);
        s.scaleSceneView(1.5f);                                           // экран крупнее - видно карту
        s.showBasePlate();
        s.rotateCameraY(45);                                              // экран лицом к зрителю
        s.idle(10);
        monitorScreen(s, u, false);                                       // стена 3x2 собрана, радаров пока нет
        for (int x = 1; x <= 3; x++) {
            show(s, u.select().position(x, 1, 2), Direction.DOWN, 2);
            show(s, u.select().position(x, 2, 2), Direction.DOWN, 2);
        }
        s.idle(5);
        Vec3 screen = face(u, 2, 2, 2, Direction.NORTH);
        sayAt(s, 90, screen, true);                                                               // 1 стена
        show(s, u.select().position(2, 1, 3), Direction.NORTH, 10);
        monitorScreen(s, u, true);                                        // передатчик в сети с радаром - карта
        sayAt(s, 100, face(u, 2, 1, 3, Direction.UP), true);                                      // 2 линк, карта
        sayAt(s, 120, screen, false);                                                             // 3 что на карте
        s.overlay().showControls(screen, Pointing.DOWN, 50).rightClick().whileSneaking();
        sayAt(s, 110, screen, true);                                                              // 4 окно: Экран
        sayAt(s, 120, screen, false);                                                             // 5 Цели, назначение
        sayAt(s, 130, screen, false);                                                             // 6 Вид
        sayAt(s, 120, screen, false);                                                             // 7 Метки
        sayAt(s, 110, face(u, 1, 1, 2, Direction.NORTH), true);                                   // 8 в мире: колесо
        sayAt(s, 80, face(u, 3, 1, 2, Direction.NORTH), false);                                   // 9 питание
        s.markAsFinished();
    }

    /**
     * Картинка стены монитора в сцене. В Ponder нет сервера: стена (ведущий - нижний блок у восточного края, стена 3x2
     * на запад) и отметки задаются тегом «Screen», как пришли бы с сервера, - иначе каждый блок был отдельным пустым
     * экраном «нет радара».
     */
    private static void monitorScreen(CreateSceneBuilder s, SceneBuildingUtil u, boolean radar) {
        BlockPos master = new BlockPos(3, 1, 2);
        for (int x = 1; x <= 3; x++) for (int y = 1; y <= 2; y++) {
            boolean lead = x == 3 && y == 1;
            s.world().modifyBlockEntityNBT(u.select().position(x, y, 2), dev.radarfcs.block.RadarMonitorBlockEntity.class,
                    nbt -> nbt.put("Screen", monitorDemo(master, lead, radar)), false);
        }
    }

    private static net.minecraft.nbt.CompoundTag monitorDemo(BlockPos master, boolean lead, boolean radar) {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putLong("Master", master.asLong());
        t.putInt("W", 3);
        t.putInt("H", 2);
        t.putInt("Side", 128);
        t.putInt("Show", dev.radarfcs.block.RadarMonitorBlockEntity.Show.ALL);
        t.putBoolean("Power", true);
        if (!lead) return t;
        t.putFloat("Range", 64);
        t.putDouble("CX", 2);
        t.putDouble("CY", 1.5);
        t.putDouble("CZ", 2);
        t.putInt("Radars", radar ? 1 : 0);
        if (!radar) return t;
        int hostile = dev.radarfcs.block.RadarMonitorBlockEntity.FLAG_HOSTILE,
                engaged = dev.radarfcs.block.RadarMonitorBlockEntity.FLAG_ENGAGED,
                ship = dev.radarfcs.block.RadarMonitorBlockEntity.FLAG_SHIP,
                friendly = dev.radarfcs.block.RadarMonitorBlockEntity.FLAG_FRIENDLY,
                inactive = dev.radarfcs.block.RadarMonitorBlockEntity.FLAG_INACTIVE;
        net.minecraft.nbt.ListTag bl = new net.minecraft.nbt.ListTag();
        bl.add(blip(18, -22, dev.radarfcs.core.Track.Kind.MOB, hostile | engaged, "entity.minecraft.husk", 4));
        bl.add(blip(-26, -14, dev.radarfcs.core.Track.Kind.MOB, hostile, "entity.minecraft.zombie", 2.5f));
        bl.add(blip(-12, 20, dev.radarfcs.core.Track.Kind.MOB, inactive, "entity.minecraft.cow", 0));
        bl.add(blip(26, 18, dev.radarfcs.core.Track.Kind.SHIP, ship | friendly, "radar_fcs.monitor.demo_friendly_ship", 12));
        bl.add(blip(-34, 26, dev.radarfcs.core.Track.Kind.SHIP, ship | hostile | engaged, "radar_fcs.monitor.demo_hostile_ship", 15));
        bl.add(blip(6, -42, dev.radarfcs.core.Track.Kind.PROJECTILE, hostile, "radar_fcs.monitor.demo_shell", 60));
        t.put("Blips", bl);
        net.minecraft.nbt.ListTag sl = new net.minecraft.nbt.ListTag();
        net.minecraft.nbt.CompoundTag site = new net.minecraft.nbt.CompoundTag();
        site.putFloat("x", 0);
        site.putFloat("z", 6);
        site.putByte("k", (byte) 0);
        site.putLong("p", new BlockPos(0, -60, 0).asLong());              // не блок сцены - курс луча из этих данных
        site.putFloat("a", 0);
        site.putFloat("w", 10);
        site.putFloat("r", 56);
        site.putFloat("s", 4);
        site.putLong("t", 0);
        sl.add(site);
        t.put("Sites", sl);
        net.minecraft.nbt.ListTag mk = new net.minecraft.nbt.ListTag();
        net.minecraft.nbt.CompoundTag mark = new net.minecraft.nbt.CompoundTag();
        mark.putFloat("x", 8);
        mark.putFloat("z", 30);
        mark.putString("n", net.minecraft.client.resources.language.I18n.get("radar_fcs.monitor.demo_base"));
        mark.putBoolean("f", true);
        mk.add(mark);
        t.put("Marks", mk);
        return t;
    }

    private static net.minecraft.nbt.CompoundTag blip(float x, float z, dev.radarfcs.core.Track.Kind kind, int flags, String nameKey,
                                                      float speed) {
        net.minecraft.nbt.CompoundTag c = new net.minecraft.nbt.CompoundTag();
        c.putFloat("x", x);
        c.putFloat("z", z);
        c.putFloat("y", 0);
        c.putByte("k", (byte) kind.ordinal());
        c.putByte("f", (byte) flags);
        c.putString("i", nameKey);
        c.putString("n", net.minecraft.client.resources.language.I18n.get(nameKey));
        c.putFloat("v", speed);
        return c;
    }

    // ------------------------------------------------------------------ транспондер
    static void transponder(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("transponder", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().fromTo(2, 1, 2, 4, 1, 4), Direction.DOWN, 5);
        show(s, u.select().position(3, 2, 3), Direction.DOWN, 10);
        Vec3 top = u.vector().topOf(3, 2, 3);
        sayAt(s, 90, top, true);                                                                  // 1 свои
        s.overlay().showControls(top, Pointing.DOWN, 50).rightClick();
        sayAt(s, 110, top, true);                                                                 // 2 имя и код
        s.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "zone", new AABB(0.5, 1, 0.5, 6.5, 4.5, 6.5), 120);
        sayAt(s, 120, new Vec3(5.5, 3, 5.5), true);                                               // 3 режим «радиус»
        s.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "zone", new AABB(1.5, 1, 1.5, 5.5, 3, 5.5), 120);
        sayAt(s, 120, new Vec3(5.5, 2, 5.5), false);                                              // 4 «сублевел», «сублевел и расстояние»
        sayAt(s, 120, top, true);                                                                 // 5 наследование
        sayAt(s, 110, top, true);                                                                 // 6 коды у вычислителя
        sayAt(s, 100, top, false);                                                                // 7 доступ, питание
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ камера
    static void camera(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("camera", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().fromTo(1, 1, 4, 1, 3, 4), Direction.DOWN, 5);
        show(s, u.select().position(2, 3, 4), Direction.WEST, 10);
        Vec3 cam = u.vector().centerOf(2, 3, 4);
        sayAt(s, 90, cam, true);                                                                  // 1 камера
        show(s, u.select().fromTo(4, 1, 1, 4, 2, 1), Direction.DOWN, 10);
        s.overlay().showControls(u.vector().topOf(4, 2, 1), Pointing.DOWN, 50).rightClick()
                .withItem(stack(FcsRegistry.CAMERA_ITEM.get()));
        sayAt(s, 110, u.vector().topOf(4, 2, 1), true);                                           // 2 подключение без линка
        Vec3 mon = face(u, 4, 1, 1, Direction.NORTH);
        s.overlay().showControls(mon, Pointing.DOWN, 50).rightClick();
        sayAt(s, 110, mon, true);                                                                 // 3 монитор: список, имя
        s.overlay().showLine(PonderPalette.RED, cam, new Vec3(6.5, 1.2, 6.5), 110);
        sayAt(s, 110, cam, true);                                                                 // 4 вид и наведение
        sayAt(s, 100, cam, false);                                                                // 5 ЛКМ и Shift
        sayAt(s, 110, mon, true);                                                                 // 6 «Орудия»
        sayAt(s, 100, cam, false);                                                                // 7 взгляд на само орудие
        sayAt(s, 90, mon, false);                                                                 // 8 питание, выход
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ своё орудие на подшипниках-шарнирах
    static void swivelTurret(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("swivel_turret", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(3, 2, 3), Direction.DOWN, 10);
        sayAt(s, 100, face(u, 3, 2, 3, Direction.WEST), true);                                    // 1 подшипник курса
        show(s, u.select().fromTo(2, 1, 3, 2, 2, 3), Direction.DOWN, 10);
        Selection yawKin = u.select().fromTo(2, 0, 3, 2, 2, 3);
        sayAt(s, 120, face(u, 2, 2, 3, Direction.WEST), true);                                    // 2 привод курса вплотную к кольцу
        ElementLink<WorldSectionElement> top = s.world().showIndependentSection(
                u.select().fromTo(2, 3, 3, 3, 3, 4).add(u.select().position(3, 4, 3)), Direction.DOWN);
        s.idle(10);
        s.overlay().showControls(face(u, 3, 2, 3, Direction.WEST), Pointing.LEFT, 50).rightClick();
        sayAt(s, 110, u.vector().topOf(3, 4, 3), true);                                           // 3 клей и сборка
        s.world().showSectionAndMerge(u.select().position(3, 4, 2), Direction.SOUTH, top);
        s.idle(10);
        sayAt(s, 110, face(u, 3, 4, 2, Direction.NORTH), true);                                   // 4 подшипник наклона
        s.world().showSectionAndMerge(u.select().fromTo(2, 4, 2, 2, 4, 3), Direction.DOWN, top);
        s.idle(10);
        s.overlay().showControls(face(u, 2, 4, 2, Direction.WEST), Pointing.LEFT, 50).rightClick().whileSneaking();
        sayAt(s, 120, face(u, 2, 4, 2, Direction.WEST), true);                                    // 5 привод наклона
        ElementLink<WorldSectionElement> barrel = s.world().showIndependentSection(u.select().fromTo(3, 4, 1, 6, 4, 1), Direction.SOUTH);
        s.idle(10);
        s.world().showSectionAndMerge(u.select().position(4, 5, 1), Direction.DOWN, barrel);
        s.idle(10);
        sayAt(s, 120, face(u, 4, 5, 1, Direction.NORTH), true);                                   // 6 ствол и прицел
        show(s, u.select().position(1, 2, 3), Direction.EAST, 3);
        s.world().showSectionAndMerge(u.select().position(2, 5, 2), Direction.DOWN, top);
        s.world().showSectionAndMerge(u.select().position(4, 6, 1), Direction.DOWN, barrel);
        s.idle(10);
        sayAt(s, 110, u.vector().topOf(4, 6, 1), true);                                           // 7 орудийные линки
        show(s, u.select().position(2, 2, 2), Direction.SOUTH, 10);
        sayAt(s, 100, face(u, 2, 2, 2, Direction.UP), true);                                      // 8 радарный линк
        s.world().setKineticSpeed(yawKin, 32);
        s.world().configureCenterOfRotation(top, u.vector().centerOf(3, 3, 3));
        s.world().configureCenterOfRotation(barrel, u.vector().centerOf(3, 4, 3));
        s.world().rotateSection(top, 0, 40, 0, 40);
        s.world().rotateSection(barrel, 0, 40, 0, 40);
        s.idle(40);
        s.world().setKineticSpeed(yawKin, 0);
        sayAt(s, 120, u.vector().topOf(4, 4, 1), true);                                           // 9 обучение приводов
        s.effects().indicateRedstone(new BlockPos(4, 5, 1));
        sayAt(s, 120, face(u, 4, 5, 1, Direction.NORTH), true);                                   // 10 сигнал прицела, огонь
        s.overlay().showControls(u.vector().topOf(4, 6, 1), Pointing.DOWN, 50).rightClick().whileSneaking();
        sayAt(s, 130, u.vector().topOf(4, 6, 1), true);                                           // 11 настройки орудия: тип кастом
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ привод орудия
    static void gunDrive(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("gun_drive", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(3, 2, 2), Direction.DOWN, 5);
        show(s, u.select().fromTo(2, 4, 2, 6, 4, 2), Direction.DOWN, 10);
        show(s, u.select().position(3, 1, 2), Direction.EAST, 10);
        sayAt(s, 110, face(u, 3, 1, 2, Direction.WEST), true);                                    // 1 привод
        show(s, u.select().fromTo(3, 2, 3, 3, 2, 4), Direction.NORTH, 10);
        s.overlay().showControls(face(u, 3, 2, 3, Direction.UP), Pointing.DOWN, 50).rightClick().whileSneaking();
        sayAt(s, 100, face(u, 3, 2, 3, Direction.WEST), true);                                    // 2 курс/наклон
        Selection yaw = u.select().position(3, 0, 2).add(u.select().position(3, 1, 2));
        Selection pitch = u.select().fromTo(3, 2, 3, 3, 2, 4);
        s.world().setKineticSpeed(yaw, 64);
        s.world().setKineticSpeed(pitch, 64);
        ElementLink<WorldSectionElement> cannon = s.world().makeSectionIndependent(u.select().fromTo(2, 4, 2, 6, 4, 2));
        s.world().configureCenterOfRotation(cannon, u.vector().centerOf(3, 4, 2));
        s.world().rotateSection(cannon, 0, 30, 0, 30);
        sayAt(s, 110, u.vector().topOf(4, 4, 2), true);                                           // 3 обучение
        s.overlay().showControls(face(u, 3, 1, 2, Direction.WEST), Pointing.LEFT, 60).rightClick();
        sayAt(s, 130, face(u, 3, 1, 2, Direction.WEST), true);                                    // 4 пределы поворота
        s.world().setKineticSpeed(yaw, 0);
        s.world().setKineticSpeed(pitch, 0);
        show(s, u.select().position(2, 2, 2), Direction.EAST, 3);
        show(s, u.select().position(2, 1, 2), Direction.EAST, 3);
        show(s, u.select().position(4, 2, 3), Direction.WEST, 10);
        Vec3 link = face(u, 2, 2, 2, Direction.UP);
        sayAt(s, 100, link, true);                                                                // 5 орудийные линки
        s.overlay().showControls(link, Pointing.DOWN, 50).rightClick().whileSneaking();
        sayAt(s, 110, link, true);                                                                // 6 настройки: имя
        sayAt(s, 150, link, false);                                                               // 7 тип
        sayAt(s, 120, link, false);                                                               // 8 автоприцеливание и стрельба
        sayAt(s, 120, link, false);                                                               // 9 основная пушка
        sayAt(s, 100, face(u, 3, 2, 2, Direction.WEST), true);                                    // 10 огонь станком, радарный линк
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ привод орудия с выходной шестернёй (Aeronautics)
    static void gunDriveCog(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("gun_drive_cog", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(3, 2, 2), Direction.DOWN, 5);
        show(s, u.select().fromTo(2, 4, 2, 6, 4, 2), Direction.DOWN, 10);
        show(s, u.select().position(3, 1, 2), Direction.EAST, 5);
        show(s, u.select().position(2, 1, 2), Direction.EAST, 10);
        sayAt(s, 140, face(u, 2, 1, 2, Direction.WEST), true);                                    // 1 привод: вал насквозь, шестерня
        show(s, u.select().fromTo(2, 2, 3, 3, 2, 4), Direction.NORTH, 10);
        s.overlay().showControls(face(u, 2, 2, 3, Direction.UP), Pointing.DOWN, 50).rightClick().whileSneaking();
        sayAt(s, 100, face(u, 2, 2, 3, Direction.WEST), true);                                    // 2 курс/наклон
        Selection yaw = u.select().position(2, 0, 2).add(u.select().fromTo(2, 1, 2, 3, 1, 2));
        Selection pitch = u.select().fromTo(2, 2, 3, 3, 2, 4);
        s.world().setKineticSpeed(yaw, 64);
        s.world().setKineticSpeed(pitch, 64);
        ElementLink<WorldSectionElement> cannon = s.world().makeSectionIndependent(u.select().fromTo(2, 4, 2, 6, 4, 2));
        s.world().configureCenterOfRotation(cannon, u.vector().centerOf(3, 4, 2));
        s.world().rotateSection(cannon, 0, 30, 0, 30);
        sayAt(s, 140, u.vector().topOf(4, 4, 2), true);                                           // 3 шестерни, обучение
        s.overlay().showControls(face(u, 2, 1, 2, Direction.NORTH), Pointing.LEFT, 60).rightClick();
        sayAt(s, 130, face(u, 2, 1, 2, Direction.NORTH), true);                                   // 4 пределы поворота
        s.world().setKineticSpeed(yaw, 0);
        s.world().setKineticSpeed(pitch, 0);
        show(s, u.select().position(3, 2, 1), Direction.SOUTH, 3);
        show(s, u.select().position(1, 1, 2), Direction.EAST, 3);
        show(s, u.select().position(1, 2, 3), Direction.EAST, 10);
        Vec3 link = face(u, 3, 2, 1, Direction.UP);
        sayAt(s, 100, link, true);                                                                // 5 орудийные линки
        s.overlay().showControls(link, Pointing.DOWN, 50).rightClick().whileSneaking();
        sayAt(s, 110, link, true);                                                                // 6 настройки: имя
        sayAt(s, 150, link, false);                                                               // 7 тип
        sayAt(s, 120, link, false);                                                               // 8 автоприцеливание и стрельба
        sayAt(s, 120, link, false);                                                               // 9 основная пушка
        sayAt(s, 100, face(u, 3, 2, 2, Direction.WEST), true);                                    // 10 огонь станком, радарный линк
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ мост автопилота (Create: Flight Control)
    static void flightBridge(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("flight_bridge", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        ElementLink<WorldSectionElement> ship = s.world().showIndependentSection(u.select().fromTo(1, 1, 1, 5, 1, 3), Direction.DOWN);
        s.idle(5);
        s.world().showSectionAndMerge(u.select().position(3, 2, 2), Direction.DOWN, ship);
        s.idle(10);
        Vec3 bridge = face(u, 3, 2, 2, Direction.NORTH);
        sayAt(s, 100, bridge, true);                                                              // 1 мост
        s.world().showSectionAndMerge(u.select().position(3, 3, 2), Direction.DOWN, ship);
        show(s, u.select().fromTo(3, 1, 5, 3, 2, 5), Direction.DOWN, 10);
        s.overlay().showLine(PonderPalette.GREEN, u.vector().topOf(3, 3, 2), u.vector().topOf(3, 2, 5), 110);
        sayAt(s, 110, u.vector().topOf(3, 3, 2), true);                                          // 2 сеть и цель
        s.world().showSectionAndMerge(u.select().position(1, 2, 2), Direction.DOWN, ship);
        s.idle(10);
        ItemStack gun = stack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create_flight_control", "flight_control_tool_gun")));
        s.overlay().showControls(u.vector().topOf(1, 2, 2), Pointing.DOWN, 40).rightClick().withItem(gun);
        s.idle(20);
        s.overlay().showControls(u.vector().topOf(3, 3, 2), Pointing.DOWN, 40).rightClick().withItem(gun);
        s.overlay().showLine(PonderPalette.OUTPUT, u.vector().centerOf(1, 2, 2), u.vector().centerOf(3, 2, 2), 110);
        sayAt(s, 110, face(u, 1, 2, 2, Direction.NORTH), true);                                   // 3 индикатор
        s.world().showSectionAndMerge(u.select().position(5, 2, 2), Direction.DOWN, ship);
        s.idle(5);
        s.world().showSectionAndMerge(u.select().position(2, 2, 3), Direction.DOWN, ship);   // регулятор скорости
        s.world().showSectionAndMerge(u.select().position(4, 2, 3), Direction.DOWN, ship);   // регулятор угловой скорости
        s.idle(10);
        s.overlay().showControls(face(u, 5, 2, 2, Direction.NORTH), Pointing.DOWN, 40).rightClick().withItem(gun);
        s.overlay().showLine(PonderPalette.BLUE, u.vector().centerOf(3, 2, 2), u.vector().centerOf(5, 2, 2), 110);
        sayAt(s, 110, face(u, 5, 2, 2, Direction.NORTH), true);                                   // 4 компьютер
        s.overlay().showControls(bridge, Pointing.DOWN, 50).rightClick();
        s.world().configureCenterOfRotation(ship, u.vector().centerOf(3, 1, 2));
        s.world().rotateSection(ship, 0, -25, 0, 40);
        sayAt(s, 110, bridge, true);                                                              // 5 поворот корпуса
        s.world().rotateSection(ship, 0, 25, 0, 40);
        sayAt(s, 130, bridge, false);                                                             // 6 режимы
        sayAt(s, 90, u.vector().topOf(3, 3, 2), false);                                           // 7 редстоун, очки
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ подшипник орудия
    static void gunBearing(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("gun_bearing", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(3, 1, 3), Direction.DOWN, 10);
        sayAt(s, 110, face(u, 3, 1, 3, Direction.WEST), true);                                    // 1 подшипник
        show(s, u.select().fromTo(2, 0, 3, 2, 1, 3), Direction.DOWN, 10);
        Selection cog = u.select().fromTo(2, 0, 3, 2, 1, 3);
        s.world().setKineticSpeed(cog, 32);
        sayAt(s, 110, face(u, 2, 1, 3, Direction.WEST), true);                                    // 2 кольцо-шестерня
        s.world().setKineticSpeed(cog, 0);
        ElementLink<WorldSectionElement> part = s.world().showIndependentSection(
                u.select().fromTo(2, 2, 2, 4, 2, 4).add(u.select().fromTo(3, 3, 3, 5, 3, 3)), Direction.DOWN);
        s.idle(15);
        s.overlay().showControls(face(u, 3, 1, 3, Direction.WEST), Pointing.LEFT, 50).rightClick();
        sayAt(s, 120, u.vector().topOf(3, 2, 3), true);                                           // 3 сборка, пластина
        s.world().setKineticSpeed(cog, 32);
        s.world().configureCenterOfRotation(part, u.vector().centerOf(3, 2, 3));
        s.world().rotateSection(part, 0, 90, 0, 60);
        s.idle(60);
        s.world().setKineticSpeed(cog, 0);
        sayAt(s, 120, u.vector().topOf(4, 3, 3), true);                                           // 4 гасит инерцию
        show(s, u.select().position(3, 0, 3), Direction.UP, 10);
        s.world().setKineticSpeed(u.select().position(3, 0, 3), 64);
        sayAt(s, 100, face(u, 3, 1, 3, Direction.NORTH), true);                                   // 5 вал насквозь
        show(s, u.select().position(3, 1, 2), Direction.SOUTH, 10);
        s.overlay().showControls(face(u, 3, 1, 3, Direction.NORTH), Pointing.DOWN, 60).rightClick();
        s.world().toggleRedstonePower(u.select().position(3, 1, 2));
        s.effects().indicateRedstone(new BlockPos(3, 1, 2));
        sayAt(s, 130, face(u, 3, 1, 3, Direction.NORTH), true);                                   // 6 блокировка
        sayAt(s, 120, u.vector().topOf(4, 3, 3), false);                                          // 7 упор, редуктор, предел
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ стыковочный контроллер (Create: Flight Control)
    static void docking(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("docking", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(1, 1, 3), Direction.DOWN, 5);
        show(s, u.select().position(3, 1, 2).add(u.select().position(3, 1, 4)), Direction.DOWN, 10);
        Vec3 ctrl = u.vector().topOf(1, 1, 3);
        s.overlay().showControls(ctrl, Pointing.DOWN, 50).rightClick();
        sayAt(s, 110, ctrl, true);                                                                // 1 роль
        ItemStack gun = stack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create_flight_control", "flight_control_tool_gun")));
        s.overlay().showControls(ctrl, Pointing.DOWN, 40).rightClick().withItem(gun);
        s.idle(20);
        s.overlay().showControls(u.vector().topOf(3, 1, 2), Pointing.DOWN, 40).rightClick().withItem(gun);
        s.overlay().showOutline(PonderPalette.OUTPUT, "ports", u.select().position(3, 1, 2).add(u.select().position(3, 1, 4)), 110);
        sayAt(s, 120, u.vector().topOf(3, 1, 2), true);                                           // 2 порты пистолетом
        show(s, u.select().position(1, 2, 3), Direction.DOWN, 10);
        sayAt(s, 110, u.vector().topOf(1, 2, 3), true);                                           // 3 номер и сеть
        ElementLink<WorldSectionElement> ship = s.world().showIndependentSection(u.select().fromTo(2, 4, 1, 5, 6, 5), Direction.DOWN);
        s.world().moveSection(ship, new Vec3(0, 2, 0), 0);
        s.idle(10);
        s.world().moveSection(ship, new Vec3(0, -2, 0), 40);
        s.idle(40);
        sayAt(s, 130, u.vector().topOf(5, 6, 3), true);                                           // 4 мост ведёт на стыковку
        sayAt(s, 110, u.vector().topOf(3, 5, 3), false);                                          // 5 пристыкован
        show(s, u.select().position(0, 1, 3), Direction.EAST, 10);
        s.world().toggleRedstonePower(u.select().position(0, 1, 3));
        s.effects().indicateRedstone(new BlockPos(0, 1, 3));
        sayAt(s, 130, face(u, 1, 1, 3, Direction.WEST), true);                                    // 6 сигнал держит порт
        s.world().toggleRedstonePower(u.select().position(0, 1, 3));
        s.world().moveSection(ship, new Vec3(0, 2, 0), 40);
        s.idle(40);
        sayAt(s, 120, u.vector().topOf(3, 1, 3), true);                                           // 7 дистанция обхода
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ маяк орбиты (Create: Flight Control)
    static void orbitBeacon(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("orbit_beacon", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().position(3, 1, 3), Direction.DOWN, 10);
        sayAt(s, 100, face(u, 3, 1, 3, Direction.NORTH), true);                                   // 1 маяк
        show(s, u.select().position(3, 2, 3), Direction.DOWN, 10);
        s.overlay().showControls(face(u, 3, 1, 3, Direction.NORTH), Pointing.DOWN, 50).rightClick();
        sayAt(s, 110, face(u, 3, 1, 3, Direction.NORTH), true);                                   // 2 сеть и код
        ElementLink<WorldSectionElement> ship = s.world().showIndependentSection(u.select().fromTo(5, 3, 2, 6, 3, 4), Direction.DOWN);
        s.idle(10);
        s.world().configureCenterOfRotation(ship, u.vector().centerOf(3, 3, 3));
        s.world().rotateSection(ship, 0, 180, 0, 100);
        sayAt(s, 120, u.vector().topOf(5, 3, 3), true);                                           // 3 мост летит вокруг
        s.world().rotateSection(ship, 0, 180, 0, 100);
        sayAt(s, 110, u.vector().topOf(3, 2, 3), false);                                          // 4 маяк на корабле
        sayAt(s, 100, u.vector().topOf(3, 2, 3), false);                                          // 5 радиус, высота, направление
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ носы ракет (CBC Enchanced Shells)
    static void rocketNoses(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("rocket_noses", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().fromTo(2, 1, 3, 2, 4, 3), Direction.DOWN, 5);
        show(s, u.select().position(2, 5, 3), Direction.DOWN, 10);
        sayAt(s, 110, u.vector().topOf(2, 5, 3), true);                                            // 1 нос на ракете
        Vec3 heat = face(u, 2, 5, 3, Direction.NORTH);
        s.overlay().showControls(heat, Pointing.DOWN, 50).rightClick();
        sayAt(s, 120, heat, true);                                                                 // 2 тепловая головка
        show(s, u.select().fromTo(5, 1, 5, 5, 2, 5), Direction.DOWN, 5);
        show(s, u.select().fromTo(4, 1, 3, 4, 4, 3), Direction.DOWN, 5);
        ElementLink<WorldSectionElement> net = s.world().showIndependentSection(u.select().position(4, 5, 3), Direction.DOWN);
        s.idle(10);
        s.overlay().showControls(u.vector().topOf(5, 2, 5), Pointing.DOWN, 50).rightClick()
                .withItem(stack(dev.radarfcs.compat.rocket.RocketNoses.NET_ITEM.get()));
        sayAt(s, 110, u.vector().topOf(5, 2, 5), true);                                            // 3 в сети, как камера
        sayAt(s, 120, u.vector().topOf(4, 5, 3), true);                                            // 4 цель сети, захват при пуске
        s.overlay().showControls(face(u, 4, 5, 3, Direction.NORTH), Pointing.DOWN, 50).rightClick();
        sayAt(s, 120, face(u, 4, 5, 3, Direction.NORTH), true);                                    // 5 автопуск / редстоун
        s.overlay().showControls(u.vector().topOf(5, 1, 5), Pointing.DOWN, 50).rightClick();
        sayAt(s, 130, u.vector().topOf(5, 1, 5), true);                                            // 6 вкладка «Ракеты»
        // пуск: ракета уходит вверх
        ElementLink<WorldSectionElement> body = s.world().showIndependentSection(u.select().fromTo(4, 1, 3, 4, 4, 3), Direction.UP);
        s.world().hideSection(u.select().fromTo(4, 1, 3, 4, 4, 3), Direction.UP);
        s.world().moveSection(body, new Vec3(0, 6, 0), 20);
        s.world().moveSection(net, new Vec3(0, 6, 0), 20);
        s.idle(25);
        s.world().hideIndependentSection(body, Direction.UP);
        s.world().hideIndependentSection(net, Direction.UP);
        s.idle(10);
        s.markAsFinished();
    }

    // ------------------------------------------------------------------ лазерный целеуказатель
    static void designator(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        s.title("designator", "");
        s.configureBasePlate(0, 0, 7);
        s.showBasePlate();
        s.idle(10);
        show(s, u.select().fromTo(1, 1, 1, 2, 2, 1), Direction.DOWN, 5);
        show(s, u.select().fromTo(5, 1, 1, 5, 2, 1), Direction.DOWN, 10);
        ItemStack des = stack(FcsRegistry.LASER_DESIGNATOR.get());
        Vec3 mon = face(u, 1, 1, 1, Direction.SOUTH);
        s.overlay().showControls(mon, Pointing.DOWN, 50).rightClick().whileSneaking().withItem(des);
        sayAt(s, 110, mon, true);                                                                 // 1 привязка к монитору
        s.world().createEntity(level -> {                                // цель - варден, лицом к игроку с целеуказателем
            net.minecraft.world.entity.monster.warden.Warden w = net.minecraft.world.entity.EntityType.WARDEN.create(level);
            if (w == null) return null;
            w.moveTo(5.5, 1, 5.5, 79, 0);                                 // и прошлая позиция - без «шага» из 0,0,0
            w.setYHeadRot(79);
            w.yBodyRot = 79;
            w.yRotO = 79;
            w.yHeadRotO = 79;
            w.yBodyRotO = 79;
            return w;
        });
        s.idle(10);
        Vec3 eye = new Vec3(0.5, 2.6, 6.5), target = new Vec3(5.5, 2.6, 5.5);
        s.overlay().showControls(eye, Pointing.UP, 60).rightClick().withItem(des);
        s.overlay().showLine(PonderPalette.GREEN, eye, target, 100);
        sayAt(s, 110, eye, true);                                                                 // 2 прицеливание
        s.overlay().showControls(eye, Pointing.UP, 40).leftClick().withItem(des);
        s.overlay().showLine(PonderPalette.RED, eye, target, 60);
        s.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "target", new AABB(5.05, 1, 5.05, 5.95, 3.9, 5.95), 100);
        sayAt(s, 120, target, true);                                                              // 3 назначить
        s.overlay().showControls(eye, Pointing.UP, 40).leftClick().withItem(des);
        sayAt(s, 100, eye, true);                                                                 // 4 снять
        sayAt(s, 100, face(u, 5, 1, 1, Direction.SOUTH), false);                                  // 5 видна радарам
        s.markAsFinished();
    }
}

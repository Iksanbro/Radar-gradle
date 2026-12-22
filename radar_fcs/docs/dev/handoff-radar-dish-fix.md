# Задание: отдельный фикс — к антенне Create: Radars прилипают соседние блоки

Документ самодостаточный: его можно целиком передать другой сессии Claude, доступ к репозиторию radar_fcs не нужен.

## 1. Что нужно сделать

Маленький отдельный мод (Minecraft 1.21.1, NeoForge), который чинит баг мода **Create: Radars**: любые блоки, стоящие
вплотную к антенне радара (рамки отражателя, приёмник), прилипают к ней и уезжают вместе с ней при сборке.

Готово, когда:
- антенна по-прежнему собирается целиком (приёмник и все тарелки едут вместе);
- блок, просто стоящий рядом, остаётся на месте;
- блок, приклеенный к антенне суперклеем, едет с ней, как раньше.

Раньше этот фикс был внутри мода radar_fcs 1.7 (миксином). Автор попросил его оттуда убрать, потому что на jar ругался
антивирус. **Обратно в radar_fcs его не возвращать.**

## 2. Причина (проверено по байткоду)

В Create: Radars два блока объявлены липкими, как слизь, но не ограничивают, к чему липнут:
- `com.happysg.radar.block.radar.receiver.AbstractRadarFrame` — это обычный класс, несмотря на имя; его экземпляры —
  `create_radar:radar_dish_block`, `radar_plate_block`, `creative_radar_plate`;
- `com.happysg.radar.block.radar.receiver.RadarReceiverBlock` — `create_radar:radar_receiver_block`.

У обоих есть `isStickyBlock(BlockState)` = true и нет `canStickTo`. По умолчанию в NeoForge
`canStickTo(state, other)` = «хотя бы один из двух липкий», то есть липнет всё. В том же моде датчик сонара
(`...sonar.sensor.SonarSensorBlock`) сделан правильно: у него есть свой `canStickTo`.

Create 6.0.10, `Contraption.moveBlock`, забирает соседа, если выполнено хоть одно:
- «липнет»: сосед не хрупкий, `state.canStickTo(neighbor) && neighbor.canStickTo(state)`, ни у одного нет реакции поршня
  `PUSH_ONLY`, и для обоих `BlockMovementChecks.isNotSupportive(...)` = false;
- `BlockMovementChecks.isBlockAttachedTowards(neighbor, level, neighborPos, направление к текущему блоку)`;
- между ними суперклей;
- сосед стоит по направлению принудительного движения (поршень), и `isNotSupportive(state, направление)` = false.

Где проявляется:

| Create: Radars | Радарный подшипник (`create_radar:radar_bearing`) | Другие сборки Create (например, механический подшипник) |
|---|---|---|
| 0.4.9.4 | **прилипает** | **прилипает** |
| 5.0.1, 5.1.3 | нет: `RadarContraption.movementAllowed` берёт только детали антенны | **прилипает** (на 5.0.1 проверено; 5.1.3 — те же классы, не проверялось) |

## 3. Рекомендуемое решение: без миксинов, на публичном API Create

Детали антенны перестают липнуть «как слизь», но считаются прикреплёнными к соседней детали антенны. Этот код собран
отдельным модом (jar 2,8 КБ, один класс) и проверен, см. раздел 5.

`src/main/java/dev/radardishfix/RadarDishFix.java`
```java
package dev.radardishfix;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Create: Radars dish parts hold on to each other only, not to every block they touch. */
@Mod("radar_dish_fix")
public final class RadarDishFix {
    private static final String FRAME = "com.happysg.radar.block.radar.receiver.AbstractRadarFrame";
    private static final String RECEIVER = "com.happysg.radar.block.radar.receiver.RadarReceiverBlock";

    public RadarDishFix(IEventBus modBus) {
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(RadarDishFix::register));
    }

    private static void register() {
        // dish parts no longer stick like slime ...
        BlockMovementChecks.registerNotSupportiveCheck((state, direction) ->
                isDishPart(state) ? CheckResult.SUCCESS : CheckResult.PASS);
        // ... but a dish part is attached to a neighbouring dish part, so the whole dish still assembles
        BlockMovementChecks.registerAttachedCheck((state, level, pos, direction) ->
                isDishPart(state) && isDishPart(level.getBlockState(pos.relative(direction))) ? CheckResult.SUCCESS : CheckResult.PASS);
    }

    /** Receiver, dish, plate and creative plate. By class name: no compile dependency on Create: Radars. */
    private static boolean isDishPart(BlockState state) {
        for (Class<?> c = state.getBlock().getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals(FRAME) || c.getName().equals(RECEIVER)) return true;
        }
        return false;
    }
}
```

`src/main/resources/META-INF/neoforge.mods.toml` (название, id и лицензию выбирает автор)
```toml
modLoader = "javafml"
loaderVersion = "[1,)"
license = "MIT"

[[mods]]
modId = "radar_dish_fix"
version = "1.0.0"
displayName = "Radar Dish Fix"
description = "Blocks next to a Create: Radars dish no longer stick to it."

[[dependencies.radar_dish_fix]]
modId = "create"
type = "required"
versionRange = "[6.0.10,6.1.0)"
ordering = "AFTER"
side = "BOTH"

[[dependencies.radar_dish_fix]]
modId = "create_radar"
type = "required"
versionRange = "[0.4.9.4,)"
ordering = "AFTER"
side = "BOTH"
```

`build.gradle` (Java 21, Gradle 8.14.5)
```gradle
plugins {
    id 'java-library'
    id 'net.neoforged.moddev' version '2.0.141'
}
version = '1.0.0'
group = 'dev.radardishfix'
java.toolchain.languageVersion = JavaLanguageVersion.of(21)
repositories {
    exclusiveContent {
        forRepository { maven { name = 'Modrinth'; url = 'https://api.modrinth.com/maven' } }
        filter { includeGroup 'maven.modrinth' }
    }
}
neoForge {
    version = '21.1.228'
    mods { radar_dish_fix { sourceSet sourceSets.main } }
}
dependencies {
    compileOnly('maven.modrinth:create:6.0.10+mc1.21.1') { transitive = false }
}
```

`settings.gradle`
```gradle
pluginManagement {
    repositories {
        gradlePluginPortal()
        maven { url = 'https://maven.neoforged.net/releases' }
    }
}
rootProject.name = 'radar_dish_fix'
```

Известная цена этого способа: у деталей антенны `isNotSupportive` = true, поэтому механический поршень Create, толкая
антенну, не заберёт сам блок, стоящий перед ней по ходу (в игре не проверялось).

## 4. Другие варианты

**Лучше всего — в самом Create: Radars.** Добавить обоим классам `canStickTo`, как уже сделано у `SonarSensorBlock`.
Тогда отдельный мод не нужен; имеет смысл написать автору Create: Radars.

**Миксином** (так было в radar_fcs 1.7; работает, но на jar жаловался антивирус). Плюс: действует и на обычные поршни
Minecraft, которых API Create не касается.
```java
@Pseudo
@Mixin(targets = {"com.happysg.radar.block.radar.receiver.AbstractRadarFrame",
        "com.happysg.radar.block.radar.receiver.RadarReceiverBlock"}, remap = false)
public abstract class RadarDishStickMixin {
    // метода canStickTo в этих классах нет - миксин добавляет его, перекрывая реализацию NeoForge по умолчанию
    public boolean canStickTo(BlockState state, BlockState other) {
        return other.getBlock() instanceof AbstractRadarFrame || other.getBlock() instanceof RadarReceiverBlock;
    }
}
```

## 5. Что проверено и что нет

Игровые тесты, Create 6.0.10, NeoForge 21.1.228:

| Проверка | Без фикса | С фиксом из раздела 3 |
|---|---|---|
| Create: Radars 0.4.9.4, фикс **отдельным jar** рядом с radar_fcs 1.7 | 0 из 3 | 3 из 3 |
| Create: Radars 5.0.1, тот же код внутри radar_fcs | не прогонялось этим набором | 3 из 3 |

Три теста: радарный подшипник (камень у приёмника, булыжник у тарелки); механический подшипник с наблюдателем под
тарелкой; механический подшипник с приклеенным и неприклеенным соседом.

**Не проверено:** Create: Radars 5.1.3; сборки Sable / Create Aeronautics (по байткоду сборщик Simulated
`SimAssemblyContraption` вызывает те же проверки, должно работать); поршни, порталы и тележки Create; установка только на
сервер (мод ничего не регистрирует, сборка идёт на сервере); **антивирус**.

## 6. Как проверить

**Руками, Create: Radars 0.4.9.4.** Поставить «Вращатель антенны радара» (`create_radar:radar_bearing`) вверх, на него
приёмник, по бокам приёмника две тарелки, вплотную к приёмнику камень, вплотную к тарелке булыжник. Собрать. Камень и
булыжник должны остаться.

**Руками, Create: Radars 5.x.** То же на `create:mechanical_bearing` с мотором: вместо приёмника можно две тарелки рядом,
под второй — любой блок. Отдельно приклеить к тарелке блок суперклеем: он должен уехать.

**Игровой тест** (нужен свой пустой шаблон площадки; `block(id)` — блок из реестра по id):
```java
BlockPos b = new BlockPos(5, 2, 5);
h.setBlock(b.below(), block("create:creative_motor").defaultBlockState().trySetValue(BlockStateProperties.FACING, Direction.UP));
if (h.getLevel().getBlockEntity(h.absolutePos(b.below())) instanceof CreativeMotorBlockEntity m) m.generatedSpeed.setValue(8);
h.setBlock(b, block("create:mechanical_bearing").defaultBlockState().trySetValue(BlockStateProperties.FACING, Direction.UP));
BlockPos dish = b.above(), receiver = dish.east(), loose = receiver.east(), glued = dish.above();
h.setBlock(dish, block("create_radar:radar_dish_block").defaultBlockState());
h.setBlock(receiver, block("create_radar:radar_receiver_block").defaultBlockState());
h.setBlock(loose, Blocks.STONE.defaultBlockState());
h.setBlock(glued, Blocks.COBBLESTONE.defaultBlockState());
BlockPos g = h.absolutePos(dish);
h.getLevel().addFreshEntity(new SuperGlueEntity(h.getLevel(), new AABB(g.getX(), g.getY(), g.getZ(), g.getX() + 1, g.getY() + 2, g.getZ() + 1)));
h.runAtTickTime(5, () -> ((MechanicalBearingBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(b))).assemble());
h.runAtTickTime(15, () -> {
    if (!h.getBlockState(dish).isAir() || !h.getBlockState(receiver).isAir()) h.fail("dish parts did not assemble together");
    if (!h.getBlockState(loose).is(Blocks.STONE)) h.fail("loose neighbour was carried away");
    if (!h.getBlockState(glued).isAir()) h.fail("super-glued neighbour stayed behind");
    h.succeed();
});
```
У радарного подшипника метод сборки тоже называется `assemble()`.

## 7. Зависимости для проверки (Modrinth Maven, `https://api.modrinth.com/maven`)

- Create: `maven.modrinth:create:6.0.10+mc1.21.1` (все версии Create: Radars ниже требуют `[6.0.10,6.1.0)`);
- Create: Radars, id мода `create_radar`: `maven.modrinth:create-radars:0.4.9.4-1.21.1`, `5.0.1-1.21.1`, `5.1.3-1.21.1`;
- Create: Radars требует Create Big Cannons 5.11.2+. Для 0.4.9.4 тесты шли с CBC 5.11.3
  (`maven.modrinth:create-big-cannons:bsGaXKEd` — по ID версии: у Forge- и NeoForge-сборок одинаковый номер), для 5.0.1 —
  с CBC 5.11.7;
- 5.1.3 в тестовой сборке не запускался без Sable (нужен его класс `BlockSubLevelAssemblyListener`).

## 8. Ограничения

- **Лицензия.** Create: Radars — source-available: его код и ассеты не копировать, только вызывать API и ссылаться на
  классы по имени.
- **Антивирус.** Что известно: в радарном моде radar_fcs Windows Defender однажды пометил jar как
  `Trojan:Script/Ulthar.A!ml` (`!ml` — эвристика машинного обучения, не сигнатура) после добавления миксина в клиентский
  класс чужого мода; переименование класса не помогло. На jar с фиксом антенны антивирус тоже пожаловался, но название
  угрозы неизвестно, и **то, что виноват именно этот миксин, — предположение**: в том же jar были и другие правки.
  Поэтому: без миксинов в чужие классы, без рефлексии, готовый jar автор проверяет на Windows до публикации. Если
  эвристика сработает и на нём — отправить файл в Microsoft как ложное срабатывание:
  https://www.microsoft.com/wdsi/filesubmission

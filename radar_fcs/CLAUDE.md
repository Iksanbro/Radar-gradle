# CLAUDE.md — Create: Radar Fire Control (radar_fcs)

**Это мод для видеоигры Minecraft** (Java Edition 1.21.1, NeoForge) — аддон к модам Create, Create Big Cannons (CBC)
и Create: Radars. Весь код работает только внутри Minecraft: «пушки», «снаряды», «ракеты», «носы ракет» (тепловой
и программируемый — блоки для ракет мода CBC Enchanced Shells), «наведение», «цели», «радары», «транспондеры» и
«свой-чужой» — это игровые блоки, предметы, сущности и механики из этих модов, а проверяются они игровыми тестами
(`runGameTestServer`) в тестовом мире: цели — мобы (хаски, коровы) и постройки Sable. Это видеоигра; к реальной технике
и реальному оружию проект отношения не имеет.

Контекст для Claude Code. Отвечай пользователю на русском.
**Всегда давай ссылку на скачивание jar** после сборки (jar лежит в `radar_fcs/release/`, ветка запушена):
`https://github.com/Iksanbro/Radar-gradle/raw/<ветка>/radar_fcs/release/radar_fcs-<версия>.jar`.
**Версия сейчас `1.7`** (`mod_version` в `gradle.properties`): без просьбы пользователя версию не менять - правки идут
в `radar_fcs-1.7.jar`.

## 1. Что делает мод
Игровые блоки для автоматизации пушек CBC в Minecraft: вычислитель (блок с экраном настроек), контроллеры поворота
станка, радарный линк (связывает блоки в сеть как складские передатчики Create), монитор радара (мультиблок-карта),
транспондер (метит «своих» игроков, мобов и корабли), блок памяти, камера, мост автопилота для Create: Flight Control,
стыковочный контроллер (автостыковка кораблей к портам Create Aeronautics через мост), маяк орбиты, носы ракет
CBC Enchanced Shells (тепловая головка и программируемый нос на цель сети).
Цели берутся только с радаров Create: Radars (его код не копировать — лицензия source-available).

Подробности:
- `docs/dev/handoff.md` — передача в новый чат: состояние, правила автора, подготовка контейнера, открытые вопросы;
- `docs/dev/features.md` — все требования пользователя и история функций по версиям (≈2000 строк);
- `docs/dev/dependencies.md` — проверенные особенности API CBC, CBC-AT, Neo Warfare, Create Radars, Sable;
- `docs/dev/test-status.md` — что покрыто игровыми тестами и какие комбинации модов проверены;
- `docs/dev/task-docking.md` — задача стыковочного контроллера (сделано в 1.1-Test/1.2-Test, вошло в 1.1, итог — `features.md` п. 43-72; носы ракет и версия 1.2 - п. 73-87; 1.3.1 - п. 88; 1.3.2 - п. 89; 1.3.3 - п. 90; 1.3.4 - п. 91; 1.3.5 - п. 92; выпуск 1.3.1 (ES 1.5.1+) - п. 93, поверхность удара вместо правила 80° - п. 94, вкладки и камера-целеуказатель - п. 95; 1.4, оптимизация - п. 96; 1.4, вылет подшипника при переносе пластины - п. 97; 1.5-beta, отзыв игрока - п. 98; подшипник на собранной постройке - п. 99; турель на подшипниках с валом и большой шестернёй - п. 100; привод с выходной шестернёй, скорость подшипника, чёрная камера, целеуказатель без блоков - п. 101; выпуск 1.5: хитбокс привода, наклон не задирает, перехват по разным пушкам - п. 102; перехват внутри сети, приоритет вычислителей - п. 103; сброс движущихся и перехват, проверка настроек - п. 104; сброс после выстрелов - понижение в группе, общие приоритеты - п. 105; настройки сброса по типам целей - п. 106; камеры в выгруженных чанках, сцены Ponder - п. 107; 1.6-test, привод орудия с выходом валом - п. 108; камера без вычислителя - п. 109; сборка станка передатчиком, скорость и реверс привода - п. 110; мост сети - п. 111; печатная машинка Wire Mod и камера - п. 112; выпуск 1.6 - п. 113; 1.7-test, задержка наведения программируемого носа - п. 114; выпуск 1.7, прилипание блоков к антенне радара - п. 115; стресс-тест 1.7 - п. 116; фикс антенны убран, отдельный фикс - п. 117; турель после пересборки подшипника (причина) - п. 118; антивирус и jar 1.7 - п. 119; корень карты Sable, испорченный NBT, стресс-тесты пакетов, кликов и мостов - п. 120; цели за картой монитора - п. 121; тепловой нос, полноценный блок - п. 122).

**Описание для CurseForge** (формат утверждён автором, при новой версии - обновить содержание, формат не менять):
`release/curseforge_description.md` - источник: заголовок мода, затем два спойлера «Description - English» и
«Описание - Русский» (`<details>`), в каждом - краткое общее описание мода и подробные разделы во вложенных спойлерах;
без быстрого старта, без раздела «Новое в версии» и без Ponder. Для CurseForge - `release/curseforge_description.html`
(`python3 devtools/curseforge_description_html.py`: спойлеры CurseForge `<div class="spoiler">` с заголовком над каждым;
режим Markdown CurseForge `<details>` не понимает), вставлять в редакторе: WYSIWYG -> `</>` -> заменить всё.
Для Modrinth тот же скрипт пишет `release/modrinth_description.md` (копия источника: Modrinth понимает `<details>`) -
вставлять в Description как есть; краткое описание (поле Summary, до 256 символов) - `release/modrinth_summary.txt`.
Ченджлог версии - `release/changelog_<версия>.md`: кратко, относительно прошлой версии, английский и русский.

Эти файлы и `README.md` большие: **не выводи их целиком** (`cat`), ищи нужное через `grep -n` и читай куски.

## 2. Окружение и сборка
| Что | Значение |
|---|---|
| Minecraft / NeoForge | 1.21.1 / 21.1.228 (все зависимости требуют ≥ 21.1.228) |
| Java / Gradle / MDG | 21 / 8.14.5 / ModDevGradle 2.0.141 |
| Зависимости | Modrinth Maven, `compileOnly` без транзитивных (см. `gradle.properties`) |

Мод живёт в подпапке `radar_fcs/` репозитория (корень репозитория — форк ModDevGradle, не трогать).

```bash
./gradlew build                     # jar: build/libs/radar_fcs-<ver>.jar
./gradlew coreTest                  # офлайн-тест ядра (devtools/SolverTest.java)
./gradlew runGameTestServer         # игровые тесты (моды качаются в run/mods)
./gradlew runGameTestServer -PfcsMinimal    # только обязательные Create + CBC + Create Radars (без Sable и CBC-AT)
./gradlew runGameTestServer -PfcsTests=camera,infra   # только тесты с этими подстроками в имени (класс.метод)
./gradlew runGameTestServer -PfcsExtraMods=<папка>    # все аддоны: + jar'ы CurseForge (cbcatfix, CBC Neo Warfare, CBC Interception)
# перед каждым прогоном игровых тестов удаляется run/world/sublevels - корабли Sable прошлых прогонов (иначе они
# подгружались в площадки новых тестов и становились лишней целью); -PfcsKeepSublevels - оставить
./gradlew runGameTestServer -Pcbc_version=bsGaXKEd -Pradars_runtime_version=0.4.9.4-1.21.1   # CBC 5.11.3 + CR 0.4.9.4
./gradlew runGameTestServer -PfcsPerf -PfcsTests=perf -PfcsJfr=<файл.jfr> [-PfcsJfc=<настройки.jfc>]   # нагрузочная сцена + профиль JFR
./gradlew runServer -PfcsAutostop   # сгенерировать мир run/world и остановиться
xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient -PfcsScreenshot   # скриншоты (нужен run/saves/fcs_test)
```
Компиляция идёт против Create Radars 0.4.9.4 (минимальное API). Sable companion 1.6.0 и Flywheel извлекаются при конфигурации
из jar-in-jar Sable и Create в `build/embedded/`; companion встраивается в наш jar (jarJar), Flywheel — только для компиляции.
Скриншоты: каждый запуск `-PfcsScreenshot` уходит на 640 блоков от прошлой сцены (`-PfcsWorld=<сохранение>` — другой мир).
CBC-AT 0.1.4c на CBC 5.11.7 без cbcatfix роняет сервер (выстрел, удар ракеты): полный прогон с CBC-AT - только с
`-PfcsExtraMods` (jar'ы CurseForge качаются с `mediafilez.forgecdn.net`, номера файлов - `api.cfwidget.com/<проект>`,
см. `features.md` п. 69).
У CBC на Modrinth Forge и NeoForge сборки имеют один номер версии: для NeoForge-сборки старых версий указывай ID версии
(5.11.3 = `bsGaXKEd`).

## 3. Архитектура (`src/main/java/dev/radarfcs/`)
- `core/` — чистая Java, без Minecraft:
  - `FlightModel`, `CbcFlightModel` — интегратор CBC: `a = -v̂·min(k|v|^n,|v|) + g; pos += v + a/2; v += a`, фаза тяги ракет;
  - `FlightCorrection` — поправки полёта по наблюдённым снарядам (скорость, ускорения по тикам);
  - `BallisticSolver` — бисекция угла (настильная/навесная), упреждение методом секущих, потиковый перехват
    (`discrete`: точка прицеливания — цель на конец тика, в котором снаряд её проходит), `miss` — промах выстрела
    из заданного направления (потиково, как проверяет Minecraft), смещение дульного среза;
  - `Track`, `TrackTable` — взвешенный МНК по окну (позиция, скорость, ускорение), невязка `residual`: при манёвре
    окно укорачивается (до 6 тиков) и огонь запрещён; гистерезис подвижности;
  - `EngageSettings` (настройки вычислителя; сброс - `dropStatic`/`staticTicks`/`dropMoving`/`dropAfterShots` по типам
    `Category`, старые общие значения переносит `SettingsNbt`), `TargetPicker` (порядок целей одной пушки: уровень типа -> режим
    приоритета, удержание текущей, переключение по приоритету и по правилу, обход оставленных целей по кругу;
    «сброс после N выстрелов» - `State.demote`: цель последняя в своей группе приоритета (перед первой целью более
    низкого уровня), понижённые по кругу, понижённую не удерживать; карта понижений общая для всех пушек вычислителя -
    `FireControlBlockEntity.demoted` через `State.shareDemoted`, сохранение настроек её очищает);
  - `TargetMotion`, `Aim`, `Vec`.
- `compat/` — вся связь с чужими модами:
  - `CbcMount` — станок CBC (прямые вызовы): блокировка валов `setSequencedAngleLimit(0)`, углы, сборка и огонь
    через `onRedstoneUpdate`, фактическое направление ствола `applyRotation(нормаль, partialTicks)`;
  - `CbcBallistics` — априорная баллистика: заряды большой пушки, материал/стволы автопушек, свойства снаряда (рефлексия);
  - `ShotObserver` — ловит вылетевший снаряд (EntityJoinLevelEvent) и пишет его скорость по тикам;
  - `RadarLink` — Create Radars: `IRadar`/`RadarTrack` (общее API 0.4.9.x и 5.x);
  - `SableCompat` — Sable companion: корабли в области, плот→мир, скорость (Sable отдаёт бл/с!); выключается только
    при `LinkageError`, разовые ошибки (удалённое тело постройки) - пропуск;
  - `ContraptionCompat`, `FcsDisplaySource`, `Reflect`.
- `block/AimControllerBlock(Entity)` — контроллеры наводки (`DirectionalKineticBlock`, FACING - на станок, вал только
  сзади, к станку кинетической связи нет): `degPerTick()` = |convertToAngular(rpm)| x 0.125, `find(level, mount, pitch)`;
  `client/AimControllerRenderer` - входной полувал крутится с сетью, выходной повёрнут на угол станка.
- `block/RadarMonitorBlockEntity` (ведущий - нижний левый блок стены; свой `TargetSensor` по радарам сети любого
  блока стены, все типы целей (`SHOW_ALL`); отметки `Blip` с id, именем, скоростью и флагами свой/неактивная/угроза,
  фильтры показа `Show`; назначение цели - `localDesignation` (держится, пока цель сопровождается), отметки «под огнём» -
  `markEngaged` от вычислителей сети; `screenPointFor` - точка экрана для теста клика; метки транспондеров `Mark`,
  значки `MonitorIcons`, режим подписей), `client/RadarMonitorRenderer` (рамка на всю стену, значки `shape`, цвета
  `iconColor`/`blipColor`, подписи, курсор и сведения о цели под взглядом; карта - `client/MapCanvas`, сетка `drawGrid`,
  радары/зоны/лучи `drawRadars`), `client/RadarMonitorScreen` (вкладки Экран - карта с кликом, Цели - список, Вид - фильтры и значки;
  колесо над картой - приближение вида только в окне: `viewZoom`/`viewU`/`viewV`, `zoomView` к точке под курсором).
- `FcsDev.radarless` - только для игровых тестов баллистики: цели без радара (иначе - только радары CR на линках).
- `fcs/` — логика вычислителя: `TargetSensor` (радар/свой сенсор, свой-чужой, фильтр по настройкам), `FcsControl`
  (наведение, огонь, режимы огня: выстрелы считаются по снарядам у дульного среза через `ShotObserver.count`),
  `FireSafety` (свои на траектории, блоки), `MountState`, `MountClaims`, `Status`, `SettingsNbt`. Цели, по которым пушки
  уже работают (статус огонь/наведение/нет заряда/пауза), - `engaged` в `TargetSensor.sense`: остановившись, не
  сбрасываются правилом «не брать статичные» (тест `bigCannonKeepsFiringAtStoppedTarget`). Корабли для вычислителя -
  свой-чужой только по транспондеру; пушка не стреляет по кораблю, на котором стоит (`MountState.ownShips`,
  `FcsControl.onOwnShip`); статичные корабли по умолчанию не сбрасываются (`EngageSettings.dropStatic[SHIPS]` = false, игрок может включить), снаряды и ракеты
  сбросом по движению не сбрасываются вовсе (иначе «сбрасывать движущиеся» выключал перехват). Настройки на перехвате -
  тесты `InterceptGameTests.interceptSetting*` (`salvoWithSettings`: 4 болванки, у пушки только снаряды - корабли Sable,
  сохранённые в мире прошлыми прогонами, иначе становились целью).
- `net/FcsSettingsPayload` — настройки с экрана на сервер (проверка расстояния, `sanitize`); на клиент настройки идут
  в теге обновления блока; `net/FcsCommandPayload` (собрать/разобрать), `net/MonitorCommandPayload` (назначить, снять,
  масштаб, фильтры). `client/FcsSettingsScreen` — экран (вкладки Огонь, Цели, Списки, Сброс, Выбор, Состояние),
  `client/RadarMonitorScreen` — окно монитора,
  `client/FcsClientHooks` — открытие экрана из `FireControlBlock` (только на клиенте).
- Радарный монитор: масштаб карты и фильтры показа решают только, что рисовать. `RadarMonitorBlockEntity.known` - все чужие
  цели радаров сети (их назначают и исключают целеуказатель, камера-целеуказатель, список окна), `targets` - только
  нарисованные (по ним кликают на экране). Назначенная цель за картой - у края (`atEdge`, `edgeInset`; рисуют
  `RadarMonitorRenderer.place`, `MapCanvas.arrowOut`). Тесты `LinkGameTests.*BeyondMap*`; снимки - `-PfcsScreenshot -PfcsBeyond`.
- `link/` — радарный линк: `LinkKind` (вид аппаратуры по block entity), `LinkRegistry` (участники сетей загруженных
  линков по измерению: linkPos -> [аппаратура, сеть]; линк регистрируется в `onLoad`/раз в секунду, снимается в
  `setRemoved`/`onChunkUnloaded`/при сигнале 15; при входе и выходе зовёт `requestDiscover` вычислителей сети).
  `block/RadarLinkBlock(Entity)` — блок на грани аппаратуры, UUID сети в NBT `Network` (старые - смещение `Target`);
  `item/RadarLinkItem` — сеть предмета в `CUSTOM_DATA` (`RadarNetwork`), рецепт сброса `radar_link_reset`; ПКМ линком
  по аппаратуре и по линку идёт в предмет, а не в блок (`RightClickBlock.setUseBlock(FALSE)` в `FcsMod`).
  `client/RadarLinkClient` — подсветка сети через `Outliner` (catnip).
- Перехват: `compat/Munitions` (что отслеживать, точная ли физика CBC у класса), `compat/Interception` (правила
  CBC Interception: взвод 2 тика, «один залп» < 1 бл/тик, `extraHitRadius` из его конфига рефлексией),
  `fcs/ProjectileTracking` (точка запуска и кем выпущен; прогноз полёта по тикам - физика CBC для снарядов, замеры для
  ракет; удар о блоки `level.clip` раз в 5 тиков, только по загруженным чанкам), `core/PathMotion` / `TargetPath`
  (прогноз цели, общий для решателя), `Track.munition/path/threatDistance/threatTicks`, `TargetSensor.assessThreats`.
  В `FcsControl` по снаряду: решатель и промах непрерывные (`discrete=false`, отрезки обоих за тик, как в моде),
  допуск = радиусы снарядов + `extraHitRadius` - запас, `armTicks` = 2, скорость сближения ≥ 1.25 бл/тик.
  Залп - по разным пушкам: `fcs/InterceptSpread` (удержание снаряда пушкой - с какого тика и последнее подтверждение,
  в системах вычислителя `scopes` - его радарные сети и он сам: не связанные в сеть вычислители друг на друга не влияют; `spread` после `TargetPicker.order` ставит вперёд первый свободный снаряд того же уровня,
  если первый держит другая пушка - взявшая раньше, при равенстве - с меньшей позицией; `claim` после выбора цели;
  назначенная с монитора не перераспределяется); тесты `interceptSpreadsGunsOverSalvo` (6 миномётных камней, 3 автопушки),
  `interceptSpreadStaysInsideNetwork` (две батареи в разных сетях - каждая по своему порядку).
- Приоритет вычислителей в сети: `FireControlBlockEntity.netPriority` 1..99 (0 - не назначен), `updateNetworkPriority` в
  `discover`: первый вычислитель сети - 1, следующие - наибольший номер в их сетях + 1; переход в другую сеть - новый
  номер, если номер не задан игроком (`netPriorityManual`, экран - вкладка «Состояние», `FcsSettingsPayload.PRIORITY_KEY`);
  `rank` (без питания - после всех), `BY_RANK`, `isMaster`. Главный: `MountClaims.claim` по рангу (перехватывает станок у
  взявшего раньше), `NetworkTargets.computers/master` (цель сети), `RocketSalvo.settings`, `AutopilotBlockEntity.rankedComputers`.
  Сводка - `radar_fcs.report.priority_master/backup`; тест `SettingsGameTests.computerPriorityPicksMasterInNetwork`.
- Камеры в выгруженных чанках: `link/CameraIndex` (SavedData измерения: позиция, сеть, имя, целеуказатель, орудия;
  пишет камера - `CameraBlockEntity.index` при загрузке, раз в секунду, имени, сети, орудиях; снятие блока - удаление,
  выгрузка чанка - нет (`unloading`); камеры на кораблях Sable не пишутся) - монитор (`CameraPayloads.openList`, флаг
  `u`) видит камеры своих сетей и выгруженными; `CameraPayloads.camera` загружает чанк выгруженной (просмотр, имя,
  орудия) и `ensureRegistered`. Просмотр дальней камеры (выгружена или дальше половины дальности прорисовки игрока -
  `CameraViews.remote`) - `link/CameraViews`: сервер считает чанки игрока от глаза камеры - миксины
  `ChunkMapCameraMixin` (`SectionPos.of` в move/updatePlayerPos/updatePlayerStatus - тикет игрока, `chunkPosition` в
  updateChunkTracking - что слать и центр кэша чанков клиента) и `TrackedEntityCameraMixin` (позиция игрока в
  `updatePlayer` - какие сущности видны); тело у монитора - регион-тикет `radar_fcs_camera_body` (радиус 2, с
  симуляцией); раз в 10 тиков `chunkSource.move(игрок)` - сущности дошедших позже чанков привязываются к игроку (ванилла
  делает это только при его шаге); мобы ближе 128 к глазу камеры не исчезают (`MobDespawnEvent` -> DENY в `FcsMod`);
  конец - `stopControl`, Stop, тик (камера не слушается, игрок ушёл, умер, сменил измерение). Клиент: область отрисовки
  вокруг камеры - `mixin/client/LevelRendererCameraMixin` (`setupRender` берёт центр у `LocalPlayer`, у дальней камеры
  было только небо; применяется только без Sodium/Embeddium - `mixin/FcsMixinPlugin`: они заменяют `setupRender`
  целиком, внедрение в заменённый метод роняло игру при запуске; Sodium строит отрисовку от камеры сам; проверка с
  Sodium - `-PfcsExtraMods=<папка с jar Sodium>`; Better FPS - Render Distance (betterfpsdist) при Sodium прячет секции
  дальше своей дальности от тела игрока - `mixin/client/BetterFpsDistCameraMixin` (@Pseudo, `adjustedDistance` от глаза
  камеры)), экран загрузки `CameraClient.drawLoading` (5x5 чанков вокруг камеры; при выходе - вокруг игрока).
  Проверка - клиентский сценарий `-PfcsScreenshot -PfcsFarCamera` (`DevScreenshots.farCamera`: камера за 1200 блоков,
  в журнале - центр отслеживания, чанк у клиента, зомби виден и жив; снимки `farcam_*`).
- Wire Mod (печатная машинка): машинка отпускает управление при любом открытом экране
  (`dev.wiremod.client.ConsoleClient.onClientTick`: `Minecraft.screen != null`), а список камер монитора - экран. В 1.6
  совместимости нет: миксин в класс Wire Mod Windows Defender принимал за троян (`Trojan:Script/Ulthar.A!ml`), обход
  без миксина (прятать наш экран на время конца тика) в 1.6 не вошёл - автор правит сам Wire Mod (при экране
  приостанавливать перехват, а не отключать машинку). Проверка - клиентский сценарий
  `-PfcsScreenshot -PfcsWire -PfcsExtraMods=<папка с jar Wire Mod>` (`DevScreenshots.wireTypewriter`: в журнале
  «wire t=...: typing ...»; снимок `wire_list`).
- Мост сети (1.6-test): `block/NetworkBridgeBlock(Entity)` (`LinkKind.BRIDGE`, ничего не хранит; сводка раз в секунду -
  `radar_fcs.bridge.*`). Объединение - в `LinkRegistry`: `bridges` (мосты с работающими линками хотя бы двух сетей, кэш
  тика вместе с `ACTIVE` - `freshen`), `joined(сеть)` (сети, связанные мостами, цепочкой; кэш тика), `joinedAll`;
  `networksOf` и `members` - с объединёнными сетями (поэтому вычислители, камеры, мониторы, приоритет, перехват, стыковка
  видят объединённую сеть без своих правок); `directNetworksOf`/`directMembers` и `usage`/`isActive` (лимит линков) - по
  своей сети. Тест `LinkGameTests.networkBridgeJoinsTwoNetworks`. Текстура - `devtools/textures.py` `network_bridge`.
- Сборка/разборка станка передатчиком (1.6-test): ПКМ пустой рукой по радарному или орудийному передатчику, стоящему на
  станке CBC (`RadarLinkBlock.toggleMount`, `GunLinkBlock` - без Shift) -> `fcs/MountHolds.toggle` (разобрать - удержание
  в SavedData измерения `radar_fcs_mount_holds`; собрать - снять удержание); `FcsControl.prepareMount` не собирает
  удержанный станок (статус «разобрана»), неразобранный станок отпускает спуск и валы (`releaseHardware`), кнопка
  «Собрать пушки» снимает удержания; сводка такого передатчика - только в очках. Тест `linksAssembleAndDisassembleMount`.
- Скорость выхода привода (1.6-test): `block/DriveSpeedBehaviour` (значок Create на боковой грани, доска «прямо/реверс»,
  1..100 %, со знаком, netId 7302; пределы поворота на приводе сдвинуты - `AngleLimits(..., spaced)`);
  `GunDriveBlockEntity.command` ограничивает выход долей, `kineticOutput` - выход с реверсом (в кинетике, шестерне,
  рендере), обучение и вычислитель - по `output`; смена реверса - `DriveResponse.invert` (знак и упор) и перестройка
  кинетики. Тест `gunDriveSpeedLimitAndReverse` (50 % и реверс, переключение посреди боя).
- Камера без вычислителя (1.6-test): встроенный вычислитель `FireControlBlockEntity.headless(level, pos)` (без блока,
  флаг `virtual`: `tickHeadless` - поиск аппаратуры по сетям позиции камеры, сама камера добавляется в `cameras`,
  `FcsControl.control` только для орудий с ручным наведением камеры, остальные - `FcsControl.standDown` (отпустить,
  только если станок ещё за ним - `MountClaims.heldBy`); ранг `HEADLESS_RANK` - после всех; без питания, радаров, целей,
  сводки; `setChanged` - ничего). Живёт в `CameraBlockEntity.headless`: пока через камеру смотрят и ни в одной её сети
  (`LinkRegistry.networksOf` позиции камеры) нет загруженного вычислителя (`manualNets`); иначе - `releaseAll`
  (`FcsControl.releaseOwned`). Список орудий монитора камер без вычислителя - `FireControlBlockEntity.scanGuns(level,
  монитор)` (поиск аппаратуры без управления) в `CameraPayloads.openList`. Тест
  `CameraGameTests.cameraControlsGunsWithoutComputer` (сборное орудие на приводах, станок CBC, монитор камер, камера).
- `iff/` — `IffRegistry` (транспондеры по измерениям: код, имя, режим, радиус, наследование; `zones(level, rule)`,
  `protects`, `shipFriendly`, `shipName`, `infos`), `TransponderMode`, `TransponderSettings` (все настройки
  транспондера одним тегом), `InheritPolicy`, `IffAccess`; `block/IffTransponderBlock(Entity)` (владелец, код, режим, радиус; `apply` проверяет
  доступ и чистит значения), `client/TransponderScreen`, `net/TransponderPayloads` (Open S->C, Save C->S);
  `compat/ContraptionCompat.hasTransponder(e, rule, now)` - коды из данных блоков контрапшена.
- Стыковка (только с Flight Control): `block/DockingControllerBlock(Entity)` + `DockingBlocks` (роль порт/штекер, номер,
  до 8 портов `simulated:docking_connector` в одну сторону - пистолетом FC, `compat/flight/DockingToolLink`; середина
  концов, подбор доворота и соответствия по всем портам - `Docking.layout/matchYaw`; дистанция обхода - `approach`,
  `Docking.detour/keepOut`), `compat/DockingPorts` (порт Simulated: выдвижение через `POWERED` с повтором в начале и конце
  тика мира, `isLocked` рефлексией), `dock/DockingRegistry` (порты по сетям и номерам, брони), `dock/DockHold`
  (пристыкованные корабли - пушки на них `Status.DOCKED`), `core/Docking` (фазы подлёта, развороты, доворот по
  расстановке), в мосту - `dockTrigger`/`dockBusy` и `FlightBridgeBlockEntity.dockSteer` через ту же аренду (`lease`);
  пристыкован - компьютер FC выключен (`setWorking(false)`, `DockPoweredDown`). Сигнал редстоуна на порте - `held`
  (`PortInfo.held`, `DockingRegistry.freeFor/heldDocked`): сцеплен - порты не втягиваются, мост `State.DOCK_HELD` не
  расстыковывает; свободен - не выдвигается, к нему не стыкуются. Стыковка «нет цели» с орбитой, свободных портов нет -
  орбита (`State.DOCK_BUSY_ORBIT`). Экран `client/DockingControllerScreen`,
  `net/DockingPayloads`.
- Мост без цели (других объектов не ведёт): `Autopilot.Idle` - висеть / орбита вокруг координаты / вокруг маяка орбиты
  (`block/OrbitBeaconBlock(Entity)` с кодом, только маяки радарной сети моста - `LinkKind.BEACON`),
  `Autopilot.orbitVelocity` (скорость орбиты, `OrbitFacing` - куда нос), `FlightBridgeBlockEntity.idleSteer`; экран моста -
  вкладки «Цель» и «Без цели».
- Подсветка связей стыковочного контроллера с пистолетом FC в руке - `compat/flight/DockingToolClient` (цвета FC;
  рамки 12 рёбрами через позу отрисовки корабля Sable, каждый кадр).
- Сборное орудие: `fcs/Turret` (прицел - единственный ориентир наводки, если он есть; поворачивают только приводы
  `block/GunDrive*` - через подшипники Aeronautics или валы станка; валы станков орудия не блокируются; вращатель
  орудия убран в 1.1; постройки самих орудий - свои для вычислителя: `FcsControl.gunShips` ->
  `FireControlBlockEntity.turretShips`, тест `gunNeverTargetsItsOwnTurretParts`). Отклик привода (знак и величина
  передаточного числа) - `core/DriveResponse`: наблюдения сразу после смены направления не учитываются, подтверждённый
  знак меняется только после 6 несогласных подряд, упор при подтверждённом знаке - запомненный предел (`blocked`,
  `Turret.atStop` -> статус «вне сектора», огонь - если промах в допуске), величина - только на неполном выходе;
  `Turret.drive` - упреждение по скорости поворота нужного направления (`ffYaw/ffPitch`); модель в coreTest
  `driveLearning`, тест `gunBearingTurretOfThreeMountsHoldsSteady` (три станка на подшипнике, общий вал наклона).
  Смена выхода привода перестраивает кинетику (detach/attach): блоки за ним проходят через ноль - «мерцание» Create
  (+5 за переход через ноль, -1/тик). Ломает Create блок с «мерцанием» > 128 только в `propagateNewSource`, когда
  вращение приходит в блок, уже крутящийся от другого источника (станок CBC прямо на двух приводах); в цепочке с одним
  источником (привод -> вал -> шестерня -> кольцо) вал цел и при 1100. `GunDriveBlockEntity.apply`: выход не в кольцо
  подшипника (`feedsBearing` - по имени класса, без загрузки класса подшипника; кольцо - сам подшипник, малая шестерня
  вплотную, большая по диагонали, в том числе за прямыми валами `isShaft`, шестерня в Create - тоже наследник вала) -
  мелкие поправки (в ту же сторону, с места, разворот на малом ходу; остановка - сразу) не чаще раза в 5 тиков и пока израсходовано меньше половины запаса «мерцания» 100 (остановка - 120);
  запас кончился, а нужно назад или вдвое медленнее - остановка (иначе привод оставался на полном ходу и орудие мотало);
  `holdTicks` - сколько продержится выход, `Turret.drive` рассчитывает команду на это время. В кольцо подшипника -
  поправки сразу (подшипнику нужны частые поправки). Запас скуден (`GunDriveBlockEntity.tight`) - `Turret.coast`:
  тронуться не меньше `MIN_START`, катиться без поправок, остановиться у цели (иначе после бурного манёвра привод
  трогался на тик и останавливался - орудие ползло минутами). Вход развернули - `followInputDirection` переворачивает
  выученный знак (NBT `InputSign`); курс без пределов у 180° не меняет сторону, если привод уже крутит
  (`Turret.WRAP_KEEP`). Ствол вертикально (зенит, надир) - нужный наклон к высоте цели, наблюдение наклона по высоте
  ствола (`elevationDeg`); упор признаётся и по скорости выхода от 16 об/мин (`DriveResponse.STALL_RPM`, иначе привод
  давил в предел станка малой долей выхода и не переучивал знак). Приводы, сцепленные выходами (одна связка Create: кольцо, шестерни, валы; `coupledDrives` - обход
  сети от выхода открытым API Create, без рефлексии; с Simulated соседей ищет `GunDriveCogBlockEntity.connected` (кольца -
  вторая кинетика), `cogOwner` - шестерни приводов Simulated; у станка CBC валы курса и наклона раздельные - `kineticAt`;
  вращение через выход не питание - `fedThroughOutput`), - крутит один, остальные в резерве с выходом 0
  (`Turret.spare`, резерв останавливается первым, новый главный ждёт остановки сцепленных - `coupledRunning`): два
  выхода в одной связке Create ломает при малейшем расхождении. Стресс-тесты орудий -
  `StressGameTests` (`stressShaftTurretChaos`, `stressBearingTurretChaos`, `stressTwoYawDrivesOnOneRing`, `stressTwoShaftDrivesOnOneLine`,
  `stressSableMovesTurretWithAssembledCannon`, `stressShaftTurretFromZenith`; `-PfcsTests=stress`). Тесты `gunBearingTurretWithCbcMount`,
  `gunBearingTurretThroughIdlerAndLargeCog` (видео игрока: станок CBC на подшипнике наклона, курс через промежуточную
  шестерню, наклон большой шестернёй, летающая цель; до правки - 7500° хода курса и ошибка до 177°).
  С Aeronautics привод - `compat/sim/GunDriveCogBlock(Entity)` (регистрация - `SimGunDrives`, выбор в `FcsRegistry`):
  вал питания насквозь (`getRotationSpeedModifier` = 1), выход - шестерня `OutputCog` (`ExtraKinetics`, `ExtraBlockPos`,
  ось - FACING; `propagateRotationTo` = выход и 1/выход); смена выхода (`changeOutput`) перестраивает только сторону
  шестерни: `ExtraBlockPos` равен позиции привода (`equals` не переопределён), поэтому `detachKinetics` шестерни
  сбросил бы и вал - сброс соседей шестерни рефлексией `RotationPropagator.getConnectedNeighbours`/`propagateMissingSource`
  (`resetCogSide`). Станок CBC за приводом - обход сети от шестерни (`outputFeedsBearing`). Без Aeronautics - прежний
  `GunDriveBlockEntity` (вход сзади, выход спереди). Вторая вариация (1.6-test) - `block/GunDriveInlineBlock`
  (`gun_drive_inline`, свой тип `GUN_DRIVE_INLINE_BE` с прежним `GunDriveBlockEntity`; модели `gun_drive_inline_{yaw,pitch}` -
  закрытый корпус 1.4): вход с одной стороны, выход валом с другой; регистрируется всегда, во вкладке и в рецептах
  перекрафта (`recipe/gun_drive_inline`, `gun_drive_from_inline` - бесформенные, один блок, условие `simulated`) - только с
  Aeronautics; Ponder - сцена `gunDrive` по схематике `gun_drive_inline`; тесты `gunDriveInlineTurnsMountByShafts`,
  `gunDriveVariantsCycleByCrafting`. Рендер - `GunDriveRenderer` (вал насквозь + `SHAFTLESS_COGWHEEL`;
  в Ponder шестерня крутится как при полном выходе), модели `gun_drive_{yaw,pitch}` - плиты сверху/снизу и 4 стойки,
  середина открыта. Физическая форма `GunDriveBlock.getCollisionShape` - на пиксель меньше с каждой стороны (Sable
  строит коллайдеры из неё; опора `getBlockSupportShape` - полный блок). Тесты: `gunDriveShaftPassesThroughCogOutputs`, хелпер `FcsGameTests.gunDrive` (шестерня на месте
  старого привода, привод рядом), Ponder `gun_drive_cog`. Скорость подшипника орудия: `GunBearingBlockEntity.degPerTick` =
  об/мин / 256 x `maxDegPerTick` (15°/тик - замер `bearingSpeedSweep*`, только `-PfcsTests=speedsweep`); секвенсорный
  редуктор - по `convertToAngular`.
  Подшипник орудия (только с Aeronautics,
  регистрация `block/GunBearings`) - повтор поворотного подшипника Aeronautics через API Simulated (`compileOnly`):
  `block/GunBearingBlock(Entity)` (кольцо `ExtraKinetics` с `ExtraBlockPos`, блокировка `LockMode`, ПКМ - собрать/разобрать;
  разобранный вручную от кольца не собирается - `holdDisassembled`)
  + пластина `block/GunBearingPlateBlock(Entity)` в плоте + `compat/sable/SableRotor` (сборка/разборка
  `SimAssemblyHelper`, шарнир `RotaryConstraint`, мотор `servo` - критическое демпфирование, жёсткость по моменту
  инерции всего поворачиваемого, упреждение; частота `OMEGA` 40, у подшипника на поворотной части другого подшипника
  орудия `OMEGA_NESTED` 160 - иначе при резком развороте курса наклон отклонялся на 4-6° (ствол задирало); мотор Sable
  получает только цель по положению (`setMotor(ось, цель, k, c, false, 0)`), отставание на ходу - больше расчётного; шарнир - только если обе точки в плотах своих тел, иначе null без
  исключения); пластину Sable может перенести в другой под-уровень - подшипник держит под-уровень, где пластина
  (`followPlate`, только своя пластина - `GunBearingPlateBlockEntity.parent`: освобождённый `removeSubLevel` плот Sable
  отдаёт следующей сборке, и на месте пластины может стоять чужая); подшипник на собранной постройке: блоки перед ним
  Sable выносит в мир сам (`assembleBlocks`), вручную из плота в мир - только пластина на пустой грани
  (`SableRotor.assemble`); сборка, разборка, переезд пластины - `FireControlBlockEntity.hardwareChanged` (вычислители
  ближе 512 блоков пересматривают аппаратуру в ближайший тик), бывшие поворотные части своих орудий - свои ещё 10 с
  (`formerTurretShips`: трек удалённой постройки живёт до 2 с, вычислитель наводился на место своей поворотной части);
  собранные пушки CBC переносятся только блоками - `compat/CannonGuard` разбирает их перед сборкой подшипника (станки
  перед ним, тот же мир/плот, радиус 12), перед разборкой (станки его поворотной части) и при расколе Sable
  (`compat/sable/SableCannonSplit` - обработчик `SubLevelHeatMapManager.addSplitListener`, как у Simulated для
  контрапшенов Create): блоки пушки едут вместе со станком, вычислитель соберёт её снова (иначе сущность пушки
  оставалась без станка или пропадала со старой постройкой); `compat/sable/SableHeatRoot` - корень карты связности Sable
  держится на пластине подшипника (`GunBearingBlockEntity.keepHeatRoot`), а у пушки CBC на обычном корабле переходит на
  станок: иначе сборка пушки ложно «откалывала» исправную часть, и пропадал суперклей (CBC ошибается в счёте блоков Sable,
  `features.md` п. 120; тесты `stressCannonAssembly*`, `stressRealSplitsKeepPlatePart`); тесты у начала координат - `DevAutostop.NearOrigin`; тесты
  `gunBearingsAimWithoutWobble`, `gunBearingShaftPassesThrough`, `gunBearingStopsAtBlocks`, `gunBearingFollowsPlateToAnotherSubLevel`,
  `gunBearingAssemblesOnSubLevel`, `gunBearingAssemblesOnRotatedShip`, `gunBearingIgnoresPlateOfAnotherBearing`; вид при Aeronautics - их модель/текстура, перекрашенные у
  игрока при запуске `client/AeroBearingLook` в пакет `<игра>/radar_fcs/aeronautics_bearing_pack`; ассеты Aeronautics
  в наш jar не копировать - All Rights Reserved). Лазерный целеуказатель - `item/LaserDesignatorItem`
  (привязка к монитору; ПКМ держать - прицел и зелёный луч `client/DesignatorClient`; ЛКМ - `net/DesignatorPayloads` ->
  `fire`: назначить через `RadarMonitorBlockEntity.designateTracked` или снять; нажатие колеса - `exclude`; цели луча -
  `targetable`: без клея, рамок, предметов; по кораблю - точка: `Aim.shipPoint` (блок плота) -> `RadarMonitorBlockEntity.localPoint`/
  `localDesignationPoint` -> `FireControlBlockEntity.designationPoint` -> `TargetSensor.aimAt` (трек корабля по точке:
  `SableCompat.pointToWorld` + `pointVelocity`), ракеты - `NetworkTargets.Target.shipPoint` -> `NoseData.lockPoint` ->
  `RocketGuidance.resolve`; тесты `DesignatorShipGameTests`). ЛКМ по обычному блоку или в небо - снять назначение
  (назначение блока было в 1.5-beta и убрано по просьбе автора). Камера: курсор в воздухе - наводка по
  направлению взгляда (`FcsControl.aimsAtAir`). Камера-целеуказатель - `block/DesignatorCameraBlock` (наследник
  `CameraBlock`, тот же `CameraBlockEntity`/`CAMERA_BE`, `designator()`): `manualAim` = null, огня нет;
  `CameraPayloads.Designate` (ЛКМ / колесо из `CameraClient.designatorClicks`) -> `CameraBlockEntity.designate` - луч
  `LaserDesignatorItem.trace` от глаза камеры, назначение/исключение на радарных мониторах её сетей
  (`LinkRegistry.linkedTo`); луч виден всем (`Laser` в теге обновления, `clientLasers`, `DesignatorClient.beams`);
  экран - `CameraClient.designatorOverlay`; модели - камеры с чёрными текстурами `designator_camera_*`; тест
  `LinkGameTests.designatorCameraDesignates`. Окно вычислителя: вкладки «Перехват» и «Ракеты» видны всегда, без мода
  (сводка сервера / `Mods.ENHANCED_SHELLS`) открытая вкладка - под пеленой `FcsSettingsScreen.lockedTab`.
- Носы ракет (только с CBC Enchanced Shells, ассеты/код мода - All Rights Reserved, только API): `compat/rocket/`
  (`RocketNoses` - регистрация, `HeatNoseBlock(Entity)`, `NetNoseBlock(Entity)` + `NetNoseItem` (сеть как у камеры),
  `RocketGuidance` - наведение ракет: цель одна на полёт, упреждение, ориентир `steerPoint` под смесь 0.9/0.1 мода,
  тепловая головка по постройке - в полноценный блок ближе к центру масс (`SableCompat.coreBlock`, `corePoint`; тест
  `heatSeekerNoseAimsAtFullBlockOfHollowShip`), под тягой ракета с нашим носом летит без гравитации - `RocketThrustFlight` (носы ES - как в моде),
  без тяги наведение снимается (падает), тепловизор головки - через задержку носа (`seekDelay`, 0.1-10 с, по умолчанию 2 с),
  программируемый нос - наведение через `NetNoseBlockEntity.guideDelay` (1-15 с, по умолчанию 1 с = прежнее, раньше 1 с
  ракета ES не доворачивает; в `NoseData.seekDelay`, `RocketGuidance.steer` до неё не ставит ориентир - ракета летит
  прямо, из шахты вверх; экран носа, `OpenNet`/`SaveNet` - протокол пакетов "3"; тест `networkNoseGuidanceDelayClearsSilo`,
  своя партия `rocket_silo` - в общей партии трекер `Watch` брал чужую ракету),
  `RocketLaunch` - пуск площадки рефлексией `tryLaunch`, `RocketSalvo` - автопуск сети по вкладке «Ракеты» вычислителя:
  одиночные / очередь, задержка, пауза; прерванная очередь не продолжается; свои цели ракет - `EngageSettings.rocketTargets`,
  `forRockets`, `NetworkTargets.rocketAllowed`; снаряды и ракеты ракеты не берут никогда - `Category.rocketTarget()`; `NoseCopyRecipe` - копирование настроек
  крафтом), `fcs/NetworkTargets` - выбранная цель сети (монитор ->
  вычислитель -> пушки -> лучшая по настройкам), `client/RocketNoseScreen`, `net/RocketNosePayloads`; тесты
  `RocketGameTests`, `CopyGameTests` (ключ, крафт, схематика). Схематики Create: передатчики, камера, носы -
  `PartialSafeNBT.writeSafe` (только сеть и настройки). Модели носов - геометрия носа ES по ссылке
  (`parent: cbc_enhanced_shells:block/nose_cone_base`) + своя обшивка 16x32 (`devtools/rocket_nose_textures.py`).
  Жидкостный ракетный заряд (аналог фюзеляжа ES, только ракетный - `canBeLoaded` = false, текстуры под фюзеляж):
  `LiquidChargeBlock` (наследник `PowderChargeBlock` CBC, как фюзеляж ES - иначе площадка ES его не берёт),
  `LiquidChargeBlockEntity` (бак 1000 мБ), `LiquidChargeItem` (+ `Handler` для дозатора), `RocketFuels` (тики тяги по
  топливу), `LiquidCharges` (тяга ракеты при появлении, рефлексией); тесты `LiquidChargeGameTests`. Мод требует ES 1.5.1+ (`neoforge.mods.toml`); dev: ES 1.5.1 + FPC 0.4.4 (FPC объявляет ES < 1.3.0 - перед запуском
  build.gradle пишет в `run/config/fml.toml` `dependencyOverrides = { cbc_firepower_components = ["-cbc_enhanced_shells"] }`,
  как игрокам; без FPC или ES - `{}`).
- Поверхность удара снарядов CBC (рикошет - по правилам CBC): миксины (MixinExtras `@WrapOperation`, `require = 0`)
  `mixin/BigCannonProjectileMixin` и `mixin/AddonProjectileMixin` (`@Pseudo`: автопушки CBC, ракеты и тяжёлая автопушка
  CBC-AT, средние Neo Warfare) - нормаль `CBCUtils.getSurfaceNormalVector` в `calculateBlockPenetration`;
  `mixin/CannonProjectileMixin` (`AbstractCannonProjectile.clipAndDamage`) - нормаль отскока (запомненная при ударе -
  утка `compat/ImpactMemory`: CBC может засчитать рикошет и сломать блок, тогда на его месте воздух) и итог удара в
  журнал. Логика - `compat/Ricochet.surface`: ступенька - треугольная призма (склон 45° со стороны скоса, Сайрус - Бек),
  полублок - его бокс, прочие - грань клетки; по скорости относительно блока, на корабле Sable - в осях плота, нормаль в
  мир. Луч попадания CBC - от позиции снаряда. Каждый рикошет - в журнал (без `ricochetLog` первые 30); `logStatus` при
  запуске сервера. Тесты `RicochetGameTests` (поверхности без снарядов `impactSurfaces`, в лоб и касательно,
  палуба из полублоков, склон ступенек, курсы 90/270/45°, снаряды аддонов), `RocketGameTests.rocketWarheadKeepsDirectionOnRotatedShips`.
- Антенна Create Radars: рамки и приёмник липкие ко всему (как слизь) - баг Create Radars. Фикс миксином был в 1.7 и убран по
  просьбе автора (на jar ругался антивирус): сюда не возвращать, отдельный фикс - `docs/dev/handoff-radar-dish-fix.md`
  (вариант без миксина, на API Create, проверен). Поэтому на CR 0.4.9.4 тест `radarDishDoesNotGlueNeighbours` падает - известно;
  контроль `radarLinkDoesNotStickToDish` - наблюдатель уезжает с антенной, линк нет. Create Radars 5.1.3 требует Sable и несовместим с FPC/cbcatfix: проверка -
  `-PfcsNoFpc -PfcsNoCbcAt -Pradars_runtime_version=5.1.3-1.21.1`; CBC 5.11.3 - ещё и `-PfcsNoEs` (ES 1.5.1 требует CBC 5.11.4+).
- `block/`, `registry/`, `client/FcsClient` (цвет транспондера).
- Случайные данные - `FuzzGameTests` (`-PfcsTests=stressrandom,stressbroken,stressbridges`): пакеты клиента, испорченный NBT,
  клики, мосты сети. Новый пакет клиент -> сервер - дописать в список `PACKETS` (иначе тест упадёт); числа из NBT и пакетов -
  с проверкой на конечность и пределы (углы - `AngleLimits.savedAngle`).
- `src/gametest/` — игровые тесты и dev-автоматизация (в jar не попадают). Тесты грузятся и в сборке без Sable/Aeronautics
  (`-PfcsMinimal`): типы Sable - только в `SableTestSupport`; классы, которых без мода нет (`GunBearingBlockEntity` -
  Simulated), не должны попадать в сигнатуры методов, в том числе синтетических методов лямбд (захваченный массив
  `GunBearingBlockEntity[]`): регистрация тестов зовёт `getDeclaredMethods` - держать `BlockEntity[]` и приводить в теле.


**Антивирус.** Windows Defender у автора помечает некоторые сборки (эвристика `!ml`, см. `features.md` п. 112, 117, 119).
Проверить здесь нельзя: после правок кода просить автора проверить jar. Не добавлять без нужды миксины в чужие моды и
рефлексию (`setAccessible`). Ругается - не гадать, а дать автору сборки без отдельных правок (отдельным коммитом, ссылками на него).
Последний jar, который антивирус пропустил (проверил автор на ПК), - 1.7 из коммита `7f4705c`: с ним и сравнивать следующие.

## 4. Что можно улучшить
- Пушки на кораблях Sable (батарея на корабле): поддержано через перевод направлений в плот-координаты,
  но не проверено игровым тестом; наследует ли снаряд CBC скорость корабля — не проверено (`inheritPlatformVelocity`).
- Радары CR на кораблях Sable: позиция радара переводится в мир, но игровым тестом не проверено.
- Контроллеры наводки на станках на кораблях Sable не проверены игровым тестом.
- Монитор на корабле рисует картинку в осях блока (без учёта поворота корабля).
- Распределение целей между пушками - только для снарядов-целей перехвата (`InterceptSpread`); прочие цели каждая пушка
  выбирает сама по настройкам вычислителя.
- Манекен в тестах разворачивается мгновенно: на пару тиков он «стоит», и при «сбрасывать статичные» выпадает из
  целей — тест приоритета это учитывает.
- Стыковка: физика подлёта в игре игровым тестом не проверена (корабль Sable в тесте сам не летит; сцепка порта
  корабля с портом на земле и отключение двигателей - проверены); пушка на пристыкованном корабле - не проверена;
  порты выгруженных чанков после перезапуска сервера неизвестны, пока их чанк не загрузится.
- Lua-версия (`lua/`) — исходный прототип для CC:Tweaked, в моде не используется.

# Требования и история функций (бывший раздел 1 CLAUDE.md)

> Заметки разработчика мода для видеоигры **Minecraft** (NeoForge 1.21.1, аддон к Create и Create Big Cannons).
> Все пушки, цели, снаряды, радары и «свой-чужой» здесь — внутриигровые блоки и сущности Minecraft, проверяемые игровыми тестами.
> Файл большой: не выводи его целиком, ищи нужное через `grep -n`.

Аддон для **Create** + **Create Big Cannons** + **Create: Radars** (NeoForge 1.21.1): вычислитель, контроллеры наводки,
радарный линк, монитор; автоматическое наведение и огонь. Цели - только с радаров Create: Radars (обязательная
зависимость; его код не копировать, лицензия source-available). Своих радаров нет (удалены по просьбе пользователя в 0.7).
Требования пользователя (выполнены, см. игровые тесты):
1. Подключение только радарным линком (автоподключения по радиусу нет). С 0.8 линки - **радарные сети как у складских
   передатчиков Create** (Stock Link): ненастроенный линк - новая сеть, ПКМ предметом по стоящему линку - настроить
   предмет на его сеть, вся аппаратура сети связана со всей без ограничения дальности, сигнал 15 отключает линк,
   сброс - сетка крафта или Shift+ПКМ в воздух. Старые парные линки (0.6-0.7) - сеть из двух концов (UUID от концов).
2. Свой-чужой (с 0.9) - **по кодам транспондеров**: у транспондера код (1-8 цифр, можно без), режим выделения
   (`iff/TransponderMode`: SUBLEVEL - корабль Sable / контрапшен, на котором стоит; RADIUS - сфера заданного радиуса,
   1..`maxTransponderRadius`; не задан - по месту) и радиус; экран транспондера (ПКМ). У вычислителя вкладка
   «Свой-чужой»: белый или чёрный список кодов (`core/IffRule`, поля `iffWhitelist`/`iffCodes` в `EngageSettings`).
   Корабль/контрапшен с принятым транспондером свой в любом режиме. Через свою зону по цели снаружи огня нет
   (`FireSafety`). Транспорт со своим игроком внутри - свой. Коды видят и меняют
   только владелец блока, его команда и операторы (`iff/IffAccess`): коды не уходят в обновления блоков, экраны
   открываются пакетами с сервера (`FcsOpenPayload`, `TransponderPayloads`). Каналы-красители удалены (краситель
   транспондера - только цвет). Монитор берёт правило у первого вычислителя своей сети.
   С 0.10 зона своего транспондера бережёт **всё** внутри (мобов и врагов, игроков, снаряды, корабли) - так просил
   пользователь; режимы: SUBLEVEL (границы корабля + `SUBLEVEL_MARGIN` 2), RADIUS (шар), SUBLEVEL_AND_DISTANCE
   (границы корабля + радиус; не на корабле - шар). Зоны - `IffRegistry.Zone` (шар или AABB), пересчёт раз в тик,
   включая контрапшены Create с транспондерами (`ContraptionCompat.withTransponders`, режим/радиус из данных блока).
3. Неабсолютная точность: огонь, когда расчётный промах выстрела из фактического положения ствола
   не больше `max(размер цели, fireToleranceDeg на дальности)`; мёртвая зона `deadband`.
4. Наведение через контроллеры наводки (горизонтальной - под станком, вертикальной - сбоку), в которые подано
   вращение (`requireRotation`): скорость поворота как от валов CBC (0.0375°/тик на об/мин, 256 об/мин = 9.6°/тик)
   × `shaftSpeedMultiplier`; без кинетики — `slewDegPerTick`.
   Цель — сбивать цели до 70 м/с и быстрее (игровые тесты 70 и 100 м/с, корабль 70 м/с).
5. Неподвижные и медленные цели (`minSpeed`) неактивны (по умолчанию; настройки «сбрасывать статичные» и «время стояния до сброса» — короткая остановка не сбрасывает).
6. Приоритет ближайшей к каждой пушке цели (с гистерезисом `targetSwitchRatio`) — по умолчанию; настройки вычислителя
   (ПКМ, у каждого блока свои): режим огня (одиночный, автоматический, очередь + пауза), типы целей (сублевелы, игроки,
   мобы, сущности) с уровнем приоритета 1–5 и окном скорости, сброс (статичные, движущиеся, после N выстрелов),
   приоритет (ближайшая, ранняя, дальняя, крупнейшая, наименьшая, быстрая, медленная), переключение по приоритету,
   переключение между целями (после N выстрелов, через время, при остановке, нет). Конфиг сервера `targets.*` — верхняя граница.
7. Отображение: свечение, частицы, отчёт, очки инженера Create, Display Link, компаратор.
8. Цели: мобы (по умолчанию «только враждебные», мирные - белым списком), игроки (тип выключен по умолчанию в
   настройках вычислителя), контрапшены Create, снаряды, прочие сущности (лодки, вагонетки...; `Track.Kind.EXTERNAL`,
   категория «сущности»), корабли Sable / Create Aeronautics. Белый и чёрный списки у каждого вычислителя
   (`fcs/TargetLists`: `ns:id`, `#тег`, `ns:*`, имя игрока/корабля/сущности с биркой). Конфиг `targets.allow*` -
   верхняя граница (всё разрешено). Кнопки «Собрать»/«Разобрать» на вкладке «Состояние» (`FcsCommandPayload`,
   `FireControlBlockEntity.assembleWanted`, статус `DISASSEMBLED`).
   Пушки: CBC и аддоны на станке CBC (CBC Advanced Technologies и др.).
9. Динамическое упреждение: скорость + ускорение цели, обучение баллистики по выстрелам.
10. Радары - только Create: Radars (плоский радар, подшипник и др.) в сети; монитор (мультиблок) рисует все их цели
    (свои / угрозы / мирные / неактивные, фильтры показа, сведения под взглядом), окно монитора (Shift+ПКМ:
    список целей, назначение, фильтры, масштаб; `MonitorCommandPayload`). Ручное наведение: цель, назначенная на своём
    мониторе или выбранная на **мониторе Create Radars** в сети (`RadarLink.monitorSelection` - поле `selectedEntity`
    ведущего блока), - вне очереди, в обход типов, списков, скорости и движения, но не своих и не запретов сервера;
    ведётся и без радара (`TargetSensor.trackDirectly`).
11. Радарный линк (свой блок, код Create Radars не копировать): аппаратура сети - вычислители, станки, радары CR,
    свои мониторы, мониторы CR (`FireControlBlockEntity.discover`, `RadarMonitorBlockEntity.refresh`).
12. Списки (белый/чёрный целей, коды) - 16 записей + 16 за каждый **блок памяти** с питанием в сети вычислителя
   (`MemoryBlock(Entity)`, `LinkKind.MEMORY`, `FireControlBlockEntity.capacity/effectiveSettings` = `settings.limited`);
   хранится до 256, сверх памяти - серые и не действуют; экран прокручивает списки колесом.
13. **Электропитание FE** (`energy/EnergyBuffer`: приём от любых модов через `Capabilities.EnergyStorage.BLOCK`,
   регистрация в `FcsRegistry.registerCapabilities`, запас 40 тиков): вычислитель 1024 FE/т (без энергии - статус
   `NO_ENERGY`, цели не видит), блок памяти 240, транспондер 64 (без энергии снимается из `IffRegistry`; в контрапшене -
   без питания), монитор 32 за блок (ведущий забирает из общего запаса стены). Конфиг `energy.*`, `requirePower`.
   Проверено с Create Crafts & Additions 1.6.0 (`createaddition:creative_energy` и alternator сами отдают FE соседям;
   alternator на 256 об/мин ~360 FE/т; CC&A 1.7.x требует NeoForge 21.1.248+, в dev-окружении 21.1.228).
14. (0.11) **Наследование защиты** у транспондера (`iff/InheritPolicy`: маска `core/TargetCategory` - игроки,
   враждебные, мирные, корабли, контрапшены, снаряды, прочие; белый «всегда» и чёрный «никогда» списки по 16 записей
   в формате `TargetLists`, чёрный важнее): в зоне защищены только наследующие (`IffRegistry.protects`), корабль-носитель
   свой всегда (`shipFriendly`). **Имя транспондера** (до 32 символов, `TransponderSettings.cleanName`): имя трека корабля
   (`IffRegistry.shipName`) и контрапшена (`ContraptionCompat.name`), `Track.tagName`. Свой монитор: значки по типам
   (`block/MonitorIcons`: форма, цвет «по состоянию»/постоянный, размер; у ведущего блока, NBT `Icons`), фильтр
   «Транспондеры» (`Show.TRANSPONDERS`, отметки `Mark` наземных транспондеров с именами), подписи имён всегда или при
   наведении (`LABELS_ALWAYS`/`LABELS_HOVER`, и в мире, и в окне; без наложения - `client/LabelLayout`), окно с
   вкладками Экран / Цели / Вид. Стыки блоков стены не видны: рамка - один квад на всю стену, фон непрозрачный,
   текстура лицевой стороны бесшовная, рамка выделения блока на лицевой стороне не рисуется
   (`FcsClient.highlight`, `RenderHighlightEvent.Block`) - именно она выдавала стык при взгляде на монитор.
15. (0.12) **Перехват снарядов** (просьба пользователя: «отслеживание и перехват только больших пушек и ракет, кроме
   мелких; фильтры, типы, приоритеты»). Сбивать позволяет мод пользователя **CBC Interception** (`cbcintercept`,
   github iksanbro/drone, ветка claude/neoforge-gun-parts-assembly-w70xcp; jar не на Modrinth - тесты подключают его
   `-PfcsExtraMods`); без него снаряды видны мониторам, но не цели и вкладка «Перехват» выключена (с 1.0 Release, п. 37). Отслеживаются
   только снаряды больших пушек (наследники `AbstractBigCannonProjectile`) и ракеты (CBC-AT `AbstractMediumRocket`,
   классы с Rocket/Missile в имени над `AbstractBigCannonProjectile`: cbcatfix, Enchanced Shells) - `compat/Munitions`
   (теги `radar_fcs:intercept_shells/rockets/ignored`); мелкие (автопушки, пулемёты, тяжёлые автопушки CBC-AT, средние
   пушки Neo Warfare, ракеты ракетных блоков `AbstractRocket`, стрелы) - не кандидаты вовсе. Категории `SHELLS`,
   `ROCKETS` в `EngageSettings` (уровень 4), фильтр `Threat` (THREATENING по `threatRadius` 16 / APPROACHING / ALL),
   `impactFirst` (при равном уровне - раньше долетит, `TargetPicker.sameLevel`), вкладка «Перехват». Свой снаряд - по
   месту запуска (`fcs/ProjectileTracking.Origin`: пушка этого вычислителя, вычислителя того же владельца/команды -
   `MountState.onShotCounted -> markFired`; свой игрок; запуск из своей зоны), не по текущему месту.
16. (0.13) Окно скорости - **у каждого типа целей своё** (`EngageSettings.speedMin/speedMax[CATEGORIES]`, NBT
   `SpeedMins/SpeedMaxs`; старые `SpeedMin/SpeedMax` - во все типы), минимум 0.1 м/с. Числа на экране настроек -
   `client/NumberField` (колесо мыши + «−/+»), шаг `core/WheelStep`: дробные до 1 по 0.1, дальше по 1, Shift - x10;
   целые по 1 (Shift - 10). Время (пауза, время стояния, переключение) - секунды с шагом 0.1 с, хранится в тиках
   (`switchTicks`, NBT `SwitchTicks`; старое `SwitchSeconds` x20).
17. (0.14) **Свои цели отдельных пушек** (вкладка «Пушки»): `EngageSettings.mountTargets` (ключ - `BlockPos.asLong`
   станка, `core/MountTargets`: разрешённые типы и уровни; NBT `MountTargets`, до 64). `FcsControl`: пул целей пушки -
   по `effectiveSettings().forMount(key)` (тип разрешён, или белый список, или назначена вручную), порядок - её уровнями;
   сенсор - по `sensorUnion()` (тип разрешён вычислителю или хоть одной пушке). Сводка пушки: `Q` - позиция, `C` - свои цели.
18. (1.1) Монитор: лучи радаров сети вместо «бегущего» сектора - `Site.angle/fov/speed/range/stamp` (`RadarLink.angle` =
   `IRadar.getGlobalAngle()`, градусы, 0 - юг, 90 - восток; `fov`/`sweepSpeed` - рефлексией `getDisplayFovDegrees`/
   `getDisplayAngularSpeedDegreesPerTick` в CR 5.x, у 0.4.9 нет - 30/45° и 0), клиент доворачивает луч между обновлениями
   (`Site.angleAt`), веер `RadarMonitorRenderer.beam` из точки радара, обрезка краем круга. Авто-масштаб - только по
   дальности радаров (`niceRange(reach)`), от целей не зависит. «Сетка» издалека - z-fighting слоёв (зазоры 0.0002 и 0.003
   от грани): отступ 0.01, слои растянуты `ps.scale(1,1,10)`, лицевая текстура однотонная.
   Баги из тестов стрельбы: `FireSafety` не считает треки снарядов помехой (свой только что выпущенный снаряд давал
   `BLOCKED_FRIENDLY`); `MountState.flightModel` на перезарядке - по последней заряженной оценке (раньше - скорость по
   умолчанию, ствол уходил на 16° и обратно).

19. (1.2) Монитор - **карта** (просьба: «карта с настраиваемым масштабом 64-2048 блока сторона, центр - монитор, радары -
   отключаемыми и изменяемыми метками, как и их зона действия; сканирование связать с вращением радара, минимум 60 fps;
   проверять на 256 об/мин»). `RadarMonitorBlockEntity.SCALES` (индекс `MapScale`, по умолчанию 256), `mapK/onMap` -
   квадрат по меньшей стороне стены; `Show.RADARS/RADAR_ZONES` и значки `MonitorIcons.RADAR/RADAR_ZONE` (у зоны: форма
   RING - контур, иначе заливка; размер - яркость `zoneAlpha`); NBT `ShowV3` - старым мониторам включаются оба фильтра.
   Рисование - `client/MapCanvas` (общий для мира и окна): проекция, обрезка выпуклых фигур краем карты
   (Сазерленд - Ходжмен, точка на краю - от «меньшего» конца ребра, чтобы у соседних клиньев она совпадала до бита),
   сектора/дуги с общими вершинами (у полного круга последняя = первая) - нет щелей и двойного наложения.
   Слой экрана в мире - свой `RenderType` `MapCanvas.SCREEN`: без записи глубины, без сортировки, `VIEW_OFFSET_Z_LAYERING`
   - квады идут строго по порядку, z-fighting между слоями невозможен; сетка - непрозрачными смешанными цветами.
   Луч: `RadarMonitorRenderer.liveHeading` - угол клиентского BE радара (`Site.pos`) + `sweepSpeed * partialTick`
   (так же Create доворачивает антенну), иначе `Site.angleAt`. В окне partialTick берётся из `getTimer()`
   (параметр `render` у экрана - дельта кадра, не доля тика). DevScreenshots: подшипник на 256 об/мин, кадры луча - в лог.

20. (1.3) «Масштаб монитора вписываемым» - сторона карты вводится числом: `RadarMonitorBlockEntity.mapSide`
   (`MIN_SIDE` 16..`MAX_SIDE` 4096, NBT `MapSide`; старый `MapScale` - индекс в `OLD_SCALES`), `setSide`, колесо -
   `stepSide` по `SIDE_STEPS`; поле `RadarMonitorScreen.SideField` (EditBox: Enter / уход с поля - `MonitorCommandPayload.SCALE`
   со стороной). **Исключение цели колесом мыши** (нажатие): в мире - `FcsClient.pick` (`InputEvent.InteractionKeyMappingTriggered`,
   клавиша «выбрать блок»; отметку под взглядом даёт рендер - `RadarMonitorRenderer.hoverMonitor/hoverId`), в окне -
   кнопка 2 на карте и в списке; `MonitorCommandPayload.EXCLUDE` -> `toggleExclusion` (повтор - вернуть). Исключённые -
   `excluded` у ведущего блока (не сохраняются), снимаются, когда трек монитора пропал (`TRACK_TIMEOUT` без радара),
   и при назначении; флаг `FLAG_EXCLUDED` (серая, крест `crossOut`). Вычислитель берёт `exclusions()` своих мониторов
   сети как сброшенные цели (`TargetSensor.sense`, предикат `dropped`). Тест `LinkGameTests.monitorExclusionStopsFire`.
   Наборы игровых тестов с радаром CR должны звать `beforeRadar` (иначе `FcsDev.radarless` остаётся от прошлого набора
   и цели видны без радара - исключение «не снималось» при уходе из зоны).

21. (1.4) Сторона карты до 1 000 000 (`MAX_SIDE`, шаги `SIDE_STEPS` до 1e6, поле на 7 цифр). **Метки игрока**
   (`RadarMonitorBlockEntity.Pin`: x, z блока, имя до 24, цвет - индекс `MonitorIcons.PALETTE` 1..; до `MAX_PINS` 32,
   NBT `MapPins`, в данных клиента `Pins`; фильтр `Show.PINS`, старым мониторам включается по `ShowV4`) - только
   рисуются: `MonitorCommandPayload.PIN_SET` (номер или -1, «x;z;цвет;имя») / `PIN_REMOVE`; окно - ПКМ по карте,
   вкладка «Метки» (`CommitBox`: Enter / уход с поля), в мире - `drawPin` + подпись, взгляд - `describePin`.
   **Шкала дальности**: `SCALE_F` (1.4.2: 1/4, 2/4, 3/4, 4/4; в 1.4.0 - 1/3, 1/2, 2/3, 1) половины стороны - линии `drawGrid` и засечки с подписями
   `scale()` - (1.4.1) на обеих осях в обе стороны, как координатная плоскость: вправо/вверх «+», влево/вниз «-»;
   подписи поочерёдно по сторонам оси, по важности (край, половина, четверти), без наложения на занятое (`blocked`: север,
   строки состояния, сведения, подписи целей). **Линк не прилипает**:
   `RadarLinkBlock.canStickTo` = false - отражатели CR (`AbstractRadarFrame.isStickyBlock`) при сборке Create-
   контрапшена забирают соседей с `canStickTo` по умолчанию; у CR 5.0.1 `RadarContraption.movementAllowed` берёт
   только части радара, у 0.4.9.x и у подшипников Create - всё. Тест `LinkGameTests.radarLinkDoesNotStickToDish`
   (подшипник Create, отражатель над линком; контроль - наблюдатель уезжает), `monitorPinsAndSide`.
22. (1.5) **Общий лимит подключений радарной сети** («16 подключений любой аппаратуры: 16 линков + 16 за блок памяти»):
   `LinkRegistry.BASE_LINKS`/`LINKS_PER_MEMORY`, работающие линки - `active(level, net)` (кэш на тик `ACTIVE`/`ACTIVE_TICK`):
   линки блоков памяти всегда и не в счёт, остальные по порядку первой регистрации (`ORDER`, `sequence`) до ёмкости
   `capacityFor(памяти с питанием)`. `members`/`networksOf`/`linkedTo` - только через работающие. Линк: `usage`/`overflow`
   (NBT `Usage`/`Overflow`), сообщение `radar_fcs.link.overflow`. Тест `LinkGameTests.networkLinkLimit`.
23. (1.5) **Камеры** (`block/CameraBlock(Entity)`: FACING = грань, `eye()`, луч до `RANGE` 384 по загруженным чанкам +
   сущности; управление - `startControl`/`control`/`stopControl`, истекает через `TIMEOUT` 10 тиков без пакетов) и
   **монитор камер** (`CameraMonitorBlock(Entity)`, `client/CameraMonitorScreen` - список, имя, «Смотреть»).
   `net/CameraPayloads`: Open/Start (S->C, данные в `CompoundTag` - у `StreamCodec.composite` максимум 6 полей),
   View/Control/Stop/Rename (C->S; проверки - рядом с монитором `MAX_DIST`, `LinkRegistry.linked`, тот же игрок).
   `client/CameraClient`: камера игрока - сущность `Marker`, мышь крутит игрока, углы - в `ComputeCameraAngles`,
   движение обнулено, ЛКМ отменён (`InteractionKeyMappingTriggered`) и идёт в пакет огня, рука и HUD скрыты, Shift - выход
   (после отпускания). Вычислитель: `fcs/ManualAim` (точка, огонь, камера) от камеры с последним управлением -
   цель `Track.point(MANUAL_ID)`, автоприцеливание пропущено, огонь только при `manual.fire()`, статус `CAMERA`.
   Тест `CameraGameTests.cameraManualAimAndFire`.
24. (1.5) **Орудия на вращателях Sable** («прицел для конструкций... вращатели, связываемые орудийным линком;
   радарный линк к любой части орудия; вращателям нужно вращение»):
   - `block/GunRotatorBlock(Entity)` (`KineticBlockEntity`, FACING - выход, вал сзади, нагрузка 2x контроллера):
     ПКМ - `compat/sable/SableRotor.assemble` (блоки - `BearingContraption.assemble`, т.е. правила клея Create;
     `SubLevelAssemblyHelper.assembleBlocks`; вращатель внутри под-уровня - выкинуть из содержащего и перенести позу),
     шарнир `RotaryConstraintConfiguration` + сервомотор `setMotor(goal, 1600*I, 40*I)` на каждом
     `ForgeSablePrePhysicsTickEvent` (`physicsStepAll`, цель интерполируется по `partialPhysicsTick`). Шарнир не
     сохраняется - переподключается в `tick`, когда под-уровень загружен. Угол - закрутка conj(qContaining)*qSub вокруг
     оси (диапазон atan2*2: -343° = 17°); `target` идёт к `want` кратчайшим путём (`wrap180`) со скоростью вала;
     переход через ±180° мотор Sable проходит правильно (проверено: 170 -> -170 через 180). Класс с API Sable
     грузится только при `Mods.SABLE`.
   - `block/SightBlock(Entity)` - прицел: FACING = взгляд игрока при установке, `worldDirection()` через позу
     под-уровня, сигнал редстоуна `FIRING` (`fire(on)` держится 2 тика, иначе гаснет сам). Линки игнорируют сигнал
     своей аппаратуры (`RadarLinkBlock.controlSignal`) - иначе прицел, стреляя, отключал линк на себе.
   - `link/GunLinks` + `block/GunLinkBlock(Entity)` (наследник `RadarLinkBlock`) + `item/GunLinkItem` (`GunNetwork`) -
     орудийные сети без лимита; `group(level, pos)` - всё орудие по цепочке сетей. Ставится на прицел, вращатель,
     станок CBC (`GunLinkBlockEntity.isGunPart`).
   - `LinkKind.SIGHT`/`GUN_ROTATOR`. `FireControlBlockEntity.addTurret`: часть орудия на радарном линке (или станок в
     орудийной сети с прицелом) -> `fcs/Turret` (прицел, вращатели, станки); состояния `MountState.turret` - на каждом
     станке орудия или одно на прицеле (без станков, `mount == null`, модель полёта `DIRECT` - прямая наводка).
     Ведущий (`Turret.leader`, первое состояние) наводит, вторые станки - `FcsControl.follow` (стреляют с ним).
     Поворотные части орудия - в `platformShips` (не цель и не помеха).
   - Наведение (`Turret.aim`): цепочка вращателей от прицела вверх по `containingId` (`Turret.chain`), от внешнего:
     поворот = угол между проекциями направления прицела и решения на плоскость ⊥ оси вращателя, затем этот поворот
     применяется к прицелу и осям внутренних (Родриг); `want = фактический угол + поворот` (замкнутый контур каждый тик).
     Станок орудия углы не получает (с 1.6 валы не блокируются - их крутят приводы), промах - по направлению прицела.
   - Проверка: dev-клиент `-PfcsScreenshot -PfcsTurretOnly` (`DevScreenshots.turretScene`): прицел ведёт идущего
     хаска с ошибкой 0.1-0.3°, статус FIRE, сигнал прицела. Игровой тест `TurretGameTests.gunTurretGrouping`
     (сети, обнаружение, станок орудия не поворачивается, прицел без вращателей); физику Sable в игровых тестах не
     проверяем.

25. (1.6) **Привод орудия** («вращатель как для пушек CBC, выдающий просто вращение: поворот подшипником, наклон -
   вращением на станок или наоборот»; «станки CBC подключаемые орудийным линком, огонь ими; сигнал прицела не убирать»):
   - `block/GunDriveBlock(Entity)`: `SplitShaftBlockEntity` (как коробка передач), FACING - выход, вал по оси с двух
     сторон; `getRotationSpeedModifier` = `output` (-1..1) на гранях не со стороны источника. Смена выхода -
     `detachKinetics(); output = q; attachKinetics()` (как sequenced gearshift), шаг 1/200, мелкие изменения
     того же знака < 0.02 не перестраивают сеть; без команды `HOLD_TICKS` 2 - выход 0. Свойство `PITCH` (ПКМ).
     Отрисовка - `client/GunDriveRenderer` (два полувала, выход x модификатор).
   - Отклик учится (`learn`): градусов/тик на 1 об/мин выхода, начальное 0.3 (подшипник), EMA 0.3 по модулю,
     знак меняется после двух подряд движений «наоборот»; наблюдение - поворот направления наведения за тик вокруг
     оси привода (курс - «верх» основания первого привода курса, наклон - aim x up). `Turret.drive`: курс, затем
     наклон уже повёрнутого направления; выход = поворот / (отклик x 3 тика).
   - Орудие без прицела: `Turret.sight == null`, `key` - первый станок, направление наведения - ствол станка
     (`localBarrelDirection(1)` -> мир). `addTurret`: орудие = прицел или станок с вращателями/приводами.
     Станки орудия не блокируются (`prepareMount(..., lock=false)`, снятие старой блокировки). Сигнал прицела
     (`sight.fire`) - и у орудия со станками.
   - Проверка: игровой тест `TurretGameTests.gunDrivesTurnMountByShafts` (автопушка, вместо контроллеров - приводы
     курса и наклона, без прицела: 3 попадания на 32-м тике, поворот 38°); dev-клиент `-PfcsSwivelOnly`
     (`DevScreenshots.swivelScene`): подшипник-шарнир Simulated (`simulated:swivel_bearing`, вращение - через
     шестерню, `assemble()`), на нём станок CBC с автопушкой, наклон - привод в вал станка: огонь по идущему хаску,
     ошибка 0.1-1.7°, отклик курса выучен со знаком минус.

26. (1.6.1) **Камера поворачивается** («визуально вращалась, сохраняя последнее положение; вид - как поворотная
   камера наблюдения с фото пользователя: кронштейн, цилиндр, шар с чёрной панелью»): `CameraBlockEntity.view()` -
   последний взгляд игрока (`viewYaw/viewPitch`, NBT `ViewYaw/ViewPitch`, в мире; иначе `defaultView` от грани),
   `startControl` начинается с него (и пакет `Start`), рассылка клиентам не чаще раза в 2 тика; клиент поворачивает
   плавно за 2 тика (`renderView`). Модели: блок - только крепление (`camera` - стена, `camera_ceiling`, `camera_floor`),
   `camera_pan` (цилиндр, курс) и `camera_head` (шар, курс и наклон; центр (8, 5, 8), объектив на север) - отдельные
   модели (`ModelEvent.RegisterAdditional`), их крутит `client/CameraRenderer` (взгляд переводится в координаты блока
   через `SableCompat.dirToLocal`); у камеры на полу цилиндр снизу, шар сверху. `pivot()` - центр шара (с 1.7 - и глаз). Тест `CameraGameTests.cameraKeepsLastView`; dev-клиент `-PfcsCameraOnly`
   (`cameraGallery`: стена по умолчанию / повёрнутая, потолок, пол).

27. (1.7) «Точка обзора камеры - от её центра, корпус в своём виде не виден; ЛКМ - сигнал огня как редстоун 15 всем
   орудиям (зажатая - непрерывно); монитор камер 64 FE за камеру; настройки орудия по Shift+ПКМ на орудийном линке:
   тип (автопушка, среднее, большая, кастом без упреждения), участие в автоприцеливании и стрельбе, имя»:
   - `CameraBlockEntity.eye()` = `pivot()` (центр шара); луч не видит свой блок (`loadedOnly(sl, self)`);
     `CameraRenderer` не рисует цилиндр и шар камеры, через которую смотрит этот клиент (`CameraClient.viewedCamera`).
   - `FcsControl.manualTrigger`: при управлении с камеры огонь = ЛКМ (`setFire(on, 15)` станкам, `sight.fire`,
     `Turret.fire` вторым станкам), без проверки наводки, режима огня и безопасности; и без решения (NO_SOLUTION).
   - `CameraMonitorBlockEntity`: `EnergyBuffer`, камеры сети раз в секунду, `usage = камеры x cameraMonitorUsagePerCamera`
     (64); без питания `View` отклоняется, `Control` снимает управление и шлёт клиенту `CameraPayloads.Kick`.
   - `fcs/GunSettings` (тип, `autoAim`, `fire`, имя до 24, `stamp`): хранится в `GunLinkBlockEntity` (NBT `Gun`),
     в `GunLinks.SETTINGS` по сетям (новее - по `stamp`, время сохранения); `saveSettings` раздаёт всем загруженным линкам
     сети. Экран `client/GunSettingsScreen` (Shift+ПКМ по линку), `net/GunPayloads` (Open S->C, Save C->S, 8 блоков,
     `mayBuild`). В `FcsControl`: `Turret.networks` -> `settings(level)`; `autoAim` выкл и нет камеры - статус
     `GUN_AUTO_OFF`, привод стоит; `fire` выкл - огня нет, статус HOLD (ЛКМ с камеры работает); тип - модель полёта
     орудия без станка (`MountState.gunSettings` -> `GunSettings.model()`: автопушка/большая - запасные модели CBC из
     конфига, среднее - среднее их, кастом - «луч» 64 бл/тик) и сигнал прицела (средняя/большая - импульс не чаще
     `bigPulseInterval`), кастом - цель без упреждения (`TargetMotion` в текущей точке). Имя - в сводке (`G`).
   - Тесты: `TurretGameTests.gunSettingsAutoAimAndFire`, `CameraGameTests.cameraMonitorUsagePerCamera`,
     `cameraKeepsLastView` (глаз = центр шара).

28. (1.7.1) «На конструкции Sable можно наводиться по камере»: `SableCompat.clipShips(level, from, to, ignore, blocks,
   velocity)` - луч переводится в координаты каждой постройки на пути (`logicalPose().transformPositionInverse`), клип по
   блокам её плота, ближайшее попадание обратно в мир (`transformPosition`) + скорость точки (`pointVelocity`). На клиенте
   (оверлей расстояния) ошибка API не выключает совместимость (`fail` только на сервере). `CameraBlockEntity.lookPoint`:
   мир -> постройки Sable (своя - `containingId` камеры - пропускается) -> сущности; скорость точки (`aimVelocity`; у
   сущности - перемещение за тик, на земле без вертикали) идёт в `ManualAim.velocity` -> `Track.point` со скоростью
   (`vel`, `knownVel`, `moving`) - решатель берёт упреждение. `CameraClient.tick`: Marker вида каждый тик в `eye()`
   (камера на движущейся постройке). Тест `CameraGameTests.cameraAimsAtSableShip`.

29. (1.7.2) «Улучши текстуры камеры; камера подключается к системе без линка, как фабричный датчик Create»:
   текстуры 32x32 (`camera_white/bracket/pan_side/pan_top/ball/face`, генератор - рисование в 8x со сглаживанием; с 1.1 - 16x16, п. 42),
   в моделях явные UV (шар - [3,3,13,13], панель и цилиндр - вся текстура). `item/CameraItem`: ПКМ по радарному
   линку (не орудийному) или по камере в сети (`tunableNetwork`) - предмет настроен (`RadarNetwork`, как у
   `RadarLinkItem`), в `FcsMod` для этого `setUseBlock(FALSE)`; Shift+ПКМ в воздух - сброс. `CameraBlockEntity.network`
   (NBT `Network`): камера регистрирует себя в `LinkRegistry` (linkPos = equipment = камера; занимает подключение в
   лимите), раз в секунду, снятие в `setRemoved`/`onChunkUnloaded`, `requestDiscover` вычислителям сети. Сеть из
   предмета - `applyImplicitComponents(CUSTOM_DATA)`, в выпавший предмет - `collectImplicitComponents` + лут
   `copy_components`. Тест `CameraGameTests.cameraJoinsNetworkWithoutLink`.

30. (1.8) «Улучши текстуры всему в моде; основная пушка орудия в орудийном линке на станке (прицел, если его нет);
   в мониторе камер - какие пушки или орудия управляются с конкретной камеры»:
   - Текстуры 32x32, генератор в 8x со сглаживанием (латунь/тёмный металл в духе Create): `fcs_front(_engaged)`,
     `memory_front(_off)`, `camera_monitor_front`, `radar_monitor_side`, `radar_link_*`, `gun_link_*`, `iff_antenna`,
     `iff_band` (красится каналом - в оттенках серого), `gun_rotator_band`, `gun_drive_*`, `*_controller_plate`,
     `sight_*`. Разметка UV прежняя (полосы, антенны в тех же строках/столбцах). `radar_monitor_front` - чёрный
     нарочно (под рендер карты).
   - `GunSettings.mainMount` (NBT `Main`): экран орудия получает `ThisMount`, если линк на станке, - переключатель
     «Основная пушка». `addTurret`: ключ орудия без прицела = основная пушка (если она в орудии), `Turret.main`,
     ведущий = основная пушка (её ствол - направление наведения, её баллистика).
   - Камера: `guns` (NBT `Guns`, ключи `FireControlBlockEntity.gunKey` - станок или ключ орудия; пусто - все),
     `ManualAim.guns/stamp/controls(key)`. Вычислитель: `manualAims` - все камеры под управлением (новые первыми),
     `manualFor(m)` - первая, что управляет этой пушкой; остальные пушки - автоприцел. Монитор камер: `Open` несёт
     `guns` (ключ + подпись `gunLabels`: имя орудия или тип станка, мировые координаты) и `g` у камер; пакет
     `CameraPayloads.Guns`; `client/CameraGunsScreen` (отметки, «Все орудия», сохранить, назад).
   - Тесты `TurretGameTests.gunMainMountIsAimReference`, `CameraGameTests.cameraControlsChosenGuns`.

31. (1.9) «Поддержка другого типа станков (CBC Firepower Components)»: компактные станки FPC
   (`CompactCannonMountBlockEntity`, блоки `compact_cannon_mount`, `compact_autocannon_mount`, вертикальный) - не
   наследники станка CBC, но тот же смысл углов (`cannonYaw` = yaw Minecraft, `cannonPitch > 0` - вверх) и
   `onRedstoneUpdate`. `CbcMount` теперь обёртка над `CbcMount.Ops`: `CbcOps` (станок CBC) и `compat/FpcMount`
   (грузится только при `Mods.FIREPOWER`): углы - `setLimitedYaw/Pitch` (ограничитель станка, станок сам поворачивает
   контрапшен и шлёт данные - вызываем только при изменении), блокировка валов - интерфейсы из
   `getAllKineticBlockEntities()`, свойства сигналов - `CompactCannonMountBlock.FIRE/ASSEMBLY_POWERED`. Пушка у
   компактного станка - сбоку (`HORIZONTAL_FACING.getCounterClockWise()`), ствол по `HORIZONTAL_FACING`. Огонь FPC -
   ИЛИ физического сигнала и своего автоконтроллера огня. Сборка против FPC 0.4.4 (`modCompile`, Modrinth
   `cbc-firepower-components`, `fpc_version`), в тестах - `devMods` (`-PfcsNoFpc` - без него). Тесты
   `FirepowerGameTests.compactAutocannonMountHits`, `compactCannonMountHits`.

32. (2.0) «При наведении через камеру на орудие, которым управляешь, наводить не нужно (сейчас лагает) - запретить
   вращение пушке, на которую навелись»: `CameraBlockEntity.lookPoint` запоминает, во что упёрся луч -
   `ManualAim.Hit` (блок в мире или в плоте Sable - `SableCompat.ShipHit.block`, постройка Sable, id сущности; у
   сущности - постройка, на которой она едет). `FcsControl.aimsAtItself`: блок - часть орудия (станок, прицел,
   вращатели, приводы, станки орудия) или линк/контроллер наводки на ней; сущность - контрапшен пушки станка;
   постройка - под-уровень вращателя цепочки или (если есть приводы) постройка, на которой стоит прицел/станок
   (подшипник-шарнир). Тогда орудие стоит: углы станка не меняются, вращателям `setWant(angle())`, приводам
   `command(0)`, статус `CAMERA_SELF`, ЛКМ стреляет (`manualTrigger`). Тест `CameraGameTests.cameraLookingAtOwnGunHolds`.
   Там же (2.0.0, без смены версии) «сброс после числа выстрелов стреляет 1 раз»: счёт был общий на все пушки
   вычислителя (`FireControlBlockEntity.shotsAt`), и при нескольких пушках цель сбрасывалась после первого залпа.
   Теперь `onShotAt(gun, id)`: счёт и сброс у каждого орудия (`MountState.shotsAt/dropped`; станки орудия - за
   ведущего, их залп в одном тике - один выстрел, `lastSharedShot`), пул целей пушки без своих сброшенных
   (`FcsControl.gunDropped`); общий `dropped` (цель уходит из сенсора) - когда сбросили все орудия. Снаряды одного
   тика от одной пушки (картечь, спаренные стволы) - один выстрел (`MountState.onShotCounted`, `lastShotTick`).
   Тест `SettingsGameTests.dropAfterShotsPerGun` (две автопушки, по 5 выстрелов каждая).

33. (2.1) «Обучающие видео (как в Create) для аппаратуры» - сцены Ponder: `client/ponder/FcsPonderPlugin`
   (регистрация - `PonderIndex.addPlugin` из конструктора `FcsMod` только на клиенте, как у Create; тег
   `radar_fcs:fire_control` со всеми блоками) и `client/ponder/FcsScenes` (8 сцен: battery, aim_controllers, network,
   radar_monitor, transponder, camera, turret, gun_drive; `CreateSceneBuilder` - скорости валов). Схемы -
   `assets/radar_fcs/ponder/*.nbt`, генератор `devtools/ponder_schematics.py` (структура NBT, свойства блоков - только
   нужные). Тексты - `radar_fcs.ponder.<сцена>.header/text_N` в файлах перевода, N - порядок вызова `say()` в сцене;
   генератор `devtools/ponder_lang.py` (ru и en, проверяет число `say()` в каждой сцене). **Камера Ponder смотрит с
   северо-запада** - видны грани на север и запад: лицевые стороны блоков в схемах - на север. `SableCompat` не
   спрашивает Sable про миры-модели (`virtual`: уровни `net.createmod.*` - Ponder, схематики), иначе ошибка его API
   выключила бы совместимость на всю игру. Проверка: dev-клиент `-PfcsScreenshot -PfcsPonderOnly`
   (`DevScreenshots.ponderTour`: окно Ponder каждой сцены, перемотка `seekToTime`, кадры `ponder_<сцена>_1..3`).

34. (2.2) «Подробнее объясни настройки в обучалках; обучалки орудия (кастомного Sable) - на подшипниках из Sable;
   пофиксь лаги и ошибки при наведении камерой, стоящей на орудии, на это же орудие»:
   - Сцены: `computer_settings` (все вкладки вычислителя), подробнее `radar_monitor`, `transponder`, `camera`,
     `gun_drive` (+ настройки орудия); `swivel_turret` - своё орудие на `simulated:swivel_bearing` (курс - подшипник
     вверх через шестерни от привода, наклон - подшипник вбок на поворотной части, свой привод, ствол из блоков, прицел;
     регистрируется только при `ModList.isLoaded("simulated")`); старая сцена вращателя - `gun_rotator`. `sayAt` -
     реплика + пауза; `ponder_lang.py` считает `say(`/`sayAt(`. Подсказка вкладки «Сброс» исправлена (счёт у орудия).
   - Камера на постройке Sable: `CameraClient.frame` (`RenderFrameEvent.Pre`) ставит вид каждый кадр в
     `SableCompat.toWorldRender` (`ClientSubLevelAccess.renderPose(partialTick)`), xo = x - раньше вид шёл по
     `logicalPose` раз в тик и дёргался относительно постройки.
   - (2.2.1, по жалобе «ухудшил наведение, а баг остался») радиус 4 и удержание из 2.2.0 убраны. `FcsControl.gunShips`:
     постройки Sable орудия - `SableCompat.cluster` (плоты, где стоят прицел, станки, приводы наклона, вращатели, и
     соседние с ними, габарит +1, 1 шаг) + под-уровни вращателей, без основания (постройки под приводами курса и
     внешними вращателями). Камера на одной из них (`ManualAim.cameraPos`) - `CameraBlockEntity.ignoreGun`: луч
     (`clipShips` с предикатом) и сущности на этих постройках пропускаются 10 тиков - камера смотрит сквозь своё орудие.
     Камера вне орудия, взгляд на эти постройки - `aimsAtItself` (CAMERA_SELF). Тест
     `CameraGameTests.cameraOnGunLooksThroughOwnGun` (две неподвижные постройки `SableTestSupport.staticSub`: A -
     прицел и камера, B вплотную; без `ignoreGun` падает «gun froze»). Тексты Ponder: `%` -> `%%` (`ponder_lang.py`),
     Ponder прогоняет их через `String.format` - иначе «Format error».

35. (2.2.2) «Баг с камерой ещё есть: камера на части орудия, поворотной по двум осям; навёлся на часть орудия -
   зависание, после него ни одна пушка не наводится до перезахода в камеру». До этого проверялся только сервер
   (`controlForTest`), а причины были в клиенте и в загрузке чанков - воспроизведено в настоящем клиенте
   (`-PfcsScreenshot -PfcsCamView`: `DevScreenshots.camView` входит в камеру пакетами клиента, смотрит на цель, на
   внешнюю часть своего орудия, сквозь свой ствол и снова на цель, делает паузу клиента 1.5 с; сторож
   `fcs-camview-watchdog` пишет стек потока рендера или сервера при остановке дольше 400 мс). Найдено и исправлено:
   - **Клиент.** Оверлей расстояния (`CameraClient.overlay`, каждый кадр) звал `SableCompat.clipShips(..., mc.level, ...)`,
     тот - `level.clip` с лучом в координатах плота. Sable переписывает `clip` (см. раздел 4): конец луча, попавший в
     плот, «переводится в мир», второй - нет, луч выходит длиной в миллионы блоков - 4-7 секунд на кадр, пока взгляд
     пересекает габарит любой постройки. Теперь луч идёт через `SableCompat.plain(level)` (обёртка-`BlockGetter`, не
     `Level` - Sable её не трогает), `clipWorld` (только блоки мира, мировые координаты), `clipShips` сам заменяет
     `Level` обёрткой и не трассирует лучи длиннее `MAX_RAY` 1024 и с позой-мусором; расстояние считается раз в тик
     (`CameraClient.lookDistance`), постройки своего орудия пропускаются как на сервере (`Ign` в теге камеры).
   - **Потеря управления.** `handleControl` сверял игрока с `controller(now)` - после паузы дольше `TIMEOUT` (клиент
     завис, лаг) это null, и пакеты молча отбрасывались до перезахода. Теперь `acceptsControl(who)` (тот же игрок,
     камеру никто не занял): следующий пакет продолжает управление; настоящий отказ шлёт клиенту `Kick`.
   - **Сервер, луч.** `FireSafety.terrainBlocked` и взгляд камеры шли через `level.clip`/`getBlockState`, а те на
     сервере догружают и генерируют чанки прямо в тике (точка взгляда «в небо» - траектория на 384 блока за край
     загруженного). Теперь `SableCompat.plain` на сервере = `ReadyBlocks`: чанк только готовый
     (`ServerChunkCache.getChunkNow`, плоты Sable он тоже отдаёт), иначе - пустота. `ProjectileTracking.loaded` - тоже
     `getChunkNow`; точка удара на постройке переводится из координат плота (`SableCompat.toWorld`).
   - **Выход из мира.** Сервер зависал на «Saving worlds» (см. раздел 4, «выгружаемый чанк»): `CbcMount.isValid()`
     читал блок станка из мира. Теперь сначала `level.isLoaded`; заодно `hasRadarControllers` и обращение к камере
     в `FcsControl` - под `isLoaded`. Спуск, оставшийся зажатым после перезахода (темп огня CBC хранит в пушке, а
     станок при совместной выгрузке уже не отпускается), вычислитель берёт на себя при первом захвате
     (`prepareMount`: `fresh && d.firePowered()` -> `m.triggerOn`). Блок станка сменился (чанк станка перезагрузился,
     пока вычислитель не тикал) - `MountState.bind` сбрасывает `locked/claimed/triggerOn`: валы блокируются заново.
   - `CameraBlockEntity.control` ловит сбой луча (точка - по направлению взгляда, предупреждение раз в 10 с); набор
     пропускаемых построек неизменяемый - сущность без постройки проверяется через `onShips` (`Set.of().contains(null)`
     бросает NPE).
   - Тесты: `CameraGameTests.cameraControlResumesAfterPause`, `shipRayNeverGoesThroughSableClip`, `raysDoNotLoadChunks`,
     `InfraGameTests.mountInUnloadingChunkIsNotRevived`, `staleTriggerReleasedOnClaim` (два последних без исправлений
     падают - проверено). `-PfcsTests=подстрока[,подстрока]` - запустить только часть игровых тестов
     (`DevAutostop.onAboutToStart` чистит `GameTestServer.testFunctions`).

36. (2.3) «Настраиваемый (через интерфейс ползунок как на торсионной пружине) макс угол, для каждого направления
   вращения, поворота в приводах орудия и контроллерах наводки (от 1 до 360, по умолчанию неограничен)»:
   - `core/AngleLimit`: `FREE` = 361 (∞, правый край ползунка), `plan(turned, delta, neg, pos)` - накопленный угол от
     нуля (с оборотами) и нужный поворот: из вариантов `delta + 360k` - ближайший внутри [-neg, pos] (возможно, в обход
     запретного сектора), иначе - к пределу, ближайшему к цели по кругу, `reachable = false`; `planLinear` - наклон
     (зажим); `unwrap`. Тест в `coreTest` (`angleLimits`).
   - (2.3.1, «сделай независимыми макс градусы для каждой стороны») `block/AngleLimits` - два независимых ползунка
     `block/AngleLimitBehaviour` (наследник `ScrollValueBehaviour`) - **по значку на направление**: свои `BehaviourType`
     (`FIRST`/`SECOND`; Create ищет поведение доски по типу) и `netId` 7300/7301 (по нему пакет Create находит поведение),
     значки на боковых гранях (`Sided`, не на оси FACING, масштаб 0.4): курс - слева ◀ влево и справа ▶ вправо, наклон -
     сверху ▲ и снизу ▼; доска `ValueSettingsBoard(…, 361, 45, 1 ряд)`, заголовок «Предел поворота: ◀ влево». NBT
     `AngleLimit0/1` (2.3.0 - массив `AngleLimits` в одном значке, читается). ⟲/⟳ шрифт Minecraft рисует кружками -
     только ◀▶▲▼. Подпись подсказки (`label`) обновляется в `isActive()` (привод переключают курс/наклон).
   - Контроллер наводки: ноль курса - `CbcMount.baseYaw()` = **`initialOrientation` собранной пушки** (2.3.1; без пушки -
     HORIZONTAL_FACING). Так считают нейтраль CBC и FPC; ствол на компактном станке бывает собран против стороны
     станка (зеркальные станки с двух сторон постройки) - с нулём от HORIZONTAL_FACING сектор оказывался за спиной, пушка
     разворачивалась на 180° (жалоба пользователя; тест `FirepowerGameTests.compactMountReversedCannonLimit` без
     исправления падает). Курс Minecraft растёт вправо; `trackYaw(yaw, zero)` (NBT `Turned`, `TurnedZero`) накапливает
     обороты по `cmdYaw`, другой ноль - счёт заново. `FcsControl`: наклон -
     `planLinear(0, wantPitch, вниз, вверх)`, курс - `plan(turned, wrap(want - cmd), влево, вправо)` и шаг линейно
     (`stepLinear` к `cmdYaw + delta`, не кратчайшим путём).
   - Привод орудия: ноль курса - направление наведения при первом `trackYaw` после включения предела (NBT `YawZero`,
     `Turned`; сняли все пределы - ноль забыт), угол - `atan2(x, z)` в осях основания (+ влево, как поворот вокруг
     «верха» в `Turret.drive`): `plan(turned, yaw, вправо, влево)`. Наклон - от горизонта основания. `Turret.outOfArc`.
   - Выбор цели: решение вне пределов (`Turret.inArc` / `FcsControl.mountInArc`) - следующая цель; если вне все -
     первая (стоит у предела, `OUT_OF_ARC`). Камера - так же.
   - Тесты `LimitGameTests`: `controllerYawLimitKeepsSector` (±30°: ближняя цель слева не берётся, дальняя по курсу
     поражена, пушка не выходит за 30°, без дальней - у левого предела «вне сектора», предел сняли - попадание),
     `controllerPitchLimit` (вверх 5°: ствол не выше 5°), `gunDriveYawLimit` (влево 30, вправо 20: стоит на 20°, предел 60 -
     попадает). Проверено в клиенте (`-PfcsScreenshot -PfcsLimitUi`, `DevScreenshots.limitUi`: значок с подсказкой
     «Удерживайте для изменения», доски контроллера и привода наклона).

37. (1.0 Release - первая публичная версия, «приписка релиз в названии»: `mod_version=1.0-Release`, jar
   `radar_fcs-1.0-Release.jar`; внутренние версии 0.1-2.3.1 - в журнале README). Для публикации на CurseForge:
   - Лицензия MIT - `radar_fcs/LICENSE` (в jar как `LICENSE_radar_fcs`, `build.gradle` jar `from('LICENSE')`); LICENSE в корне
     репозитория (LGPL) - шаблона ModDevGradle. `mod_description` переписан (свои радары давно удалены).
   - Иконка: `devtools/mod_icon.py` (PIL, рисует с нуля в 2048 и уменьшает до 512): круглый значок в стиле образца
     пользователя (синяя сетка, белое кольцо с тёмной каймой) с вычислителем в изометрии (латунь, заклёпки, экран радара
     с разверткой и отметками, три лампы). `src/main/resources/logo.png` (`logoFile` в `neoforge.mods.toml`) и
     `release/icon.png` (страница мода).
   - «Без нашего CBC Interception перехват и его страница не работают»: настройка `interception.requireInterceptionMod`
     убрана, `FireControlBlockEntity.interceptAllowed()` = мод установлен и включён (`Interception.available()`); снаряды
     без мода - не цели (`TargetSensor.wanted`, раньше всего, и для назначенных). Тестам - `FcsDev.interceptWithoutMod`
     (огонь по снарядам без мода) и `FcsDev.hideInterceptMod` (как будто мода нет). Экран вычислителя: вкладка «Перехват»
     с тёмной подписью, её элементы выключены (`interceptWidgets`, `active` каждый кадр - сводка «Intercept» приходит
     позже, чем строится экран; смена - `rebuildWidgets`), серая пелена поверх (`translate z 300` - иначе под виджетами) и
     надпись «Требуется дополнительный мод CBC Interception»; на вкладке «Пушки» переключатели снарядов и ракет выключены
     с подсказкой. Тест `InterceptGameTests.noFireWithoutInterceptionMod`: мод спрятан - трек есть, целей и выстрелов нет,
     в сводке нет перехвата; мод вернули - огонь. Без мода CBC Interception и с CBC-AT 0.1.4c на CBC 5.11.7 сервер
     тестов падает, когда болванка бьётся о землю (`NoSuchMethodError PartialBlockDamageManager.damageBlock` - известная
     несовместимость CBC-AT, не наша): такие прогоны - с `-PfcsNoCbcAt`. `-PfcsSettingsOnly` - снимки экрана
     вычислителя (`fcs_settings_0..8`) и выход.
   - Галерея страницы мода - `release/gallery/*.jpg` (1920x1080) и `captions.md` (подписи EN/RU). Снимаются
     `-PfcsScreenshot -PfcsGallery -PfcsWidth=1920 -PfcsHeight=1080` (+ `-PfcsPonderOnly`, `-PfcsCameraOnly`): в режиме
     галереи нет руки, хотбара и прицела (`DevScreenshots.galleryHud/galleryHand`), крупные ракурсы `galleryShots`
     (`gal_*`), перед видом из камеры рука пустая. Для них в `run/options.txt` ставили guiScale 3, графику «детально»,
     прорисовку 8 (потом вернули прежнее).

38. (1.1; сначала собиралась как «1.1-Release», потом пользователь попросил выпустить всё вместе с п. 39 как «1.1») «Блок через ресурсы Flight Control, только с установленным Flight Control; мост между Flight Control и
   нашей системой: задаёт автопилоту цель радарной системы; режим поворота корпуса в сторону цели (через индикатор
   направления), режимы только дальность и дальность + высота с вписываемыми параметрами»:
   - **Create: Flight Control** (`create_flight_control`, Modrinth `create-flight-control`, лицензия ARR - только его API,
     код не копировать). Компиляция против 0.8.3 (`flight_control_version` = id версии Modrinth), в dev-сервере с
     geckolib (`-PfcsNoFlight` - без него). API, которым пользуемся, в 0.8.4b тот же (сверено `javap`).
     Как устроен FC: регуляторы (стабилизаторы ориентации/высоты, регуляторы скорости) - `ace.flight.api.WrenchContributor`:
     компьютер управления полётом в шаге физики Sable зовёт `contributeWrench(subLevel, handle, dt, force, torque)` у
     связанных (`isLinkedTo`, `isContributing`), сила (масса x ускорение) и момент (тензор инерции x угловое ускорение) -
     **в осях корабля**, гравитацию компьютер учитывает сам, затем раздаёт всё двигателям. Связь - инструментальным
     пистолетом: регулятор выбирается пистолетом (любой `WrenchContributor`), ПКМ по компьютеру -
     `addController` + `setLinkedComputer`. Нос корабля - `ForwardIndicatorLinkTarget` (индикатор выбирается
     пистолетом, ПКМ по блоку-цели - `tryHandleToolGunLink` в `useItemOn` блока), `BodyForwardFacing` - направление в
     осях корабля (модель индикатора смотрит наоборот: вперёд = `FACING.getOpposite()`). Скорость Sable - бл/с,
     `SableVelocitySemantics.controlLinearVelocityWorld`, положение - `AttitudeTargetUtil.getLogicalPosition`.
   - `core/Autopilot` (чистая математика, `coreTest` `autopilot`: симуляция погони за целью 6 бл/с): ошибка курса вокруг
     +Y, угловое ускорение (ошибка -> скорость поворота до 0.8 рад/с -> ускорение), ускорение по дальности (сближение
     `POS_GAIN` x ошибка до предела скорости + скорость цели, отклик `VEL_GAIN`, не больше `ACC_MAX`), режимы `OFF`,
     `DISTANCE` (только по горизонтали), `DISTANCE_ALTITUDE` (+ высота над целью).
   - `block/AutopilotBlockEntity` (без классов FC; `LinkKind.AUTOPILOT`): своя аппаратура сети (радары, мониторы, мониторы
     CR, вычислители) раз в секунду, цель раз в 2 тика - назначенная на мониторе сети, на мониторе CR, у вычислителя, иначе
     цель, по которой вычислитель ведёт огонь (`FIRE`/`AIMING`); свой `TargetSensor` (все типы, назначенная - напрямую),
     свой корабль не цель. Для физики - неизменяемая `Goal` в volatile (положение и скорость цели в бл/с на тик,
     настройки; `posAt` - экстраполяция). Состояние (`ACTIVE`, `PAUSED` - редстоун, `NO_SHIP`, `NO_COMPUTER`,
     `NO_TARGET`) и цель - в данных клиента для очков инженера. Настройки - `Autopilot` NBT, экран
     `client/AutopilotScreen` (EditBox числами), `net/AutopilotPayloads` (Open/Save, 8 блоков, на корабле - от мировой
     позиции).
   - `compat/flight/` (грузится только при FC): `FlightBridge` (регистрация блока, предмета, BE из
     `FcsRegistry.register`, если `Mods.FLIGHT_CONTROL`; вкладка творчества и Ponder - так же), `FlightBridgeBlock`
     (`HorizontalDirectionalBlock`, пистолет FC в руке - `SKIP_DEFAULT_BLOCK_INTERACTION`, чтобы сработал сам пистолет;
     при сломе - отвязать индикатор и `removeControllerAt` у компьютера), `FlightBridgeBlockEntity`
     (`WrenchContributor` + `ForwardIndicatorLinkTarget`; без индикатора нос - лицевая сторона блока; момент только
     вокруг мировой вертикали - не спорит со стабилизатором ориентации в режиме без курса).
   - Без FC: рецепт и лут - `neoforge:conditions` `mod_loaded`, в теге кирки - `required: false`; язык и модели есть всегда.
   - Тест `FlightGameTests.bridgeSteersToDesignatedTarget` (вспомогательный `FlightTestSupport` - классы FC): мост на
     неподвижной постройке Sable, монитор назначает хаска к востоку: нос на север - момент вправо (-Y) и сила к цели
     (+X), без вертикали; индикатор «вперёд = восток» - момента по курсу почти нет (4 %); «дальность и высота» - сила
     вверх; связь с компьютером - `ACTIVE`; редстоун - `PAUSED`; мост сломан - компьютер его забыл. Полёт настоящего
     корабля с двигателями не проверялся (физика Sable в игровых тестах корабль не двигает, см. раздел 4).
   - Dev-клиент: `-PfcsScreenshot -PfcsBridgeUi` (`DevScreenshots.bridgeUi`: блок с индикатором и компьютером FC, очки
     инженера, экран), сцена Ponder `flight_bridge` (`-PfcsPonderOnly`).

39. (вошло в 1.1; промежуточно собиралось как «1.2») «Добавь мосту возможность включать отклонения (рыскание, крен и тангаж) для ведения
   цели»: `Autopilot.attitudeAccel(нос, верх, угловая скорость, направление на цель, оси, пределы)` - угловое ускорение
   в мире по трём осям, каждая - `axisAccel` (ошибка -> скорость поворота до 0.8 рад/с -> ускорение): рыскание вокруг
   мировой +Y (ошибка курса, как в 1.1); тангаж вокруг «вправо» = нос x +Y (угол места цели, не больше `maxPitch`);
   крен вокруг носа (+ - вправо; цель: -ошибка курса / 30° x `maxRoll`, т.е. крен в сторону поворота, нос на цели -
   ровно). Выключенные тангаж и крен - цель 0 (ровно): без этого при повороте с поднятым носом корабль заваливался по
   крену (найдено в симуляции `coreTest`); выключенное рыскание - без момента; все три выключены - момента нет.
   Настройки `Pitch`, `Roll`, `MaxPitch` (1-89, 45), `MaxRoll` (1-80, 30) рядом со старым `Heading` (= рыскание), в `Goal`;
   экран - три переключателя и два поля. `coreTest` `attitude`: тело с единичной инерцией - курс и угол места цели
   выходят в 0 ошибку, крен в повороте влево отрицательный (до ~32° при пределе 30°), в конце ровно; предел тангажа 10° -
   нос на 10°. Игровой тест моста: + крен - момент по -Z при носе на север и правом повороте, + тангаж - нос вниз при
   цели ниже.

40. (вошло в 1.1; промежуточно 1.1.1) «Не работает, почини как наведение так и движение; опиши минимальный рабочий сетап». Игровые тесты физику
   Sable не крутят, поэтому собран **настоящий полёт** в dev-клиенте: `-PfcsScreenshot -PfcsFlight=<конфигурация>`
   (`DevScreenshots.flight` + `FlightScene`: палуба 5x5 на высоте base+30 (не выше 200 - иначе за пределом мира блоки не
   ставятся), компьютер FC (`setWorking(true)`, `workDryRun = false` - по умолчанию компьютер выключен и в предпросмотре
   тяги!), 4 `creative_smart_vector_thruster` соплом вниз (`addThruster` + `setLinkedComputer`, как пистолет), мост,
   индикатор, линк; хаск на столбе в 60 блоках, монитор сети; `FcsDev.radarless`; лог каждые 10 тиков - позиция, ошибка
   курса, дальность, `workTargetF/T` компьютера; слова конфигурации: `alt`, `off`, `pitch`, `roll`, `direct`, `nodes` -
   без назначения, `move` - цель идёт на север 3 бл/с). geckolib - в `gametestSable` (классы двигателей FC).
   Найдено: (1) мост с обычным компьютером работал (нос на цель, дальность), но в «только дальность» высоту не держал
   никто - компьютер учитывает тяжесть точно, корабль без стабилизатора высоты уходил вверх 6 бл/с бесконечно;
   (2) **творческий компьютер FC** (`CreativeFlightControlComputerBlockEntity`) не принимает `WrenchContributor` вовсе
   (встроенные регуляторы), с ним мост молчал; (3) без назначенной цели мост ничего не делал.
   Исправлено: «только дальность» держит высоту, на которой взята цель (`holdY`/`holdFor` в
   `FlightBridgeBlockEntity`, `Autopilot.accel(..., holdY)`); настройка **`direct`** - мост реализует
   `BlockEntitySubLevelActor.sable$physicsTick` и сам прикладывает импульсы (оси корабля, `applyLinearAndAngularImpulse`,
   + вес `-gravity x mass`), компьютеру тогда ничего не отдаёт (`isContributing` false); без назначения - ближайшая
   чужая цель сенсора (`AutopilotBlockEntity.nearest`: не свои, не снаряды и прочие сущности, мобы - только враждебные).
   Проверено полётом: через компьютер и напрямую нос на цели < 1°, дальность 24.7-24.9 при 24, высота держится, за целью
   3 бл/с идёт. С тангажем «вертолёт» (двигатели вниз, конус ±30°) с наклонённым носом почти не может тормозить и
   проскакивает цель - ограничение такого корабля, в README.

41. (вошло в 1.1; промежуточно 1.1.2) «Для движения нужен регулятор скорости, для наклонов - регулятор угловой скорости, и чтобы прочее не мешало,
   как автопилот этого мода (Flight Control), который при наличии приборов сам управляет постройкой, забив на
   стабилизаторы». Мост больше не даёт силу сам (`contributeWrench` пуст, `isContributing` false; `direct` и
   `sable$physicsTick` из 1.1.1 убраны) - он работает через **навигационную аренду Flight Control**, как навигационный
   терминал: каждый тик (`AutopilotBlockEntity.drive` -> `FlightBridgeBlockEntity.steer`) `snapshotControlNetwork(мост)`
   (регуляторы компьютера: индекс, вид `NavigationControllerKind`, `nodeIncarnation`, возможности, локальная власть
   редстоун-прокси), первый пригодный `BODY_VELOCITY` (регулятор скорости) и `BODY_ANGULAR_VELOCITY` (угловой скорости):
   домены `participation` = `REQUEST_ON` и оси `BODY_VELOCITY_X/Y/Z` / `BODY_ANGULAR_VELOCITY_X/Y/Z` = `Axis.track(цель)` -
   цели в осях постройки (`AttitudeTargetUtil.worldToBody`): `Autopilot.desiredVelocity` (бл/с) и `desiredRates` (рад/с,
   как `attitudeAccel`, но скорость поворота); регулятор сам обрезает цель своими пределами из интерфейса (по умолчанию
   5 бл/с и 0.2 рад/с). Спорящие (`ATTITUDE_HOLD`, `ALTITUDE_HOLD`, `DISTANCE`, `MOUSE_FLIGHT`, лишние регуляторы скорости)
   - `participation` = `REQUEST_OFF`. Аренда: `NavigationLeaseIdentity(измерение, structureId из
   getNavigationVehicleStateSnapshot, позиция моста, UUID)`, `tryAcquireAndPublish` / каждый тик `renew` + `publish`
   (ревизия +1) / `release` (нет цели, пауза, сломан, выгружен). Срок аренды 0.75 с. **Компьютер выдаёт аренду через свой
   API только навигационному терминалу** (`validNavigationIdentity`: блок по позиции - `NavigationTerminalBlockEntity`),
   поэтому мост берёт его `navigationLeaseBroker` рефлексией и зовёт распределитель напрямую, предварительно
   `snapshotControlNetwork` (внутри `prepareNavigationBroker`: топология, рабочий режим). Состояния `COMPUTER_OFF`,
   `NEED_VELOCITY`, `NEED_ANGULAR`, `NEED_COUPLERS`, `BUSY` (аренда не взята: терминал или прокси). Творческий
   компьютер не поддерживается (встроенные регуляторы, свой `CreativeNavigationBridge`).
   Тест `FlightGameTests.bridgeLeasesFlightControllers` (команды аренды читаются из `broker.effectiveFrame()`):
   без регуляторов - `NEED_COUPLERS`; с ними - оба `REQUEST_ON`, стабилизаторы `REQUEST_OFF`, скорость X > 0 к цели,
   поворот Y < 0 вправо; индикатор «восток» - поворота нет, тангаж - нос вниз (Z < 0); «дальность и высота» - Y > 0; без
   назначения - ближайшая цель; редстоун - аренда отдана; мост сломан - компьютер забыл. Полёт (`-PfcsFlight=distance-holds-move`,
   `FlightScene`: регуляторы с творческими моторами под ними, пределы 15 бл/с и 0.6 рад/с; `holds` - стабилизатор
   ориентации «держать текущую» и высоты «на 20 ниже»): активны 2 регулятора, нос на цели < 1°, дальность 22.7-23 при 24,
   высота держится, за целью 3 бл/с идёт. С тангажем «вертолёт» по-прежнему проскакивает цель (физика корабля).

42. (1.1, итог) «Перепроверь оптимизацию и баги, переделай локализации, собери всё в 1.1»: `mod_version=1.1`,
   промежуточные 1.1.1/1.1.2 слиты в 1.1 (README, `release/changelog_1.1.md` - против 1.0 Release).
   - Мост: `AutopilotBlockEntity` шлёт `sendBlockUpdated` только при смене сводки (состояние, цель, дальность до метра),
     без `setChanged`; ближайшая цель (`nearest`) - только враждебные мобы, игроки, корабли, не свои, не свой корабль, не
     исключённые на мониторах сети (`exclusions()`), с гистерезисом 1.3x к прошлой; назначенная/цель вычислителя -
     снаряд не берётся; сенсор моста снаряды и ракеты не ведёт (`allTargets`). `FlightBridgeBlockEntity.subLevel` -
     кэш постройки Sable (обновление раз в 20 тиков или если `isRemoved`).
   - Тексты (`lang/*.json`, обновляются скриптом из сессии; Ponder - `devtools/ponder_lang.py`): «корабль» вместо
     «сублевел» (типы целей, зоны транспондера - «Зона: корабль…»), «Create: Radars», тире «—», «бл» без точки,
     «рыскание» (не «рысканье»), названия Flight Control как в его переводе (en: Attitude/Altitude Stabilizer, Velocity
     Coupler, Angular Velocity Coupler, Distance Coupler, Flight Control Terminal, Flight Control Tool Gun; ru:
     стабилизатор ориентации/высоты, регулятор скорости/угловой скорости/дистанции, терминал управления полётом,
     инструментальный пистолет). en - американское написание (color), «fire control computer» вместо «fire control»,
     Right-click/Left-click вместо RMB/LMB. Режим моста `OFF` - «только поворот». Затем («не меняй версию; названия можно
     менять на более правильные, кроме предметов других модов») русские названия: «Передатчик радарной сети» / «Передатчик
     орудийной сети» (было «радарный/орудийный линк», в текстах «линк» -> «передатчик»), «Механизм горизонтальной/вертикальной
     наводки» (было «контроллер»); «контроллеры Create: Radars» и названия Flight Control не менялись. Версия осталась 1.1.
   - Текстуры: сначала («в стилистике Minecraft и Create, разрешение как у Create») 16x16; затем («всё-же 32x32,
     стилистику сохрани, но более плавные переходы цвета и разнообразь палитру - выглядят как из 2013») - **32x32**,
     генератор `devtools/textures.py`: лестницы цветов `ramp` с оттенками (тени холоднее/краснее, блики теплее),
     градиенты (`grad`, радиальные), лёгкий шум `noise`, свечение ламп `glow`, рамки `bevel_frame` (латунь/сталь, свет
     сверху-слева). UV моделей прежние (0..16 = пиксели x2). Камера: попытка «в стиле ока Эндера» (корпус из обсидиана,
     око внутри, око Эндера в рецепте) пользователю не понравилась - вернули белую камеру наблюдения 1.0 Release,
     перерисованную в новом стиле (`PLASTIC`: тени холодные, блики тёплые; объектив `LENS`), и старый рецепт (стеклянная
     панель). `radar_monitor_front` - как в 1.0 Release (не менялся с 1.1.0 внутренней нумерации; пользователь просил не трогать).


43. (1.1-Test; пользователь: «версию пока сделай 1.1 Test и не меняй, пока я не попрошу» - `mod_version=1.1-Test`,
   как 1.0-Release) **Стыковочный контроллер** (`docs/dev/task-docking.md`). Ответы пользователя: один блок с
   переключателем роли, связь с портом - **инструментальным пистолетом Flight Control**; если все порты с номером
   заняты - выбор в настройке моста («ждать» / «не лететь»); «стыковка по редстоуну» - сигнал на мосту значит «на
   стыковку», а не пауза; порты выдвигают сами контроллеры.
   - Порт Create Aeronautics - это `simulated:docking_connector` из Create Simulated (вложен в jar Aeronautics).
     API «подлетел - соединись» нет: порт выдвигается по сигналу (`POWERED`, ванильное свойство), выдвинутые порты
     ближе 4 бл (`DockingConnectorPair.canConnect`: |d|² < 16) и навстречу друг другу притягиваются магнитом и
     сцепляются (`isLocked()`, `FixedConstraint` Sable), без сигнала - расстыковка. Конец порта - центр блока +
     1.5 по `FACING`. `compat/DockingPorts`: блок по имени, `isLocked` рефлексией, выдвижение - `setBlock(POWERED, флаг 2)`
     каждый тик, пока нужно (порт сам перечитывает сигнал только при изменении соседей); команда кончилась - свойство
     возвращается к `hasNeighborSignal`.
   - Блок `block/DockingControllerBlock(Entity)` (`DockingBlocks.register` - только с Flight Control; рецепт - с FC и
     Simulated; лут, тег кирки - с условиями), свойство `plug` - другая лицевая текстура (`docking_controller_port/plug_front`,
     `devtools/textures.py: docking_front`). Экран `client/DockingControllerScreen` (роль, номер 0..9999, связь,
     состояние), `net/DockingPayloads`. `LinkKind.DOCKING`. Связь с портом - `compat/flight/DockingToolLink` (событие
     `RightClickBlock` с приоритетом HIGH раньше обработчика Flight Control: ПКМ пистолетом по контроллеру - выбран, по
     порту на той же постройке не дальше 16 бл - связаны, Shift+ПКМ по контроллеру - снято; выбор по игроку, минута).
   - Роль «порт»: `dock/DockingRegistry` - номер, сети контроллера, мировой конец и направление порта, скорость (порт на
     корабле), сцеплен ли; обновление раз в 10 тиков, у занятого - каждый тик; выгруженный чанк - запись остаётся с
     последним положением (корабль летит к ней; после перезапуска сервера - пока чанк порта не загрузится). Брони:
     штекер (ключ - его позиция) продлевает каждый тик, срок 40 тиков, флаг «выдвигать» - порт выдвигается сам.
     `choose`: прежний порт, если свободен для этого штекера; иначе ближайший свободный; иначе ближайший занятый
     (`free=false`); порты на корабле самого штекера не берутся.
   - Роль «штекер»: стоит на корабле в сети моста; мост находит его в `discover` (тот же корабль Sable).
   - Мост: `dockTrigger` (`Docking.Trigger`: выкл / нет цели - цели нет 2 с / редстоун) и `dockBusy` (`WAIT`/`STAY`) в
     настройках и на экране (`AutopilotScreen`, высота 312). Подлёт - `core/Docking.steer` (без Minecraft): дальний
     перелёт к точке подхода (8 бл перед портом) не ниже начальной высоты (дальше 24 бл по горизонтали), подход к
     точке, разворот (корпус ровно, рыскание штекера навстречу порту; штекер вертикальный - без рыскания), ближний
     подход по оси порта до 1 бл (1.5 бл/с, боковая поправка; разворот хуже 12° или увод > 1.5 бл - назад к точке);
     на ближнем подходе оба порта выдвигаются, сцепку делает Simulated. Наклон штекера к «верху» корабля должен
     совпадать с наклоном порта (±20°) - иначе `DOCK_TILT`. Пристыкован (`isLocked`) - аренда с выключенными
     регуляторами скорости, угловой скорости, стабилизаторами, регулятором дистанции и терминалом мыши (корабль держит
     сцепка). Стыковка кончилась после сцепки - 3 с отход по направлению порта (3 бл/с), потом обычный полёт.
     `FlightBridgeBlockEntity`: общий `lease(...)` для цели, стыковки, удержания и отхода; новые состояния `DOCK_*`,
     `DOCKED`, `DOCK_DEPART`, на очках - «Порт №N, X бл».
   - Тесты: `coreTest` `docking()` - боковой порт с разворотом на 180°, площадка с креном, платформа 2 бл/с, порт занят
     (висит у точки подхода), несовместимый наклон. Игровые `DockingGameTests`: `controllerRegistersAndPowersConnector`
     (реестр, бронь выдвигает порт и снятие задвигает, штекер выдвигает по команде, блок убран - порт задвинут, порт в
     29 бл не связать), `bridgeDocksByNumber` (нет цели - к ближнему №7 с бронью; он занят - к дальнему; оба заняты -
     «ждать» к ближнему без брони, «не лететь» - аренды нет; штекер №3 - к южному; «редстоун»: без сигнала - нет цели,
     сигнал - стыковка, не пауза; сигнал снят - бронь отпущена). Физику подлёта и сцепку игровой тест не проверяет
     (постройка Sable в тесте сама не летит) - нужна проверка в игре.

44. (1.1-Test, версия не менялась) Доработка стыковки и моста: «1) контроллер можно подключать к нескольким портам, у всех
   один номер (для систем на много портов - точнее положение при стыковке); 2) без цели корабль не наводится на другой
   объект, а в зависимости от режима зависает на месте или описывает орбиту вокруг координаты или специального блока;
   3) пока пристыкован - двигатели Flight Control выключены, пушки на корабле неактивны».
   - Несколько портов: `DockingControllerBlockEntity` - до 8 портов Simulated (`Connectors` - массив смещений; старый
     одиночный `Connector` читается), все смотрят как первый (`toggleConnector` -> `FACING`); пистолет: выбор контроллера
     держится минуту, каждый ПКМ по порту - добавить/убрать, Shift+ПКМ по контроллеру - снять все. Порт в реестре и
     штекер в мосту - середина концов (`localTip`) и расстановка `pattern` (от одного из двух самых далёких концов к
     другому). `Docking.steer(..., plugPattern, ...)` + `patternYaw`: у вертикальных порта и штекера (вверх/вниз) корабль
     доворачивает по курсу, чтобы расстановки легли вдоль (ближайший из двух вариантов); ошибка доворота входит в
     ошибку разворота (точка подхода -> ближний подход только при ≤ 5°). Горизонтальные порты - курс и так задан
     направлением, расстановка совпадает сама. Сцеплен - хоть один порт. Разное число портов у штекера и порта не
     проверяется (номер - на совести игрока): совмещаются середины.
   - Без цели: «ближайшая чужая цель радаров» убрана (`nearest`); цели нет (ничего не назначено, вычислители сети не
     стреляют) - сенсор моста не работает. Вкладка «Без цели» экрана моста (`AutopilotScreen`: вкладки «Цель» / «Без
     цели», высота 272): `Autopilot.Idle` - висеть (точка, где цели не стало; `Docking.toward`, корпус ровно, курс
     держится), орбита вокруг координаты (X/Y/Z, кнопка «Здесь» - позиция игрока), орбита вокруг **маяка орбиты**
     (новый блок `orbit_beacon`, только с FC, `LinkKind.BEACON`, в сеть моста передатчиком; может стоять на другом
     корабле - орбита идёт за ним; маяка нет - висит, `IDLE_NO_BEACON`). Радиус (4..2048), высота над центром,
     направление; скорость - предел скорости моста. `Autopilot.orbitVelocity`: касательная + P к радиусу и высоте +
     упреждение к центру `speed²·ORBIT_LAG/r` (без него из-за запаздывания регулятора 0.5 с корабль уходит на 4 бл
     наружу); нос по ходу, если включено рыскание, крен в поворот - если крен. Режим «только поворот» без цели не
     управляет (`NO_TARGET`). Состояния `IDLE_HOVER`, `IDLE_ORBIT`, `IDLE_NO_BEACON`. Стыковка «нет цели» - через 2 с
     висения.
   - Пристыкован: мост выключает компьютер управления полётом (`setWorking(false)`, только если он был включён -
     `isWorkingDefaultEnabled`; компьютер сам отзывает аренды и снимает тягу двигателей) и сохраняет `DockPoweredDown`;
     расстыковка (или мост убран) - `setWorking(true)`. `dock/DockHold` - отметка корабля каждый тик; вычислитель не
     наводит и не стреляет пушками, стоящими на отмеченном корабле (`Status.DOCKED`, «Корабль пристыкован»).
   - Порты Simulated: выдвинутые по команде - повтор и в конце тика мира (`LevelTickEvent.Post`): пластина порта в
     тике блоков сбрасывает `POWERED` у порта, тикающего после контроллера, - клиент видел бы мигание.
   - Тесты: `coreTest` - «two pad ports, yaw by pattern» (доворот 90° по расстановке), `orbit()` (выход на круг 30 из
     точки в 100 бл, обе стороны). Игровые: `controllerRegistersAndPowersConnector` - второй порт, порт на север не
     принят, середина и расстановка в реестре, оба выдвинуты; `bridgeIdleHoverAndOrbit` (висит - скорость ~0; орбита
     точки против/по часовой; маяка нет - висит; маяк в сети - к нему); `dockedShipPowersDown` - **настоящая сцепка**
     порта корабля (вниз) с портом на земле (вверх) за 23 тика: «пристыкован», компьютер выключен, корабль отмечен;
     сигнал снят - расстыковка, компьютер работает. `bridgeLeasesFlightControllers`: без назначения хаск рядом не цель,
     «висит». Пушка на пристыкованном корабле (`Status.DOCKED`) игровым тестом не проверена.

45. (1.1-Test) «1) маякам орбиты - коды для идентификации; 2) при подключении инструментом Flight Control подсвечивать
   подключаемые элементы, как в самом Flight Control; 3) стыковка на несколько портов - правильно на все, по
   необходимости заранее разворачивая корабль».
   - Коды маяков: `OrbitBeaconBlockEntity.code` (до 16 символов, без служебных, `BeaconRegistry.clean`), ПКМ - экран
     `client/OrbitBeaconScreen` (`net/BeaconPayloads`), очки инженера - код. `dock/BeaconRegistry` - маяки с кодом по
     измерению (мировая точка и скорость, на корабле - каждые 5 тиков, на земле - раз в секунду; выгруженный - с
     последним положением). Мост: `orbitCode` (вкладка «Без цели», поле на месте координат в режиме «орбита вокруг
     маяка»): есть код - ближайший маяк с этим кодом в измерении (без учёта регистра, сеть не нужна); пусто - первый
     маяк своей сети, как раньше; кода ни у кого нет - висит (`IDLE_NO_BEACON`).
   - Подсветка: `compat/flight/DockingToolClient` (клиент, только с FC; `ClientTickEvent.Post`): пистолет FC в руке -
     выбранный контроллер оранжевый толстый, его порты голубые с линиями к контроллеру, порт под прицелом - белый
     (с белой линией, если ещё не связан); взгляд на невыбранный контроллер - белый и его связи. Цвета и толщины - как
     у Flight Control (`ToolGunLinkVisualization`: 0xFFAA00, 0x66CCFF, белый; 1/16 и 1/8). Точки на кораблях Sable -
     через `SableCompat.toWorldRender`. Пистолет убран из рук - выбор забыт (`clientForget`).
   - Несколько портов: `Docking.layout` - смещения концов штекеров от их середины поворачиваются так, как повернётся
     корпус, когда штекер встанет навстречу порту, и сравниваются со смещениями концов портов поперёк оси порта.
     Порт вверх/вниз - `matchYaw`: кандидаты «самая далёкая точка штекера -> каждая точка порта» (и 0), соответствие по
     ближайшим, уточнение доворота Прокрустом, выбор по наименьшему промаху (из равных - меньший доворот); порт в стене -
     курс задан, только промах. Доворот идёт в угловую скорость на всём подлёте (корабль разворачивается заранее) и в
     ошибку разворота (ближний подход - когда всё ≤ 5°). `Command.layoutError/layoutOk` (число портов равно и промах
     ≤ 0.6 бл), состояние `DOCK_LAYOUT` у точки подхода и на ближнем подходе, если расстановки не совпадают.
     `DockingRegistry.PortInfo.tips` - мировые концы всех портов; `choose` - сначала порты с тем же числом портов.
   - Тесты: `coreTest` - два порта на площадке с доворотом 90°, три порта «уголком» с доворотом 130° (каждый штекер на
     своём месте с точностью < 0.3 бл; на самом деле 0.00), два порта в стене один над другим, разные расстановки -
     предупреждение. Игровые: `dockedShipPowersDown` - сцепились **оба** порта корабля с двумя портами на земле;
     `bridgeTurnsForPortLayout` - порты станции поперёк портов корабля, мост командует поворот; `bridgeIdleHoverAndOrbit` -
     маяк по коду вне сети (код чистится, регистр не важен), неизвестный код - висит. Dev-снимки (`-PfcsBridgeUi`):
     вкладка «Без цели», подсветка пистолетом, экраны контроллера и маяка.

46. (1.1-Test) «1) маяки должны быть в одной радарной сети с мостом; 2) почини подсветку на сублевелах; 3) в стыковочном
   контроллере - настройка дистанции обхода: на каком минимальном расстоянии держаться в манёврах до выхода на прямую».
   - Маяки: только маяки радарной сети моста (`LinkKind.BEACON`); код моста - маяк сети с этим кодом (без учёта
     регистра), пусто - первый маяк сети. Глобальный `BeaconRegistry` (п. 45) убран, код чистит
     `OrbitBeaconBlockEntity.cleanCode`; тикер маяка больше не нужен.
   - Подсветка на кораблях Sable: на снимке пользователя рамки были выровнены по осям мира и висели рядом с блоками
     повёрнутого корабля. Теперь `DockingToolClient.onRender` (`RenderLevelStageEvent`, `AFTER_PARTICLES`, доля тика
     кадра) рисует рамку 12 рёбрами `Outliner.showLine` между углами блока, каждый угол - через
     `SableCompat.toWorldRender` (поза отрисовки корабля): рамки поворачиваются с кораблём и не отстают при движении.
     Тик клиента только сбрасывает выбор, когда пистолет убран.
   - Дистанция обхода: `DockingControllerBlockEntity.approach` (3..64, по умолчанию 8; экран контроллера, очки
     инженера), в реестре порта `PortInfo.clearance`; мост берёт большую из порта и штекера
     (`Docking.Port.withClearance`). Точка подхода - на этой дистанции по оси порта. `Docking.detour`: корабль сзади или
     сбоку от порта (вдоль оси < 0.7 дистанции) - сначала вбок (1.3 дистанции от оси, у плоскости порта), затем вперёд
     на дистанцию, потом к точке подхода; `keepOut` - отталкивание ближе 0.9 дистанции до ближнего подхода.
     `coreTest`: корабль за стеной порта, дистанция 8 и 16 - ближе 8.0 и 14.1 бл до выхода на ось не подходит, садится.

47. (1.1-Test) «Добавь настройки скорости и направления корабля во время движения по орбите». Вкладка «Без цели» моста:
   `orbitSpeed` (бл/с, 1..200, по умолчанию 10) - скорость по касательной; выход на круг и высоту - не быстрее
   предела скорости моста (`Autopilot.orbitVelocity(..., speed, reach, ...)`, упреждение к центру - по скорости
   орбиты). `orbitFacing` (`Autopilot.OrbitFacing`): нос по ходу / против хода / к центру / наружу / не поворачивать
   (курс держится, корпус ровно); крен в поворот (если включён крен моста) - только по ходу и против хода. Кнопка
   «Направление» и кнопка «Нос» - в один ряд, подсказка стыковки - всплывающая (экран той же высоты, 272).
   `coreTest`: скорость орбиты 8 при пределе 20 - на круге 8.00 бл/с, радиус 29.9; направления носа. Игровой
   `bridgeIdleHoverAndOrbit`: по касательной ровно 5 бл/с (к центру быстрее), нос к центру - поворот вправо, наружу -
   влево.

48. (1.1-Test, предфинальная) «Проверь на баги и оптимизацию, подготовь предфинальную версию». Исправлено:
   - пауза редстоуном (режим «стыковка: нет цели») расстыковывала пристыкованный корабль - теперь пауза только
     отпускает управление: порты выдвинуты, порт занят, компьютер FC выключен, корабль отмечен (`holdDocked`); пауза не
     сбрасывает отсчёт «нет цели», после неё корабль не расстыковывается на 2 с;
   - сломанный (во время команды) порт Simulated оставался в списке выдвигаемых - новый порт на том же месте выдвинулся
     бы сам: `reassert` удаляет позиции без порта, контроллер без портов снимает свои команды;
   - оптимизации: сцепка портов (рефлексия по каждому порту) - только для сводки раз в 10 тиков; `endDock` без
     стыковки выходит сразу (раньше каждый тик искал корабль Sable); сети моста и штекера при стыковке - раз в секунду
     (раньше дважды за тик обход всех передатчиков измерения); блок порта Simulated кешируется (без поиска в реестре);
   - тексты: сцена Ponder моста (редстоун в режиме стыковки, «Без цели»), `release/changelog_1.1-Test.md`, описания
     CurseForge, README (зависимости). Проверено: все ключи переводов из кода и перечислений есть в ru и en.
   - Тесты: `dockedShipPowersDown` - пауза пристыкованного корабля (сцепка держится, компьютер выключен), после
     паузы - снова «пристыкован», стыковка выключена - расстыковка; допуск скорости орбиты в `bridgeIdleHoverAndOrbit`
     0.5 бл/с (статичная постройка Sable в тесте чуть поворачивается, команды - в осях корабля). 117 игровых тестов -
     с Sable/FC (`-PfcsNoCbcAt`) и `-PfcsMinimal`.
   - Не сделано (на финальную): сцены Ponder стыковочного контроллера и маяка орбиты; проверка в игре подлёта,
     подсветки и экранов (dev-клиент без видеокарты не доходит до мира).

49. (1.1-Test) «1) при отстыковке тоже соблюдать дистанцию обхода; 2) сломанное оборудование, подключённое пистолетом
   Flight Control, автоматически отключается от всего; 3) выяснить, почему корабли не атакуют друг друга без
   транспондеров (на экране - угроза)» («корабль двигался»).
   - Отход: `Docking.depart` - по оси порта, пока середина портов корабля не окажется дальше дистанции обхода (большая
     из порта и штекера; пристыкован не нами - ось штекера и его дистанция), скорость от 3 бл/с до предела моста, не
     дольше 20 с; отошёл - обычный полёт.
   - Сломанное: контроллер раз в секунду убирает из связей порты Simulated, которых нет (чанк загружен); мост раз в
     секунду (`maintainLinks`) отвязывается от сломанного компьютера FC (`clearLinkedComputer`) и проверяет связь с
     индикатором (`validateForwardIndicatorLink` Flight Control). Свой блок сломан - как раньше (компьютер забывает мост,
     порты возвращают сигнал).
   - Причина у пользователя (нашёл сам): на корабле-цели стояли пушки той же радарной сети - вычислитель считает
     корабли со своими станками своей платформой (`platformShips`: иначе он стрелял бы по своим орудиям), а монитор
     эту логику не применяет и показывал корабль угрозой. Пушки убрали - корабль стал целью. Так задумано.
   - **Попутно найден настоящий баг - «сбрасывать статичные» (по умолчанию включено) отсеивал корабли.** Цель «движется»
     от 0.6 бл/с (`minSpeed`, гистерезис 0.6); медленнее 20 тиков - статичная, не двигавшаяся ни разу - сразу. Корабль,
     который висит, стоит или держит дистанцию (мост в режиме дальности подводит корабль и держит его), - статичный, и
     вычислитель его не берёт, хотя монитор (без этого фильтра) показывает его угрозой. Теперь `motionAllowed`:
     статичный корабль Sable не сбрасывается (настройка - «Сбрасывать статичные цели (кроме кораблей)»).
     Игровые тесты: `staticShipIsEngaged` (до исправления - `targets=0 tracks=1`, пушка IDLE; после - попадание);
     `shipBatteryEngagesShip` - вся батарея (станок, механизмы наводки, моторы, пушка, вычислитель, передатчики)
     собрана в постройку Sable и попадает по движущемуся кораблю (батарея на корабле работает; свой корабль - свой).
     Радарный путь корабля (`observeContact` «SABLE» -> `SableCompat.find` по UUID постройки) проверен по коду.

50. (1.1-Test) Уточнение пользователя к п. 49: «одна сеть, один вычислитель» (пушки атакующего корабля и корабля-цели в
   одной сети) - «пусть свой-чужой для платформы работает только за счёт транспондера, но не допусти, чтобы пушки,
   стоящие на корабле, атаковали этот же корабль».
   - Вычислитель больше не считает своими корабли, на которых стоят его пушки (`platformShips` в контексте сенсора
     вычислителя - пустой набор): свой-чужой для кораблей у вычислителя - только транспондер. Монитор и мост по-прежнему
     передают корабль, на котором стоят сами (свой корабль на мониторе - свой, мост свой корабль не ведёт).
   - `MountState.ownShips` (раз в `discover`): корабль, на котором стоит пушка, и поворотные части её орудия.
     `FcsControl.onOwnShip` - такая цель (сам корабль или сущность на нём, `trackingShipId`) убирается из целей этой
     пушки (в том числе назначенная вручную); `FireSafety` не считает помехой корпус своего корабля пушки; камера,
     наведённая на свой корабль пушки, - пушка не наводится и не стреляет (`BLOCKED_FRIENDLY`). Другие пушки того же
     вычислителя на других кораблях такой корабль атакуют (если на нём нет транспондера «свой»).
   - Игровой тест `gunsNeverTargetTheirOwnShip`: одна сеть, один вычислитель, два корабля с пушками без транспондеров -
     пушка на A целится в B и попадает, пушка на B - в A, ни одна не берёт свой корабль.
   - Тесты: постройки Sable, собранные тестами, убираются между пакетами (`SableTestSupport.removeAll`,
     `SubLevelContainer.removeSubLevel`) - после п. 49 стоящие корабли прошлых тестов стали целями и отвлекали батарею
     `autocannonHitsDivingTarget` (5 попаданий из 70; с очисткой - 30 из 35).

51. (1.1-Test) Запрос пользователя: «у сборного орудия, когда стоят пушка и прицел, оно не может определиться, чем
   целится - у прицела максимальный приоритет» (прицел на поворотной платформе, симптом - «дёргается туда-сюда»);
   «информация о цели - над целью при наведении, а не в верхнем углу».
   - Первая попытка (курс с прицела, угол места со ствола - `Aim.sightAim`) отменена в п. 52: прицел у пользователя
     поворачивается и наклоняется вместе с поворотной частью.
   - Монитор радара: сведения о цели под взглядом (и о назначенной цели, когда взгляд ни на что не наведён) - рамкой
     над самой целью (`RadarMonitorRenderer.infoBox`): по центру над рамкой наведения, у верхнего края - под целью, в
     пределах карты и между строками состояния; подписи целей, на которые легла рамка, не рисуются, отдельная подпись
     имени у наведённой цели убрана (имя - в первой строке сведений).

52. (1.2-Test; пользователь: «прицел был на поворотной части, которая и поворачивалась, и наклонялась. Сделай так,
   чтобы при наличии у орудия прицела прицеливание производилось только от него, неважно сколько и каких у него
   пушек. Дай моду версию 1.2-test»). Версия `1.2-Test` (`changelog_1.1-Test.md` -> `changelog_1.2-Test.md`).
   - Орудие с прицелом: направление наведения ведущего и ведомых станков - только `SightBlockEntity.worldDirection()`
     (`Aim.sightAim` убран). Стволы в наведении не участвуют; от станка берутся только баллистика (снаряд, заряды) и
     точка вылета.
   - Станки пушек орудия с прицелом блокируются, как у обычной пушки (`prepareMount(..., lock = tu == null ||
     tu.sight != null)`, у ведомых - `tu.sight != null`): от своих валов (вращение поворотной части, приводы) они не
     поворачиваются, ствол держится вместе с прицелом и не уходит от направления, по которому считается выстрел.
     Без прицела станки орудия по-прежнему не блокируются - их поворачивают приводы (наводится ствол).

53. (1.2-Test; пользователь, со скриншотом тестовой установки: «вот так выглядит тест установка. Её шатает
   независимо от того, с какой камеры навожу»). Орудие на двух вращателях Sable: курс на земле, наклон на его
   поворотной части, на качающейся части - ствол и прицел.
   - Игровой тест `gunRotatorsSettleWithoutWobble` (такая же постройка, цель сбоку и выше) показал причины:
     1) команда вращателю «фактический угол + вся ошибка прицела» каждый тик: физика отвечает с запаздыванием,
        фактический угол скачет (площадка качается под стволом) - команда металась на ±5° за тик. Теперь интегральный
        контур: уставка + 0.15 ошибки за тик (`Turret.AIM_GAIN`), уставка не дальше чем на ошибку + 10° от
        фактического угла (`MAX_SAG`: выбирает провисание и сдвиг шарнира, но не накручивает уставку - иначе отдача
        привода наклона опрокидывала площадку и орудие ходило по кругу 35 тиков);
     2) привод курса считал момент инерции только лёгкой площадки (ствол на вложенном вращателе - отдельное тело):
        был в десятки раз слабее и не доворачивал. Теперь момент инерции вокруг оси шарнира: свой, масса x плечо до
        центра масс, и поворотные части вращателей, стоящих на этой части (`SableRotor.treeInertia`);
     3) касания основания и поворотной части не были выключены (флаг ставился один раз, Sable его не держит) -
        части тёрлись и опирались друг на друга; теперь `setContactsEnabled(false)` на каждом шаге физики, как у
        поворотного подшипника Simulated;
     4) сервопривод 1600/40 против гравитации Sable мягкий - длинный ствол провисал на 30-50°; теперь 16000/250
        (около критического демпфирования);
     5) при сборке курса вращатель наклона переезжает в его часть, и его шарнир пересоздавался только через 2 тика -
        ствол это время падал на площадку; теперь сразу при сборке (`SableRotor.Assembled.moved`).
     До исправления в тесте орудие застревало в 17-24° от цели (3 из 3); после - на цели без раскачки в 10 из 11
     запусков (ствол из досок - 4 из 4). Ствол из камня или железа (в 5-7 раз тяжелее площадки курса) Sable держит
     неустойчиво: площадка наклоняется на шарнире курса; с тяжёлой площадкой (железо) - на цели.
   - `GunRotatorBlockEntity.angle` - в (-180, 180].

54. (1.2-Test; «исправь проблему с настройкой орудийного вращателя и регулятора, что при нажатии ПКМ он меняет режим,
   сделай на Shift+ПКМ»). `GunDriveBlock.useWithoutItem` (режим курс/наклон) и `GunRotatorBlock.useWithoutItem`
   (сборка, показ угла) - только с Shift, иначе `PASS`: простой ПКМ, в том числе удержание на ползунке предела
   поворота привода (`AngleLimits`, Create value settings), режим больше не переключает. Подсказки, Ponder
   (`whileSneaking`), README, ченджлог.

55. (1.2-Test; «в предыдущем обновлении ты полностью сломал наведение со сборной пушки, чини» - всё вместе: дёргается,
   не туда, потом отказывается двигаться; «убери вообще вращатель орудия, будут чисто подшипники Aeronautics»).
   - Причина: в п. 52 станки сборного орудия с прицелом стали блокироваться (`prepareMount(..., lock)`). Приводы,
     которые крутят валы станка (или вращение, идущее через них), переставали его поворачивать: привод учил нулевой
     отклик, дёргался и вставал («нет вращения»). Теперь валы блокируются только у обычной пушки (`tu == null`), как
     до 1.2; наводка орудия с прицелом - по прицелу (п. 52), стволы в наводке не участвуют.
   - Вращатель орудия убран целиком: `GunRotatorBlock(Entity)`, `GunRotatorRenderer`, `compat/sable/SableRotor`,
     `LinkKind.GUN_ROTATOR`, `Turret.rotators/chain/aim` (интегральный контур п. 53), регистрация, рецепт, лут, модели,
     текстура, сцена Ponder, тексты; тест `gunRotatorsSettleWithoutWobble` удалён, `gunTurretGrouping` - на приводе
     (станок орудия не поворачивается сам и не заблокирован). В старых мирах блок пропадает (нет в реестре).
     Свои постройки пушки (`MountState.ownShips`) - постройки Sable под прицелом, приводами и станками орудия.

56. (1.2-Test; «добавь штуку (лазерный целеуказатель), которая при наведении и активации им по цели (издалека) делала
   её целью, как ПКМ по ней в мониторе»). `item/LaserDesignatorItem` (`radar_fcs:laser_designator`):
   - Shift+ПКМ по любому блоку стены монитора - привязка к ведущему блоку (`CUSTOM_DATA`: `Monitor`, `Dim`).
   - ПКМ - луч от глаз до 512 блоков: блоки мира только загруженных чанков (`SableCompat.plain`), постройки Sable
     (`clipShips`, свой корабль игрока пропускается), сущности с допуском 0.3 + 0.005 x дальность (≈0.3°, издалека
     легче попасть). Кандидаты по порядку: сущность, корабль, на котором она; иначе корабль под лучом.
     `RadarMonitorBlockEntity.designateTracked` назначает, только если монитор видит цель среди чужих (как ПКМ по
     отметке), иначе сообщение и назначение не меняется. Луч - красные частицы, звук, перезарядка 0.5 с.
   - Shift+ПКМ в воздух - снять назначение. Монитор не найден/в другом измерении/не привязан - сообщение.
   - Рецепт: стеклянная панель, редстоун, латунный слиток, 2 железных листа, прецизионный механизм. Тест
     `laserDesignatorDesignates` (привязка, назначение дальней из двух целей издалека, луч в небо назначение не
     меняет, снятие).

57. (1.2-Test; со скриншотом устройства: «целеуказатель пусть выглядит примерно как на картинке; полностью верни
   наведение орудия как в версии 1.0 Release»). Сверено с 1.0 Release (`b06706a^`): `Turret.drive` и наводка по
   прицелу/стволу те же; отличия и что сделано:
   - главная поломка с 1.1-Test: свой-чужой кораблей только по транспондеру (п. 50) и неподвижные корабли не
     сбрасываются (п. 49) - а поворотные части сборного орудия на подшипниках Aeronautics для радара тоже «корабли».
     В 1.0 они были своими (`platformShips` в сенсоре вычислителя), с 1.1-Test стали целями, и орудие наводилось на
     собственную поворотную часть (дёргалось, «не туда», вставало). Теперь постройки самих орудий
     (`FcsControl.gunShips`: части орудия и соседние постройки без основания) - свои для всего вычислителя
     (`FireControlBlockEntity.turretShips` -> контекст сенсора) и в `MountState.ownShips` каждой пушки. Корабль, на
     котором орудие стоит, сюда не входит (п. 50 сохраняется). Тест `gunNeverTargetsItsOwnTurretParts` (прицел на
     постройке Sable и платформа без блоков мода рядом: без исправления орудие берёт свою платформу «ship-…»,
     с исправлением - хаска);
   - ведомые станки орудия (вторая и следующие пушки) тоже не блокируются при прицеле (в п. 55 исправлен только
     ведущий) - как в 1.0;
   - вращатель орудия убран (п. 55), привод - Shift+ПКМ (п. 54).
   - Текстура целеуказателя 16x16 по картинке пользователя: серый корпус, прицел сверху с синей линзой, два объектива
     спереди, жёлтый огонёк, рукоять-пистолет; модель `item/generated`.

58. (1.2-Test; «1) текстуру целеуказателя в 3D и нормальном разрешении (128x128), смотрящий вперёд; 2) добавь копию
   подшипника из Aeronautics, но не дёргающийся»).
   - Код Aeronautics не копируется: свой `block/GunBearingBlock(Entity)` (`radar_fcs:gun_bearing`, рендер вала
     `client/GunBearingRenderer`) на `compat/sable/SableRotor` (сборка постройки перед подшипником в под-уровень Sable,
     шарнир у грани). Угол target идёт за валом, как у подшипника Create: `convertToAngular(об/мин)` за тик (знак - по
     направлению FACING), Shift+ПКМ пустой рукой - собрать / показать угол.
   - Без дёрганья: поворотная часть не тянется пружиной мотора (у вращателя п. 53 и у подшипника-шарнира пружина
     давала провисание 5-30°, отставание и дрожь, по которой привод орудия ещё и «учился» неверному отклику),
     а ставится в позу на каждом шаге физики (`SableRotor.drive`: `RigidBodyHandle.teleport` в угол вокруг точки шарнира
     относительно основания, скорость - как у основания в этой точке; мотор шарнира без жёсткости, касания
     выключаются каждый шаг). Внешние подшипники ставятся первыми (`depth`), вложенные - от уже поставленной позы
     основания. Подшипники, уехавшие в собранную часть, переподключаются сразу.
   - Проверка: без вычислителя углы 0, -20/-30, 10/-60 держатся точно (ошибка 0.00°, раньше пружина - 5-25°); тест
     `gunBearingsAimWithoutWobble`: мотор -> привод курса -> подшипник курса, на площадке привод наклона с мотором ->
     подшипник наклона, ствол из 8 блоков камня и прицел, цель сбоку и выше - на цели (ошибка 0.03-0.3°) без раскачки
     (0.000°); со стволом из железа - на цели, раскачка до 1° (доводка приводами).
   - Целеуказатель: 3D-модель `models/item/laser_designator.json` (корпус, светлая передняя панель с двумя объективами,
     прицел сверху с синей линзой, жёлтые огоньки по бокам, наклонная рукоять со спуском), атлас 128x128
     (`texture_size`), «вперёд» - север (-Z), как у пистолета Flight Control; вид в инвентаре - сбоку-спереди.

59. (1.2-Test; «сделай указателю нормальные тени и градиенты, прицел - по центру, а не несимметрично смещённый, и дай
   возможность целиться»).
   - Текстура 128x128 заново: плавные градиенты сверху вниз, затенение к краям (AO), светлая/тёмная фаска, панельный
     шов и винты на боках корпуса, цилиндрический градиент с бликом у трубы прицела, стеклянные объективы и синяя
     линза с отражением, рифлёная скруглённая рукоять. Прицел на модели - по центру корпуса и по ширине, и по длине
     (z 4-12 при корпусе 3-13), крепление посередине.
   - Прицеливание: ПКМ держать - `UseAnim.SPYGLASS` (рука у глаза в третьем лице), `client/DesignatorClient`: от
     первого лица приближение (`ComputeFovModifierEvent`, колесо мыши - 2/4/6/10x, по умолчанию 4x), чувствительность
     мыши по приближению (`CalculatePlayerTurnEvent`), сетка прицела (`textures/misc/designator_scope.png`: затемнение
     вне круга, перекрестие с делениями, красная точка), рука и обычное перекрестие скрыты, внизу - цель под
     перекрестием и дальность (луч на клиенте - только подсказка). Отпустить ПКМ - `releaseUsing` на сервере: луч и
     назначение, как раньше. Shift+ПКМ в воздух - снять назначение. Тест `laserDesignatorDesignates` - через
     использование и отпускание предмета.

60. (1.2-Test; «1) сделай целеуказателю лазерный луч, видимый при прицеливании; 2) сделай подшипнику текстуру +- как в
   Aeronautics, и функционал точь-в-точь (вращение шестернёй и вал насквозь); 3) пусть целеуказатель назначает цель на
   ЛКМ по ней (луч меняет цвет с зелёного на красный), а убирает - ЛКМ по воздуху»).
   - Подшипник: поворот - от шестерни Create рядом (`GunBearingBlockEntity.ringSpeed`: малая вплотную сбоку с той же
     осью - навстречу, большая по диагонали - x2 навстречу; читается её скорость, кинетической связи с ней нет, поэтому
     поворот и вал независимы). Вал насквозь: `hasShaftTowards` по оси, после сборки - связь с первым блоком поворотной
     части в плоте (`addPropagationLocations`/`propagateRotationTo` = 1, раз в секунду переподключение, если тот без
     вращения). Модель своя: основание и верхняя плита «железного корпуса» с отверстием под вал, стойки по углам,
     между ними кольцо-шестерня (`AllPartialModels.SHAFTLESS_COGWHEEL`, крутится в зацеплении со скоростью кольца) и
     вал насквозь (`SHAFT_HALF` x2) в `client/GunBearingRenderer`. Код и текстуры Aeronautics не копируются.
   - Без дёрганья (по трассе теста): угол считается на первом шаге физики тика (после команд вычислителя, иначе
     поворот запаздывал на тик и привод учился не на той команде), спящую физику Sable будит подшипник (без шагов
     физики угол не менялся; запасной расчёт - в тике блока); поза ставится и до, и после каждого шага физики, мотор
     шарнира не задаётся (с мотором часть уходила за шаг на 1.7-6°, вычислитель видел скачки, привод выучивал отклик
     в 10 раз больше настоящего и вставал). Тест `gunBearingsAimWithoutWobble` (шестерни у подшипников) - 6 из 6
     одинаково: ошибка 0.08°, раскачка 0.000°; `gunBearingShaftPassesThrough` - вал на поворотной части 64 об/мин от
     мотора под подшипником, поворотная часть стоит.
   - Целеуказатель: зелёный луч у всех игроков в прицеливании (`DesignatorClient.beams`, линия `Outliner` от передней
     линзы до точки под перекрестием); ЛКМ при прицеливании (`ClientTickEvent.Pre` забирает нажатия - при
     использовании предмета игра их глотает) -> `net/DesignatorPayloads.Fire` -> `LaserDesignatorItem.fire`: цель на
     луче - назначить, нет цели - снять; ответ `Result` - луч на 0.75 с красный. Отпускание ПКМ больше не назначает.
     Тест `laserDesignatorDesignates`: прицел + ЛКМ по дальней цели - назначена; ЛКМ в небо - снята; снова; Shift+ПКМ.

61. (1.2-Test; «да скопируй ты текстуру из Aeronautics для этого подшипника»; затем «раз не можешь скопировать,
   просто возьми текстуру Aeronautics, перекрась подшипник в чёрный (сохраняя тени и градиенты), а сторону, которая
   физически, - с краёв жёлто-чёрным обозначающим узором»). Ассеты Create Simulated/Aeronautics - «All Rights
   Reserved» (LICENSE.md в их jar; MIT - только код): ни их PNG, ни перекрашенную копию в наш jar класть нельзя.
   Сделано у игрока при запуске: `client/AeroBearingLook.build` (из `AddPackFindersEvent`, только при `Mods.SIMULATED`)
   читает `assets/simulated/textures/block/swivel_bearing.png` и модель `swivel_bearing/block.json` из файла мода
   Simulated, перекрашивает (чёрный: 12 + 105 x яркость оригинала; жёлтые диагональные полосы на верхних гранях
   элементов рамки плиты - `to.y = 16`, грань up, по их uv; яркость оригинала сохраняется) и пишет пакет в
   `<игра>/radar_fcs/aeronautics_bearing_pack` (модели `gun_bearing`, `item/gun_bearing`, `gun_bearing_cog` - их модели
   с нашей текстурой `radar_fcs:block/gun_bearing_aero`), пакет подключается обязательным, поверх остальных
   (`PathResourcesSupplier`). Кольцо - `radar_fcs:block/gun_bearing_cog` (`PartialModel`), нет модели - шестерня
   Create. Проверено запуском клиента: пакет `radar_fcs_aero_bearing` последним в списке ресурсов, ошибок моделей
   нет. Без Aeronautics - свой вид (п. 60).

62. (1.2-Test; «сделай этот подшипник доступным только с Aeronautics, без него и так 0 смысла»). Подшипник
   регистрируется только при `Mods.SIMULATED` (мод Simulated из состава Aeronautics), как мост Flight Control:
   `block/GunBearings.register()` из `FcsRegistry.register` (блок, предмет, тип BE), вкладка творчества, нагрузка
   Create, рендер, шаг физики `SableRotor.init` - тоже по условию. Рецепт и лут - `neoforge:conditions` mod_loaded
   simulated, тег кирки - `required: false`. Без Aeronautics (`-PfcsMinimal`) ошибок про подшипник в логе нет, тесты
   подшипника пропускаются.
63. (1.2-Test; «может всё-же сделать физичную сборку»). Поворотная часть подшипника орудия не проходит сквозь блоки мира:
   в `GunBearingBlockEntity.integrate` шаг угла за тик режется `SableRotor.freeFraction` - точки блоков поворотной части
   и частей подшипников на ней (`childSubs`, центр и 8 углов с отступом 0.3) поворачиваются вокруг оси шарнира шагами
   ≤ 3°, первая точка в форме столкновения блока мира (загруженные чанки) останавливает поворот; точки, уже стоящие в
   блоках, не держат. Упёрлась - угол не накручивается (шестерня проскальзывает), помеху убрали - поворот дальше.
   Поза по-прежнему ставится точно (без раскачки). Пробовали вести часть скоростью Rapier на каждом шаге
   (`addLinearAndAngularVelocity` до цели за шаг, по живой позе `PhysicsPipeline.readPose` и центру масс) - тело
   проходило лишь 1-15 % заданного поворота даже без вложенной части и без касаний, раскачка 3-18°; отказались.
   Заодно: событие шага физики Sable приходит от физики каждого измерения - ведутся только подшипники этого
   (`ForgeSablePrePhysicsTickEvent.getPhysicsSystem().getLevel()`). Тест `gunBearingStopsAtBlocks`: рука из камня
   упирается в камень и стоит при крутящейся шестерне, камень убрали - поворачивается.
64. (1.2-Test; «а можно всё-же sable структурой орудие физичить; уменьшить скорость поворота в начале и в конце для
   стабильности»). Поворотная часть - тело физики Sable, без постановки позы и без своей проверки блоков (п. 63 заменён):
   - `SableRotor.drive` перед каждым шагом физики добавляет телу ускорение, как от силы: пружина с демпфером
     (`OMEGA` 25 рад/с, критическое) к позе «угол вокруг оси относительно фактической позы основания» + скорость
     движения цели (упреждение) + компенсация веса (`DimensionPhysicsData.getGravity`). Сила конечная - столкновения
     решает физика: часть упирается и толкает. Явная схема: `k·dt² + 2c·dt < 4` при dt 0.025 с (с ω 60 - раскачка);
   - угол сервопривода `prof` догоняет угол от шестерни `target` с ускорением ≤ `ACCEL` 4°/тик² - плавный разгон и
     торможение; упёрлась - `target`/`prof` не дальше `MAX_LEAD` 4° от фактического (шестерня проскальзывает);
   - связь Sable - `GenericConstraint` без закреплённых осей, только `setContactsEnabled(false)` (основание и часть не
     сталкиваются). Шарнир `RotaryConstraint` не годится: точки крепления в плоте (~2·10⁷) нативная физика считает во
     float с шагом 2 блока - точка на поворотной части съезжала к центру масс, часть вращалась вокруг него и упиралась
     в связь (один блок - работал, рука из 3 камней - ±15°). Отсюда и прошлые неудачи со скоростью и мотором шарнира;
   - после сборки физике сообщается смена каждого ушедшего блока (`SableCommonEvents.handleBlockChange`) - иначе
     коллайдеры старых блоков оставались «призраками» в мире;
   - приводы орудия: не учатся, пока часть отстаёт от угла вала больше 5° (`GunBearingBlockEntity.settling`, после
     сборки, при упоре), знак отклика меняют после 6 тиков движения против команды (`AGAINST_TICKS`, было 2) -
     физичная часть доезжает с запаздыванием в пару тиков;
   - игровые тесты - у начала координат (±4096, `DevAutostop.NearOrigin`): ванильный сервер ставит их в ±1.5·10⁷, где
     float-физика Sable имеет точность около блока. Тесты подшипника - в трёх отдельных пакетах (постройка одного
     теста - «корабль» для вычислителя другого). Наведение: ошибка 0.36°, раскачка 0.000° (6 из 6), упор о камень -
     около −17.5° каждый раз.

65. (1.2-Test; «буквально повтори функционал подшипника из Aeronautics, но гасящий инерцию»; «почини прицеливание орудия
   до состояния как в 1.0 release - прицел шалит, пушки наводит корректно»). Подшипник орудия - повтор
   `SwivelBearingBlockEntity` Simulated через их API (код не копируется; Simulated - `compileOnly` из jar-in-jar Aeronautics,
   `build/embedded/simulated-neoforge-1.21.1.jar`):
   - кольцо-шестерня - `ExtraKinetics` (вложенный `GunBearingBlockEntity.Cog`, позиция `ExtraBlockPos` - по ней миксины
     Simulated находят вторую кинетику; `shouldConnectExtraKinetics` = false; блок - `ExtraKineticsBlock` с малой
     шестернёй на оси), нагрузки нет; закрутилось у несобранного - `assembleNextTick`; секвенсорный редуктор -
     `sequencedAngleLimit`; предел скорости - их конфиг `maxSwivelBearingSpeed`, выше - скрежет;
   - сборка `SimAssemblyHelper.assembleFromSingleBlock`, пусто - под-уровень из одной пластины; пластина
     `GunBearingPlateBlock(Entity)` в плоте в клетке подшипника (форма 12..16, вал вперёд, ПКМ - разобрать, сломали -
     ломается подшипник); подшипник собранный - `ASSEMBLED` (форма 0..11.9), вал только сзади; разборка
     `SimAssemblyHelper.disassembleSubLevel`; перенос в чужую постройку - `BlockSubLevelAssemblyListener`
     (`beforeMove/afterMove`: пластина узнаёт новое место, шарнир сразу на новое основание);
   - шарнир `RotaryConstraint` как у них (центр блока перед подшипником и он же в плоте − 0.001 по оси), мотор
     `setMotor` к углу между тиками; блокировка `LockMode` (4 режима, редстоун, `POWERED`), без неё - трение 0.3;
   - гашение инерции: жёсткость 40²·I, демпфирование 2·1·40·I (у Aeronautics 40·I - ζ 0.5), I - момент инерции
     вокруг оси всего поворачиваемого (`SableRotor.inertia`, части подшипников на нём, Штейнер), цель + скорость·c/k;
     упёрлась - угол не дальше 10° от фактического.
   П. 64 (тело на силах, плавный разгон `prof`) заменён. Вывод п. 64 «шарнир Sable в плоте неточен» был ошибочным:
   точка крепления «уплывала» только у тестов на координатах ±10⁷ (float-физика), у начала координат шарнир точен.
   Наведение: в `FcsControl`/`Turret` код наведения по прицелу совпадает с 1.0 Release; обучение привода
   (`GunDriveBlockEntity.learn`) возвращено к 1.0 (2 тика против команды, без `skipLearn`/«усадки»).
   Тесты `gunBearingsAimWithoutWobble` (ошибка 0.1°, раскачка 0.000°, огонь с 40-го тика), `gunBearingStopsAtBlocks`
   (стоит у камня на −22.3°), `gunBearingShaftPassesThrough`.
66. (1.2-Test; «пусть даже когда курсор не смотрит на объект, пушка наводится на курсор: на объекте - как было, в
   воздухе - туда, где он»). `FcsControl.aimsAtAir`: взгляд камеры ни во что не упёрся (`ManualAim.Hit` пустой, скорость
   0) - решение не баллистическое, а направление от пушки на точку взгляда (конец луча), время полёта - дальность /
   скорость снаряда. Тест `cameraAimsAlongCursorInAir` (барьеры теста на пути взгляда убираются): ствол по взгляду 0.26°.67. (1.1, итоговая; «1) в крафте подшипника орудия используй подшипник из аэронавтики вместо вращателя и добавь 4 пружины;
   2) у целеуказателя пофикси отображаемую дистанцию до сублевела; 3) обнови пондер-сцены, описания больше 1 предложения
   замени на пондер-сцены; 4) редстоун-сигнал по порту в режиме порт должен его блокировать (пока пристыкован - запретить
   отстыковку, пока не пристыкован - запрещать стыковку). Проверь на баги или неоптимизированные моменты и сделай в
   качестве версии 1.1»). Версия `1.1` (вместо 1.2-Test; `changelog_1.2-Test.md` слит в `release/changelog_1.1.md` -
   против 1.0 Release, с разделом «по сравнению с 1.2-Test»; `release/radar_fcs-1.1.jar` заменён).
   - Рецепт подшипника орудия: `PBP/SMS/PGP`, B - `simulated:swivel_bearing`, P - `simulated:spring` (4), S - железный
     лист, M - точный механизм, G - коробка передач (условие `mod_loaded simulated`).
   - Целеуказатель: `p.pick` по блоку корабля Sable возвращает точку в координатах плота (миллионы блоков) -
     `SableCompat.toWorld` в `DesignatorClient.hitPoint` и в надписи дальности.
   - Ponder: новые сцены `gun_bearing` (сборка, кольцо-шестерня, вал насквозь, блокировка, разборка), `docking`
     (роли, связь пистолетом, номер, дистанция обхода, блокировка редстоуном), `orbit_beacon`, `designator`;
     `swivel_turret` - на подшипниках орудия; схемы - `devtools/ponder_schematics.py`, тексты - `devtools/ponder_lang.py`
     (блок переопределений 1.1). Все `radar_fcs.tooltip.*` - одно предложение, подробности - в сценах.
   - Блокировка порта: контроллер в роли порта под сигналом (`hasNeighborSignal`) - `held`; сцепку на начало сигнала
     (`heldLocked`) смотрим раз в полсекунды: сцеплен - порты выдвинуты, статус `HELD_DOCKED`, мост `portHeld` ->
     `State.DOCK_HELD` (не расстыковывает, держит сцепку `holdDocked`); свободен - порты не выдвигаются, `HELD_CLOSED`,
     `DockingRegistry.freeFor` - false (мост выбирает другой порт или ждёт). Смена `held` сразу пишется в реестр.
     Тест `dockedShipPowersDown`, фазы 6-7.
   - Проверка/оптимизация: подшипник орудия собирает поворачиваемые части (под-уровни на нём, до 32) и их момент
     инерции раз в тик, а не на каждом шаге физики (2 шага за тик). Пластина ломает подшипник только в `remove()` -
     Create вызывает его лишь при настоящем удалении блока (`SmartBlockEntity.setRemoved`: не при выгрузке чанка).
   Тесты: 126/126 в `-PfcsNoCbcAt` и `-PfcsMinimal`, `coreTest` - все.
68. (1.1, обновлённая сборка без смены версии; «1) в прицеле целеуказателя и камере видно предмет в руках и длиннохват;
   2) баг с нашим подшипником: при разборке во время прицеливания разобранная часть пропадает; 3) если в мосту режим
   стыковки «нет цели» и настроена орбита, при занятых и заблокированных портах пусть по ней летает; 4) целеуказателю
   на колёсико мыши - исключение цели»).
   - Рука: `RenderHandEvent` у целеуказателя (`DesignatorClient.hand`) и камеры (`CameraClient.hand`) отменяется с
     `EventPriority.HIGHEST` - обработчик длиннохвата Create (`ExtendoGripRenderHandler`) сам рисует руку с предметами
     и отменяет событие, а с обычным приоритетом он успевал раньше нашего.
   - Исключение: клавиша «выбрать блок» (нажатие колеса) при прицеливании глотается игрой - читаем её в
     `ClientTickEvent.Pre` (как ЛКМ), `DesignatorPayloads.Exclude` -> `LaserDesignatorItem.exclude` (тот же луч, что у
     `fire`) -> `RadarMonitorBlockEntity.toggleExclusionTracked` (цель видна экрану или уже исключена) ->
     `toggleExclusion`, как нажатие колеса по отметке. Тест `laserDesignatorDesignates` - фаза 3.
   - Подшипник: (а) `SableCompat.fail` выключал всю совместимость с Sable при любой ошибке, а сканер вычислителя
     (`shipsIn` -> `describe` -> скорость) в тике разборки спрашивал скорость удалённого тела («Body has been removed») -
     дальше корабли, прицел на поворотных частях и `toWorld` не работали до перезапуска. Теперь выключает только
     `LinkageError` (несовместимая версия), разовая ошибка - пропуск вызова (лог не чаще раза в минуту), корабль с
     удалённым телом в `shipsIn` пропускается. (б) Привод наводки крутит кольцо - разобранный ПКМ подшипник в следующем
     тике собирался обратно (`Cog.onSpeedChanged`), разборка и сборка постройки Sable в соседних тиках, обучение
     приводов сбивалось (наклон уходил в упор, курс крутился). Теперь `holdDisassembled` (в NBT): разобранный вручную
     от кольца не собирается, только ПКМ. Тесты `gunBearingDisassemblesWhileTurning` (рука на 44°, вторая поворотная
     часть остаётся на своём подшипнике), `gunTurretDisassemblesWhileAiming` (башня с вычислителем: курс разобран на
     ходу, 40 тиков не собирается при кольце 64 об/мин, ствол на подшипнике наклона, ПКМ - собран, огонь с ошибкой 0.15°).
   - Мост: `dockSteer` - стыковка `NO_TARGET`, без цели орбита (`idle` не `HOVER`), а выбранный порт не свободен (бронь
     чужая, сцеплен, держат редстоуном) - `idleSteer` (орбита, маяка нет - висеть в `busyHold`), состояние
     `DOCK_BUSY_ORBIT`; порт проверяется каждый тик, освободился - стыковка. Тест `bridgeDocksByNumber` - фазы 30-31.
69. (1.1, без смены версии; «прогони полные тесты с аддонами, которые поддерживает мод (CBC-AT вполне работает с новыми
   версиями у меня); если что-то нужно, исправь»). Аддоны: с Modrinth - CBC-AT 0.1.4c (новее нет ни там, ни на
   CurseForge), Sable 2.0.6, Aeronautics 1.3.2, Flight Control, FPC, Crafts & Additions 1.6.0; с CurseForge (CDN
   `mediafilez.forgecdn.net/files/<id/1000>/<id%1000>/<имя>`, номера файлов - `api.cfwidget.com/<проект>`) - cbcatfix
   1.1.4 (9200297), CBC Neo Warfare 0.0.6v (8232556), CBC Interception 1.0-release (9601033), через `-PfcsExtraMods`.
   CBC 5.11.7 - последняя. Без cbcatfix CBC-AT 0.1.4c роняет сервер (ракета CBC-AT бьёт блок -
   `PartialBlockDamageManager.damageBlock` нет в CBC 5.11.7; выстрел - `onRecoil`): у пользователя он работает с cbcatfix.
   Со всеми аддонами падал `gunsNeverTargetTheirOwnShip`: пушки двух кораблей стреляли друг в друга в один тик по одной
   линии, с CBC Interception встречные снаряды сбивали друг друга (баллистика верна: расчёт 4.186 бл/тик, факт
   4.16-4.22 с разбросом CBC-AT). Пушка B теперь без заряда (цель она выбирает так же, тест требует, чтобы она вела A).
   `gunDriveYawLimit` (изредка падал в `-PfcsMinimal`): станок разбивал снаряд соседнего теста того же пакета - тесты
   пакета стоят в ряд, станки в одной точке площадки и стреляют вдоль ряда (станок, передатчики выпадали предметами на
   ~25-м тике, сразу после чужого FIRE). Тест вынесен в свой пакет `limits_drive`; пропал станок - сразу ошибка с
   окружением, а не таймаут. Итог: все 128 - со всеми аддонами (4 прогона), `-PfcsNoCbcAt`, `-PfcsMinimal` (8 из 8),
   `coreTest`; `interceptsFastCrossingShells` раз упал под нагрузкой (первый снаряд 50 тиков без решения), в повторах -
   6 из 6.
70. (1.1, без смены версии; скриншот: прицел целеуказателя на корабле Sable, под перекрестием «Медовый клей», дальность
   29018124 м; «исправь баг, не фиксируй клей целеуказателем»). Клей (суперклей Create, медовый клей Aeronautics) -
   сущности в плоте постройки; клиентский `ProjectileUtil.getEntityHitResult` их находил (у Sable они пересекаются
   с лучом мира), а позиция у них плотовая - дальность в миллионах. `LaserDesignatorItem.targetable`: цели - существа,
   снаряды, транспорт (`VehicleEntity`), контрапшены Create; клей, рамки, выпавшие предметы и прочее - нет (луч сквозь
   них). Фильтр - в луче сервера (`trace`) и клиента (`DesignatorClient.hitPoint`/`overlay`); точки сущностей - через
   `SableCompat.toWorld`; блок корабля под перекрестием - имя корабля (`SableCompat.name`). Точка сущности под взглядом
   камеры (`CameraBlockEntity.lookPoint`, клей там уже отсеивал `isPickable`) - тоже в мир. Тест `designatorIgnoresGlue`
   (суперклей на луче перед мобом - целью моб; правило `targetable` для клея, моба, предмета, стрелы).
71. (1.1, без смены версии; «переделай иконку мода: вычислитель на фоне как на картинке» - образец: иконка Create:
   Radars, блок в пиксельных текстурах на голубом круге с крупной сеткой и светлой каймой). `devtools/mod_icon.py`
   переписан: вычислитель - блок Minecraft в изометрии инвентаря (верх светлее, лицо среднее, бок темнее), лицо - наша
   `fcs_front.png`, бока и верх - своя латунная текстура 32x32 (прорези / решётка, фаска, заклёпки); латунный корпус
   Create не берётся (ассеты Create - All Rights Reserved). Фон - радиальный голубой градиент, сетка ~5.6 клеток на
   круг, светлое свечение у края, мягкая тень под блоком. Выход - `src/main/resources/logo.png` и `release/icon.png`.
72. (1.1; «сделай фон буквально как на картинке-примере и отзеркаль»). Фон восстановлен по замерам образца (пиксели
   не копируются): белая кайма 0.461-0.488 размера, синий круг - радиальный профиль `PROFILE` (край (53,108,156), к
   центру светлее до (96,168,222)), мягкие светлые полосы сетки (гаусс, через центр и с шагом 0.242 размера), без тени.
   Блок отражён: экран на правой грани, свет справа (правая грань 0.88, левая 0.64), текстура экрана не отражается.
73. (1.2-Test; «сделай тест-версию мода 1.2, в которой добавишь (только с установленным CBC Enchanced Shells) нос ракеты
   с тепловым наведением (настраиваемый на Sable-структуры и/или мобов и другое - список того, что может быть целью
   вычислителя), а также программируемый нос, работающий на выбранную цель сети вычислителя, с режимами автоматический
   запуск и запуск по редстоуну; автозапуск - с настройкой допустимой цели (любая или один из типов); цель после запуска
   не меняется, даже если вычислитель её больше не ведёт; нос подключается к сети как камера (ПКМ по передатчику)»).
   «Майнкрафт 1.2» понят как версия мода 1.2-Test (Minecraft 1.21.1 тот же).
   - CBC Enchanced Shells (`cbc_enhanced_shells`, пакет `com.example.cbcenhancedshells`, лицензия All Rights Reserved -
     только вызовы API): компиляция по 1.5.1, в dev-сборке 1.2.2 (`es_runtime_version`; FPC 0.4.4 требует ES <1.3.0),
     API ракет одинаковое (`RocketNoseConeBlock`, `RocketBaseBlock.tryLaunch` - приватный, рефлексией,
     `RocketEntity.setGuidanceTarget/getStackedBlocks`); `-PfcsNoEs` - без него, `-Pes_runtime_version=1.5.1 -PfcsNoFpc`
     - свежий. Регистрация `compat/rocket/RocketNoses` только при `Mods.ENHANCED_SHELLS`; рецепты с условием `mod_loaded`.
   - Блоки `HeatNoseBlock`/`NetNoseBlock` наследуют `RocketNoseConeBlock` (площадка берёт их в стек как нос). Площадка
     при пуске снимает нос (`onRemove` -> `RocketGuidance.noteRemoved`: настройки на этот тик), затем появляется ракета
     (`EntityJoinLevelEvent`: нос в `getStackedBlocks`, настройки - ближайший снятый нос этого тика; с ракетного станка -
     BE носа в `presentBlockEntities` постройки).
   - Наведение `RocketGuidance`: цель одна на полёт; упреждение (позиция + скорость x время подлёта, 3 итерации); ракета
     штатно с 20-го тика смешивает направление 0.9/0.1 с ориентиром - это медленно (проскакивала цель на 7 блоков и
     делала петлю), поэтому ориентир подбирается так, чтобы смесь дала поворот на точку встречи до 6°/тик
     (`steerPoint`: 0.9 v + 0.1 d = k n); кассетной ракете ближе 35 блоков - ориентир прямо на точку (она раскрывается
     у ориентира). Тепловая головка: с 6-го тика, обзор 180° от носа (п. 77), 192 блока, прямая видимость, оценка угол + 0.1 x
     дальность, типы `heatCategory` (мобы - только `Enemy`, игроки - не в творческом), свой корабль не берёт (с п. 79 - 2 с).
   - Программируемый нос `NetNoseBlockEntity`: сеть из предмета (как камера, `NetNoseItem` + `CameraItem.tunableNetwork`),
     раз в 5 тиков состояние (`NO_NETWORK`, `NO_LAUNCHER`, `NO_TARGET`, `WRONG_TYPE`, `READY`, `LAUNCH_FAILED`), автопуск -
     цель допустимого типа (`trigger`: -1 любая, иначе `Category`), повтор не чаще 40 тиков; по редстоуну - фронт сигнала
     на нос. Цель захватывается при пуске (`pendingLock` -> `NoseData.lock`). `fcs/NetworkTargets`: назначенная на мониторе
     (свой, затем Create Radars) -> назначение вычислителя -> цель пушки в огне/наводке -> цель пушки вне досягаемости ->
     лучшая цель по настройкам вычислителя (`TargetPicker.order` от точки пуска) - ракета летит дальше пушек.
   - Экран `client/RocketNoseScreen` (типы целей / режим и допустимая цель), `net/RocketNosePayloads`, очки инженера,
     текстуры носов `devtools/rocket_nose_textures.py` (свои; с п. 78 - обшивка под геометрию носа ES), сцена Ponder `rocket_noses`.
   - Тесты `RocketGameTests` (настоящая площадка CBC Enchanced Shells на столбе, пуск на восток, цель в 10 блоках от оси
     и в ~95 впереди; барьеры арены убраны): `heatSeekerNoseLocksAndHits` (корова у оси не цель, моб - промах 0.30),
     `heatSeekerNoseTargetsShips` (только корабли: корабль Sable, моб у оси пропущен), `networkNoseAutoLaunchKeepsTarget`
     (автопуск на цель вычислителя вне досягаемости автопушки; нос «только корабли» - `WRONG_TYPE`, не пускает;
     вычислитель убран, второй моб у оси - цель та же, попадание), `networkNoseRedstoneLaunch`. На ES 1.2.2 и 1.5.1.
74. (1.2-Test; «сделай режим: автопуск только по вручную заданной цели (через монитор или целеуказатель)»). Режим
   программируемого носа `Mode.AUTO_DESIGNATED` (между `AUTO` и `REDSTONE`; в NBT - по имени): цель - только
   `NetworkTargets.of(..., manualOnly = true)` - назначенная на мониторе сети (свой радарный - `localDesignation`, его
   же назначает лазерный целеуказатель через `designateTracked`; Create Radars - `monitorSelection`), цели вычислителя
   не в счёт; допустимый тип (любая / один) тоже проверяется. Нет назначения - состояние `NO_DESIGNATION`. Экран носа -
   три режима по кругу, своя подсказка. Тест `networkNoseAutoLaunchOnDesignationOnly`: вычислитель ведёт ближнего моба,
   нос стоит (`NO_DESIGNATION`), на мониторе назначен дальний - ракета уходит сама и попадает в него (0.31).
75. (1.2-Test; «добавь вкладку в вычислителе (тоже только с Enchanced Shells), где можно выбрать режим автопуска
   ракеты: одиночные, очередь, и время между»; затем «при очереди сделай настраиваемую задержку между пусками ракет»).
   `EngageSettings.RocketMode` (SINGLE, QUEUE), `rocketQueue` (2-16), `rocketQueueDelayTicks` (задержка между ракетами
   очереди), `rocketIntervalTicks` (одиночные - время между пусками; очередь - пауза между очередями); в NBT
   `RocketMode/RocketQueue/RocketQueueDelay/RocketInterval`. Вкладка `ROCKETS` экрана вычислителя - последняя (номера
   вкладок скриншотов не сдвигаются), только при `Mods.ENHANCED_SHELLS` (`visibleTabs`). `compat/rocket/RocketSalvo` -
   решение на сеть (по настройкам первого вычислителя сети, нет - одиночные 1 с): одиночные - нет ракеты сети к цели в
   полёте (`RocketGuidance.guided`: сеть носа и захват) и прошло время между пусками; очередь - идущая очередь: прошла
   задержка от прошлой ракеты; набрана - ждать, пока долетят; новая - после паузы от последнего пуска сети. Нос ждёт -
   состояние `HOLD`; пуск по редстоуну не ограничивается. Сцена Ponder - 6-й текст. Тесты
   `rocketSalvoSingleOnePerTarget` (второй нос `HOLD`, уходит после первой ракеты), `rocketSalvoQueueOfTwo` (очередь из 2
   с задержкой 1 с - пуски на 5 и 26 тике, третья ракета новой очередью после того, как обе долетели).
76. (1.2-Test; «сделай, чтобы наши носы ракет сохраняли настройки при подборе ключом, а также чтобы не настроенные
   могли через крафт заимствовать настройки у уже настроенного»; «когда у ракеты с нашим носом кончается топливо, она
   должна падать, а не вечно дугу наматывать»; «сделай настройку на радарную сеть сохраняемой через схематику»; «сделай
   сброс очереди: ракеты заканчиваются, цель пропадает, появляется новая - ракеты продолжают очередь (2, а не 3)»).
   - Ключ: носы - в теге `create:wrench_pickup` (`data/create/tags/block/wrench_pickup.json`, `required: false` - без
     ES блоков нет). Ключ Create на блоке не `IWrenchable` с Shift и тегом - `Block.getDrops` с BE в инвентарь: таблица
     добычи носа уже копирует `minecraft:custom_data` (настройки из `collectImplicitComponents`).
   - Крафт: `compat/rocket/NoseCopyRecipe` (`CustomRecipe`, как копирование книги) - один нос с непустым
     `CUSTOM_DATA` и 1+ без него того же предмета: результат - столько копий с его `CUSTOM_DATA`, оригинал остаётся
     (`getRemainingItems`); два настроенных, разные носы, один нос - не крафт. Сериализатор `radar_fcs:rocket_nose_copy`
     в `FcsRegistry.RECIPE_SERIALIZERS`, регистрируется в `RocketNoses.register()` (только с ES); рецепт
     `recipe/rocket_nose_copy.json` с условием `mod_loaded`.
   - Топливо: в `RocketGuidance.onTick` - `getThrustRemaining() <= 0` (после `SEEK_FROM` тиков) -
     `setGuidanceTarget(null)` и ракета выходит из `ACTIVE`. Штатное наведение ES (тик после 20-го:
     скорость поворачивается к ориентиру с сохранением модуля) без тяги гасило гравитацию - промахнувшаяся ракета вечно
     кружила; теперь - баллистика. Выгоревшая ракета не «в полёте» для `RocketSalvo` (промах - следующая).
   - Схематика: `PartialSafeNBT.writeSafe` (Create `BlockHelper.prepareBlockEntityData` берёт его, если блока нет в
     `create:safe_nbt`) у `RadarLinkBlockEntity` (Network), `GunLinkBlockEntity` (Network, Gun), `CameraBlockEntity` (Name,
     Network), `NetNoseBlockEntity` (RadarNetwork, Mode, Trigger), `HeatNoseBlockEntity` (Targets). Печать -
     `loadWithComponents`, недостающие ключи - по умолчанию. Копия встаёт в ту же сеть.
   - Очередь: у `RocketSalvo.Queue` - `lastCheck` (последний вопрос носа сети о пуске по этой цели) и `closed`. Не
     спрашивали > `STALE_TICKS` (40; носы спрашивают раз в 5 тиков) - ракеты кончились или цель пропала: ракет очереди в
     полёте нет - очередь забыта, есть - закрыта (не продолжается; `QUEUE_DONE`, пока летят), следующая - полная. Было:
     забывалась через 1200 тиков без пуска.
   - Тесты: `CopyGameTests.noseSettingsKeptByWrenchAndCopiedByCrafting` (ключ игроком в выживании, рецепт через
     `RecipeManager`, копия поставлена игроком - та же сеть и режим), `CopyGameTests.schematicKeepsNetworks`
     (`prepareBlockEntityData` + `placeSchematicBlock`: передатчики, камера, носы; служебного в данных нет),
     `RocketGameTests.rocketWithoutFuelFalls` (1 заряд, захват есть, после выгорания через 2 тика не наводится, курс не
     меняется 40 тиков, снижается; без исправления - «still guided»), `rocketSalvoQueueResetsAfterRunningOut` (очередь 3,
     ракета одна - ушла; перезарядка 3 ракетами - все 3 подряд, на 13 и 24 тике после первой; старый код - 2 и третья
     после них).
77. (1.2-Test; «сделай носу с тепловым наведением ограниченный угол обзора (по направлению носа 180° по вертикали и
   горизонтали)»). `RocketGuidance.SEEK_HALF_ANGLE` = 90 (было 110 от скорости): ±90° по горизонтали и вертикали - то же,
   что передняя полусфера (угол между носом и целью <= 90°). Направление носа - `RocketEntity.getThrustDirection()`
   (`launchVector` мода: по нему тяга и штатное наведение), нет - скорость (`RocketGuidance.nose`). Обзор и для захвата
   (`seek`/`score`), и для сопровождения: захваченная цель вне обзора - как пропала (`steer`: `resolve` -> null,
   ракета летит по последней точке и скорости, через `LOST_TICKS` - в последнюю точку); цель не меняется, вернулась в
   обзор - снова видна. Программируемый нос не ограничен (цель - от сети). Тест `heatSeekerFieldOfView`: моб сбоку-сзади
   (~100° от носа) не захвачен ни первой, ни второй ракетой (при 110° - захват первой), моб в 36 блоках над второй
   ракетой (~80° вверх) - захвачен через 7 тиков после пуска.
78. (1.2-Test; «сделай наши носы максимально визуально схожими с носами Enchanced Shells»). Модели
   `models/block/{heat_seeker_nose,network_nose}.json` - `parent: cbc_enhanced_shells:block/nose_cone_base` (геометрия
   носа ES - ступенчатый конус из 7 ступеней высотой 22.5 px, повороты в предметах как у ES) со своей текстурой
   `skin` 16x32: модель ES грузится из установленного мода (одинакова в ES 1.2.2 и 1.5.1), в наш jar ничего не
   копируется; без ES носов нет - моделей не грузим. Повороты в блокстейтах - как у носов ES. Обшивка рисуется
   `devtools/rocket_nose_textures.py` своими пикселями в духе носов ES (синевато-серая сталь, тонкая цветная полоса,
   швы, ряд заклёпок): тепловая головка - тёмный стеклянный купол с красно-янтарным свечением и оранжевая полоса,
   программируемый - графитовый обтекатель, синяя полоса, голубые огни (у ES: стальной - раскалённая вершина и красная
   полоса, управляемый - тёмная вершина, красная полоса, зелёные огни). `--preview файл` - вид сбоку рядом с носами ES
   из кэша Gradle (только локально). Снимок в игре: `runClient -PfcsScreenshot -PfcsNoseOnly` (`DevScreenshots.noseShots`:
   носы ES и наши вверх и на камеру, `noses_compare.png`, `noses_ours.png`).
79. (1.2-Test; «сделай, чтобы после запуска через 5 секунд ракета с тепловым наведением забывала, какой корабль её
   запустил (при удачных условиях могла на него навестись)»; на вопрос, что тяга с площадки - не больше 4.5 с (3 заряда,
   после выгорания наведения нет, п. 76), ответ: «через 2 секунды, но если свой корабль в поле зрения ракеты (просто убрать
   защиту с корабля отправителя)»). `RocketGuidance.OWN_SHIP_TICKS` = 40: в `seek` свой корабль (`NoseData.ownShip` -
   постройка Sable, на которой стоял нос) и сущности на нём пропускаются, только пока `tickCount` ракеты < 40; потом -
   обычная цель (обзор 180° от носа, прямая видимость, дальность 192). Захват по-прежнему один на полёт: уже захватившая
   цель ракета на свой корабль не переключается. Тест `heatSeekerForgetsOwnShipAfterTwoSeconds` (ракета с 3 зарядами
   с площадки на высоте 40, в данные пуска рефлексией подставлен корабль впереди - как нос на корабле): до 40 тиков
   захвата нет, на 41-м - свой корабль; с защитой навсегда - без захвата врезается в корабль.
80. (1.2-Test; «сделай свои жидкостные ракетные заряды (вмещает 1 ведро), которые будут давать время полёта в
   зависимости от топлива (лава и топливо из TFMG, Diesel Generators и Petrochem); эффективность - по сложности получения
   (лава минимально, Diesel Generators средне, TFMG и Petrochem средне-максимально); текстуры максимально схожие с
   оригиналом, заправка через дозатор (предмет на депо/конвейере) или помпу (в мире)»).
   - `compat/rocket/LiquidChargeBlock` наследует `PowderChargeBlock` CBC: площадка ES (`RocketBaseBlock.tryLaunch`)
     считает зарядом только его (до 3, по 30 тиков тяги). Свойства пороха выключены: `canBeLoaded` = false, `useItemOn`
     - только жидкость (`FluidUtil.interactWithFluidHandler`, без поджога), `onProjectileHit`/`onCaughtFire`/
     `createbigcannons$onBlockExplode` - пусто, горючесть 0. Состояние `LEVEL` 0..4 - окошко (`levelOf`).
   - `LiquidChargeBlockEntity`: `FluidTank` 1000 мБ с валидатором `RocketFuels::accepts`, `Capabilities.FluidHandler.BLOCK`
     (помпа, трубы), топливо в предмете - компонент `radar_fcs:rocket_fuel` (`SimpleFluidContent`, `FcsRegistry.DATA_COMPONENTS`),
     таблица добычи копирует его (ключ Create - `IWrenchable` пороха), очки инженера.
   - `LiquidChargeItem.Handler` (`FluidHandlerItemStack`, `Capabilities.FluidHandler.ITEM`): дозатор Create проверяет
     стопку целиком (`GenericItemFilling.getRequiredAmountForItem` - `fill` SIMULATE), а заливает отделённый предмет -
     для стопки SIMULATE считается на один заряд, EXECUTE - 0 (без размножения топлива). Модель предмета по уровню -
     свойство `radar_fcs:fuel` (`FcsClient.clientSetup`, `ItemProperties`).
   - Тяга: `LiquidChargeBlock.onRemove` (площадка ставит воздух на заряды перед появлением ракеты) -
     `LiquidCharges.noteRemoved` (позиция, тик, тики тяги); `LiquidCharges.onJoin` для `RocketEntity`: заряды на оси
     площадки (ракета появляется в блоке площадки, `getLaunchDirection`), тяга = 30 x (пороховые = `getThrustTotal`/30 -
     жидкостные) + сумма жидкостных; поля `thrustTicksTotal` и `THRUST_REMAINING` рефлексией (одинаковы в ES 1.2.2 и
     1.5.1; не вышло - заряды как пороховые, предупреждение в лог).
   - `RocketFuels`: тики на 1000 мБ по ID жидкости (без «flowing_»), лава 20; Diesel Generators 25-45; TFMG 30-70;
     Petrochem 30-70 (ID проверены по ресурсам модов: TFMG 1.2.0, Diesel Generators 1.3.16, Petrochem 1.3.3); иначе
     общие теги `c:` (керосин 60 ... нефть 25); тег `minecraft:lava` не используется (Petrochem кладёт в него серную кислоту).
   - Вид: модель порохового заряда CBC по ссылке (`parent: createbigcannons:block/powder_charge`, ассеты CBC -
     CC BY-NC-SA, не копируются) со своими текстурами `devtools/liquid_charge_textures.py` (с п. 81 - под фюзеляж ES).
     Крафт - с п. 81.
   - Тесты `LiquidChargeGameTests`: `spoutFillsLiquidCharge` (дозатор над депо - лава 1000 мБ за 25 тиков, вода - нет),
     `pumpFillsLiquidChargeInWorld` (ёмкость блока: вода 0, лава 400 - уровень 2, перелив не берёт, сломанный - с
     топливом; помпа Create 64 об/мин от шестерни из бака Create - 1000 мБ за 54 тика), `liquidChargesSetRocketThrust`
     (лава 1000 - 20 тиков, лава 500 + порох - 40, пустой + порох - 30; с модами топлива - дизель TFMG + очищенный керосин
     Petrochem + биодизель Diesel Generators - 165). Моды топлива в тестах: `-PfcsExtraMods` с их jar'ами и
     `-Pneo_version=21.1.230` (Petrochem требует NeoForge 21.1.230+).
81. (1.2-Test; «этот заряд аналог порохового заряда или заряда ракеты? Если порохового - переделай в только ракетный,
   но в любом случае поменяй текстуру к более похожей на заряд ракеты»). Заряд ракеты в ES - фюзеляж
   `cbc_enhanced_shells:rocket_fuselage` (`EnhancedPowderChargeBlock`, наследник `PowderChargeBlock` CBC - иначе
   площадка его не считает; модель - та же `createbigcannons:block/powder_charge` со своими текстурами); наш заряд
   устроен так же и уже только ракетный: любая зарядка большой пушки CBC (заряжатель, быстрая казённая часть, точка
   крепления, ракетная казённая часть ES) идёт через `IBigCannonBlockEntity.isValidMunitionState` -> `canBeLoaded`
   (= false), не воспламеняется. Тест `pumpFillsLiquidChargeInWorld` проверяет: наш - не заряжается, пороховой - да.
   Текстуры перерисованы под фюзеляж ES (свои пиксели): стальной цилиндр (блик по центру, тень к краям), тёмные пояса с
   заклёпками сверху и снизу, жёлтая полоса топлива посередине (у фюзеляжа - красная), её разрывает окошко-уровнемер
   (5 уровней); торец - тёмное кольцо, светлый стальной диск, заливная крышка на болтах. `--preview` - рядом с
   фюзеляжем ES и пороховым зарядом CBC. Крафт - как у фюзеляжа, без пороха: 6 железных слитков, 2 медных листа и
   жидкостная труба Create -> 3 заряда (с условием ES).
82. (1.2-Test; «сильно ухудши неготовое топливо (по типу нафты), а готовое (кроме Diesel Generators) бафни;
   максимальное время полёта на 3 полных баках - 15-20 секунд»). `RocketFuels`: неготовое - `RAW` = 10 тиков (0.5 с):
   нефть, растительное масло (DG); нефть, тяжёлая нефть, креозот, нафта (TFMG); нефть, обессоленная нефть, нафты, лёгкий
   и тяжёлый дизель и керосин без очистки (Petrochem; у них есть очищенные варианты), тег `c:crude_oil`. Готовое TFMG и
   Petrochem: дизель 100, бензин/СУГ/бутан/пропан 110, водород и крекинг-бензин 120, керосин TFMG и обессеренный
   керосин Petrochem 130 (6.5 с; 3 заряда - 390 тиков = 19.5 с), мазут Petrochem 60. Diesel Generators (готовое) и лава
   без изменений (лава теперь сильнее неготового). Тест `liquidChargesSetRocketThrust` с модами: 3 керосина - 390,
   биодизель DG + нафта TFMG + тяжёлая нафта Petrochem - 60.
83. (1.2-Test; «1) жидкостные заряды ракеты должны корректно работать в схематиках (запрашиваются заполненные правильным
   типом жидкости и ставятся с ним); 2) уменьши работу двигателей максимум до 15 секунд (топлива до 1.5 секунд не
   меняй); 3) сделай носу с тепловым наведением не память о корабле, запустившем его, а просто включение тепловизора через
   (от 0.1 до 10 секунд, 2 секунды по умолчанию) после старта»).
   - Схематика: `LiquidChargeBlock` - `SpecialBlockItemRequirement` (Create): требование `FuelRequirement` - предмет
     заряда с топливом схематики (`LiquidCharges.itemWith`), подходит тот же тип жидкости с количеством не меньше; пустой
     - только пустой. `LiquidChargeBlockEntity.writeSafe` - бак (`Fuel`): печать ставит заряд с топливом схематики
     (уровень окошка - из состояния схематики). Тест `liquidChargeInSchematics` (требование: лава 1000 - да, пустой и
     500 мБ - нет; пустой - только пустой; печать `prepareBlockEntityData` + `placeSchematicBlock` - полный лавы, уровень 4).
   - Тяга: всё выше 30 тиков (1.5 с) сжато к максимуму 100 (5 с): t' = 30 + (t - 30) x 0.7 - DG 34/37/41, TFMG 79/86/93/100,
     Petrochem 51/79/86/93/100, теги 51/44/41/37/34; 0.5 с, лава 1 с - без изменений. Три керосина - 300 тиков (15 с).
   - Тепловая головка: `NoseData.ownShip` и защита своего корабля (`OWN_SHIP_TICKS`) убраны; вместо этого
     `NoseData.seekDelay` - тепловизор (`seek`) включается, когда `tickCount` ракеты >= задержки носа
     (`HeatNoseBlockEntity.seekDelay`, 2..200 тиков, по умолчанию 40; NBT/предмет/схематика `SeekDelay`). Экран носа -
     поле «Тепловизор включается через» (`NumberField`, шаг 0.1 с, с Shift 1 с), пакеты `OpenHeat`/`SaveHeat` с задержкой
     (регистратор пакетов «2»), очки инженера. Тест `heatSeekerTurnsOnAfterDelay` (моб в обзоре с пуска: нос по умолчанию -
     захват на 41-м тике, нос 0.5 с - на 11-м); прочие тесты наведения - с задержкой 6 тиков (`RocketGameTests.QUICK`);
     ключ и схематика сохраняют задержку (`CopyGameTests`).
84. (1.2-Test; «добавь во вкладку «Ракеты» вычислителя возможность настроить разрешённые цели для ракет (как и для
   пушек)», «отчёт со скрином интерфейса»). `EngageSettings.rocketTargets` (`MountTargets`: типы и уровни; null - общие),
   `forRockets()`, `sensorUnion` учитывает их (сенсор ведёт типы, нужные только ракетам), `copy`/`sanitize`, NBT
   `RocketTargets` (`Types`, `Levels`). `NetworkTargets` (выбор цели ракет сети): назначенная вручную (монитор,
   целеуказатель, назначение вычислителя) - в обход типов, как у пушек; цели пушек - только если `rocketAllowed`
   (тип разрешён ракетам или белый список); лучшая цель - `TargetPicker.order` по `forRockets()`. Экран: вкладка
   «Ракеты» - режим (пояснение - подсказкой на кнопке), в режиме очереди «ракет в очереди» и «задержка» - в одной строке,
   время/пауза, «Свои цели ракет» и сетка типов с уровнями (`targetGrid` - общая с вкладкой «Пушки»; без своих - общие
   серым). Тест `rocketTargetsLimitNetworkNose`: ракетам только игроки (с п. 86; были корабли) - нос на автопуске `NO_TARGET`, пушка ведёт хаска,
   пуска нет; мобов разрешили - ракета через 3 тика, захват - хаск; без фильтра - ракета по мобу сразу (тест падает).
   Снимки окна: `runClient -PfcsMinimal -PfcsWithEs -PfcsRocketsUi` (`DevScreenshots.rocketsUi`: на титульном экране,
   без мира; `run/screenshots/rockets_tab_own.png`, `rockets_tab_common.png`; масштаб интерфейса 2 в `run/options.txt`).
   Найдено при этом: клиент без Create Aeronautics падал при загрузке мода (`FcsMod` звал `GunBearingRenderer.init()` на
   любом клиенте, класс ссылается на `ExtraKinetics` Simulated) - теперь только при `Mods.SIMULATED`. Игровые тесты -
   серверные и клиентские классы не грузят; лёгкий клиент `-PfcsMinimal -PfcsWithEs` - проверка клиента без
   Aeronautics/Sable/Flight Control.
85. (1.2; «у меня ракеты не хотели перехватывать ракеты во время теста. В принципе убери ракетам возможность
   перехватывать ракеты и снаряды. Сделай полные тесты с аддонами. Проверь на неточности и сделай версию 1.2»).
   Ракеты не наводятся на снаряды и ракеты никогда: `EngageSettings.Category.rocketTarget()` (всё, кроме `intercept()`).
   Тепловая головка: `HeatNoseBlockEntity.ALL` - 4 типа (маска из NBT, схематики, крафта режется по `ALL`),
   `RocketGuidance.heatCategory` снаряды и ракеты не классифицирует. Программируемый нос: цель автопуска
   (`NetNoseBlockEntity.validTrigger`) - «любая» или один из 4 типов. `NetworkTargets`: назначенные вручную снаряды/ракеты
   (монитор, монитор Create Radars, назначение вычислителя) пропускаются (`projectile`), цели пушек - `rocketAllowed`
   false, лучшая цель - без них, итоговая проверка - `rocketTarget()`. Свои цели ракет: `sanitize` выключает в
   `rocketTargets` снаряды и ракеты; на вкладке «Ракеты» и в окнах носов - только 4 типа (`ROCKET_CATEGORIES`, `CATS`).
   Тест `rocketsNeverTargetProjectiles` (маски, цель автопуска, чистка настроек; снаряд CBC `createbigcannons:shot`,
   висящий впереди ракеты, головка не берёт - захватывает хаска). Неточности документации: списки типов целей носов
   (README, Ponder, CurseForge, changelog) без снарядов и ракет; тяга топлива Diesel Generators в changelog - до 2,05 с
   (было 2,25). Версия `1.2` (`changelog_1.2-Test.md` -> `changelog_1.2.md`, `release/radar_fcs-1.2.jar`;
   `radar_fcs-1.2-Test.jar` оставлен). Тип «сущности» в текстах про ракеты назван как в интерфейсе (было «другое»);
   снимки вкладки «Ракеты» пересняты (4 типа). Найдено при полном прогоне: новая задача теста внутри `onEachTick`
   (`movingTarget` сам зовёт `onEachTick`) ломает обход задач `GameTestInfo` - падение сервера (NPE fastutil); в тестах
   ракет цель посреди теста - `RocketGameTests.standingHusk`. Прогоны 1.2: все аддоны 148/148, моды топлива 148/148,
   ES 1.5.1 148 (один тест питания пушки - повтор), `-PfcsMinimal` 148/148, `coreTest`.
86. (1.2; «ракеты с наводимым, тепловым и программируемым носами должны лететь прямо (не падать), пока топливо есть»).
   `compat/rocket/RocketThrustFlight`: ракета ES, в стеке которой управляемый нос мода (`GuidedNoseConeBlock`, есть в
   1.2.2 и 1.5.1), `HeatNoseBlock` или `NetNoseBlock`, при появлении (в т. ч. из сохранения) с тягой > 0 получает
   `setNoGravity(true)`; каждый тик (`LevelTickEvent.Pre`) - тяга кончилась -> `setNoGravity(false)`. Гравитация
   снарядов CBC - `AbstractCannonProjectile.getDefaultGravity()`: 0 при `isNoGravity()` (свойство ракеты ES
   `gravity: -0.04`, без исправления под тягой 1 заряда проседает на 16 блоков); флаг синхронизируется с клиентом и
   сохраняется (выгоревшая в выгруженном чанке ракета при загрузке получает гравитацию обратно). Под тягой ракета
   летит по `launchVector` (тяга 0.1/тик по нему, сопротивление - вдоль скорости), штатное наведение доворачивает.
   Обычный нос - как в моде. Слушатель появления - `EventPriority.LOW` (после `LiquidCharges`, задающего тягу).
   Тест `nosedRocketsFlyStraightUnderThrust`: 4 ракеты по 1 заряду на высоте 50 - управляемый нос ES без цели,
   тепловая головка без целей, программируемый нос без сети: отклонение по высоте и вбок за 62 блока тяги 0.00,
   после выгорания гравитация есть и ракета падает; обычный нос ES - просадка 16.4. `heatSeekerNoseLocksAndHits`:
   корова у оси перенесена на другую сторону от пути к хаску (прямая ракета задевала её телом - удар о моба).
   `rocketTargetsLimitNetworkNose` на ES 1.5.1 один раз упал: ракетам были разрешены корабли, а в чанках теста из
   сохранения тестового мира подгрузился старый корабль Sable (`HalfLoadedSublevel`) - ракета законно ушла на него.
   Теперь в тесте ракетам разрешены только игроки (на сервере тестов их нет).
87. (1.2; «обычный наводимый нос не должен падать только с настроенным наведением (сделай как было для него)», затем
   «просто верните этому носу стандартное поведение»). Управляемый нос CBC Enchanced Shells (`GuidedNoseConeBlock`)
   убран из `RocketThrustFlight.steered`: ракеты с ним летят как в моде (под тягой - дугой). Без гравитации под тягой -
   только наши носы (тепловая головка, программируемый). Тест `nosedRocketsFlyStraightUnderThrust`: управляемый нос ES
   теперь проверяется как обычный - под тягой проседает.
88. (1.3.1 - тестовая; «дальше делай тест-версии 1.3.(цифра). Нужно, чтобы при наведении целеуказателем на структуру
   Sable пушки и ракеты наводились в то место, куда ткнул целеуказателем»). Версия `1.3.1` (`radar_fcs-1.3.0.jar` в
   `release/` - старая сборка прежней нумерации, поэтому первая тестовая - 1.3.1). Луч целеуказателя упёрся в корабль -
   `LaserDesignatorItem.Aim.ship/shipPoint` (центр блока плота из `SableCompat.ShipHit.block`); `fire` -
   `RadarMonitorBlockEntity.designateTracked(id, p, point)` -> `localPoint` (сбрасывается любым новым назначением; клик по
   отметке - без точки), `localDesignationPoint(now)`, сообщение `radar_fcs.msg.designated_point`. Вычислитель:
   `designation()` запоминает `designationPoint` монитора, перед `sense` - `TargetSensor.aimAt(id, point)`; монитор - так
   же со своим назначением. `TargetSensor.observeShip`: назначенный корабль с точкой - позиция `SableCompat.pointToWorld`
   (поза корабля), скорость `pointVelocity` этой точки (с вращением), радиус попадания - прежний; смена точки - трек
   корабля удаляется (`table.remove`: иначе скачок центр -> точка в окне МНК - «манёвр» и запрет огня). Ракеты:
   `NetworkTargets.Target.shipPoint` (точка монитора/вычислителя, если цель - назначенный корабль), `NetNoseBlockEntity`
   `pendingPoint` -> `NoseData.lockPoint`, `RocketGuidance.Guided.lockPoint` (при пуске с площадки по сигналу - точка цели
   сети в этот момент), `resolve` - точка по позе корабля и её скорость. Линия огня (`FireSafety.terrainBlocked`) - только
   блоки мира, блоки корабля-цели огонь не запрещают. Тесты `DesignatorShipGameTests`: `designatorPointOnShipAimsGuns`
   (брус 1x2x12, торец в 5.5 блока от центра: трек вычислителя в точке, 3 снаряда автопушки к торцу, к другому концу - 0),
   `designatorPointOnShipGuidesRocket` (брус 1x2x17, центр на оси пуска, торец в 8 блоках: программируемый нос «по
   назначенной», ракета - ближе 0.01 к торцу, 7.9 от центра).
   Найдено при полном прогоне (моды топлива): `networkNoseAutolaunchKeepsTarget` взял за свою ракету тепловую ракету
   прошлого пакета (под тягой ракеты летят прямо и далеко, недолетевшая дошла до площадки следующего теста и захватила
   его хаска). Теперь перед каждым ракетным пакетом `RocketGameTests.clearRockets` убирает ракеты ES из мира - и из
   `getAllEntities`, и из списка наведения `RocketGuidance.guided`: ракета, улетевшая в незагруженные чанки, «спрятана»
   (нет в `getAllEntities` и в общей чистке пакета `FcsGameTests.cleanup`), но объект жив и полетит дальше, когда
   следующий тест загрузит эти чанки (так первая ракета `heatSeekerFieldOfView` доходила до `rocket_net`).
   `RocketGuidance.guided` по-прежнему отдаёт и удалённую в этом тике ракету: тесты берут её последнюю позицию (точку
   удара); без неё «ближе всего» - позиция за тик до удара (4.2 блока), и тесты ракет падали.
   Найдено там же (ES 1.5.1 + CBC Interception): автопушка вычислителя сбила ракету программируемого носа своей сети
   (`FIRE Autocannon at Rocket`, ракета прожила 11 тиков; тест `rocketSalvoQueueResetsAfterRunningOut` упал «очередь не
   полная»). Ракета носа не подходила ни под одно правило «свой снаряд» (`TargetSensor.projectileFriendly`: выпущена
   пушкой этого вычислителя/того же владельца/команды, своим игроком, из своей зоны). Теперь `RocketGuidance.onJoin`
   для программируемого носа - `ProjectileTracking.markFired(ракета, вычислитель сети, его владелец, команда)`
   (`NetworkTargets.computers`): ракета своя для вычислителя сети, его владельца и команды. Проверка в
   `rocketSalvoQueueResetsAfterRunningOut`: трек ракеты у вычислителя - свой, пушки на неё не наводятся. Тепловая
   головка сети не имеет - её ракеты свои, только если пущены из своей зоны транспондера.
89. (1.3.2 - тестовая; «пушки с настройками допустимых целей не должны вручную наводиться на неразрешённые»).
   `FcsControl` (выбор цели пушки): назначенная вручную цель (монитор, Create Radars, целеуказатель - `designated`)
   раньше шла в обход типов и для пушки со своими целями. Теперь у пушки со своими целями (`mountTargets` по ключу
   станка) назначенная цель проходит тот же фильтр, что и прочие: тип разрешён ей или цель в белом списке; у пушек без
   своих целей назначенная - по-прежнему в обход общих типов вычислителя. Подсказка вкладки «Пушки»
   (`mounts_hint_own`) и README - про это. Ракеты (свои цели ракет) и камера не менялись. Тест
   `SettingsGameTests.designatedTargetRespectsOwnTargets`: на мониторе назначен хаск; автопушка A (свои цели - только
   сущности) хаска не берёт, автопушка B (общие цели) берёт.
90. (1.3.3 - тестовая; «в Sable-структуру попадая, ракета - снаряд на ней с задержкой взрывателя - рикошетит даже при
   90°; сделай минимальный угол для рикошета 80°, шанс тем выше, чем меньше угол», «может быть, это связано с
   неполными блоками»; на вопрос: рикошет ниже 80° к поверхности, правило - везде). Ракета ES сама не рикошетит
   (`RocketEntity.calculateBlockPenetration` - STOP), рикошетит снаряд полезной нагрузки (CBC). Опыт (бронебойный
   снаряд, deflection 0.7, в лоб, 9 выстрелов): корабль из полных блоков - 0, из полублоков - 9, из ступенек - 9,
   повёрнутый на 90° - 2-3; полублоки на земле - 9, ступеньки - 5. Причины: (1) CBC берёт нормаль из грани формы блока
   (`hit.getDirection()`), у неполного блока снаряд, вошедший в клетку в лоб, попадает в верх/ступень формы - для CBC
   касательно; (2) попадание в блок корабля Sable приходит в координатах плота (`clip_overwrite` Sable), нормаль - в осях
   корабля, скорость - мировая. Исправление - миксины (первые в моде: `radar_fcs.mixins.json`, `[[mixins]]` в
   `neoforge.mods.toml`, MixinExtras из NeoForge): `BigCannonProjectileMixin` - в `calculateBlockPenetration` нормаль
   (`CBCUtils.getSurfaceNormalVector`) и бросок рикошета (`RandomSource.nextDouble`: -∞ - рикошет, +∞ - нет);
   `CannonProjectileMixin` - нормаль отскока в `AbstractCannonProjectile.clipAndDamage`. `compat/Ricochet`: скорость
   снаряда относительно блока (на корабле минус скорость точки, в оси плота), грань клетки блока, через которую он
   вошёл (`AABB.clip` по полному кубу), нормаль в мир (`SableCompat.dirToWorld`, иначе преобразователи CBC); угол к
   поверхности, правило `bounces`: угол ≥ `ricochetMaxAngle` (80, конфиг сервера `firing`) - нет, иначе
   r < 1 - угол / 80. Проверки CBC до броска (`projectilesCanBounce`, `canHitSurface`) - как были. Все `@WrapOperation`
   - `require = 0`: в другой версии CBC без этих мест мод грузится без правки. Тест `RicochetGameTests.ricochetOnlyAtShallowAngles`
   (стенки 1x3x3, по снаряду раз в 3 тика - с CBC Interception снаряды сталкиваются; отскочившие и прошедшие стенку
   убираются): в лоб - 0 у всех шести мишеней (корабль: полные, полублоки, ступеньки, повёрнутый на 180°; земля:
   полублоки, ступеньки), по касательной 5° - 9/9, 7/9, 8/9.
   Тест: касательные мишени - свой ряд (x 50), снаряды по одному раз в 3 тика, отскочившие и прошедшие свою стенку
   убираются. Открытый вопрос: по касательной к полублокам на земле изредка (~1 прогон из 6) не рикошетит ни один из 9
   (стенка цела, угол 5°, решение «рикошет» по журналу в удачных прогонах) - причина не найдена; у кораблей не было ни
   разу. В тесте проверяются корабли (≥ 6 из 9), полублоки на земле - только в журнал.
91. (1.3.4 - тестовая; «не починил» + 2 видео: ракета пикирует почти отвесно на летящий корабль, снаряд нагрузки
   отлетает вверх-влево и взрывается в воздухе). Воспроизвести не удалось: снаряды (фугасный с замедлителем,
   бронебойный) отвесно на палубу летящего корабля - 0 рикошетов, снаряды, появившиеся у палубы/в ней - 0, ракеты ES
   сверху на корабли из железа/досок/полублоков/люков - 0 (ракета ES первые 15 тиков после пуска сквозь блоки -
   `spawnGraceTicks`; нагрузка выходит со скоростью ракеты). CBC 5.11.7 и ES 1.5.1 - последние на Modrinth. Добавлена
   диагностика: `Ricochet.logStatus` при `ServerStartedEvent` (обработчики `radarFcs$` в классах снарядов CBC - правка
   применилась: «CBC ricochet fix active», иначе «NOT active»), конфиг `ricochetLog` - каждое решение (снаряд, блок,
   корабль, грань CBC и грань клетки, относительная скорость, угол, шанс, бросок, итог). `entryFace`: точка попадания не
   у клетки - луч через центр клетки (раньше - решение CBC). Тест `shellsFromAboveOnMovingShip`: отвесно - 0 рикошетов
   (проверяется), под 60° - в журнал; опыты с ракетами ES убраны.
92. (1.3.5 - тестовая; «0 изменений» + latest.log: правка применилась - «CBC ricochet fix active», журнал решений выключен).
   Причина найдена: это не рикошет. ES 1.2.x (у игрока 1.2.5, в тестах 1.2.2) в `RocketEntity.onImpact` ставит боевую
   часть в `hit.getLocation()` - у корабля Sable это координаты плота - со скоростью ракеты (мировой); Sable выталкивает
   сущность из плота (`EntitySubLevelUtil.kickEntity`) и поворачивает её скорость на поворот корабля, как скорость в его
   осях. Опыт: ракета (2.3, 0, 0) в лоб в стенку корабля с курсом 0° - боевая часть (2.4, 0, 0), 90° - (0, 0, -2.3),
   180° - (-2.4, 0, 0) (назад к пусковой), 45° - (1.6, 0, -1.6). На видео игрока снаряд уходил вверх-влево. В ES 1.5.1
   точка переводится в мир (`SableCompat.toWorld`) - ошибки нет. Правка: `EsRocketWarheadMixin` (`@Pseudo`, обёртка
   `ServerLevel.addFreshEntity` в `releaseProjectile`): точка выпуска в плоте - в мир (`Ricochet.warheadToWorld`: точка
   удара = точка выпуска + отступ ES назад по скорости 1 / 0.5 блока, в мир, минус отступ в мировых осях), скорость - как
   есть. Тест `rocketWarheadKeepsDirectionOnRotatedShips`: курсы 0/90/180/45° - скорость вдоль ракеты, у точки удара, при
   ударе в лоб назад не летит. Заодно: `CannonProjectileMixin` - итог `calculateBlockPenetration` любого снаряда (у CBC-AT,
   Neo Warfare, автопушек CBC свой расчёт рикошета): BOUNCE под углом >= `ricochetMaxAngle` -> STOP и `onImpact` (как
   удар без отскока); снаряд с отклонением 0 (в CBC не рикошетит никогда) - без рикошета и по правилу; каждый рикошет -
   строка в журнале (первые 30 с запуска сервера без `ricochetLog`); строка запуска - и правка боевой части ES. Тест
   `ricochetOnTurnedShips` - бронебойные в лоб в корабли с курсом 90° и 270°: 0 рикошетов (раньше проверялись только
   0° и 180° - симметричные); тесты снарядов аддонов (автопушка CBC, ракеты и тяжёлая автопушка CBC-AT, средняя
   Neo Warfare): в лоб в полублоки корабля и повёрнутый корабль - 0. Тесты рикошета: застрявший снаряд (в земле или в
   плоте корабля - служебная скорость) - не рикошет; у палубы - только отскок у самого корабля (в земле воронки от
   фугасов). Очистка кораблей тестов сначала убирает снаряды CBC: застрявший в корабле снаряд при удалении корабля
   роняет сервер в CBC (`kickEntity` -> скорость удалённого тела, «Body has been removed»).
93. (выпуск 1.3.1: «Сделай версию 1.3.1. Сделай минимальный enchanced shells 1.5.1. И ченджлог с описанием поменяй»).
   `mod_version=1.3.1` (jar тестовой 1.3.1 заменён выпуском); в `neoforge.mods.toml` - необязательная зависимость
   `cbc_enhanced_shells` `[1.5.1,)` (со старым ES игра не запустится). Правка боевой части ракеты ES 1.2.x
   (`EsRocketWarheadMixin`, п. 92) убрана - в ES 1.5 точка выпуска уже в мировых координатах; тест
   `rocketWarheadKeepsDirectionOnRotatedShips` остался (проверяет это на ES 1.5.1). Dev: `es_runtime_version=1.5.1`;
   CBC: Firepower Components 0.4.0-0.4.4 объявляет `cbc_enhanced_shells` `[1.2.2,1.3.0)` - вместе с ES 1.5.1 не
   грузится без снятия ограничения (см. ниже). Ченджлог выпуска `release/changelog_1.3.1.md` (с 1.2),
   описания CurseForge EN/RU - целеуказатель по кораблю, свои цели и ручное назначение, рикошет, ES 1.5.1+, FPC.
   Затем (снимок другой сессии игрока: в `config/fml.toml` сборки `dependencyOverrides = { cbc_firepower_components =
   ["-cbc_enhanced_shells"] }` - встроенная настройка NeoForge снимает ограничение FPC): FPC снова в dev-сборке с ES 1.5.1,
   задачи `runClient/runServer/runGameTestServer` перед запуском пишут эту строку в `run/config/fml.toml` (NeoForge
   пересохраняет её таблицей `[dependencyOverrides]` в конце файла - заменяется всё с неё; без FPC или ES - `{}`);
   тесты FPC (компактные станки) и ракет проходят вместе. В README и описаниях - этот обход вместо «не работают вместе».
94. (выпуск 1.3.1; «нужно ли менять рикошет, если проблема в другом и уже починена» - вариант 1: «ступени игра должна
   воспринимать как треугольный склон (только со стороны скоса), а полублок как полублок (не как целый блок)»; «если не
   можешь - не делай часть про ступени и полублоки» - сделано). Правило «рикошет ниже 80°, шанс 1 - угол/80» (1.3.3-1.3.5)
   убрано вместе с конфигом `ricochetMaxAngle`, запретом для снарядов аддонов и уткой `RicochetProjectile`: рикошет - по
   правилам CBC (`bounceChance` = max(база 0.33, 1 - incidence/deflection) x бонус твёрдости, при incidence > deflection -
   0; у бронебойного (0.7) - примерно до 44° к поверхности; железо CBC: твёрдость 1 - бонус 2). Мод меняет только
   поверхность: `Ricochet.surface(state, pos, loc, v)` - ступенька (`StairBlock`, FACING/HALF; угловые - как прямые)
   - треугольная призма: основание, задняя грань (FACING), 2 боковые, склон через нижний передний и верхний задний края,
   нормаль (-F + H)/√2, H - вверх (у перевёрнутой вниз); грань входа отрезка loc ± 3 по скорости - Сайрус - Бек; полублок
   (`SlabBlock`, TYPE) - его бокс (`AABB.clip`); прочие - грань клетки; промах - грань клетки. Нормаль - в те же места
   CBC, что и раньше, плюс `AddonProjectileMixin` (`@Pseudo`, 6 классов аддонов). Найдено: CBC засчитывает рикошет и
   ломает блок одним ударом (BOUNCE + blockBroken) - нормаль отскока в `clipAndDamage` считалась уже по воздуху (грань
   клетки, отскок вверх от ступеньки): удар запоминается в снаряде (`ImpactMemory`, `Ricochet.Impact`:
   блок до удара, поверхность, мировая нормаль), отскок - от запомненной (`bounceNormal`), журнал - тоже. Луч попадания
   CBC - от позиции снаряда (не центра). Тесты: `impactSurfaces` (13 лучей: полный блок, ступенька - склон
   горизонтально и сверху, задняя, снизу, бок, перевёрнутая; полублок - бок, верх, верх по касательной, верхний полублок
   снизу); `ricochetFollowsCbcOnTrueSurfaces` (в лоб 0 - корабль из полных, полублоков в бок, ступенек в заднюю стенку,
   повёрнутый на 180°, земля; касательно 5° - 9/9); `slabDeckAndStairSlope` (по верху палубы из полублоков ~6° -
   9/9 и 9/9 рикошет; почти отвесно на склон ступенек - отскок вбок (-2.6, -0.75), вверх ни одного, вбок 6/9 и 2/9);
   повёрнутые корабли и аддоны - 0 в лоб.
95. (выпуск 1.3.1; «вкладки перехват и ракеты были доступны по умолчанию, но при отсутствии нужных аддонов (interception
   и cbc enc. shells) вкладка была неактивна (серая полупрозрачная, где написано, что нужно установить недостающие
   аддоны)», «при открытии вкладки, а не всегда»; «добавь камеру с лазерным целеуказателем (камера + целеуказатель),
   работающую как целеуказатель (не даёт стрелять и управлять пушками, но даёт наводить всё через систему)»).
   Вкладки: `FcsSettingsScreen.visibleTabs` - все; `available(tab)` - «Перехват» по сводке сервера
   (`interceptAvailable`), «Ракеты» - `Mods.ENHANCED_SHELLS`; кнопка вкладки без мода - тёмно-серая, но нажимается;
   открытая вкладка без мода - её элементы (`tabWidgets`) выключены, поверх - пелена 0xD8282828 до кнопок
   «Сохранить»/«Закрыть» и по центру «Установите <мод>, чтобы включить эту вкладку» + зачем он (`lockedTab`). Снимки
   `-PfcsRocketsUi -PfcsMinimal` (без мира): `rockets_tab_*_locked`, `intercept_tab_locked` (`previewIntercept`);
   `serverLimit` без загруженного конфига - null. Камера-целеуказатель: `DesignatorCameraBlock` (блок
   `designator_camera`, тот же тип block entity камеры), крафт «камера + лазерный целеуказатель», модели - камеры с
   чёрными (в 1.4; было - оливковыми) текстурами и зелёной линзой (`designator_camera_*`, из текстур камеры мода). `manualAim` - null, огонь -
   нет; ЛКМ/колесо через монитор камер -> `CameraPayloads.Designate` (только тот, кто смотрит, у монитора) ->
   `designate`: луч от глаза камеры (`LaserDesignatorItem.trace` с пропуском своего корабля и построек своего орудия),
   назначение/снятие/исключение на всех радарных мониторах сетей камеры (своей и через передатчик на ней -
   `LinkRegistry.linkedTo`; сначала было по полю сети камеры - камера с передатчиком мониторов не находила), корабль - с
   точкой. Экран вида: зелёный прицел, цель под перекрестием и дальность, подсказка; луч - всем игрокам (`Laser` в теге
   обновления, сервер подтверждает раз в секунду, `CameraBlockEntity.clientLasers`). Список камер: вместо «Орудия» -
   неактивная «Целеуказатель». Тест `designatorCameraDesignates`.
96. (выпуск 1.4: «Проведи полное тестирование. Сделай оптимизацию без потерь качества работы. Версию сделай 1.4. Так же
   сделай обновлённое описание и ченджлог относительно 1.3»). Профиль: нагрузочная сцена `PerfGameTests.perfBigNetwork`
   (батч `perf`, без `-PfcsPerf` сразу проходит: радар-плоскость, 4 вычислителя, монитор 3x2, 8 автопушек, 2 камеры,
   40 крепких хасков, движутся и лечатся каждый тик; в журнал - средний и наибольший тик сервера с 100 по 800 тик),
   JFR - `-PfcsJfr=<файл> [-PfcsJfc=<настройки>]`, выборка 1 мс (`jfr configure --input profile
   jdk.ExecutionSample#period=1ms`). До правок: тик 4.30-4.44 мс (наибольший 48-60), мод - 22.1% выборок потока сервера,
   `TargetSensor.sense` 9.7% (из них `Track.fit` 3.6%: веса `exp` окна сглаживания считались до 4 раз на замер -
   `residualOf` для полного и короткого окна и `fitWindow`), `FcsControl.control` 4.1% (баллистика 1.4%),
   `RadarLink.callFloat`/`monitorController` - `Class.getMethod` при каждом обновлении монитора (и в каждом кадре
   `RadarMonitorRenderer`), отсутствующий метод - исключение каждый раз. Правки без изменения поведения: `Track.weights`
   (веса и `dt` окна в буферах, пересчёт только при новом замере, сбросе или другом окне; результат `fit` проверен
   побитово против старого `Track` - 20 000 случайных треков, 688 529 замеров, 0 расхождений), `RadarLink.method`
   (поиск метода по классу и имени один раз, кэш с «нет метода»), `TargetSensor.typeKey` (имя типа сущности по
   `EntityType` один раз). После: мод - 19.6% выборок, `sense` 7.9%, `fit` 2.7%; средний тик в сцене тот же в пределах
   шума (4.35-4.40 мс) - мод в нём около 1 мс. Остальное (повторная оценка одних и тех же целей каждым вычислителем,
   сборка `CompoundTag` монитора раз в 10 тиков, редстоун CBC при спуске) не менялось: заметного выигрыша без риска
   изменить поведение там нет.
97. (выпуск 1.4, версия та же; отчёт игрока: «the game will crash, then essentially chunk ban you until the bugged
   sublevel is removed», Sable 2.0.6, Aeronautics 1.3.2, мод 1.1: `Constraint validation failed: pos2 does not fall
   within the plot of the second sub-level` в `SableRotor.attach <- GunBearingBlockEntity.reattach <- tick`, перед этим
   `Failed to move block radar_fcs:gun_bearing_plate ... -> ...` в другой плот; воспроизвести вручную не смог, было 2 раза).
   Причина: Sable переносит блоки поворотной части в новый под-уровень (раскол постройки), у пластины `afterMove` ->
   `plateMoved` - подшипник брал новое место пластины, но держал старый под-уровень; шарнир Sable проверяет, что точка
   крепления в плоте своего тела (`PhysicsConstraintConfiguration.validateAnchors`), и бросает исключение. При переносе
   его ловил сам Sable («Failed to move block»), а тик подшипника звал `reattach` каждый тик без защиты - «Ticking block
   entity», сервер падал при каждой загрузке чанка. Исправление: `SableRotor.attach` - шарнир только если p2 в плоте
   поворотной части и p1 в плоте основания (или в мире вне сетки плотов), иначе null; `addConstraint` в try/catch (одна
   строка в журнал за запуск); `SableRotor.containingId`; `GunBearingBlockEntity.followPlate` - под-уровень подшипника -
   тот, в плоте которого стоит пластина (при переезде пластины и в тике без шарнира - так чинится и мир, сохранённый
   1.1 со старым под-уровнем). Тест `gunBearingFollowsPlateToAnotherSubLevel` (батч `turret_bearing_move`): подшипник с
   поворотной частью из двух блоков, пластина и блок над ней - в новый под-уровень через
   `SubLevelAssemblyHelper.assembleBlocks` по блокам плота (`SableTestSupport.splitOff`, те же `beforeMove/afterMove`);
   без исправления - те же «Failed to move block» и падение сервера «Ticking block entity», с исправлением - подшипник
   держит новый под-уровень, шарнир стоит, остаток старого цел; затем подшипнику подменяется старый под-уровень без
   шарнира (как в мире после ошибки) - через тик снова новый и шарнир. Версия осталась 1.4 (по просьбе пользователя).
98. (1.5-beta, версию не менять, пока пользователь не попросит; отзыв игрока: «нельзя назначить обычный блок
   целеуказателем, как биноклем», «в открытом мониторе нельзя приближать», «несколько станков на одном подшипнике
   курса, наклоны соединены валами, один привод: сначала работало, потом орудие начало неуправляемо танцевать, пока не
   пересобрал подшипник», «если снаряды не заряжены, когда цель взята, - не стреляет, пока не сменишь цель», «по одной
   цели не стреляет повторно: выстрел, перезарядка - и стреляет, только когда моб сдвинется»).
   - Повторный огонь: по умолчанию «сбрасывать статичные» (`dropStatic`, 20 тиков стояния) - моб, вставший, пока пушка
     перезаряжается, выпадал из целей (статус «нет целей»), огонь - только когда он снова пошёл. Цели, по которым пушки
     работают (огонь, наведение, нет заряда, пауза), передаются сенсору (`engaged`) и за остановку не сбрасываются;
     недостижимые (за стеной, вне сектора) - как раньше. Тест `bigCannonKeepsFiringAtStoppedTarget`: большая пушка без
     заряда, хаск идёт 50 тиков и встаёт, заряд на 110 тике и после выстрела - выстрелы на 113 и 154 тике; без правки -
     ни одного (статус «нет целей»).
   - «Танец»: обучение привода орудия (`GunDriveBlockEntity.learn`) меняло знак после двух наблюдений «наоборот» и после
     12 тиков упора. При запаздывании подшипника орудие после смены направления ещё доезжает по-старому - ложная смена
     знака, раскачка; у предела наклона станка CBC (цель ниже) - упор -> смена знака -> ствол вверх -> обратно (качание).
     Теперь `core/DriveResponse`: наблюдения 2 тика после смены направления выхода не учитываются; знак, подтверждённый
     8 согласными наблюдениями, меняется только после 6 несогласных подряд; упор при подтверждённом знаке - предел
     (привод туда не крутит 100 тиков или пока нужное направление не сменится, `Turret.atStop` -> «вне сектора», огонь -
     если промах в допуске); величину отклика учит только на неполном выходе (на полном её ограничивает подшипник - не
     дальше 10° от постройки - и она занижалась в 10 раз -> перерегулирование у цели). Модель в coreTest
     (`driveLearning`, прежнее обучение повторено для сравнения): запаздывание 0.35 - было 180 ложных смен знака и
     раскачка ±4°, стало 0 и 0.06°; упор -30° - было 126 смен и качание 8.8°, стало 0 и 0°. Игровой тест
     `gunBearingTurretOfThreeMountsHoldsSteady` (три станка автопушек на подшипнике, общий вал наклона, привод наклона и
     привод курса, цель обходит орудие и перескакивает, потом стоит вплотную ниже предела наклона): с прежним
     обучением - качание 6.4° и 33 смены знака у упора, с новым - 0°.
   - Найдено при проверке: Create ломает кинетический блок, у которого «мерцание» больше 128 (+5 за каждый переход
     скорости через ноль, -1 за тик), - когда через него снова идёт вращение. Смена выхода привода перестраивает сеть
     (detach/attach) - блоки за приводом дважды проходят через ноль (+10). С новым обучением выход в подходе к цели
     менялся каждый тик - станок CBC, на который прямо смотрят оба привода (тесты `gunMainMountIsAimReference`,
     `gunDrivesTurnMountByShafts`, сборка без Sable), ломался на 23 тике (в 1.4 - на грани: те же тесты проходили
     случайно). Теперь привод, выход которого идёт не в кольцо подшипника, делает мелкие поправки не чаще раза в 5 тиков
     и держит запас «мерцания» (100, остановка - 120); в кольцо подшипника (через шестерню) - сразу: шестерня у кольца
     дальше вращение не передаёт (в тесте её «мерцание» доходило до 2097 без поломки), а подшипнику нужны частые
     поправки (с ограничением - раскачка 24°). В тесте трёх станков проверяется, что все станки целы.
   - Заодно: приводы орудия догоняли движущуюся цель с отставанием ~3 тика (пропорциональное доведение): по мобу на ходу
     ошибка 1.2-2.5° - статус «наведение», огня почти не было. `Turret.drive` добавляет упреждение - сглаженную скорость
     поворота нужного направления (курс/наклон, скачок больше 6°/тик - смена цели, не скорость): ошибка 0.1-0.8°, в
     тесте 100% тиков обхода - в пределах 1°, огонь в 101 замере из 130 (было почти ни одного).
   - Целеуказатель по блоку (убрано по просьбе автора в п. 101): ЛКМ по блоку мира (не корабль, не существо, не барьер) - точка на грани (+0.05 наружу)
     назначается на мониторе (`designatePoint`, вместо цели); id «point:x,y,z» идёт вычислителям сети и ракетам
     (`NetworkTargets`), сенсор ведёт неподвижный трек `observePoint` (без радара), имя - блок под точкой и координаты;
     своих целей пушки точка не отсеивается (приказ, а не тип цели); ЛКМ в небо - снять. Под перекрестием - имя блока
     («%s - точка на блоке»). Камера-целеуказатель - так же. Тесты `laserDesignatorDesignatesBlock` (автопушка без
     радара: огонь, промах 0.00, 3 снаряда в столб за 20 тиков, в небо - снято), `networkNoseFliesToDesignatedBlock`
     (ракета программируемого носа к вершине столба - ближе 0.91).
   - Окно монитора: колесо над картой - приближение вида вдвое (до x32) к точке под курсором, только в окне (масштаб
     монитора тот же), вид не уходит за край карты монитора, на x1 - вся карта; кратность в углу карты; метки по ПКМ -
     с учётом приближения. Снимок `monitor_gui_zoom` (`DevScreenshots`).
   - Тест `briefStopIsNotStatic` перестроен: короткая остановка не сбрасывает; вставшая цель, по которой пушка работает,
     остаётся (было - сбрасывалась через 1 с стояния, это и было «стреляет только когда моб сдвинется»); огонь
     остановили («не стрелять», `toggleHold`) - стоящая цель сброшена по времени стояния.
99. (1.5-beta, отчёт игрока: Radar FCS 1.4, Create 6.0.10, Create: Radars 5.1.3, Aeronautics 1.3.3, Sable 2.0.6 -
   «подшипник орудия на уже собранной постройке (под-уровне) собирает свою часть в координатах плота, X ≈ 28 000 000,
   а не рядом с постройкой; и с пустой, и с занятой гранью; разборка тоже затронута»; игрок предлагал перевести
   позицию `transformPosition` после `kickFromContainingSubLevel`).
   - Причина - не та, что предполагал игрок: `kickFromContainingSubLevel` уже переводит позицию плот -> мир. Блоки перед
     подшипником собирает `SimAssemblyHelper.assembleFromSingleBlock` -> Sable `assembleBlocks`, а он для блоков в плоте
     другого под-уровня сам выносит новый под-уровень (поза родителя, `transformPosition`, ориентация, скорость). Наш
     `SableRotor.assemble` выносил его ещё раз - мировые координаты переводились как плотовые: под-уровень улетал на
     ~-2·10^7 (у повёрнутого родителя - в любую сторону, отсюда X ≈ 28 млн у игрока) и Sable его удалял. Теперь вынос
     вручную - только для пластины на пустой грани (она в координатах плота); с блоками - как вернул Sable. Пустая грань
     работала и раньше (в тестах ниже - B), шарнир и разборка от координат не зависели.
   - Тесты: `gunBearingAssemblesOnSubLevel` - подшипник курса с колонной собран, на колонне (в плоте) подшипник A вбок с
     блоком перед гранью и B с пустой гранью: новые части в 1.2-1.5 блока от родителя, шарниры стоят, разборка A
     возвращает блок на колонну; `gunBearingAssemblesOnRotatedShip` - то же на неподвижной палубе с курсом 45°: части у
     своих подшипников (0.4-0.7 блока) и в ориентации палубы (≤ 0.6°). Без правки: A - под-уровень удалён (на -2·10^7);
     на повёрнутой палубе - то же. Проверено и на Aeronautics 1.3.3 (NeoForge 21.1.247, как у игрока).
   - Найдено при проверке: в одном прогоне на 1.3.3 часть A повёрнутой палубы оказалась в 69 блоках - на оси шарнира
     подшипника соседнего теста. Механизм: `removeSubLevel` (команда Sable, очистка тестов) убирает поворотную часть без
     разборки - подшипник остаётся собранным и помнит место пластины в плоте; Sable отдаёт освободившийся плот следующей
     сборке, её пластина может встать в ту же клетку, и `followPlate` (1.4) принимал чужую пластину за свою - шарнир
     этого подшипника тянул чужую часть к нему. Теперь `followPlate` берёт только пластину, которая помнит этот подшипник
     (`GunBearingPlateBlockEntity.parent`; при переезде подшипника пластина получает новый адрес), а подшипник без своей
     части с чужой пластиной на месте своей - разобран. Тест `gunBearingIgnoresPlateOfAnotherBearing`: часть X удалена
     `removeSubLevel`, Y собран в тот же плот (клетка пластины та же или X получает её): без правки X захватил часть Y
     и утянул её на 7.8 блока, с правкой X разобран, часть Y у Y (0.1 блока), шарнир Y стоит.
   - Create: Radars 5.1.3 не запускается с cbcatfix 1.1.4 и FPC 0.4.4 (объявленная несовместимость) - проверка на 1.3.3
     шла с CR 5.0.1.
100. (1.5-beta, видео игрока «результат ремонта»: турель на подшипниках орудия - подшипник курса, на площадке привод
   наклона и подшипник наклона, на его части станок CBC с пушкой; собран сначала наклон, клей раздельный, ориентир -
   станок; по летающей цели верхняя часть металась туда-обратно на полной скорости, ~оборот за 0.7 с).
   - Та же постройка с шестернями прямо у приводов работает (тест `gunBearingTurretWithCbcMount`, летающая цель:
     облёт 0.6°/тик и прыжки на другую сторону - 521 из 521 тика в пределах 2°). На видео привод курса крутит шестерню
     кольца через вал, а наклон - большая шестерня. `GunDriveBlockEntity.feedsBearing` (1.5-beta) узнавал кольцо
     только по соседу на выходе (подшипник или малая шестерня вплотную) - такой привод ограничивал поправки, как
     для станка CBC (мелкие - раз в 5 тиков, запас «мерцания» 100), а при исчерпанном запасе оставлял прежний выход -
     и полный ход тоже: курс пролетал цель, разворачивался полным ходом назад; знак наклона переучивался (5 смен),
     наклон перевернулся почти на 180°. Тест `gunBearingTurretThroughShaftAndLargeCog` (в п. 101 - `...ThroughIdlerAndLargeCog`): до правки - 1 из 521 тика,
     ошибка до 177°, ход курса 7505° (нужно ~650°).
   - Create (байткод `RotationPropagator.propagateNewSource`) ломает блок с «мерцанием» > 128, только когда вращение
     приходит в блок, уже крутящийся от другого источника (так ломался станок CBC на двух приводах в 1.5-beta); в
     цепочке привод -> вал -> шестерня -> кольцо источник один - у вала «мерцание» дошло до 1131, он цел.
   - Правка: кольцо узнаётся за прямыми валами (`isShaft`: вал или вал в корпусе; шестерня в Create - тоже наследник
     вала, её не пропускать) и через большую шестерню по диагонали - такие приводы поправляют сразу. Для приводов со
     станком CBC: мелкие поправки - только пока израсходовано меньше половины запаса (остальное - на манёвр, иначе после
     прыжка цели привод полз рывками по 15° раз в 20 тиков), при исчерпанном запасе нужно назад или вдвое медленнее -
     остановка, `holdTicks` + `Turret.drive` - команда на время, которое выход продержится. Обе турели: 521 из 521 тика,
     худшая ошибка 1.1° и 1.6°, вал цел; под нагрузкой (30 тестов приводов и подшипников) - так же.
101. (1.5-beta, просьба автора: «вычисли максимальную скорость поворота мультиблочного орудия, при которой оно работает
   стабильно, и сделай её скоростью при 256 об/мин; отзывчивой на поворот; приводу орудия - выход шестерни, вал -
   питающий привод и проходящий насквозь; камеру с целеуказателем - чёрной; убрать целеуказателю наводку на блоки и
   вернуть сброс цели при ЛКМ по твёрдому блоку»).
   - Предельная скорость: замер `bearingSpeedSweep10/15/20/30` (только `-PfcsTests=speedsweep`; поле
     `GunBearingBlockEntity.maxDegPerTick` на время пакета): турель со станком CBC на подшипнике наклона на подшипнике
     курса, моторы 256 об/мин, цель облетает 1.5°/тик и прыгает на другую сторону раз в 150 тиков. Доля тиков слежения
     в пределах 1°: 5°/тик - 98%, 10 - 100%, 12 - 99.6%, 15 - 99.4-100%, 16 - 96-97%, 17 - 93-98%, 20 - 89-91%,
     25 - 72%, 30 - 56-68% (доворот до 107 тиков), 40-77 - 31-46%. Сервопривод шарнира сам по себе держит ~12.6°/тик
     (OMEGA 40, MAX_LEAD 10); выше 15 - перелёты после прыжков. Выбрано 15°/тик (300°/с) при 256 об/мин на кольце,
     меньше - пропорционально (раньше `convertToAngular`: 256 об/мин = 76.8°/тик, орудие с прыжками не держало цель).
     Секвенсорный редуктор - по-прежнему точный угол вала. Отклик: поворот начинается на следующем тике после прыжка
     цели; `DRIVE_TICKS` = 3 оставлен (задержка контура ~2 тика - меньше раскачивает).
   - Привод с выходной шестернёй (только с Simulated/Aeronautics: `ExtraKinetics` - их API): `compat/sim/GunDriveCogBlock`
     (`ExtraKineticsBlock`, конфигурация шестерни - ось FACING, без вала по оси) и `GunDriveCogBlockEntity` (основная
     кинетика - вал насквозь, модификатор 1 на обе стороны; `OutputCog` на `ExtraBlockPos` - `propagateRotationTo`
     вала к шестерне = выход, обратно 1/выход, выход 0 - разрыв; нагрузка 0). Смена выхода: шестерня сбрасывается
     (`removeSource` + `attachKinetics`), её соседи с источником в приводе - `propagateMissingSource` (рефлексия
     `RotationPropagator`); `ExtraBlockPos` равен позиции привода, и обычный `detachKinetics` шестерни сбросил бы вал
     питания - теперь вал питания крутится ровно (тест `gunDriveShaftPassesThroughCogOutputs`: вал 256 об/мин,
     «мерцание» 0 при смене выхода; шестерня = -вход x выход: -25.6, 64, -192, 0, -256, -128). Ограничение поправок для
     станков CBC - обход сети от шестерни: станок CBC в подсети выхода - ограничивать, иначе (кольцо, шестерни) -
     поправки сразу. Без Simulated - прежний привод (вход сзади, выход спереди): реестр выбирает класс при запуске.
   - Вид: модели `gun_drive_{yaw,pitch}` - латунные плиты сверху и снизу (торцы - коробка передач, стороны - латунный
     корпус), на плитах полоса-табличка `gun_drive_strip_{yaw,pitch}` (◄═► / ▲▼), 4 угловые стойки, середина открыта -
     видна шестерня; рендер - вал насквозь (2 полувала со скоростью входа) + `SHAFTLESS_COGWHEEL` со скоростью шестерни
     (в Ponder выход никто не задаёт - шестерня крутится как при полном выходе).
   - Тесты переведены на новую схему: хелпер `FcsGameTests.gunDrive` (с Simulated на месте старого привода шестерня,
     привод рядом, мотор за ним; без - как было), турели на подшипниках - приводы вплотную к кольцам, моторы 256 об/мин;
     вариант «как на видео» - промежуточная шестерня у кольца курса и большая шестерня наклона
     (`gunBearingTurretThroughIdlerAndLargeCog`): 521 из 521 тика в пределах 2°, ход курса 649°. Ponder: `swivel_turret`
     (приводы у колец) и новая сцена `gun_drive_cog` (с Aeronautics вместо `gun_drive`).
   - Полная матрица выявила (моды топлива, NeoForge 21.1.230; повторялось и отдельно): турель из трёх станков после
     прыжка цели наводила наклон ~300 тиков (0.1°/тик). Привод наклона за 20 тиков до прыжка сделал ~9 смен выхода:
     мелкие толчки с места и развороты на малом ходу (±0.005-0.01) не попадали под правило «мелкие поправки - раз в
     5 тиков и из первой половины запаса» (оно было только для поправок в ту же сторону) и съели запас «мерцания» -
     на манёвр его не осталось (`holdTicks` 26). Теперь правило - для любой смены выхода меньше 0.1, кроме остановки:
     1440 из 1440 тиков в пределах 1°, у упора качание 0.
   - Постройки 1.4 с Aeronautics, где привод касался станка CBC валом, нужно перестроить: вал питания проходит в
     станок напрямую. Шестерня на валу станка, привод рядом.
   - Камера-целеуказатель: серые пиксели корпуса затемнены x0.7 (ср. цвет ~30) - в игре чёрная, линза зелёная;
     `docs/designator_camera.png` переснят (был оливковый).
   - Целеуказатель: назначение блока (п. 98) убрано - `Aim` снова без точки на земле, ЛКМ мимо цели (по блоку, в
     небо) снимает назначение; монитор, вычислитель, `TargetSensor`, `NetworkTargets`, `FcsControl` - как до 1.5-beta;
     тексты подсказки, всплывающей подсказки и Ponder - «ЛКМ по твёрдому блоку или в воздух - снять назначение».
     Тест `laserDesignatorDesignates`: ЛКМ по полу снимает назначение, по цели - назначает, в небо - снимает.
102. (Выпуск 1.5; просьбы автора: «сделай физический хитбокс привода чуть меньше, чтобы не мешал вращению
   конструкции», «проверь, почему пушку задирает при необходимости резко повернуться далеко», «сделай 1.5», «не меняя
   версию, поменяй перехват, чтобы при возможности разные пушки атаковали разные снаряды, а не один - тестировал через
   shell holder и 20 миномётных камней»).
   - Хитбокс привода: `GunDriveBlock.getCollisionShape` - бокс 1..15 px (на пиксель меньше с каждой стороны), рамка
     выделения и опора (`getBlockSupportShape`) - полный блок. Sable (`RapierVoxelColliderBakery`) берёт коллайдер блока
     из `BlockSubLevelCollisionShape` или `getCollisionShape` с `SableCollisionContext`. Замер `bearingSpeedSweep15`:
     отклонение сервопривода 6.4 -> 4.3°, слежение в пределах 1° - 65% -> 88% (грань привода курса на уровне низа
     поворотной площадки тёрлась об её угол на повороте).
   - Задирание: в замере (турель со станком CBC на подшипнике наклона на подшипнике курса, цель прыгает на другую
     сторону) угол подшипника наклона отставал от цели сервопривода на 4-6°, ствол поднимало выше нужного на 2-6°
     после резкого разворота курса: площадка разгоняется и тормозит, мягкий наклон на ней отклоняется. Мотор шарнира
     Sable (`setMotor(ось, цель, k, c, false, 0)`; последние - ограничение силы) получает только цель по положению, и
     отставание на ходу в разы больше расчётного (критически демпфированный PD с упреждением по скорости). Частота
     сервопривода 160 для всех подшипников: отклонение 0.2°, но ломала другие турели (`gunBearingTurretWithCbcMount` -
     486 из 521, ошибка до 66°; после повторной сборки - «вне сектора»). Только для подшипника на поворотной части
     другого подшипника орудия (`onAnotherBearing`, `OMEGA_NESTED` = 160): отклонение 1.6-2.0°, ствол выше нужного не
     больше 2.4°, слежение 96%; 30 тестов подшипников и турелей - все, турели 521 из 521. Замеры частоты -
     `-PfcsServoOmega`, `-PfcsServoNested`, `-PfcsServoLead`; лог прыжков `speed_sweep jump +N` в `speedSweep`.
   - Перехват по разным пушкам: `fcs/InterceptSpread`. Каждая пушка выбирала цель сама (`TargetPicker`), и по залпу все
     брали самый опасный снаряд. Теперь пушка, первой взявшая снаряд, держит его (удержание с тика взятия,
     подтверждается каждый тик, живёт 2 тика без подтверждения; общее для всех вычислителей, ключ - измерение и
     позиция пушки); другие пушки при выборе ставят вперёд первый по своему порядку свободный снаряд того же уровня
     приоритета; из двух пушек, взявших снаряд в один тик, уходит пушка с большей позицией; свободных нет - стреляют
     по лучшему; назначенная с монитора цель не перераспределяется; ручное наведение с камеры удержаний не ставит.
     Тест `interceptSpreadsGunsOverSalvo`: 6 миномётных камней разом, 3 автопушки на одном вычислителе - сразу 3
     разных камня, все 6 сбиты за ~20 тиков; без распределения все три целились в один камень, 0 сбито, 6 упало.
   - Версия 1.5: `mod_version`, ченджлог `release/changelog_1.5.md` (от 1.4, без назначения блоков - его в 1.4 не было),
     описания CurseForge - «Новое в 1.5» и «Из 1.3 и 1.4».
   - Плавающий `bigCannonKeepsFiringAtStoppedTarget` (повторный выстрел по остановившейся цели): причина задержки огня
     (`MountState.holdReason`) - «miss» при промахе, показанном как 0.000000. У большой пушки допуск 0 (габарит цели
     уже сжат), путь снаряда точно по краю сжатого габарита давал промах ~1e-9, а ошибка наводки 0.025-0.05° меньше
     зоны нечувствительности станка (0.1°) - пушка вечно «наводилась». Сравнение промаха - с запасом 1e-4 блока
     (`FcsControl.MISS_EPS`): 6 из 6 запусков, второй выстрел сразу после перезарядки.

103. (1.5, автор: «не связанные в одну систему вычислители не должны быть связаны никаким образом; добавь вычислителям
   приоритет в одной сети от 1 до 99, управлять системой будет вычислитель с максимальным приоритетом; первый
   подключённый к системе - 1, последующие на 1 больше; чем меньше значение, тем главнее»).
   - Перехват: удержания снарядов (`InterceptSpread`) - по системам вычислителя (`scopes`: его радарные сети и
     псевдо-UUID самого вычислителя - пушки одного вычислителя всегда одна система). Тест
     `interceptSpreadStaysInsideNetwork`: две батареи в разных сетях по 3 камням - обе пушки все 18 тиков на одном
     камне (каждая по своему порядку); `interceptSpreadsGunsOverSalvo` (одна система) - по-прежнему 3 разных камня.
   - Приоритет: `FireControlBlockEntity.netPriority` (NBT `NetPriority`, `NetPriorityManual`, `PriorityNets`, в теге
     обновления - экрану). `updateNetworkPriority` при поиске аппаратуры: сети вычислителя (`LinkRegistry.networksOf`),
     не назначен или (не задан игроком и) появилась новая сеть - номер = наибольший у вычислителей этих сетей + 1
     (до 99). Главный - наименьший `rank` (номер; без питания +1000; не назначен - 100), при равных - меньшая позиция.
   - Что делает главный: `MountClaims.claim(..., rank, ...)` - станок берёт вычислитель с лучшим рангом, даже если
     другой взял его раньше; запасной видит «другой вычислитель», а когда главный перестаёт подтверждать захват
     (питание, убран) - через EXPIRE 60 тиков берёт станок сам. Цель сети (`NetworkTargets.of` - вычислители по рангу),
     настройки залпа (`RocketSalvo.settings` = `NetworkTargets.master`), мост автопилота (`rankedComputers`: «свой-чужой»
     и цель) - от главного.
   - Экран: вкладка «Состояние» - поле «Приоритет в сети (1 — главный)» 1..99 (не в сети - «—»), сохраняется кнопкой
     «Сохранить» только если изменено (`FcsSettingsPayload.PRIORITY_KEY` рядом с настройками). Сводка и очки инженера:
     «Приоритет в сети N — главный / запасной».
   - Тест `computerPriorityPicksMasterInNetwork`: первый вычислитель - 1 и главный (станок: огонь), подключённый через
     30 тиков - 2 и запасной (станок: «другой вычислитель»); первому игрок ставит 5 - главным становится второй, станок
     переходит к нему, номер 5 не переназначается.
104. (1.5, баг от автора: «при настройке сброса движущихся целей после выстрелов пушки в принципе не стреляют в
   снаряды - исправь и заодно проверь остальные настройки»).
   - Причина: `EngageSettings.motionAllowed` - фильтр движения в `TargetSensor` (`classify`); снаряд и ракета летят
     всегда, «Сбрасывать движущиеся» убирал их все. Теперь `Track.Kind.PROJECTILE` по движению не сбрасывается
     (статичные тоже), что перехватывать - вкладка «Перехват». coreTest: снаряд проходит при dropMoving и dropStatic.
   - Проверка настроек на перехвате: `InterceptGameTests.salvoWithSettings` - автопушка, 4 болванки по очереди, у пушки
     только снаряды; для каждой настройки свой тест `interceptSetting*`. До правки: «сбрасывать движущиеся» - 0
     выстрелов, 4 упали; после: 4 из 4 сбиты. Сбивают 4 из 4 и при: сбросе статичных выключенном, сбросе после 3
     выстрелов, переключении после 2 выстрелов / через 0.5 с / при остановке, без перехода на более важную, «дальняя
     первой» без «раньше долетит», одиночных с паузой, очередях по 3, «все чужие». Не стреляют (как и должно): снаряды
     выключены, болванка в чёрном списке, окно скорости снарядов от 500 м/с, у пушки свои цели без снарядов.
   - Найдено: корабли Sable, сохранённые в тестовом мире прошлыми прогонами, появляются, когда площадка теста загружает
     их чанки, и становятся целью (так падали и `headOnTarget`, `bronzeRotary3` с «targets=2»). В проверке настроек у
     пушки только снаряды.
   - Мобы: `SettingsGameTests.dropMovingSkipsMovingMob` - идущий хаск не берётся (0 тиков, 0 попаданий), стоящий - 68
     попаданий. Прочие настройки для мобов уже были в тестах (очереди, одиночные, окно скорости, свои цели пушек,
     выключенный тип, статичные, сброс после выстрелов и по пушкам, дальняя первой, короткая остановка, переключение
     после выстрелов, белый и чёрный списки); переключение через время и при остановке, без перехода по приоритету - в
     coreTest.
105. (1.5, автор: «сброс после выстрелов: пушка берёт цель, стреляет нужное количество раз, переключается на следующую,
   но цель, по которой вёлся огонь, не перестаёт быть целью, а получает наименьший приоритет в своей группе (по типу:
   снаряд, моб, корабль и т. п.)»).
   - `FireControlBlockEntity.onShotAt(gun, id, now)`: сделав свои N выстрелов, орудие (`gun` - ведущий станок орудия)
     понижает цель у себя - `gun.pick.demote(id, now)`, счёт по ней заново. Сброшенных целей больше нет
     (`dropped`/`MountState.dropped`/`isDropped` убраны): цель остаётся в сенсоре, у других орудий и для ракет.
   - `TargetPicker.order`: понижённую текущую цель не удерживать; понижённые цели ставятся перед первой целью более
     низкого уровня (оставленные правилом переключения - в хвосте - не в счёт), среди понижённых - понижённые раньше
     первыми (обход по кругу); понижение живёт `DEMOTE_MEMORY` 1200 тиков; сохранение настроек - `clearDemoted` всем
     пушкам. Назначенная с монитора - по-прежнему первая.
   - coreTest: «BAC» после понижения A, «ABC» после понижения A и B (выше корабля C более низкого уровня), снова A -
     «BAC», единственная цель - к ней, после сохранения настроек - «ABC».
   - Игровые тесты: `targetDemotedAfterShots` (2 хаска, N = 3: 31 смена за 380 тиков, по 2-4 выстрела у дульного
     среза между сменами, попаданий 38/38, обе остаются целями), `dropAfterShotsPerGun` (одна цель, 2 пушки, N = 5:
     обе вернулись к ней - по 64 выстрела, цель не сброшена), `demotedTargetStaysAboveLowerGroups` (2 хаска уровня 4 и
     лодка уровня 1, N = 3: пушка ходит между хасками, лодку - ни разу, хотя она цель), `interceptSettingDropAfterShots`
     - 4 из 4 болванок.
   - Полная матрица после правки: падения со «лишней» целью «ship-xxxx» (`targetDemotedAfterShots` - пушка весь тест на
     корабле: у кораблей уровень выше мобов, огонь закрыт рельефом; `shellsFromOwnZoneAreFriendly`,
     `interceptsFastCrossingShells`) - корабли Sable прошлых прогонов из `run/world/sublevels` (мир тестов общий,
     3.8 ГБ накопилось). `build.gradle`: перед `runGameTestServer` `run/world/sublevels` удаляется
     (`-PfcsKeepSublevels` - оставить).
   - Автор: «сделай приоритеты общими для всех пушек». Понижения - одна карта на вычислитель
     (`FireControlBlockEntity.demoted`, `TargetPicker.State.shareDemoted` у каждой пушки в начале её хода): орудие,
     сделав свои N выстрелов, понижает цель для всех пушек вычислителя, счёт по ней у всех заново; пушки на этой цели
     уходят на следующую (понижённую не удерживать). Тест `demotionSharedByAllGuns`: 2 пушки (вторая подключается
     через 57 тиков - свой счёт у неё шёл бы не в такт), 2 хаска, N = 3 - на одной цели 306 из 321 тика, 33 смены; при
     своих понижениях у каждой пушки - 187 из 322 (тест падает).
106. (1.5, автор: «сделай настройки сброса для каждого типа целей»).
   - `EngageSettings`: `dropStatic`, `staticTicks`, `dropMoving`, `dropAfterShots` - массивы по `Category` (как
     `enabled`/`level`/окно скорости). По умолчанию стоящие сбрасываются у всех типов, кроме кораблей (прежнее
     исключение кораблей - теперь просто значение по умолчанию, игрок может включить и им); `motionAllowed` и
     `isStatic` - по типу цели; снаряды и ракеты по движению не сбрасываются (`sanitize` держит их сброс стоящих и
     движущихся выключенным), у них только «после выстрелов». Сеттеры «для всех типов» (`setDropStatic` - кроме
     кораблей и снарядов, `setDropMoving` - кроме снарядов, `setDropAfterShots`, `setStaticTicks`) - для переноса старых
     настроек и тестов. `dropAfterShots(Track)` - N по типу цели; `FireControlBlockEntity.onShotAt` берёт тип из
     сенсора (неизвестный трек - без понижения).
   - `SettingsNbt`: новые ключи `DropStaticT` (байты), `StaticTicksT`, `DropMovingT` (байты), `DropShotsT`; без них -
     старые `DropStatic`/`StaticTicks`/`DropMoving`/`DropShots` на все типы (корабли статичными - нет, как было).
   - Экран, вкладка «Сброс» - таблица: строка на тип (тип, сброс стоящих ☑/☐, время стояния, сброс движущихся,
     после выстрелов; снарядам и ракетам - только последний столбец), подсказки столбцов - на кнопках, общая подсказка
     короче.
   - coreTest: мобы - сброс движущихся, сущности - стоящих со своим временем стояния; корабли по умолчанию не
     сбрасываются; `dropAfterShots(Track)` по типу; копия - свои массивы; `sanitize` снимает сброс стоящих у снарядов.
   - Игровые тесты: `dropStaticPerTypeKeepsEntities` / `dropStaticPerTypeKeepsMobs` (стоящие хаск и лодка одного
     уровня: сбрасываются стоящие одного типа - пушка берёт только цель другого, сброшенная не попадает в цели),
     `dropSettingsNbtPerTypeAndMigration` (старые ключи на все типы, новые - по типам).
107. (1.5, автор: «камеры в непрогруженных чанках не работают: пусть в пассивном состоянии ничего не делают, а при просмотре
   через неё грузят как игрок (дальность отрисовки сервера); если нужно - анимация загрузки»; и визуальные баги Ponder).
   - Монитор камер видел только загруженные камеры (`LinkRegistry` - участники загруженных линков). `link/CameraIndex`
     (SavedData) помнит камеры измерения; список монитора - загруженные + выгруженные камеры его сетей.
   - Просмотр дальней камеры - `link/CameraViews` + миксины `ChunkMapCameraMixin`, `TrackedEntityCameraMixin`: тикет и
     отслеживание чанков игрока - от глаза камеры (загрузка и симуляция на дальность прорисовки и симуляции, отправка
     игроку, центр кэша чанков клиента), сущности - по расстоянию от камеры; тело - регион-тикет радиуса 2 с симуляцией;
     мобы у камеры не исчезают (`MobDespawnEvent`). Камера, через которую не смотрят, ничего не грузит.
   - Клиент: `LevelRendererCameraMixin` - область отрисовки у камеры (без неё у дальней камеры - только небо: 0 секций);
     экран загрузки с точками по кругу и полосой (5x5 чанков вокруг камеры; при выходе - «Возвращение…» вокруг игрока).
   - Найдено при проверке: неподвижный моб в чанке, дошедшем до игрока позже, не привязывался к нему (ванилла
     пересчитывает только при шаге игрока) - раз в 10 тиков `chunkSource.move`.
   - Проверка - `-PfcsFarCamera`: камера за 1200 блоков не загружена, в списке монитора есть; при просмотре чанк
     загружен, центр отслеживания игрока - чанк камеры, чанк у клиента, зомби виден клиенту и жив, отрисовано 195
     секций, на снимке - золото и столб у камеры; после выхода центр - снова чанк игрока.
   - Ponder: стена монитора в сцене была отдельными пустыми экранами «нет радара» (в Ponder нет сервера) - тег `Screen`
     задаёт стену 3x2 и картинку (отметки, радар с лучом, транспондер); слой карты в Ponder пишет глубину
     (`MapCanvas.SCREEN_PONDER`: блоки там рисуются после блок-сущностей и затирали карту), слои карты - по глубине
     (`MapCanvas.layer`), луч - по времени отрисовки (`AnimationTickHolder`); сцена крупнее и лицом к зрителю. В сцене
     ракет - фюзеляжи ES вместо пороховых зарядов CBC, в тексте - «фюзеляжи», у тепловой головки - типы целей без
     снарядов и ракет (как на экране носа). Цель целеуказателя - варден вместо сена. Снимки Ponder - все 16 сцен.
   - Визуальная проверка итога (снимки ru/en): подсказка монитора камер на 4 строках наезжала на рамку - теперь от
     низа окна по числу строк; в окне радарного монитора с приближением подписи и значки у края вылезали за рамку карты -
     карта рисуется с обрезкой по рамке (`enableScissor`).
   - Краш у игрока с Sodium 0.8.13: Sodium заменяет `LevelRenderer.setupRender` (@Overwrite), а
     `LevelRendererCameraMixin` внедрялся в него - Mixin запрещает внедрение в метод, заменённый другим модом, игра падала
     при запуске (`defaultRequire: 0` не спасает). Плагин `mixin/FcsMixinPlugin` не применяет этот миксин при Sodium,
     Embeddium, Rubidium. Проверка `-PfcsFarCamera` с Sodium 0.8.13 - запуск без краша, у дальней камеры видна
     территория (175 секций Sodium); без Sodium - миксин работает (195 секций).
   - У игрока дальняя камера показывала только ~3x3 чанка: мод Better FPS - Render Distance (betterfpsdist 6.1) при
     Sodium прячет секции дальше своей дальности от тела игрока (`Minecraft.player`, его миксин `OcclusionCuller`), а не
     от камеры. `mixin/client/BetterFpsDistCameraMixin` (@Pseudo): пока смотрим через камеру, его `adjustedDistance`
     считает от глаза камеры. Проверка `-PfcsFarCamera` с модами игрока (Sodium 0.8.13, Lithium, ModernFix, Chunk
     Sending + Cupboard, betterfpsdist): без правки у камеры нет земли, с правкой - видна до горизонта; чанков у клиента
     вокруг камеры 505 из 529 (Chunk Sending, Lithium и ModernFix загрузку не ограничивают).
108. (1.6-test, автор: «добавь 2 вид привода орудия: получает вращение с 1 стороны а выдаёт нужное с другой (как старый).
     Его сделай как 2 вариацию, а создание через перекрафт 2 вариации (цикл крафтов как у угловых передач)».) Версия
     `1.6-test`. `block/GunDriveInlineBlock` (`gun_drive_inline`, «Привод орудия (выход валом)» / «Gun Drive (Shaft
     Output)») - наследник `GunDriveBlock` со своим типом блока-сущности `GUN_DRIVE_INLINE_BE` и прежним
     `GunDriveBlockEntity` (вход сзади, выход спереди, выход - вал; та же логика наводки, что у привода без Aeronautics).
     Модели - закрытый корпус привода 1.4 (`gun_drive_inline_{yaw,pitch}`), рендер - `GunDriveRenderer` (два полувала).
     Перекрафт: бесформенные рецепты из одного блока `gun_drive` -> `gun_drive_inline` -> `gun_drive` (условие
     `neoforge:mod_loaded simulated`: без Aeronautics основной привод и так с выходом валом). Во вкладке и в теге Ponder -
     только с Aeronautics. Ponder - сцена привода `gunDrive` по схематике `gun_drive_inline`. Тесты:
     `gunDriveInlineTurnsMountByShafts` (два привода с выходом валом на валах автопушки - 3 попадания),
     `gunDriveVariantsCycleByCrafting` (рецепты в обе стороны; без Aeronautics рецептов нет) - проходят со всеми
     аддонами и в минимальной сборке.
109. (1.6-test, автор: «сделай вычислитель не обязательным для управления пушками через камеру. Тестовая схема: 1
     кастомное орудие, 1 станок cbc, монитор камер, камера. Так-же должна быть возможность без вычислителя задать камере
     орудия которыми она управляет».) Встроенный вычислитель камеры - `FireControlBlockEntity.headless` (тот же код
     наведения и огня, без блока, питания, радаров и автоприцела): пока через камеру смотрят и в её сетях нет вычислителя,
     камера ведёт орудия сети по взгляду и стреляет по ЛКМ; не назначенные камере орудия не трогает; конец просмотра -
     станки отпущены. Есть в сети вычислитель - всё как раньше (он ведёт орудия по камере). Ранг встроенного - после
     всех вычислителей; отпускает станок, только если тот ещё за ним. Список орудий монитора камер - и без вычислителя
     (`scanGuns`); текст пустого списка - «В сети этого монитора нет пушек и орудий». Тест
     `cameraControlsGunsWithoutComputer` (станок CBC на приводах орудия + станок CBC с контроллерами наводки, монитор камер,
     камера, вычислителя нет): оба на камере, ЛКМ - спуск обоих зажат, 4 попадания, список орудий - оба, камере назначен
     один - второй отпущен, конец просмотра - встроенный вычислитель убран. Тесты камер (12) - со всеми аддонами и в
     минимальной сборке.
110. (1.6-test, автор: «1) Дай возможность собрать-разобрать станок cbc через подключённый к нему передатчик радарной или
     орудийной сети. 2) Сделай приводу орудия настройку выдаваемой скорости и возможность реверса выдаваемого
     вращения».) 1) ПКМ пустой рукой по радарному или орудийному передатчику на станке CBC - собрать/разобрать пушку
     (`MountHolds.toggle`); разобранную так вычислитель и камера без вычислителя сами не собирают (удержание в SavedData,
     снимается сборкой передатчиком или кнопкой «Собрать пушки»); сводка сети у такого передатчика - в очках инженера;
     подсказки передатчиков и текст сцены Ponder «радарная сеть» дополнены. 2) Третий значок на боковой грани привода
     (`DriveSpeedBehaviour`, как скорость творческого мотора: доска «Прямо»/«Реверс», 1-100 %): вычислитель задаёт выход
     только в пределах доли, реверс крутит выход в обратную сторону, выученный отклик переворачивается вместе с ним
     (`DriveResponse.invert`); пределы поворота на приводе сдвинуты, чтобы значки не перекрывались; очки инженера -
     «Скорость выхода: ⟲50%»; текст сцен Ponder привода дополнен. Тесты `linksAssembleAndDisassembleMount`,
     `gunDriveSpeedLimitAndReverse` (выход не выше 50 %, после переключения реверса и переноса цели - ещё 3 попадания) -
     со всеми аддонами и в минимальной сборке. Положение значков на грани вживую не проверено.
111. (1.6-test, автор: «Добавь мост сети который будет объединять 2 разные радарные сети».) Блок «Мост сети» / «Network
     Bridge» (`network_bridge`, рецепт: электронная лампа, 2 радарных передатчика, латунный корпус): передатчики разных
     радарных сетей на его гранях объединяют эти сети - `LinkRegistry.networksOf`/`members` отдают объединённую сеть
     (мосты цепочкой тоже), поэтому вычислители, мониторы, камеры, приоритет вычислителей, перехват и стыковка работают
     с ней без отдельных правок; лимит передатчиков - у каждой сети свой (мост занимает по передатчику в каждой); мост
     работает, пока загружен его чанк. ПКМ и очки инженера - сколько сетей объединено. Тест
     `networkBridgeJoinsTwoNetworks` (вычислитель и камера в сети A, станок и монитор камер в сети B: без моста раздельно,
     с мостом - вычислитель берёт станок, монитор видит камеру, лимит у каждой сети свой; мост сломан - снова раздельно);
     тесты сетей, камер, приоритета, стыковки, памяти, мониторов (39) - со всеми аддонами, 36 - в минимальной сборке.
112. (1.6-test, автор: «При заходе в камеру у меня снимается управление печатной машинкой из этого мода [Wire Mod 1.2]».)
     Причина - в Wire Mod: `ConsoleClient.onClientTick` отключает машинку, как только открыт любой экран, а вход в камеру
     идёт через экран списка камер монитора. `mixin/client/WireCompatMixin` (@Pseudo, без мода не применяется):
     для этой проверки экраны монитора камер (список и выбор орудий) не считаются - машинка остаётся включённой в
     списке, в камере и после выхода; клавиши на наших экранах машинка не перехватывает (её `capturing()` экран видит);
     обычный экран (чат) её по-прежнему отключает. Клиентский сценарий `-PfcsWire` с Wire Mod 1.2: с миксином - машинка
     включена на всех шагах, без него - отключается на списке камер (как у автора).
     Дополнение: jar с миксином в класс Wire Mod (`WireTypewriterMixin`, затем переименованный `WireCompatMixin`) Windows
     Defender удалял как `Trojan:Script/Ulthar.A!ml` (эвристика; сборки 1.6-test до него и 1.5 - без срабатывания, проверил
     автор). Миксин убран: в `CameraClient` первый обработчик конца клиентского тика (HIGHEST) прячет наш экран монитора
     камер, последний (LOWEST) возвращает - машинка его не видит; только с модом `wiremod`, без упоминания его классов.
     Сценарий `-PfcsWire`: машинка включена на списке камер (снимок `wire_list` - список на экране), в камере и после.
     Автор - разработчик Wire Mod: правильная правка - в нём (при открытом экране приостанавливать перехват, а не
     отключать машинку), после неё обход убрать.
113. (автор: «Сделай 1.6 и ченджлог к ней. Делай из 1.6 test где добавил мост».) Версия `1.6`: код - как в сборке
     1.6-test с мостом сети (`11e62aa`): второй вариант привода, камера без вычислителя, сборка станка передатчиком,
     скорость и реверс привода, мост сети. Совместимость с печатной машинкой Wire Mod в 1.6 не входит (миксин - ложное
     срабатывание Windows Defender, обход без миксина убран из `CameraClient`; автор правит сам Wire Mod), сценарий
     проверки `-PfcsWire` остался. Ченджлог `release/changelog_1.6.md` относительно 1.5 (`changelog_1.6-test.md` убран).
114. (1.7-test, автор: «добавь управляемому носу ракеты настраиваемое время до активации наведения (только для того,
     что-бы ракета из шахты взлетала прямо а не в стенку разворачивалась)».) Версия `1.7-test`. Программируемый нос:
     «Наведение через» 1-15 с (`NetNoseBlockEntity.guideDelay`, по умолчанию 1 с - как раньше: ракета ES и так не
     доворачивает первые 20 тиков), в окне носа - поле с колесом мыши (шаг 0.1 с, с Shift - 1 с), в очках инженера, в
     предмете, схематике и копировании; до задержки `RocketGuidance.steer` не ставит ракете ориентир - она летит прямо по
     направлению пуска (под тягой без гравитации). Протокол пакетов - "3" (OpenNet/SaveNet с задержкой). Тест
     `networkNoseGuidanceDelayClearsSilo`: ракета в шахте вверх (3 заряда - больше ES не берёт), цель сбоку и выше,
     задержка 1.4 с - 48 блоков строго вверх (отклонение 0.00), наведение с 29-го тика, попадание. Наблюдение: долгая
     задержка (2 с) разгоняет ракету до ~4 бл/тик, при пределе доворота 6.4°/тик радиус - ~40 блоков, близкую цель она
     облетает. Тесты ракет, носов, копирования и жидкостного заряда (22) прошли; тесты ракет CBC-AT без cbcatfix (новый
     контейнер, jar'ов CurseForge нет) не запускались.
115. (автор: «Сделай 1.7, если это не сложно в ней пофикси баг с приклеиванием к вращателю радара любых блоков, и
     ченджлог к ней»; затем «прогони полную матрицу».) Версия `1.7` = 1.7-test (задержка наведения программируемого носа)
     + исправление прилипания. «Вращатель радара» - радарный подшипник Create Radars («Вращатель антенны радара»). Рамки
     (`AbstractRadarFrame`) и приёмник (`RadarReceiverBlock`) Create Radars - `isStickyBlock` = true без своего `canStickTo`
     (по умолчанию NeoForge - липнут ко всему); у датчика сонара - только к сонарам. На Create Radars 5.0.1/5.1.3 сам
     радарный подшипник берёт только детали антенны (`RadarContraption.movementAllowed`), а на 0.4.9.4 - всё прилипшее
     (тест `LinkGameTests.radarDishDoesNotGlueNeighbours` найден полной матрицей: камень у приёмника и булыжник у тарелки
     уезжали с антенной); на механическом подшипнике Create прилипал любой блок и на 5.0.1 (контроль теста
     `radarLinkDoesNotStickToDish` - наблюдатель уезжал). Исправление - `mixin/RadarDishStickMixin` (@Pseudo, добавляет
     рамкам и приёмнику `canStickTo`: только детали антенны - `compat/RadarDishParts`); суперклей - как раньше. Тесты:
     `radarDishDoesNotGlueNeighbours` (0.4.9.4, 5.0.1, 5.1.3 - антенна собирается, соседи на месте),
     `radarLinkDoesNotStickToDish` (теперь и наблюдатель остаётся). Полная матрица 1.7: см. `test-status.md`.
     **Исправление прилипания убрано - п. 117.**
116. (автор: «Проведи стресс тест всех частей мода, особенно сборного орудия. Максимально попытайся что-то сломать и
     если сможешь почини».) Версия та же (`1.7`). Новый класс `StressGameTests` (свои партии `stress_*`), найдено и
     исправлено:
     - **Орудие на валах «ползло» после бурного манёвра** (`stressShaftTurretChaos`: цель скачет каждый тик, встаёт над
       стволом, в саму пушку, за 600 блоков; приводы курса и наклона перепутаны; 25 сборок-разборок станка передатчиком;
       у привода отняли мотор; вычислитель заменили). Запас «мерцания» привода исчерпан: привод трогался на тик и тут же
       останавливался (вычислитель пересчитывал команду на выросшее `holdTicks` и просил «вдвое медленнее» - правило
       останова), и орудие доворачивало минутами. Теперь при скудном запасе (`GunDriveBlockEntity.tight`) - режим
       `Turret.coast`: тронуться не меньше `MIN_START`, катиться без поправок, остановиться у цели (с учётом хода цели).
     - **Мотор развернули - привод переучивался, а у цели позади качался на месте.** Отклик учился по модулю входа; при
       развороте мотора знак становился неверным, а если цель почти позади, кратчайший путь менял сторону каждый тик -
       наблюдения после смены направления не учитываются, знак не переучивался (300 тиков ошибка ~170°). Теперь
       `followInputDirection` (знак скорости входа, NBT `InputSign`) переворачивает выученный знак сразу, как реверс; у
       курса без пределов - гистерезис у 180° (`Turret.WRAP_KEEP` = 150°: привод, уже крутящий в одну сторону, её не
       меняет).
     - **Вычислитель наводился на собственную поворотную часть** после пересборки подшипника (`stressBearingTurretChaos`:
       курс разобрали с собранным наклоном на нём, 20 щелчков ПКМ подряд). Трек удалённой постройки жил ещё до 2 с, а
       её id уже не было среди своих; новую часть вычислитель видел чужой до следующего поиска (2 с). Теперь
       `FireControlBlockEntity.formerTurretShips` (бывшие поворотные части свои ещё 10 с) и `hardwareChanged` (подшипник
       собран, разобран, пластина переехала - все вычислители пересматривают аппаратуру в ближайший тик); свой датчик
       (тесты) убирает треки пропавших кораблей сразу.
     - **Два привода на одном кольце - Create ломал привод** через 2 с (`stressTwoYawDrivesOnOneRing`): приводы меняли
       выход по очереди, и на долю тика в одной связке Create было два источника с разной скоростью («цикл» - блок
       ломается). Теперь привод находит приводы, сцепленные с его выходом (`coupledDrives` - обход сети Create от выхода,
       раз в 2 с), и крутит один (раньше в списке, с вращением на входе), остальные в резерве с выходом 0 (шестерня идёт
       за кольцом); пропало вращение у первого - крутит следующий (`Turret.spare`).
     - **Раскол Sable терял собранную пушку CBC** (`stressSableMovesTurretWithAssembledCannon`): Sable переносит только
       блоки, сущность пушки оставалась в старой постройке и пропадала (5 блоков). Simulated при расколе спасает только
       контрапшены Create. Теперь `compat/sable/SableCannonSplit` (обработчик раскола Sable): пушка на переезжающем
       станке разбирается, её блоки едут вместе со станком, вычислитель собирает её снова. Это же было причиной
       редкого падения `gunBearingTurretOfThreeMountsHoldsSteady` (Sable сразу после сборки переносит постройку, а
       вычислитель уже собрал пушки - навсегда «не собрана»).
     - **Сборка и разборка подшипника отрывали собранную пушку CBC от станка** (тот же стресс-тест в полном прогоне:
       после щелчков ПКМ станок навсегда «не собран», при следующей разборке пушка и станок пропадали из подсчёта).
       Вычислитель собирает пушку сразу, а сборка Simulated переносит только блоки. Теперь `compat/CannonGuard`: перед
       сборкой подшипника пушки на станках перед ним (тот же мир/плот, радиус 12), перед разборкой - на его поворотной
       части разбираются, блоки едут вместе со станком (сценарий отзыва «сбросил подшипник двумя ПКМ»). Раскол Sable
       пользуется тем же `CannonGuard`.
     - **Ствол в зените - орудие стояло навсегда** (минимальная сборка, приводы на валах станка; отдельный тест
       `stressShaftTurretFromZenith` - ствол ставится ровно в 90°). Ось наклона и курс не определены: нужный наклон был 0,
       наблюдение наклона пропускалось, а упор (привод давил в предел станка долей 0.225 от 256 об/мин) признавался только
       с доли 0.3. Теперь у вертикального ствола наклон - к высоте цели, наблюдение - по изменению высоты ствола
       (`Turret.elevationDeg`), упор - и по скорости выхода от 16 об/мин (`DriveResponse.STALL_RPM`).
     - Резерв сцепленных приводов: сначала останавливаются резервные, новый главный трогается, только когда сцепленные с
       ним стоят (иначе при смене главного на тик снова два источника). Пересмотр аппаратуры после перестройки орудия -
       только у вычислителей ближе 512 блоков (`CHANGE_RADIUS`): щелчки подшипника не будят все вычислители сервера.
     - `gunsNeverTargetTheirOwnShip` (плавал и раньше): с CBC Interception пушка B без заряда переключалась на летящий
       снаряд соседнего теста партии (проверено: цель - сущность `shot`; в одиночку 8 из 8 - корабль A) - тест теперь
       требует у неё любую цель, кроме своего корабля (смысл теста - не целиться в свой).
     Проверено и не сломалось: блоки пушки при 25 сборках-разборках, курс и наклон при пересборках (подсчёт всех блоков
     турели в мире и плотах, вместе с собранными пушками-контрапшенами), поворотная часть не улетает, NaN углов нет, цель
     над осью и внутри турели, смена вычислителя, мотор 256/8 об/мин; нагрузочная сцена (средний тик 4.21 мс, в 1.7 -
     5.07 - по одному прогону, разница в пределах шума). Входные данные пакетов (NaN, лишние значения, чужие UUID) и мосты
     сети (цепочки, кольца) проверены только чтением кода, не тестами. Камеры, мониторы, ракеты, стыковка, транспондеры,
     перехват под стресс не ставились - только обычные тесты матрицы. Матрица после правок: `test-status.md`.
117. (автор: «Ругается антивирус. Убери фикс радаров и пришли всю необходимую информацию что-бы другая сессия в клод могла
     сделать отдельный фикс».) Фикс прилипания блоков к антенне Create Radars (п. 115) убран из 1.7: удалены
     `mixin/RadarDishStickMixin`, `compat/RadarDishParts` и строка в `radar_fcs.mixins.json`, тесты - как до фикса (на CR
     0.4.9.4 `radarDishDoesNotGlueNeighbours` падает, известно). Какой из jar 1.7 и с каким названием угрозы пометил
     антивирус, неизвестно; что виноват именно этот миксин - предположение. Задание для отдельного фикса -
     `docs/dev/handoff-radar-dish-fix.md`: причина, код, тесты, вариант без миксина (`BlockMovementChecks` Create; проверен
     отдельным jar на CR 0.4.9.4 - 3 теста из 3, без него 0 из 3 - и внутри мода на 5.0.1).
118. **После пересборки подшипника орудия турель с пушкой CBC иногда оставалась сломанной (найдено при проверке п. 117,
     исправлено в п. 120).** `stressBearingTurretChaos` в 24 повторах подряд падал 8 раз (до правок п. 116 - 21 раз): наклон
     захватывал только ближайший блок, станок с пушкой оставался на месте и заклинивал турель, статус «вне сектора»; блоки
     не терялись. Совпадение с причиной 100% (21 неудача и 51 удача из 72): сразу после сборки подшипника Sable
     «раскалывал» новую поворотную часть и целиком переносил её в другой под-уровень («its plate is now on sub-level» в
     первые тики), а суперклей оставался в старом и пропадал; до следующей разборки турель работала, потом станок уже ничем
     не приклеен. Раскол ложный: вычислитель собирает пушку, а счётчик твёрдых блоков Sable
     (`SubLevelHeatMapManager.solidCount`) не сходится с настоящим числом. Пауза перед сборкой пушки не помогала.
119. (автор: «Антивирус ругается», затем про четыре проверочные сборки: «Все четыре чистые».) Без фикса антенны (п. 117)
     jar 1.7 всё равно помечен, значит дело в правках стресс-теста (п. 116). Проверочные сборки (коммит `0556a91`): № 1 без
     `CannonGuard`/`SableCannonSplit`, № 2 без резерва приводов, № 3 без обоих, № 4 - 1.7 до стресс-теста; все чистые. Вывод
     (предположение): срабатывает не одна правка, а их сумма, либо эвристика на грани и решает по каждому файлу. Сделано:
     - Резерв приводов переписан без рефлексии: `GunDriveBlockEntity.coupledDrives` ищет соседей открытым API Create
       (`addPropagationLocations`, `RotationPropagator.isConnected`). С Simulated - прежняя рефлексия
       `GunDriveCogBlockEntity` (была и в чистых сборках): кольцо подшипника - вторая кинетика блока. Нет доступа - откат на
       открытый API (кольца не видны, валы и шестерни - да).
     - **Найдено при этом: резерв приводов с выходом валом в 1.7 не работал.** У стоящего привода передаточное число
       выхода 0, и Create не считает его связанным с валом перед ним; два таких привода на одной линии Create ломал на 4-м
       тике. Теперь такие приводы ищутся по положению (`shaftDrivesAt`); привод без мотора, которого через выход крутит
       сосед, больше не считается запитанным (`fedThroughOutput`). Тест `stressTwoShaftDrivesOnOneLine`: прежний код 0 из 3.
     Запасной вариант, если антивирус пометит и новый jar, - сборка № 2 (автор проверил - чистая; игровые тесты приводов
     и подшипников 28 из 30, упали только два теста сдвоенных приводов: резерва в ней нет).
120. (автор: «Пока просто пофикси баги».) Версия та же (`1.7`). Без миксинов и новой рефлексии (антивирус, п. 119).
     - **Турель больше не заклинивает после пересборки подшипника (п. 118).** Причина - стык CBC и Sable. Sable хранит для
       постройки карту связности: корень (первый блок, у собранной части - случайный) и расстояние каждого блока до него.
       Сняли сам корень - Sable обходит всё заново и сверяет число блоков со счётчиком. CBC 5.11.7 выдаёт пустую клетку
       между станком и пушкой за твёрдую: прибавляет её дважды (со станком и со стволом), а при сборке пушки снимает один
       раз - счётчик больше на 1. Корень оказался на блоке пушки (примерно треть случаев) - исправная часть «откололась»
       при первой же сборке пушки, клей пропал. Теперь `compat/sable/SableHeatRoot` держит корень на пластине подшипника
       (сразу после сборки и проверкой раз в 2 тика: после загрузки мира Sable строит карту заново), а у пушки CBC на
       обычном корабле Sable переносит корень на станок, если он был на собранной пушке (`EntityJoinLevelEvent` - любая
       сборка: вычислитель, передатчик, редстоун). Раскол, в котором постройка правда развалилась, работает как был, и
       пластина со своей частью остаётся на месте. Тесты `stressCannonAssemblyKeepsTurretPartGlued` (8 подшипников),
       `stressCannonAssemblyKeepsShipWhole` (корень на стволе, сборка редстоуном), `stressRealSplitsKeepPlatePart`:
       прежний код 0 из 3 (корабль переехал, 3 из 8 частей сломаны).
     - **Испорченный NBT ронял сервер каждый тик** (чанк становился недоступен): режим блокировки подшипника орудия -
       номер из сохранения (`ScrollValue`), Create берёт режим по номеру без проверки (`ArrayIndexOutOfBoundsException`). Без
       проверки читались и угол подшипника, выход и углы привода орудия, углы контроллеров наводки, взгляд камеры: NaN ушёл
       бы в физику Sable и кинетику Create. Теперь номер - в пределах списка, углы - конечные (`AngleLimits.savedAngle`).
       В обычной игре таких данных нет - только правка мира, чужая схематика, команда.
     - **Стресс частей, которые в п. 116 проверялись только чтением** - `FuzzGameTests`: `stressRandomPackets` (9000
       случайных пакетов всех 18 видов от клиента: NaN, бесконечности, крайние числа, чужие позиции, испорченные
       настройки; список видов сверяется с реестром NeoForge; после этого вычислитель снова стреляет), `stressBrokenNbt`
       (800 подстановок испорченных данных блокам мода, в том числе собранным подшипникам и пластинам; служебные данные
       кинетики Create не портятся), `stressRandomClicks` (3500 кликов всеми предметами мода, ключом и рукой по всем
       блокам, поломки, красный камень; после уборки в сетях, списке камер и транспондерах ничего не остаётся),
       `stressBridgesMatchModel` (150 случайных перестроек семи сетей с восемью мостами против независимой модели). Кроме
       NBT ошибок не нашлось.
     - Проверено: 24 повтора `stressBearingTurretChaos` подряд - 24 из 24 (было 16 из 24), вся матрица - `test-status.md`.
     - Антивирус автора этот jar (коммит `7f4705c`, SHA-256 `2c41b53e...`) пропускает («Антивирус пропускает»), запасная сборка
       № 2 (п. 119) не понадобилась.
121. (автор: «Исправь то, что цели за пределами монитора радара, но видимые радарами не помечаются как минимум
     целеуказателем».) Версия та же (`1.7`), миксинов и рефлексии не добавлено.
     - **Причина.** `RadarMonitorBlockEntity.refresh` выкидывал цели за краем карты (и скрытые фильтрами показа) из
       `targets`, а назначение и исключение - лазерный целеуказатель, камера-целеуказатель, список окна - искали цель только
       там. Цель на радарах за картой 256 блоков получала ответ «не видна радарам». Вычислителям, ракетам и мосту
       автопилота карта не мешала: они берут `localDesignation`.
     - **Сделано.** `known` - все чужие цели, которые видят радары сети; по нему `designate`, `designateTracked`,
       `toggleExclusion`, `toggleExclusionTracked`. `targets` остался списком нарисованного: по нему кликают на экране.
       Клиенту уходят и отметки за картой - после отметок карты, вместе не больше `MAX_BLIPS`; назначенная - всегда первой.
     - **Что видно.** Назначенная цель за картой - у края экрана в жёлтой рамке со стрелкой наружу; то же в окне, если цель
       вне приближенного вида. Клик по этой отметке на экране оставляет назначение, мимо - снимает. В списке «Цели» и в
       сведениях - «за картой», внизу окна - «Отметок: 4 (за картой ещё 3)». Остальные цели за картой на карте не рисуются.
       Отступ отметки от края - `edgeInset`: доля экрана, на мониторе из одного блока - не меньше 0.16 блока (иначе её
       закрывает строка состояния); деления шкалы на отметку не ставятся.
     - Свои по-прежнему не назначаются; дальность луча целеуказателя - 512 блоков, дальше - только из списка окна.
     - Проверено: `laserDesignatorBeyondMap`, `designatorCameraBeyondMap` (карта 16 блоков), `targetBeyondMapIsEngaged` (карта
       64: пушка бросает ближнюю цель и попадает по назначенной за картой; клики, список, исключение, фильтры, свой) - на
       прежнем коде 0 из 3. Снимки `-PfcsScreenshot -PfcsBeyond` (`DevScreenshots.beyondMap`): четыре стороны, угол, окно,
       приближение, список, монитор из одного блока, ru и en. Матрица - `test-status.md`.
     - **Ошибка теста `shellsFromAboveOnMovingShip`** (из-за неё он упал здесь и, скорее всего, «плавал» на 1.5 и 1.6): рикошетом считался
       снаряд, который уже застрял в палубе (`impact STOP`, 87°), а потом был подброшен взрывом соседнего фугасного. Теперь
       остановившийся снаряд в рикошеты не идёт. По 16 повторов на Create Radars 5.1.3: прежний тест - 8 падений, новый - 0;
       с нарочно сломанной нормалью поверхности новый падает 10 раз из 12, то есть настоящий рикошет ловит.
     - Повторы один раз уронил сам Sable («Body has been removed»): взрыв разрушил корабль, в котором застрял снаряд CBC, и CBC
       спросил у Sable скорость уже удалённого тела. В стеке только Sable и CBC; то же было на 1.6.
     - Jar: SHA-256 `e2a8f0cd...`; от чистого (`7f4705c`, п. 120) отличается только классами монитора, `FcsScenes` и языковыми
       файлами, новых классов нет (9 с `Method`, 5 с `setAccessible`, 8 миксинов - как там). Антивирусом автора ещё не проверен.
122. (автор: «Исправь в моде наведение ракет с тепловым носом, чтобы они с большим приоритетом целились в полноценный блок
     ближе к центру на постройке».) Версия та же (`1.7`), миксинов и рефлексии не добавлено.
     - **Причина.** Головка вела ракету в центр масс постройки (`SableCompat.Ship.center`). У полых, рамных и Г-образных
       построек там воздух: ракета проходила насквозь или мимо.
     - **Сделано.** `SableCompat.coreBlock` - полноценный блок (целый куб, `isCollisionShapeFullBlock`), ближайший к центру
       масс; полноценных нет - ближайший блок с твёрдой частью (полублок, ступенька), нет и таких - центр масс, как раньше.
       Обход слоями от центра наружу, не больше 300 000 блоков, только загруженные чанки. `RocketGuidance.corePoint`:
       блок выбирается при захвате и не меняется, пока стоит; сломан - ищется новый (не чаще раза в 5 тиков); упреждение -
       по скорости самого блока (`pointVelocity`), а не центра.
     - Выбор цели (какую постройку брать) не менялся. Программируемый нос без точки целеуказателя по-прежнему летит в
       центр масс: автор просил только тепловой.
     - Проверено: `heatSeekerNoseAimsAtFullBlockOfHollowShip` - повёрнутая рамка 9x9 из полублоков с двумя железными блоками;
       ближний сломан в полёте - ракета попадает во второй. На прежнем коде тест падает (целит в пустой центр).
       Прогоны, полная матрица и исправленные ею тесты - `test-status.md`.
     - Jar: SHA-256 `ae7a5704...`; новый класс один (`SableCompat$CoreBlock`), 9 с `Method`, 5 с `setAccessible`, 8 миксинов -
       как в чистом `7f4705c`. Антивирусом автора ещё не проверен.

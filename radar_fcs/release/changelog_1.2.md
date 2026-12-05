# 1.2 — changes since 1.1

## English
**New: rocket noses** (with **CBC Enchanced Shells**, tested 1.2.2 and 1.5.1)
- **Heat-seeking rocket nose** (crafted from the Enchanced Shells steel nose cone, a blaze rod, 2 redstone and a precision mechanism). Placed last on a launchpad stack — launchpad, charges, shell, nose. After launch it finds a target ahead by itself — 180° field of view horizontally and vertically around the nose, up to 192 blocks, line of sight only — and steers the rocket to it. The locked target never changes; if it is lost, the rocket flies to its last position.
  - Right-click: target types from the computer's list — Sable ships, players (not in creative), hostile mobs, entities (Create contraptions, boats, minecarts).
  - The **thermal imager turns on a set time after launch** (0.1–10 s, 2 s by default), so the rocket gets clear of its own ship first.
- **Programmable rocket nose** (crafted from the Enchanced Shells guided nose cone, a radar link, 2 electron tubes and a precision mechanism). Joins a radar network like a camera: right-click a network link with the nose item, then place it on a rocket. The rocket flies to the network's selected target — designated on a monitor (ours or Create: Radars) or with the Laser Designator, otherwise the fire control computer's target, even beyond gun range. The target is locked at launch and never changes, even if the network no longer tracks it.
  - Modes: **automatic launch** as soon as the network has a target of the allowed type (any or one type), **automatic launch on a hand-designated target only**, or **launch by redstone** on the nose.
  - Engineer's Goggles show the network, mode and state ("no target", "wrong type", "ready", "waiting").
- **Rockets tab** in the fire control computer: how the network's programmable noses launch automatically — **single** (one rocket per target while it flies, time between launches) or **queue** (2–16 rockets, delay between rockets, pause between queues; an interrupted queue is not continued, the next one is full) — and **own targets for rockets**: allowed target types and priority levels, like own targets of a cannon.
- **Flight**: rockets with these noses steer to the predicted intercept point at up to ~6° per tick. While a rocket has fuel it flies **straight, without dropping**; out of fuel, guidance stops and it falls ballistically. Rockets with the Enchanced Shells' own noses fly as in that mod.
- Rockets never target **shells or rockets** (neither the heat seeker nor the programmable nose, even when designated by hand or whitelisted) — shooting those down is the guns' job on the Intercept tab.
- The **Create Wrench** picks a nose up with its settings; **crafting** a configured nose with unconfigured ones of the same kind copies its settings (the configured one stays in the grid).
- The noses have the shape of the Enchanced Shells nose cone with their own skins. Ponder scene for the rocket noses.

**New: liquid rocket charge** (with **CBC Enchanced Shells**)
- Holds **1 bucket of fuel** and goes on a launchpad instead of a powder charge (up to 3 charges, mixing with powder is fine). It is a rocket charge only — a liquid version of the Enchanced Shells rocket fuselage — not a cannon propellant, and it does not ignite. Crafting: 6 iron ingots, 2 copper sheets and a Create fluid pipe make 3 charges.
- Filled with a Create **spout** (charge on a depot or belt), a **pump** and pipes (charge placed in the world) or a **bucket**. Goggles and the item tooltip show the fuel, amount and thrust.
- Thrust time of a full charge (powder charge: 1.5 s):
  - unrefined fuels — crude oil, plant oil, heavy oil, creosote, naphtha, unrefined Petrochem fractions: 0.5 s;
  - lava: 1 s;
  - Create: Diesel Generators — ethanol / biodiesel / diesel, gasoline: 1.7 / 1.85 / 2.05 s;
  - Create: The Factory Must Grow — diesel / gasoline, LPG, butane, propane / hydrogen / kerosene: 3.95 / 4.3 / 4.65 / 5 s;
  - Create: Petrochem — fuel oil / diesel, desulfurized heavy diesel / gasoline, LPG, butane / cracked gasoline, hydrogen / desulfurized kerosene: 2.55 / 3.95 / 4.3 / 4.65 / 5 s;
  - fuels of other mods by common `c:` tags.
  - Three kerosene charges give 15 s of thrust (three powder charges: 4.5 s).
- **Create schematics** ask for charges with the same fuel and place them filled.

**Other changes**
- Radar and gun network links, cameras and rocket noses keep their **network in Create schematics**.

**Fixed**
- The game client crashed on start without Create Aeronautics.

**Compatibility**
- Tested with Create 6.0.10, Create Big Cannons 5.11.7, Create: Radars 5.0.1, Sable 2.0.6, Create Aeronautics 1.3.2, Create: Flight Control, CBC Enchanced Shells 1.2.2 and 1.5.1, CBC Interception 1.0, CBC Advanced Technologies 0.1.4c with crash fix 1.1.4, CBC Neo Warfare 0.0.6v, CBC: Firepower Components 0.4.4, Create Crafts & Additions 1.6.0, Create: The Factory Must Grow 1.2.0, Create: Diesel Generators 1.3.16, Create: Petrochem 1.3.3.
- Create: Petrochem needs NeoForge 21.1.230+ (its own requirement).
- CBC: Firepower Components 0.4.4 does not load with CBC Enchanced Shells newer than 1.3.0 (its own restriction).
- Nothing to rebuild when updating from 1.1. The server and the players need the same version of the mod.

## Русский
**Новое: носы ракет** (с **CBC Enchanced Shells**, проверено 1.2.2 и 1.5.1)
- **Нос ракеты с тепловым наведением** (крафт: стальной нос ракеты Enchanced Shells, огненный стержень, 2 редстоуна, точный механизм). Ставится последним в стек стартовой площадки — площадка, заряды, снаряд, нос. После пуска сам находит цель впереди — обзор 180° по горизонтали и вертикали от направления носа, до 192 блоков, только в прямой видимости — и ведёт к ней ракету. Захваченную цель не меняет; потерял — ракета летит в её последнюю точку.
  - ПКМ — типы целей из списка вычислителя: корабли Sable, игроки (кроме творческого режима), враждебные мобы, сущности (контрапшены Create, лодки, вагонетки).
  - **Тепловизор включается через заданное время после старта** (0,1–10 с, по умолчанию 2 с) — ракета успевает отойти от своего корабля.
- **Программируемый нос ракеты** (крафт: управляемый нос ракеты Enchanced Shells, передатчик радарной сети, 2 электронные лампы, точный механизм). Подключается к радарной сети как камера: ПКМ предметом носа по передатчику сети, потом поставить на ракету. Ракета летит на выбранную цель сети — назначенную на мониторе (своём или Create: Radars) или лазерным целеуказателем, иначе на цель вычислителя, даже вне досягаемости пушек. Цель захватывается при пуске и не меняется, даже если сеть её больше не ведёт.
  - Режимы: **автопуск**, как только у сети есть цель допустимого типа (любая или один тип), **автопуск только по цели, назначенной вручную**, или **пуск по редстоуну** на нос.
  - Очки инженера показывают сеть, режим и состояние («нет цели», «не того типа», «готов», «ждёт»).
- **Вкладка «Ракеты»** в вычислителе: как программируемые носы его сети пускают ракеты автопуском — **одиночными** (по цели одна ракета, пока она летит; время между пусками) или **очередью** (2–16 ракет, задержка между ракетами, пауза между очередями; прерванная очередь не продолжается, следующая — полная), и **свои цели ракет** — разрешённые типы целей и уровни приоритета, как свои цели пушки.
- **Полёт**: ракеты с этими носами доворачивают на упреждённую точку встречи до ~6° за тик. Пока есть топливо, ракета летит **прямо, без снижения**; топливо кончилось — наведение снимается, ракета падает по баллистике. Ракеты с носами самого Enchanced Shells летят как в этом моде.
- Ракеты не наводятся на **снаряды и ракеты** (ни тепловая головка, ни программируемый нос — даже назначенные вручную или из белого списка): их сбивают пушки на вкладке «Перехват».
- **Ключ Create** снимает нос с настройками; **крафт** настроенного носа с ненастроенными того же вида копирует его настройки (настроенный остаётся в сетке).
- Носы — той же формы, что нос Enchanced Shells, со своей обшивкой. Сцена Ponder для носов ракет.

**Новое: жидкостный ракетный заряд** (с **CBC Enchanced Shells**)
- Бак на **1 ведро топлива**, ставится на стартовую площадку вместо порохового заряда (до 3 зарядов, можно вместе с порохом). Только ракетный заряд — жидкостный аналог фюзеляжа ракеты Enchanced Shells: в пушку не заряжается и не воспламеняется. Крафт: 6 железных слитков, 2 медных листа и жидкостная труба Create — 3 заряда.
- Заправка: **дозатор** Create (заряд на депо или конвейере), **помпа** и трубы (заряд стоит в мире) или **ведро**. Очки инженера и подсказка предмета показывают топливо, количество и тягу.
- Время тяги полного заряда (пороховой заряд — 1,5 с):
  - неготовое топливо — сырая нефть, растительное масло, тяжёлая нефть, креозот, нафта, неочищенные фракции Petrochem: 0,5 с;
  - лава: 1 с;
  - Create: Diesel Generators — этанол / биодизель / дизель, бензин: 1,7 / 1,85 / 2,05 с;
  - Create: The Factory Must Grow — дизель / бензин, СУГ, бутан, пропан / водород / керосин: 3,95 / 4,3 / 4,65 / 5 с;
  - Create: Petrochem — мазут / дизель, обессеренный тяжёлый дизель / бензин, СУГ, бутан / крекинг-бензин, водород / обессеренный керосин: 2,55 / 3,95 / 4,3 / 4,65 / 5 с;
  - топливо других модов — по общим тегам `c:`.
  - Три заряда керосина — 15 с тяги (три пороховых — 4,5 с).
- **Схематики Create** требуют заряды с тем же топливом и ставят их заполненными.

**Другие изменения**
- Передатчики радарной и орудийной сети, камеры и носы ракет сохраняют **сеть в схематиках Create**.

**Исправлено**
- Клиент игры падал при запуске без Create Aeronautics.

**Совместимость**
- Проверено с Create 6.0.10, Create Big Cannons 5.11.7, Create: Radars 5.0.1, Sable 2.0.6, Create Aeronautics 1.3.2, Create: Flight Control, CBC Enchanced Shells 1.2.2 и 1.5.1, CBC Interception 1.0, CBC Advanced Technologies 0.1.4c с crash fix 1.1.4, CBC Neo Warfare 0.0.6v, CBC: Firepower Components 0.4.4, Create Crafts & Additions 1.6.0, Create: The Factory Must Grow 1.2.0, Create: Diesel Generators 1.3.16, Create: Petrochem 1.3.3.
- Create: Petrochem требует NeoForge 21.1.230+ (его собственное требование).
- CBC: Firepower Components 0.4.4 сам не загружается с CBC Enchanced Shells новее 1.3.0.
- При обновлении с 1.1 ничего перестраивать не нужно. У сервера и игроков должна быть одна версия мода.

# 1.2 — changes since 1.1

## English
- **New: heat-seeking rocket nose** (only with **CBC Enchanced Shells**, tested 1.2.2 and 1.5.1; crafted from its steel nose cone). Goes last on a launchpad stack; after launch it finds a target ahead by itself — 180° field of view around the nose, up to 192 blocks, line of sight only — and steers the rocket to it, never switching the locked target.
- Heat seeker target types come from the computer's list: Sable ships, players, hostile mobs, entities. The thermal imager turns on a set time after launch (0.1–10 s, 2 s by default), so the rocket gets clear of its own ship first.
- **New: programmable rocket nose** (crafted from the Enchanced Shells guided nose cone and a radar link). Joins a radar network like a camera and sends the rocket to the network's target: the one designated on a monitor or with the Laser Designator, otherwise the fire control computer's target, even beyond gun range. The target is locked at launch and never changes.
- Programmable nose modes: **automatic launch** on a target of the allowed type (any or one type), **automatic launch on a hand-designated target only**, or **launch by redstone**; Engineer's Goggles show the network, mode and state.
- **New: Rockets tab** in the fire control computer: automatic launches **one at a time** (time between launches) or in a **queue** (2–16 rockets, delay between rockets, pause between queues), and **own targets for rockets** — allowed types and priority levels, like own targets of a cannon.
- Rockets with these noses steer to the predicted intercept point at up to ~6° per tick, fly straight without dropping while they have fuel and fall when it runs out. They never target shells or rockets — that is the guns' job on the Intercept tab. Rockets with the Enchanced Shells' own noses fly as in that mod.
- **New: liquid rocket charge** (only with CBC Enchanced Shells; 6 iron ingots, 2 copper sheets and a Create fluid pipe make 3). Holds a bucket of fuel and goes on a launchpad instead of a powder charge; filled with a spout, a pump or a bucket.
- Thrust of a full liquid charge depends on the fuel: unrefined fuels 0.5 s, lava 1 s, Create: Diesel Generators fuels up to 2.05 s, refined Create: The Factory Must Grow and Create: Petrochem fuels up to 5 s (a powder charge gives 1.5 s; three kerosene charges give 15 s). Create schematics ask for charges with the right fuel and place them filled.
- The Create Wrench picks rocket noses up with their settings; crafting a configured nose with unconfigured ones copies its settings. Ponder scene for the rocket noses.
- Radar and gun network links, cameras and rocket noses keep their network in Create schematics.
- Fixed: the game client crashed on start without Create Aeronautics.
- Note: CBC: Firepower Components 0.4.4 does not load with CBC Enchanced Shells newer than 1.3.0; Create: Petrochem needs NeoForge 21.1.230+.

## Русский
- **Новое: нос ракеты с тепловым наведением** (только с **CBC Enchanced Shells**, проверено 1.2.2 и 1.5.1; крафт из его стального носа ракеты). Ставится последним в стек стартовой площадки; после пуска сам находит цель впереди — обзор 180° от направления носа, до 192 блоков, только в прямой видимости — и ведёт к ней ракету, захваченную цель не меняет.
- Типы целей тепловой головки — из списка вычислителя: корабли Sable, игроки, враждебные мобы, сущности. Тепловизор включается через заданное время после старта (0,1–10 с, по умолчанию 2 с) — ракета успевает отойти от своего корабля.
- **Новое: программируемый нос ракеты** (крафт из управляемого носа Enchanced Shells и передатчика радарной сети). Подключается к радарной сети как камера и ведёт ракету на цель сети: назначенную на мониторе или лазерным целеуказателем, иначе на цель вычислителя, даже вне досягаемости пушек. Цель захватывается при пуске и потом не меняется.
- Режимы программируемого носа: **автопуск** по цели допустимого типа (любая или один тип), **автопуск только по цели, назначенной вручную**, или **пуск по редстоуну**; очки инженера показывают сеть, режим и состояние.
- **Новое: вкладка «Ракеты»** в вычислителе: автопуск **одиночными** (время между пусками) или **очередью** (2–16 ракет, задержка между ракетами, пауза между очередями) и **свои цели ракет** — разрешённые типы и уровни приоритета, как свои цели пушки.
- Ракеты с этими носами доворачивают на упреждённую точку встречи до ~6° за тик, пока есть топливо — летят прямо, без снижения, топливо кончилось — падают. На снаряды и ракеты не наводятся — их сбивают пушки на вкладке «Перехват». Ракеты с носами самого Enchanced Shells летят как в этом моде.
- **Новое: жидкостный ракетный заряд** (только с CBC Enchanced Shells; крафт: 6 железных слитков, 2 медных листа и жидкостная труба Create — 3 заряда). Бак на ведро топлива, ставится на стартовую площадку вместо порохового заряда; заправка — дозатор, помпа или ведро.
- Тяга полного жидкостного заряда зависит от топлива: неготовое топливо — 0,5 с, лава — 1 с, топливо Create: Diesel Generators — до 2,05 с, готовое топливо Create: The Factory Must Grow и Create: Petrochem — до 5 с (пороховой заряд — 1,5 с; три заряда керосина — 15 с). Схематики Create требуют заряды с нужным топливом и ставят их заполненными.
- Ключ Create снимает носы ракет с настройками; крафт настроенного носа с ненастроенными копирует его настройки. Обучающая сцена Ponder для носов ракет.
- Передатчики радарной и орудийной сети, камеры и носы ракет сохраняют сеть в схематиках Create.
- Исправлено: клиент игры падал при запуске без Create Aeronautics.
- Важно: CBC: Firepower Components 0.4.4 сам не загружается с CBC Enchanced Shells новее 1.3.0; Create: Petrochem требует NeoForge 21.1.230+.

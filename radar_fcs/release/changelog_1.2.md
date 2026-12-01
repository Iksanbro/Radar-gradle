# 1.2 — changes since 1.1

## English
**Added** (only with **CBC Enchanced Shells**, tested 1.2.2 and 1.5.1)
- **Heat-seeking rocket nose**: placed last on a launchpad stack; after launch it finds a target of the chosen types ahead (field of view 180° horizontally and vertically around the nose direction) (the computer's target types: Sable ships, players, hostile mobs, entities) and steers the rocket to it. The locked target never changes.
- **Programmable rocket nose**: joins a radar network like a camera (right-click a network link with the item). The rocket flies to the network's selected target — designated on a monitor, otherwise the fire control computer's target, even beyond gun range. The target is locked at launch and never changes, even if the network no longer tracks it.
- Programmable nose modes: **automatic launch** when the network has a target of the allowed type (any or one type), **automatic launch on a designated target** only (designated by hand on a network monitor or with the Laser Designator; the computer's own targets do not count), or **launch by redstone** on the nose. Engineer's Goggles show the network, mode and state.
- **Rockets tab** in the fire control computer (only with CBC Enchanced Shells): how the network's programmable noses launch automatically — **single** (one rocket per target in flight, time between launches) or **queue** (rockets per queue, delay between rockets, pause between queues), and **own targets for rockets** — allowed target types and priority levels, like own targets of a cannon.
- Rockets never target shells or rockets (heat seeker, programmable nose, own targets of rockets — even when designated by hand or whitelisted): shooting those down is the guns' job on the Intercept tab.
- Rockets with these noses steer to the predicted intercept point up to ~6° per tick (the stock guidance of the mod turns too slowly and overshoots fast rockets).
- Ponder scene for the rocket noses.
- The noses use the shape of the CBC Enchanced Shells nose cone with their own skins in the same style.
- The heat seeker's thermal imager turns on a set time after launch (0.1–10 s, 2 s by default; in the nose's window) — until then it looks for nothing.
- **Liquid rocket charge** (1 bucket of fuel; a liquid version of the Enchanced Shells rocket fuselage, rockets only — not a cannon propellant) instead of a powder charge on a launchpad: thrust time depends on the fuel — unrefined fuels (crude oil, naphtha) 0.5 s, lava 1 s, Create: Diesel Generators fuels up to 2.05 s, refined Create: The Factory Must Grow and Create: Petrochem fuels up to 5 s (15 s for three kerosene charges). Create schematics ask for charges with the right fuel and place them filled. Filled with a spout (item on a depot or belt), a pump (block in the world) or a bucket.
- The **Create Wrench** picks rocket noses up with their settings; **crafting** a configured nose with unconfigured noses of the same kind copies its settings (the configured one stays in the grid).
- Radar and gun network links, cameras and rocket noses keep their **network in Create schematics**.

**Fixed**
- The game client crashed on start without Create Aeronautics (the gun bearing renderer was set up even without it).
- A rocket with our nose that runs out of fuel now falls instead of circling around the target forever.
- While it has fuel, a rocket with a guiding nose — heat seeker, programmable nose or the Enchanced Shells guided nose — flies straight without dropping (no gravity under thrust); out of fuel, gravity returns. Rockets with a plain nose arc as before.
- An interrupted rocket queue (out of rockets or the target was lost) is no longer continued: the next queue is a full one.

**Note**
- CBC: Firepower Components 0.4.4 does not load with CBC Enchanced Shells newer than 1.3.0 (its own restriction).

## Русский
**Добавлено** (только с **CBC Enchanced Shells**, проверено 1.2.2 и 1.5.1)
- **Нос ракеты с тепловым наведением**: ставится последним в стек стартовой площадки; после пуска сам находит впереди (обзор 180° по горизонтали и вертикали от направления носа) цель выбранных типов (типы целей вычислителя: корабли Sable, игроки, враждебные мобы, сущности) и ведёт к ней ракету. Захваченную цель не меняет.
- **Программируемый нос ракеты**: подключается к радарной сети как камера (ПКМ предметом по передатчику сети). Ракета летит на выбранную цель сети — назначенную на мониторе, иначе цель вычислителя, даже вне досягаемости пушек. Цель захватывается при пуске и не меняется, даже если сеть её больше не ведёт.
- Режимы программируемого носа: **автопуск**, когда у сети есть цель допустимого типа (любая или один тип), **автопуск по назначенной цели** (только по цели, назначенной вручную на мониторе сети или лазерным целеуказателем; цели вычислителя без назначения не в счёт) или **пуск по редстоуну** на нос. Очки инженера показывают сеть, режим и состояние.
- **Вкладка «Ракеты»** в вычислителе (только с CBC Enchanced Shells): как программируемые носы его сети пускают ракеты автопуском — **одиночными** (одна ракета на цель в полёте, время между пусками) или **очередью** (ракет в очереди, задержка между ракетами, пауза между очередями), и **свои цели ракет** — разрешённые типы целей и уровни приоритета, как свои цели пушки.
- Ракеты не наводятся на снаряды и ракеты (ни тепловая головка, ни программируемый нос, ни свои цели ракет — даже назначенные вручную или из белого списка): их сбивают пушки на вкладке «Перехват».
- Ракеты с этими носами доворачивают на упреждённую точку встречи до ~6° за тик (штатное наведение мода поворачивает медленно и проскакивает быструю цель).
- Сцена Ponder для носов ракет.
- Носы — той же формы, что носы CBC Enchanced Shells, со своей обшивкой в том же стиле.
- Тепловизор тепловой головки включается через заданное время после старта (0,1–10 с, по умолчанию 2 с; в окне носа) — до этого целей не ищет.
- **Жидкостный ракетный заряд** (1 ведро топлива; жидкостный аналог фюзеляжа ракеты Enchanced Shells, только для ракет — не порох для пушек) вместо порохового на стартовой площадке: время тяги зависит от топлива — неготовое (нефть, нафта) — 0,5 с, лава — 1 с, топливо Create: Diesel Generators — до 2,05 с, готовое топливо Create: The Factory Must Grow и Create: Petrochem — до 5 с (три заряда керосина — 15 с). Схематики Create требуют заряды с нужным топливом и ставят их заполненными. Заправка — дозатор (предмет на депо или конвейере), помпа (блок в мире) или ведро.
- **Ключ Create** снимает носы ракет с настройками; **крафт** настроенного носа с ненастроенными того же вида копирует его настройки (настроенный остаётся в сетке).
- Передатчики радарной и орудийной сети, камеры и носы ракет сохраняют **сеть в схематиках Create**.

**Исправлено**
- Клиент игры падал при запуске без Create Aeronautics (рендер подшипника орудия настраивался и без него).
- Ракета с нашим носом, у которой кончилось топливо, теперь падает, а не кружит вокруг цели бесконечно.
- Пока есть топливо, ракета с носом наведения — тепловой головкой, программируемым носом или управляемым носом Enchanced Shells — летит прямо, без снижения (под тягой гравитации нет); топливо кончилось — гравитация возвращается. Ракеты с обычным носом идут дугой, как раньше.
- Прерванная очередь ракет (ракеты кончились или цель пропала) больше не продолжается: следующая очередь — полная.

**Важно**
- CBC: Firepower Components 0.4.4 сам не грузится с CBC Enchanced Shells новее 1.3.0.

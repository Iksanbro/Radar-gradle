# Create: Radar Fire Control

<details>
<summary><b>Description - English</b></summary>

**Automatic fire control for Create Big Cannons.** Radars from **Create: Radars** find the targets, the **Fire Control Computer** tracks them, solves the ballistics with lead, turns your cannons and fires — only when the barrel is really on target and no friendlies are in the line of fire.

From anti-aircraft autocannon batteries to big guns firing at airships, custom turrets on Create Aeronautics ships, guided rockets — and even shooting down incoming shells and rockets.

<details>
<summary><b>🎯 Fire Control Computer</b></summary>

- Tracks targets from Create: Radars and **leads moving targets** using real CBC projectile physics (drag, gravity, barrel length, charges).
- **Learns from its own shots**: muzzle velocity, drag corrections, rocket acceleration.
- Fires only when the predicted miss is within tolerance; checks the line of fire for **terrain and friendlies**.
- Hits targets moving at **70–100 m/s** (tested with autocannons and big cannons).
- Settings screen with tabs: **fire mode** (single, automatic, bursts with pause), **target types** with priority levels and speed windows, **white/black lists**, **target priority** (nearest, farthest, fastest, largest…), **switching** rules, **per-cannon targets** (also respected for hand-designated targets), status report with Assemble/Disassemble buttons.
- **Dropping per target type**: drop static targets (all types but ships by default), standing time, drop moving targets, and drop after N shots — the target goes to the end of its priority group for all guns of the computer but stays a target. Shells and rockets are never dropped by motion.
- **Several computers in one network**: each gets a priority 1–99 (the first one 1, the next ones +1; can be changed on the Status tab). The lowest number is the main computer — it controls the network guns, the network target and the rocket salvo; the others are backups and take over when the main one loses power.
- Works with Engineer's Goggles, Display Links and comparators.

</details>

<details>
<summary><b>⚙️ Aim Controllers</b></summary>

- **Yaw** and **pitch** controllers placed next to a CBC cannon mount. The shaft speed is the turn speed — just like CBC's own shafts (256 RPM = 192°/s).
- **Rotation limits** for each direction (left/right, up/down, 1–360°) — set with a Create slider, just like the Torsion Spring. Cannons never swing through a forbidden arc.

</details>

<details>
<summary><b>📡 Radar Network & Radar Monitor</b></summary>

- **Radar Links** work like Create's Stock Links: everything on one network is connected — at any distance. Create schematics keep the network of links, cameras and rocket noses.
- **Network Bridge** joins radar networks: put Radar Links of two (or more) networks on its faces and their equipment works as one network (computers take the other network's guns and radars, camera monitors see its cameras). Each network keeps its own link limit.
- **Right-click a Radar Link or Gun Link on a CBC cannon mount** with an empty hand to assemble or disassemble the cannon; computers do not reassemble a cannon disassembled this way.
- Multiblock **Radar Monitor**: a live **map** with radar beams synced to the radar's rotation, target icons, names, friendly/hostile colors, player pins, range scale and a full GUI (designate a target, exclude a target, filters, scale up to 1,000,000 blocks; the mouse wheel zooms the map in the window towards the cursor, up to ×32).
- Pick a target on your monitor (or on a Create: Radars monitor) — the guns engage it out of turn.
- **Laser Target Designator**: bind it to a monitor, aim like a spyglass (zoom, laser beam, target name and range) and designate a mob, projectile or ship block from afar, even one beyond the monitor's map if a radar sees it — on a Sable ship the guns and rockets aim at **the exact block you pointed at**, and the point moves and turns with the ship. A mouse wheel click excludes the target from fire; left-click on an ordinary block or the sky clears the designation.
- **Memory Blocks** extend list capacity and network size.

</details>

<details>
<summary><b>🛡️ IFF Transponders (friend or foe)</b></summary>

- Transponders with **codes**, **protection zones** (ship, radius or both) and **inheritance rules** (which types inside the zone are protected).
- Whitelist or blacklist of codes per computer. Ships and contraptions carrying an accepted transponder are friendly.
- The computer never fires **through** a friendly zone.

</details>

<details>
<summary><b>🎥 Cameras</b></summary>

- Security-style cameras that rotate and remember their view. Look through a camera from the **Camera Monitor**: the guns follow your view, **left-click fires** (hold for continuous fire).
- Choose which guns each camera controls. Works with targets on moving Sable ships, with lead. With the cursor in the air the guns point along your view.
- **No computer needed for the camera**: a camera, a Camera Monitor and guns (CBC mounts or custom guns) in one radar network are enough — while you look through the camera, it aims and fires them itself, and the gun list for each camera works too.
- **Cameras in unloaded chunks** stay on the monitor's list and load nothing while nobody watches. Looking through a far camera loads the terrain around it like a player standing there (server view distance, with a loading screen).
- **Designator Camera** (black; camera + Laser Designator): look through it and designate targets for the network like with the Laser Designator (LMB — designate, wheel click — exclude); it never aims or fires the guns, so auto-aim keeps working.

</details>

<details>
<summary><b>🔧 Custom guns (Create Aeronautics / Sable)</b></summary>

- Build your own turret on **Swivel Bearings** or this mod's **Gun Bearings**: a **Sight**, **Gun Drives** (yaw and pitch from any shafts, gear ratio learned automatically) and **Gun Links** that join all parts into one gun.
- **Gun Drive** with Create Aeronautics: the power shaft passes straight through, the output is a cogwheel — put the drive right next to a bearing's cog ring or a cogwheel on a mount shaft. A third box on the drive sets its **output speed** (1–100%) and **reverse**. Its second variant, **Gun Drive (Shaft Output)**, takes rotation on one side and gives the output shaft on the other; craft one variant alone to get the other (like Create's gearbox and vertical gearbox). Without Aeronautics: input at the back, output at the front. Two drives on the same axis (one ring or shaft line): one turns it, the other waits in reserve and takes over if the first loses power.
- **Gun Bearing** (only with Create Aeronautics; crafted from an Aeronautics Swivel Bearing and 4 springs): works like the Aeronautics swivel bearing — cog ring, shaft through the plate, lock modes — but damps inertia, so the turret does not overshoot or sway even with a heavy barrel. 256 RPM = 15°/tick. Works on an assembled ship too: the turning part assembles right next to the bearing in the ship's orientation.
- Gun settings: type (autocannon, medium, big, custom), auto-aim on/off, firing on/off, main cannon, name.

</details>

<details>
<summary><b>🚀 Guided rockets (requires CBC Enchanced Shells 1.5.1+)</b></summary>

- **Heat-Seeking Rocket Nose**: put it last on a launchpad stack — after launch it finds a target ahead by itself (180° field of view, up to 192 blocks, line of sight) and steers the rocket to it, never switching the locked target. Target types are chosen like the computer's; the thermal imager turns on 0.1–10 s after launch, so the rocket gets clear of its own ship first.
- **Programmable Rocket Nose**: joins a radar network like a camera and sends the rocket to the network's target — designated on a monitor or with the Laser Designator, otherwise the fire control computer's target, even beyond gun range. Modes: automatic launch, automatic launch on a hand-designated target only, or launch by redstone. **Guidance after** (1–15 s) — until then the rocket flies straight along the launch direction, e.g. up out of a silo instead of turning into the wall.
- **Rockets tab** in the computer (greyed out with a note until CBC Enchanced Shells is installed): automatic launches one at a time or in a queue (rockets per queue, delay, pause between queues) and **own allowed targets for rockets**, like cannons have. In a network with several computers the main one's tab decides.
- Rockets with these noses lead the target, fly straight while they have fuel and fall when it runs out. They never chase shells or rockets — that's the guns' job.
- **Liquid Rocket Charge**: a bucket of fuel instead of a powder charge, thrust depends on the fuel — from 0.5 s for crude oil to 5 s for refined TFMG and Petrochem fuels (powder: 1.5 s). Filled with a spout, a pump or a bucket.
- The Create Wrench picks a nose up with its settings; crafting copies a configured nose's settings onto blank ones.

</details>

<details>
<summary><b>🛩️ Autopilot Bridge (requires Create: Flight Control)</b></summary>

- The block exists **only when Create: Flight Control is installed** and is crafted from its parts.
- Flies a Flight Control ship to the **radar network's target**: the one designated on a monitor (own or Create: Radars), otherwise the main fire control computer's target.
- **Deflections used to track the target** are toggled separately: **yaw** (nose on the target bearing), **roll** (bank into the turn) and **pitch** (nose on the target elevation), with roll and pitch limits. The nose comes from the Flight Control **Forward Indicator** (linked with the Flight Control Tool Gun).
- Modes **"turn only"**, **"distance only"** and **"distance and altitude"** — distance, height above the target and speed limit are typed in.
- Works like the Flight Control **Navigation Terminal**: flies the ship through a **Velocity Coupler** and an **Angular Velocity Coupler** linked to the Flight Control Computer and switches the stabilizers off while flying to the target. It chases nothing else: with no target the ship **hovers** or flies an **orbit** around a point or an **Orbit Beacon** of its network (radius, height, direction, orbit speed, where the nose points). Redstone pauses it.

</details>

<details>
<summary><b>⚓ Docking Controller (requires Create: Flight Control and Create Aeronautics)</b></summary>

- One block, two roles: **port** (next to the connectors ships dock to — ground, station, another ship) and **plug** (on the ship next to its own connectors). Up to **8 Docking Connectors** per controller, linked with the Flight Control Tool Gun and highlighted like Flight Control links.
- The bridge takes the ship to the **nearest free port with the plug's number**, turning in advance so every connector meets its own port, keeping the **clearance distance** and flying around the port until it is on the port axis. Controllers extend the connectors; the connectors lock on their own.
- When to dock: when there is no target or on a redstone signal. While docked, the ship's Flight Control engines are off and its guns are inactive.
- Redstone on a port controller locks it: a docked ship cannot undock, a free port cannot be docked to.
- Docking on "no target" with an orbit set: while all ports are busy or locked, the ship flies the orbit.

</details>

<details>
<summary><b>💥 Shell & rocket interception (requires CBC Interception)</b></summary>

- Shoots down incoming **big cannon shells** and **rockets** (CBC, CBC Advanced Technologies and other addons): threat filter, types and priorities, "first to arrive first".
- **A salvo is spread over the guns:** the gun that took a projectile first keeps it, the other guns of the same system (the computer's radar network) take free projectiles of the same level; when none are free they help on the most dangerous one. Computers not linked into one network never affect each other.
- **Requires the additional mod CBC Interception.** Without it CBC projectiles pass through each other, so interception is disabled: the tab opens, but its settings are greyed out with a note on what to install.

</details>

<details>
<summary><b>↩️ CBC shells hit the real surface</b></summary>

- Ricochets follow CBC's own rules, but the angle and the bounce use the real surface: **stairs are a 45° slope** from the sloped side (a shell bounces off sideways along it), **slabs are half blocks**, and on **turned Sable ships** a head-on hit no longer looks like a graze. Also for shells of CBC addons.
- Every ricochet is written to the server log.

</details>

<details>
<summary><b>📦 Requirements and optional mods</b></summary>

**Requirements**

- Minecraft **1.21.1**, NeoForge **21.1.228+**
- **Create** 6.0.x
- **Create Big Cannons** 5.10+
- **Create: Radars** 0.4.9.x or 5.x

**Optional**

- **Create Aeronautics / Sable** — ships as targets, transponders on ships, custom turrets on Swivel Bearings and Gun Bearings
- **CBC Interception** — shooting down shells and rockets
- **Create: Flight Control** — the Autopilot Bridge, Docking Controller and Orbit Beacon (0.8.3+; docking also needs Create Aeronautics)
- **CBC Enchanced Shells 1.5.1+** — heat-seeking and programmable rocket noses, liquid rocket charge (older versions are not supported)
- **Create: The Factory Must Grow**, **Create: Diesel Generators**, **Create: Petrochem** — fuels for the liquid rocket charge (Petrochem itself needs NeoForge 21.1.230+)
- **CBC Advanced Technologies** — rifled barrels, heavy/twin autocannons, rockets (its reworked cannon physics is taken into account)
- **CBC Neo Warfare** — rotary and medium cannons
- **CBC: Firepower Components** — compact mounts
- Any **FE** power mod, e.g. **Create Crafts & Additions** (power can be disabled in the server config: `energy.requirePower`)

</details>

<details>
<summary><b>⚠️ Known issues</b></summary>

- **CBC Advanced Technologies 0.1.4c** is not compatible with CBC 5.11.4+ on its own (crash on firing and when its rockets hit a block). Use **CBC: Advanced technologies crash fix** (tested 1.1.4 with CBC 5.11.7) or CBC 5.11.3. This is not caused by this mod.
- With **CBC 5.11.3**, cannon mounts on Sable ships do not assemble in our tests (on the ground they work); with CBC 5.11.7 they do.
- **CBC: Firepower Components 0.4.4** (the latest) refuses CBC Enchanced Shells newer than 1.3.0 on its own, and this mod needs Enchanced Shells 1.5.1+. They work together (tested) once NeoForge is told to skip that check — add this line to `config/fml.toml` of your instance:
  `dependencyOverrides = { cbc_firepower_components = ["-cbc_enhanced_shells"] }`
- **Create: Radars 5.1.3** itself declares that it is incompatible with CBC: Advanced technologies crash fix 1.1.4 and CBC: Firepower Components 0.4.4, so the game does not start with them together; Create: Radars 5.0.1 works.
- Don't put Create: Radars' own auto yaw/pitch controllers on the same mount — the computer leaves such mounts to them.

</details>

<details>
<summary><b>🌐 Languages and license</b></summary>

- Languages: English, Russian.
- License: MIT. The only library bundled inside the jar is Sable companion (MIT); all other mods are separate dependencies.

</details>

</details>

<details>
<summary><b>Описание - Русский</b></summary>

**Автоматическая система управления огнём для Create Big Cannons.** Радары **Create: Radars** находят цели, **вычислитель управления огнём** сопровождает их, решает баллистику с упреждением, поворачивает пушки и стреляет — только когда ствол действительно наведён и на линии огня нет своих.

От зенитных батарей автопушек до больших пушек против дирижаблей, своих башен на кораблях Create Aeronautics, ракет с наведением — и даже перехват летящих снарядов и ракет.

<details>
<summary><b>🎯 Вычислитель управления огнём</b></summary>

- Ведёт цели с радаров Create: Radars и **берёт упреждение** по настоящей физике снарядов CBC (сопротивление, гравитация, длина ствола, заряды).
- **Учится на своих выстрелах**: начальная скорость, поправки сопротивления, разгон ракет.
- Стреляет, только когда расчётный промах в допуске; проверяет линию огня на **рельеф и своих**.
- Поражает цели на **70–100 м/с** (проверено на автопушках и больших пушках).
- Экран настроек по вкладкам: **режим огня** (одиночный, автоматический, очереди с паузой), **типы целей** с уровнями приоритета и окнами скорости, **белый и чёрный списки**, **приоритет** (ближайшая, дальняя, быстрая, крупная…), **переключение** целей, **свои цели у каждой пушки** (и для целей, назначенных вручную), отчёт с кнопками «Собрать»/«Разобрать».
- **Сброс у каждого типа цели свой**: сброс стоящих (по умолчанию у всех типов, кроме кораблей), время стояния, сброс движущихся и сброс после N выстрелов — цель уходит в конец своей группы приоритета для всех пушек вычислителя, но остаётся целью. Снаряды и ракеты по движению не сбрасываются.
- **Несколько вычислителей в одной сети**: у каждого приоритет 1–99 (первый — 1, следующие — +1; меняется на вкладке «Состояние»). Главный — с наименьшим номером: он управляет пушками сети, целью сети и ракетным залпом; остальные — запасные и берут управление, если главный остался без питания.
- Очки инженера, Display Link и компаратор.

</details>

<details>
<summary><b>⚙️ Механизмы наводки</b></summary>

- **Горизонтальной** и **вертикальной** наводки — вплотную к станку CBC. Скорость вала — скорость поворота, как у валов самого CBC (256 об/мин = 192°/с).
- **Пределы поворота** в каждую сторону (влево/вправо, вверх/вниз, 1–360°) — ползунком Create, как у торсионной пружины. Через запретный сектор пушка не поворачивает.

</details>

<details>
<summary><b>📡 Радарная сеть и радарный монитор</b></summary>

- **Передатчики радарной сети** работают как складские передатчики Create: вся аппаратура одной сети связана — на любом расстоянии. Схематики Create сохраняют сеть передатчиков, камер и носов ракет.
- **Мост сети** объединяет радарные сети: передатчики двух (или больше) сетей на его гранях — и их аппаратура работает как одна сеть (вычислители берут пушки и радары другой сети, мониторы камер видят её камеры). Лимит передатчиков у каждой сети свой.
- **ПКМ пустой рукой по передатчику** (радарному или орудийному) **на станке CBC** собирает и разбирает пушку; разобранную так пушку вычислитель сам не собирает.
- Монитор-мультиблок: живая **карта** с лучами радаров (синхронно с вращением радара), значки целей, имена, цвета свой/чужой, метки игрока, шкала дальности и окно (назначение цели, исключение цели, фильтры, масштаб до 1 000 000 блоков; колесо мыши приближает карту в окне к курсору, до ×32).
- Цель, выбранная на своём мониторе (или на мониторе Create: Radars), — вне очереди для всех пушек.
- **Лазерный целеуказатель**: привяжите к монитору, цельтесь, как в подзорную трубу (приближение, лазерный луч, имя цели и дальность), и назначайте издалека моба, снаряд или блок корабля, даже за картой монитора, если цель видят радары, — по кораблю Sable пушки и ракеты целятся **в тот блок, в который ткнули**, точка движется и поворачивается вместе с кораблём. Нажатие колеса мыши исключает цель из огня; ЛКМ по обычному блоку или в небо снимает назначение.
- **Блоки памяти** расширяют списки и сеть.

</details>

<details>
<summary><b>🛡️ Транспондеры «свой-чужой»</b></summary>

- Транспондеры с **кодами**, **зонами защиты** (корабль, радиус или оба) и **наследованием** (кого в зоне беречь).
- У вычислителя — белый или чёрный список кодов. Корабли и контрапшены с принятым транспондером — свои.
- **Через свою зону** вычислитель не стреляет.

</details>

<details>
<summary><b>🎥 Камеры</b></summary>

- Поворотные камеры наблюдения, которые помнят последний взгляд. Смотрите через камеру с **монитора камер**: пушки наводятся туда, куда вы смотрите, **ЛКМ — огонь** (зажать — очередь).
- Можно выбрать, какими орудиями управляет камера. Цели на движущихся кораблях Sable — с упреждением. Курсор в воздухе — орудия смотрят по направлению взгляда.
- **Для камеры вычислитель не обязателен**: достаточно камеры, монитора камер и орудий (станки CBC или сборные орудия) в одной радарной сети — пока через камеру смотрят, она сама наводит их и стреляет; выбор орудий камеры тоже работает.
- **Камеры в выгруженных чанках** остаются в списке монитора и, пока через них не смотрят, ничего не грузят. Просмотр через дальнюю камеру грузит территорию вокруг неё, как будто там стоит игрок (дальность прорисовки сервера, с экраном загрузки).
- **Камера-целеуказатель** (чёрная; камера + лазерный целеуказатель): через неё назначают цели сети, как лазерным целеуказателем (ЛКМ — назначить, колесо — исключить); пушки она не наводит и не стреляет — автоприцеливание работает.

</details>

<details>
<summary><b>🔧 Свои орудия (Create Aeronautics / Sable)</b></summary>

- Соберите башню на **подшипниках-шарнирах** Aeronautics или **подшипниках орудия** этого мода: **прицел**, **приводы орудия** (курс и наклон от любых валов, передаточное число выучивается само) и **передатчики орудийной сети**, объединяющие части в одно орудие.
- **Привод орудия** с Create Aeronautics: вал питания проходит насквозь, выход — шестерня; ставьте привод вплотную к кольцу-шестерне подшипника или к шестерне на валу станка. Третий значок на приводе — **скорость выхода** (1–100 %) и **реверс**. Вторая вариация — **привод орудия (выход валом)**: вращение входит с одной стороны, выход валом — с другой; варианты переделываются друг в друга крафтом одного блока (как коробка передач и вертикальная коробка Create). Без Aeronautics — вход сзади, выход спереди. Два привода на одной оси (одно кольцо или линия валов): крутит один, второй ждёт в резерве и подхватывает, если у первого пропало вращение.
- **Подшипник орудия** (только с Create Aeronautics; крафт из поворотного подшипника Aeronautics и 4 пружин): работает как поворотный подшипник Aeronautics — кольцо-шестерня, вал через пластину, режимы блокировки, — но гасит инерцию, башня не перелетает угол и не раскачивается даже с тяжёлым стволом. 256 об/мин = 15°/тик. Работает и на собранном корабле: поворотная часть собирается прямо у подшипника, в ориентации корабля.
- Настройки орудия: тип (автопушка, среднее, большая, кастом), автоприцеливание, стрельба, основная пушка, имя.

</details>

<details>
<summary><b>🚀 Ракеты с наведением (нужен CBC Enchanced Shells 1.5.1+)</b></summary>

- **Нос с тепловым наведением** ставится последним в стек стартовой площадки. После пуска сам находит цель впереди — обзор 180° от направления носа, до 192 блоков, в прямой видимости — и ведёт к ней ракету; захваченную цель не меняет. Типы целей — из списка вычислителя: корабли Sable, игроки, враждебные мобы, сущности. **Тепловизор включается через 0,1–10 с** после старта (по умолчанию 2 с), чтобы ракета успела отойти от своего корабля.
- **Программируемый нос** подключается к радарной сети как камера и ведёт ракету на **выбранную цель сети** — назначенную на мониторе или лазерным целеуказателем, иначе на цель вычислителя, даже вне досягаемости пушек. Цель захватывается при пуске и потом не меняется. Режимы: **автопуск** по цели допустимого типа, **автопуск только по цели, назначенной вручную**, или **пуск по редстоуну**. **«Наведение через»** (1–15 с) — до этого ракета летит прямо по направлению пуска, например вверх из шахты, а не разворачивается в стенку.
- **Вкладка «Ракеты»** вычислителя (без CBC Enchanced Shells — серая, с надписью, что установить): автопуск **одиночными** (одна ракета на цель, время между пусками) или **очередью** (2–16 ракет, задержка между ракетами, пауза между очередями) и **свои разрешённые цели ракет** с уровнями приоритета — как у пушек. В сети из нескольких вычислителей действует вкладка главного.
- **Полёт**: ракета доворачивает на упреждённую точку встречи до ~6° за тик; пока есть топливо — летит прямо, без снижения; топливо кончилось — падает по баллистике. На снаряды и ракеты наведения нет — их сбивают пушки на вкладке «Перехват». Ракеты с носами самого Enchanced Shells летят как в этом моде.
- **Жидкостный ракетный заряд** на ведро топлива — вместо порохового на площадке (до 3 зарядов, можно вместе с порохом). Тяга полного заряда зависит от топлива: нефть и нафта — 0,5 с, лава — 1 с, топливо Diesel Generators — до 2,05 с, готовое топливо TFMG и Petrochem — до 5 с (пороховой заряд — 1,5 с; три заряда керосина — 15 с). Заправка дозатором, помпой или ведром; схематики Create ставят заряды заполненными.
- Ключ Create снимает нос с настройками, а крафт копирует настройки настроенного носа на ненастроенные.

</details>

<details>
<summary><b>🛩️ Мост автопилота (нужен Create: Flight Control)</b></summary>

- Блок есть **только с установленным Create: Flight Control** и крафтится из его деталей.
- Ведёт корабль Flight Control к **цели радарной сети**: назначенной на мониторе (своём или Create: Radars), иначе к цели главного вычислителя.
- **Отклонения для ведения цели** включаются по отдельности: **рыскание** (нос на цель по курсу), **крен** (в сторону поворота) и **тангаж** (нос на угол места цели), с пределами крена и тангажа. Нос задаёт **индикатор направления вперёд** Flight Control (связывается инструментальным пистолетом).
- Режимы **«только поворот»**, **«только дальность»** и **«дальность и высота»** — дальность, высота над целью и предел скорости вписываются числами.
- Работает как **навигационный терминал** Flight Control: ведёт корабль через **регулятор скорости** и **регулятор угловой скорости**, связанные с компьютером управления полётом, а стабилизаторы на время полёта к цели выключает. Других объектов не ведёт: без цели корабль **висит** на месте или летит по **орбите** вокруг координаты или **маяка орбиты** своей сети (радиус, высота, направление, скорость по орбите, куда смотрит нос). Редстоун — пауза.

</details>

<details>
<summary><b>⚓ Стыковочный контроллер (нужны Create: Flight Control и Create Aeronautics)</b></summary>

- Один блок, две роли: **порт** (у портов, куда садятся — земля, станция, другой корабль) и **штекер** (на корабле у его портов). До **8 стыковочных портов** на контроллер — связь инструментальным пистолетом Flight Control с подсветкой, как у связей Flight Control.
- Мост ведёт корабль к **ближайшему свободному порту с номером штекера**, заранее разворачивая его так, чтобы каждый порт встал на свой, держит **дистанцию обхода** и облетает порт, пока не выйдет на его ось. Порты выдвигают контроллеры, сцепляются порты сами.
- Когда стыковаться: когда нет цели или по сигналу редстоуна. Пока корабль пристыкован, его двигатели Flight Control выключены, пушки неактивны.
- Сигнал редстоуна на контроллере-порте блокирует его: пристыкованный корабль не расстыкуется, к свободному порту не пристыкуются.
- Стыковка «нет цели» с настроенной орбитой: пока все порты заняты или заблокированы, корабль летает по орбите.

</details>

<details>
<summary><b>💥 Перехват снарядов и ракет (нужен CBC Interception)</b></summary>

- Сбивает летящие **снаряды больших пушек** и **ракеты** (CBC, CBC Advanced Technologies и другие аддоны): фильтр угрозы, типы и приоритеты, «раньше долетит — первым».
- **Залп распределяется по пушкам:** пушка, первой взявшая снаряд, держит его, остальные пушки той же системы (радарной сети вычислителя) берут свободные снаряды того же уровня; свободных нет — помогают по самому опасному. Не связанные в одну сеть вычислители друг на друга не влияют.
- **Требуется дополнительный мод CBC Interception.** Без него снаряды CBC пролетают друг сквозь друга, поэтому перехват выключен: вкладка открывается, но её настройки закрыты серой пеленой с надписью, что установить.

</details>

<details>
<summary><b>↩️ Снаряды CBC бьются о настоящую поверхность</b></summary>

- Рикошет — по правилам самого CBC, но угол и отскок — от настоящей поверхности: **ступенька — склон 45°** со стороны скоса (снаряд отскакивает вбок по склону), **полублок — полублок**, у **повёрнутого корабля Sable** удар в лоб больше не выглядит касательным. И для снарядов аддонов CBC.
- Каждый рикошет пишется в журнал сервера.

</details>

<details>
<summary><b>📦 Требования и моды по желанию</b></summary>

**Требования**

- Minecraft **1.21.1**, NeoForge **21.1.228+**
- **Create** 6.0.x
- **Create Big Cannons** 5.10+
- **Create: Radars** 0.4.9.x или 5.x

**По желанию**

- **Create Aeronautics / Sable** — корабли как цели, транспондеры на кораблях, свои башни на подшипниках-шарнирах и подшипниках орудия
- **CBC Interception** — перехват снарядов и ракет
- **Create: Flight Control** — мост автопилота, стыковочный контроллер и маяк орбиты (0.8.3+; для стыковки ещё Create Aeronautics)
- **CBC Enchanced Shells 1.5.1+** — носы ракет с тепловым наведением и программируемый, жидкостный ракетный заряд (более старые версии не поддерживаются)
- **Create: The Factory Must Grow**, **Create: Diesel Generators**, **Create: Petrochem** — топливо для жидкостного ракетного заряда (Petrochem сам требует NeoForge 21.1.230+)
- **CBC Advanced Technologies** — нарезные стволы, тяжёлые и спаренные автопушки, ракеты (его физика выстрела учитывается)
- **CBC Neo Warfare** — роторные и средние пушки
- **CBC: Firepower Components** — компактные станки
- Любой мод с **FE**, например **Create Crafts & Additions** (электричество можно отключить в конфиге сервера: `energy.requirePower`)

</details>

<details>
<summary><b>⚠️ Известные проблемы</b></summary>

- **CBC Advanced Technologies 0.1.4c** сам по себе несовместим с CBC 5.11.4+ (вылет при выстреле и когда его ракета бьётся о блок). Ставьте **CBC: Advanced technologies crash fix** (проверено 1.1.4 с CBC 5.11.7) или CBC 5.11.3. Это не связано с этим модом.
- С **CBC 5.11.3** станки пушек на кораблях Sable в наших тестах не собираются (на земле работают); с CBC 5.11.7 собираются.
- **CBC: Firepower Components 0.4.4** (последний) сам запрещает CBC Enchanced Shells новее 1.3.0, а этому моду нужен Enchanced Shells 1.5.1+. Вместе они работают (проверено тестами), если сказать NeoForge не проверять это — строка в `config/fml.toml` сборки:
  `dependencyOverrides = { cbc_firepower_components = ["-cbc_enhanced_shells"] }`
- **Create: Radars 5.1.3** сам объявляет несовместимость с CBC: Advanced technologies crash fix 1.1.4 и CBC: Firepower Components 0.4.4 — вместе с ними игра не запускается; Create: Radars 5.0.1 работает.
- Не ставьте на тот же станок автоконтроллеры курса/наклона Create: Radars — вычислитель уступает такие станки им.

</details>

<details>
<summary><b>🌐 Языки и лицензия</b></summary>

- Языки: английский, русский.
- Лицензия: MIT. Внутри jar — только библиотека Sable companion (MIT); остальные моды — отдельные зависимости.

</details>

</details>

# 1.4 — changes since 1.2 (everything new in 1.3 and 1.4)

## English

### New
- **Designator Camera** (camera + Laser Designator; black with a green lens). Look through it from a Camera Monitor and designate targets for the network like with the Laser Designator: LMB designates or clears, wheel click excludes. It never aims or fires the guns, so auto-aim keeps working. The beam is visible to all players.
- **Laser Designator on a Sable ship**: the network's guns and rockets aim at the block you pointed at, not at the ship's centre; the point moves and turns with the ship.
- The computer's **Intercept** and **Rockets** tabs are always shown. Without CBC Interception / CBC Enchanced Shells the opened tab is greyed out with a note on what to install.

### Changed
- **CBC shells hit the real surface.** Ricochet follows CBC's own rules, but stairs are a 45° slope (from the sloped side), slabs are half blocks, and turned Sable ships no longer make a head-on hit look like a graze. Also for shells of CBC add-ons (CBC autocannons, CBC Advanced Technologies, CBC Neo Warfare).
- Every ricochet is written to the server log (the first 30 after start).
- A cannon with its own targets no longer aims at a hand-designated target of a type it is not allowed.
- The rocket features need **CBC Enchanced Shells 1.5.1 or newer** (with older versions a rocket's warhead flew off sideways or back after hitting a turned ship).

### Fixed
- **Server crash with the Gun Bearing on Sable.** When Sable moved the bearing plate into another sub-level (for example, when the turning part split in two), the server crashed every time that chunk loaded (`Constraint validation failed: pos2 does not fall within the plot of the second sub-level`). The bearing now follows its plate, and a world already saved in that state repairs itself on load — there is no need to delete the sub-level.
- With CBC Interception, guns could shoot down rockets of their own programmable noses.

### Performance (no change in behaviour)
- Target tracking computes the smoothing weights once per measurement instead of up to four times; the results are bit-for-bit the same.
- The radar monitor looks up Create: Radars methods once instead of on every update and every rendered frame (a method missing in the installed Create: Radars version used to throw an exception each time).
- Target type names are no longer rebuilt every tick.
- In a stress scene (4 fire control computers, 8 autocannons, 40 moving targets), target tracking uses about 20% less server time and the computers as a whole about 10–15% less.

### Tested
- 166 game tests with every supported set of mods: all add-ons, without CBC Enchanced Shells, with fuel mods, and only the required mods.

## Русский

### Новое
- **Камера-целеуказатель** (камера + лазерный целеуказатель; чёрная, с зелёной линзой). Через неё с монитора камер назначают цели сети, как лазерным целеуказателем: ЛКМ — назначить или снять, нажатие колеса — исключить. Пушки она не наводит и не стреляет, автоприцел продолжает работать. Луч видят все игроки.
- **Лазерный целеуказатель по кораблю Sable**: пушки и ракеты сети целятся в блок, в который ткнули, а не в центр корабля; точка движется и поворачивается вместе с кораблём.
- Вкладки **«Перехват»** и **«Ракеты»** вычислителя видны всегда. Без CBC Interception / CBC Enchanced Shells открытая вкладка закрыта серой пеленой с надписью, что установить.

### Изменено
- **Снаряды CBC бьются о настоящую поверхность.** Рикошет — по правилам самого CBC, но ступенька — склон 45° (со стороны скоса), полублок — полублок, а у повёрнутого корабля Sable удар в лоб больше не выглядит касательным. И для снарядов аддонов CBC (автопушки CBC, CBC Advanced Technologies, CBC Neo Warfare).
- Каждый рикошет пишется в журнал сервера (первые 30 после запуска).
- Пушка со своими целями больше не наводится на цель, назначенную вручную, если её тип этой пушке не разрешён.
- Для ракет нужен **CBC Enchanced Shells 1.5.1 или новее** (со старыми боевая часть ракеты после попадания в повёрнутый корабль улетала вбок или назад).

### Исправлено
- **Вылет сервера с подшипником орудия на Sable.** Когда Sable переносил пластину подшипника в другой под-уровень (например, поворотная часть раскалывалась надвое), сервер падал при каждой загрузке этого чанка (`Constraint validation failed: pos2 does not fall within the plot of the second sub-level`). Теперь подшипник следует за пластиной, а мир, уже сохранённый в таком состоянии, чинится сам при загрузке — удалять под-уровень не нужно.
- С CBC Interception пушки могли сбивать ракеты своих же программируемых носов.

### Производительность (без изменений в работе)
- Сопровождение целей считает веса сглаживания один раз на замер, а не до четырёх раз; результат тот же до последнего бита.
- Радарный монитор ищет методы Create: Radars один раз, а не при каждом обновлении и в каждом кадре (метод, которого нет в установленной версии Create: Radars, каждый раз ещё и бросал исключение).
- Имена типов целей больше не собираются заново каждый тик.
- В нагрузочной сцене (4 вычислителя, 8 автопушек, 40 движущихся целей) сопровождение целей тратит примерно на 20% меньше времени сервера, вычислители в целом — на 10–15% меньше.

### Проверено
- 166 игровых тестов во всех поддерживаемых сборках: все аддоны, без CBC Enchanced Shells, с модами топлива и только обязательные моды.

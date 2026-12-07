# 1.4 — changes since 1.3.1

## English
- **Optimization, no change in behaviour.** The mod was profiled in a stress scene (4 fire control computers, 8 autocannons, a 3x2 radar monitor, 2 cameras, 40 moving targets) and its hot spots were reworked:
  - target tracking computes the smoothing weights of a track once per measurement instead of up to four times — the fitted position, velocity and acceleration are bit-for-bit the same (checked on 20 000 random tracks, 688 000 measurements);
  - the radar monitor no longer looks up Create: Radars methods by reflection on every monitor update and every rendered frame (a method missing in the installed Create: Radars version used to throw an exception each time) — the lookup is done once;
  - entity type names of targets are no longer rebuilt every tick.
  - Result in the stress scene: target tracking takes about 20% less server time, the fire control computers as a whole about 10–15% less.
- **Fixed: server crash with the Gun Bearing on Sable.** When Sable moved the bearing plate into another sub-level (for example, the turning part split in two), the bearing kept holding the old sub-level; Sable rejected the joint ("Constraint validation failed: pos2 does not fall within the plot of the second sub-level") every tick, so the server crashed each time the chunk loaded. Now the bearing follows the plate to its new sub-level, and a world already saved in that state repairs itself on load.
- The Designator Camera is now black (with the same green lens).
- Tested again with every supported set of mods: all add-ons, without CBC Enchanced Shells, with fuel mods and minimal (only required mods).

## Русский
- **Оптимизация без изменений в работе.** Мод прогнан через профилировщик в нагрузочной сцене (4 вычислителя, 8 автопушек, радарный монитор 3x2, 2 камеры, 40 движущихся целей), горячие места переделаны:
  - сопровождение цели считает веса сглаживания трека один раз на замер, а не до четырёх раз — положение, скорость и ускорение цели выходят те же до последнего бита (проверено на 20 000 случайных треков, 688 000 замеров);
  - радарный монитор больше не ищет методы Create: Radars через отражение при каждом обновлении и в каждом кадре (метод, которого нет в установленной версии Create: Radars, каждый раз ещё и бросал исключение) — поиск делается один раз;
  - имена типов целей больше не собираются заново каждый тик.
  - Итог в нагрузочной сцене: сопровождение целей занимает примерно на 20% меньше времени сервера, вычислители в целом — на 10–15% меньше.
- **Исправлено: вылет сервера с подшипником орудия на Sable.** Когда Sable переносил пластину подшипника в другой под-уровень (например, поворотная часть раскалывалась надвое), подшипник продолжал держать старый под-уровень; Sable отвергал шарнир («Constraint validation failed: pos2 does not fall within the plot of the second sub-level») каждый тик, и сервер падал при каждой загрузке чанка. Теперь подшипник переходит на новый под-уровень пластины, а мир, уже сохранённый в таком состоянии, чинится сам при загрузке.
- Камера-целеуказатель теперь чёрная (линза по-прежнему зелёная).
- Заново проверено во всех поддерживаемых сборках: все аддоны, без CBC Enchanced Shells, с модами топлива и минимальная (только обязательные моды).

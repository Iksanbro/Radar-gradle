# 1.4 — changes since 1.3.1

## English
- **Optimization, no change in behaviour.** The mod was profiled in a stress scene (4 fire control computers, 8 autocannons, a 3x2 radar monitor, 2 cameras, 40 moving targets) and its hot spots were reworked:
  - target tracking computes the smoothing weights of a track once per measurement instead of up to four times — the fitted position, velocity and acceleration are bit-for-bit the same (checked on 20 000 random tracks, 688 000 measurements);
  - the radar monitor no longer looks up Create: Radars methods by reflection on every monitor update and every rendered frame (a method missing in the installed Create: Radars version used to throw an exception each time) — the lookup is done once;
  - entity type names of targets are no longer rebuilt every tick.
  - Result in the stress scene: target tracking takes about 20% less server time, the fire control computers as a whole about 10–15% less.
- Tested again with every supported set of mods: all add-ons, without CBC Enchanced Shells, with fuel mods and minimal (only required mods).

## Русский
- **Оптимизация без изменений в работе.** Мод прогнан через профилировщик в нагрузочной сцене (4 вычислителя, 8 автопушек, радарный монитор 3x2, 2 камеры, 40 движущихся целей), горячие места переделаны:
  - сопровождение цели считает веса сглаживания трека один раз на замер, а не до четырёх раз — положение, скорость и ускорение цели выходят те же до последнего бита (проверено на 20 000 случайных треков, 688 000 замеров);
  - радарный монитор больше не ищет методы Create: Radars через отражение при каждом обновлении и в каждом кадре (метод, которого нет в установленной версии Create: Radars, каждый раз ещё и бросал исключение) — поиск делается один раз;
  - имена типов целей больше не собираются заново каждый тик.
  - Итог в нагрузочной сцене: сопровождение целей занимает примерно на 20% меньше времени сервера, вычислители в целом — на 10–15% меньше.
- Заново проверено во всех поддерживаемых сборках: все аддоны, без CBC Enchanced Shells, с модами топлива и минимальная (только обязательные моды).

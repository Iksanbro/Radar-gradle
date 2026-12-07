# 1.4 — changes since 1.3 (1.3.1)

## English

### Fixed
- **Server crash with the Gun Bearing on Sable.** When Sable moved the bearing plate into another sub-level (for example, when the turning part split in two), the bearing kept holding the old sub-level, and the server crashed every time that chunk loaded (`Constraint validation failed: pos2 does not fall within the plot of the second sub-level`). The bearing now follows its plate to the new sub-level. A world already saved in that state repairs itself on load — there is no need to delete the sub-level.

### Changed
- The Designator Camera is now black (the lens stays green).

### Performance (no change in behaviour)
- Target tracking computes the smoothing weights once per measurement instead of up to four times; the results are bit-for-bit the same.
- The radar monitor looks up Create: Radars methods once instead of on every update and every rendered frame (a method missing in the installed Create: Radars version used to throw an exception each time).
- Target type names are no longer rebuilt every tick.
- In a stress scene (4 fire control computers, 8 autocannons, 40 moving targets), target tracking uses about 20% less server time and the computers as a whole about 10–15% less.

### Tested
- 166 game tests with every supported set of mods: all add-ons, without CBC Enchanced Shells, with fuel mods, and only the required mods.

## Русский

### Исправлено
- **Вылет сервера с подшипником орудия на Sable.** Когда Sable переносил пластину подшипника в другой под-уровень (например, поворотная часть раскалывалась надвое), подшипник продолжал держать старый под-уровень, и сервер падал при каждой загрузке этого чанка (`Constraint validation failed: pos2 does not fall within the plot of the second sub-level`). Теперь подшипник переходит на новый под-уровень вместе с пластиной. Мир, уже сохранённый в таком состоянии, чинится сам при загрузке — удалять под-уровень не нужно.

### Изменено
- Камера-целеуказатель теперь чёрная (линза по-прежнему зелёная).

### Производительность (без изменений в работе)
- Сопровождение целей считает веса сглаживания один раз на замер, а не до четырёх раз; результат тот же до последнего бита.
- Радарный монитор ищет методы Create: Radars один раз, а не при каждом обновлении и в каждом кадре (метод, которого нет в установленной версии Create: Radars, каждый раз ещё и бросал исключение).
- Имена типов целей больше не собираются заново каждый тик.
- В нагрузочной сцене (4 вычислителя, 8 автопушек, 40 движущихся целей) сопровождение целей тратит примерно на 20% меньше времени сервера, вычислители в целом — на 10–15% меньше.

### Проверено
- 166 игровых тестов во всех поддерживаемых сборках: все аддоны, без CBC Enchanced Shells, с модами топлива и только обязательные моды.

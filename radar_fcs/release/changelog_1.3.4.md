# 1.3.4 — changes since 1.3.3 (test version)

## English
- Ricochet diagnostics: the server log says at start whether the CBC ricochet fix is active; `ricochetLog = true` in the server config logs every ricochet decision (shell, block, ship, angle, chance, result).
- If a hit point is not at the block cell, the face is taken along the shell's path through the cell centre (before: CBC's own rules).

## Русский
- Диагностика рикошета: при запуске сервера в журнале — работает ли правка рикошета CBC; `ricochetLog = true` в конфиге сервера пишет каждое решение о рикошете (снаряд, блок, корабль, угол, шанс, итог).
- Если точка попадания не у клетки блока, грань берётся по пути снаряда через центр клетки (раньше — правила CBC).

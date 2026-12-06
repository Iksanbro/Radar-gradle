# 1.3.5 — changes since 1.3.4 (test version)

## English
- Fixed: the shell of a CBC Enchanced Shells rocket (ES 1.2.x) that hit a Sable ship flew off sideways or back towards the launcher, depending on the ship's heading — it looked like a ricochet even on a head-on hit. It now keeps the rocket's flight direction.
- The ricochet rule (only below 80° to the surface) now also covers shells of any CBC addon: a ricochet at 80° or more is blocked whatever projectile decided it.
- Every ricochet is written to the server log (the first 30 after start) without changing the config.

## Русский
- Исправлено: снаряд ракеты CBC Enchanced Shells (ES 1.2.x), попавшей в корабль Sable, улетал вбок или назад к пусковой — смотря как развёрнут корабль, — это выглядело как рикошет даже при ударе в лоб. Теперь он летит дальше по направлению ракеты.
- Правило рикошета (только под углом к поверхности меньше 80°) распространяется и на снаряды аддонов CBC: рикошет под 80° и больше запрещён, какой бы снаряд его ни решил.
- Каждый рикошет пишется в журнал сервера (первые 30 после запуска) без правки конфига.

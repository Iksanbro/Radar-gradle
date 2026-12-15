# 1.5 — changes since 1.4

## English
**New**
- Interception spreads over a salvo: each gun takes its own incoming projectile. Computers of different networks never affect each other.
- Computer priority in a radar network (1–99, set on the Status tab): the main computer controls the network guns, target and rockets; the others are backups.
- Mouse wheel zoom in the Radar Monitor window.
- Drop settings per target type: drop static, standing time, drop moving and drop after N shots — each type has its own (old settings carry over to every type).

**Changed**
- Drop after N shots: the guns move to the next target, and the old one stays a target but goes to the end of its priority group (shared by all guns).
- With Create Aeronautics the Gun Drive's shaft passes through and its output is a cogwheel. Builds where a drive touched a cannon mount with its shaft need a cogwheel on the mount shaft and the drive beside it.
- Gun Bearing: 256 RPM = 15°/tick.
- The Gun Drive's hitbox is a pixel smaller, so turning structures don't rub against it.
- The Designator Camera is black.

**Fixed**
- "Drop moving targets" no longer turns interception off.
- The barrel of a turret on Gun Bearings no longer lifts on fast far swings.
- Turrets on Gun Drives no longer sway or swing wildly, keep up with moving targets, and Create no longer breaks mounts behind a drive.
- A gun fires again at a target that stopped.
- A Gun Bearing on an assembled ship no longer sends its turning part far away or grabs another bearing's part.

## Русский
**Новое**
- Перехват распределяется по залпу: каждая пушка берёт свой летящий снаряд. Вычислители разных сетей друг на друга не влияют.
- Приоритет вычислителей в радарной сети (1–99, вкладка «Состояние»): главный управляет пушками, целью и ракетами сети, остальные — запасные.
- Приближение колесом в окне радарного монитора.
- Настройки сброса у каждого типа цели свои: сброс стоящих, время стояния, сброс движущихся и сброс после N выстрелов (старые настройки переносятся на все типы).

**Изменено**
- Сброс после N выстрелов: пушки переходят на следующую цель, а прежняя остаётся целью, но уходит в конец своей группы приоритета (общей для всех пушек).
- С Create Aeronautics вал проходит сквозь привод орудия, выход — шестерня. Постройки, где привод касался станка валом, нужно перестроить: шестерня на валу станка, привод рядом.
- Подшипник орудия: 256 об/мин = 15°/тик.
- Хитбокс привода орудия на пиксель меньше — поворотные постройки о него не трутся.
- Камера-целеуказатель — чёрная.

**Исправлено**
- «Сбрасывать движущиеся цели» больше не выключает перехват.
- Ствол турели на подшипниках больше не задирает при резком развороте.
- Орудия на приводах не раскачиваются и не мечутся, успевают за движущейся целью; Create больше не ломает станки за приводом.
- Пушка снова стреляет по остановившейся цели.
- Подшипник орудия на собранном корабле больше не уносит поворотную часть и не захватывает чужую.

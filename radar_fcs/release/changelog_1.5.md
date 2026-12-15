# 1.5 — changes since 1.4

## English
**New**
- Interception: guns of one system spread over a salvo — each gun takes a different incoming projectile while free ones remain, instead of all firing at the same one. Computers not linked into one radar network never affect each other.
- Computer priority in a radar network (1–99, lower is more important): the first computer of a network gets 1, each next one gets the next number; set it on the Status tab. The main computer controls the network guns, the network target and the rocket salvo; the others are backups and take over when it stops.
- Mouse wheel over the map in the Radar Monitor window zooms in (only in the window).

**Changed**
- Drop after N shots: once a gun has fired N shots at a target, the target is not dropped any more — it becomes the last in its priority group (type) for all guns of the computer (shared priorities), they move to the next target and come back to it when nothing else is left.
- With Create Aeronautics the Gun Drive's power shaft passes straight through it, and its output is a cogwheel in the middle — place the drive right next to a Gun Bearing ring, a Swivel Bearing or a cogwheel on a cannon mount shaft. Builds where a drive touched a cannon mount with its shaft need a cogwheel on the mount shaft and the drive beside it.
- Gun Bearing speed: 256 RPM on the ring = 15°/tick (300°/s), the fastest speed at which a turret still holds its target; slower speeds scale down.
- The Gun Drive's physical hitbox is one pixel smaller on each side, so a turning structure next to it no longer rubs against it.
- The Designator Camera is black.

**Fixed**
- "Drop moving targets" no longer turns interception off: shells and rockets always move and are not dropped by the static/moving options any more.
- The barrel of a turret on Gun Bearings no longer lifts by several degrees when the turret swings far and fast.
- A gun fires again at a mob that stopped, and when it was loaded after the target was taken.
- Guns on Gun Drives (e.g. several cannon mounts on one Gun Bearing) no longer sway uncontrollably, keep up with moving targets and swing quickly when the target jumps; Create no longer breaks mounts or shafts behind a drive.
- A turret on Gun Bearings no longer swings wildly when its drive turns the ring through a shaft or a large cogwheel.
- A Gun Bearing placed on an assembled structure (a Sable ship) no longer sends its turning part ~28 million blocks away; disassembly returns the blocks onto the structure.
- A Gun Bearing whose turning part was removed no longer grabs another bearing's turning part.

## Русский
**Новое**
- Перехват: пушки одной системы распределяются по залпу — каждая берёт свой летящий снаряд, пока есть свободные, а не все стреляют по одному. Вычислители, не связанные в одну радарную сеть, друг на друга не влияют.
- Приоритет вычислителей в радарной сети (1–99, меньше — главнее): первый вычислитель сети получает 1, каждый следующий — следующий номер; задаётся на вкладке «Состояние». Главный управляет пушками сети, целью сети и ракетным залпом, остальные — запасные и берут управление, когда он останавливается.
- Колесо мыши над картой в окне радарного монитора — приближение (только в окне).

**Изменено**
- Сброс после N выстрелов: когда пушка сделала по цели N выстрелов, цель больше не выкидывается — она становится последней в своей группе приоритета (по типу) для всех пушек вычислителя (приоритеты общие), пушки переходят на следующую цель и возвращаются к этой, когда других нет.
- С Create Aeronautics вал питания проходит сквозь привод орудия насквозь, а выход — шестерня посередине: ставьте привод вплотную к кольцу подшипника орудия, подшипнику-шарниру или шестерне на валу станка CBC. Постройки, где привод касался станка валом, нужно перестроить: шестерня на валу станка, привод рядом с ней.
- Скорость подшипника орудия: 256 об/мин на кольце = 15°/тик (300°/с) — наибольшая скорость, при которой турель держит цель; меньше — пропорционально.
- Физический хитбокс привода орудия на пиксель меньше с каждой стороны: поворотная постройка рядом больше не трётся о него.
- Камера-целеуказатель — чёрная.

**Исправлено**
- «Сбрасывать движущиеся цели» больше не выключает перехват: снаряды и ракеты летят всегда, сброс статичных и движущихся их больше не касается.
- Ствол турели на подшипниках орудия больше не задирает на несколько градусов при резком развороте далеко.
- Пушка снова стреляет по остановившемуся мобу и если её зарядили, когда цель уже была взята.
- Орудия на приводах (например, несколько станков на одном подшипнике орудия) больше не раскачиваются, успевают за движущейся целью и быстро разворачиваются, когда цель прыгает; Create больше не ломает станки и валы за приводом.
- Турель на подшипниках больше не мечется, если привод крутит кольцо через вал или большую шестерню.
- Подшипник орудия на уже собранной постройке (корабле Sable) больше не отправляет поворотную часть за ~28 млн блоков; разборка возвращает блоки на постройку.
- Подшипник, чью поворотную часть удалили, больше не захватывает поворотную часть другого подшипника.

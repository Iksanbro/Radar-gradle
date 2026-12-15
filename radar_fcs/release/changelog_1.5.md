# 1.5 — changes since 1.4

## English
**New**
- Interception: guns spread over a salvo — each gun takes a different incoming projectile while free ones remain, instead of all firing at the same one.
- Mouse wheel over the map in the Radar Monitor window zooms in (only in the window).

**Changed**
- With Create Aeronautics the Gun Drive's power shaft passes straight through it, and its output is a cogwheel in the middle — place the drive right next to a Gun Bearing ring, a Swivel Bearing or a cogwheel on a cannon mount shaft. Builds where a drive touched a cannon mount with its shaft need a cogwheel on the mount shaft and the drive beside it.
- Gun Bearing speed: 256 RPM on the ring = 15°/tick (300°/s), the fastest speed at which a turret still holds its target; slower speeds scale down.
- The Gun Drive's physical hitbox is one pixel smaller on each side, so a turning structure next to it no longer rubs against it.
- The Designator Camera is black.

**Fixed**
- The barrel of a turret on Gun Bearings no longer lifts by several degrees when the turret swings far and fast.
- A gun fires again at a mob that stopped, and when it was loaded after the target was taken.
- Guns on Gun Drives (e.g. several cannon mounts on one Gun Bearing) no longer sway uncontrollably, keep up with moving targets and swing quickly when the target jumps; Create no longer breaks mounts or shafts behind a drive.
- A turret on Gun Bearings no longer swings wildly when its drive turns the ring through a shaft or a large cogwheel.
- A Gun Bearing placed on an assembled structure (a Sable ship) no longer sends its turning part ~28 million blocks away; disassembly returns the blocks onto the structure.
- A Gun Bearing whose turning part was removed no longer grabs another bearing's turning part.

## Русский
**Новое**
- Перехват: пушки распределяются по залпу — каждая берёт свой летящий снаряд, пока есть свободные, а не все стреляют по одному.
- Колесо мыши над картой в окне радарного монитора — приближение (только в окне).

**Изменено**
- С Create Aeronautics вал питания проходит сквозь привод орудия насквозь, а выход — шестерня посередине: ставьте привод вплотную к кольцу подшипника орудия, подшипнику-шарниру или шестерне на валу станка CBC. Постройки, где привод касался станка валом, нужно перестроить: шестерня на валу станка, привод рядом с ней.
- Скорость подшипника орудия: 256 об/мин на кольце = 15°/тик (300°/с) — наибольшая скорость, при которой турель держит цель; меньше — пропорционально.
- Физический хитбокс привода орудия на пиксель меньше с каждой стороны: поворотная постройка рядом больше не трётся о него.
- Камера-целеуказатель — чёрная.

**Исправлено**
- Ствол турели на подшипниках орудия больше не задирает на несколько градусов при резком развороте далеко.
- Пушка снова стреляет по остановившемуся мобу и если её зарядили, когда цель уже была взята.
- Орудия на приводах (например, несколько станков на одном подшипнике орудия) больше не раскачиваются, успевают за движущейся целью и быстро разворачиваются, когда цель прыгает; Create больше не ломает станки и валы за приводом.
- Турель на подшипниках больше не мечется, если привод крутит кольцо через вал или большую шестерню.
- Подшипник орудия на уже собранной постройке (корабле Sable) больше не отправляет поворотную часть за ~28 млн блоков; разборка возвращает блоки на постройку.
- Подшипник, чью поворотную часть удалили, больше не захватывает поворотную часть другого подшипника.

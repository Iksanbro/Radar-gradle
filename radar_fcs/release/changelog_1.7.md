# 1.7 — changes since 1.6

## English
**New**
- Programmable Rocket Nose: **Guidance after** (1–15 s, default 1 s as before). Until then the rocket flies straight along the launch direction — e.g. up out of a silo instead of turning into the wall. Keep it just long enough to clear the silo: a long boost makes the rocket fast and its turns wide.

**Fixed**
- Custom gun on shafts no longer crawls towards the target in jerks after violent manoeuvres.
- Reversing or re-speeding the motor of a Gun Drive no longer confuses it (the turret used to rock in place with the target behind it).
- The Fire Control Computer no longer aims at its own turret's rotating part right after a Gun Bearing is re-assembled.
- Two Gun Drives on one ring (or one shaft line) no longer make Create break a drive: one drives, the other waits in reserve and takes over if the first loses power.
- An assembled CBC cannon is no longer lost or torn off its mount when a Gun Bearing is assembled or disassembled (e.g. "reset" with two right-clicks) or when Sable splits the ship or turret part the mount stands on: the cannon is disassembled first and moves with the mount (the computer re-assembles it).
- A custom gun whose barrel ended up pointing straight up no longer freezes there.
- A turret with a CBC cannon no longer jams after its Gun Bearing is re-assembled: Sable could mistake the turret part for a broken-off piece, and its super glue disappeared. The same is fixed for CBC cannons on ordinary Sable ships.
- Corrupted saved data of a Gun Bearing (edited world, broken schematic) no longer crashes the server.
- Heat-Seeking Rocket Nose: against Sable ships the rocket now steers to the full block nearest to the ship's centre instead of the centre itself, which is empty in hollow or frame-like ships.
- The Laser Target Designator and the Designator Camera can designate targets beyond the Radar Monitor's map (or hidden by its filters) as long as the network's radars see them. Such a target is shown at the edge of the screen with an arrow, and the target list in the monitor window includes targets off the map.

## Русский
**Новое**
- Программируемый нос ракеты: **«Наведение через»** (1–15 с, по умолчанию 1 с, как раньше). До этого ракета летит прямо по направлению пуска — например, вверх из шахты, а не разворачивается в стенку. Ставьте ровно столько, чтобы выйти из шахты: долгий разгон делает ракету быстрой, и она разворачивается широко.

**Исправлено**
- Сборное орудие на валах больше не доворачивает до цели рывками после резких манёвров.
- Разворот или смена скорости мотора привода орудия больше не сбивает привод (раньше при цели позади турель качалась на месте).
- Вычислитель больше не наводится на поворотную часть собственной турели сразу после пересборки подшипника орудия.
- Два привода орудия на одном кольце (или на одной линии валов) больше не ломают привод: крутит один, второй в резерве и подхватывает, если у первого пропало вращение.
- Собранная пушка CBC больше не пропадает и не отрывается от станка при сборке и разборке подшипника орудия (например, «сброс» двумя ПКМ) и когда Sable раскалывает корабль или поворотную часть, на которой стоит её станок: пушка сначала разбирается и едет вместе со станком (вычислитель соберёт её снова).
- Сборное орудие, ствол которого оказался направлен вертикально вверх, больше не застывает в этом положении.
- Турель с пушкой CBC больше не заклинивает после пересборки подшипника орудия: Sable мог принять поворотную часть за отколовшуюся, и её суперклей пропадал. То же исправлено для пушек CBC на обычных кораблях Sable.
- Испорченные данные подшипника орудия (правка мира, сломанная схематика) больше не роняют сервер.
- Нос ракеты с тепловым наведением: по кораблям Sable ракета летит в полноценный блок, ближайший к центру постройки, а не в сам центр — у полых и рамных построек он пустой, и ракета промахивалась.
- Лазерный целеуказатель и камера-целеуказатель назначают и цели за картой радарного монитора (или скрытые его фильтрами), если их видят радары сети. Такая цель показана у края экрана со стрелкой, а в списке целей окна монитора есть и цели за картой.

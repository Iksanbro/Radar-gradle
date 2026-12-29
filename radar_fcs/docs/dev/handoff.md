# Передача в новый чат (29.12.2026, версия 1.7)

Сначала - `radar_fcs/CLAUDE.md` (что делает мод, архитектура, сборка). Здесь то, чего там нет: состояние на сегодня,
правила автора, подготовка нового контейнера, открытые вопросы. `README.md`, `features.md` и `test-status.md` большие -
читать кусками через `grep -n`.

## Состояние
- Это мод для игры Minecraft 1.21.1 (NeoForge), аддон к Create, Create Big Cannons и Create: Radars. Код мода - только в
  `radar_fcs/`, корень репозитория (форк ModDevGradle) не трогать.
- Ветка `claude/dazzling-johnson-ce8kqu`, всё отправлено. Последняя правка кода мода - `b0ab95a`, jar - `a309ae0`;
  после них менялись только игровые тесты и заметки.
- Версия `1.7`: https://github.com/Iksanbro/Radar-gradle/raw/claude/dazzling-johnson-ce8kqu/radar_fcs/release/radar_fcs-1.7.jar
  (SHA-256 `ae7a5704f6808a790282e8e456300c1eb81bede679e3e760b3775b2b4d0d649c`).
- Последнее сделанное - тепловой нос целит в полноценный блок постройки (`features.md` п. 122). Следующая запись там - п. 123.
  Полная матрица на этом коде прогнана 29.12.2026: падений из-за мода нет (таблица ниже, подробности - `test-status.md`).
- Тексты для публикации соответствуют 1.7: `release/changelog_1.7.md`, `release/curseforge_description.html`,
  `release/modrinth_description.md`.

## Правила автора
- Отвечать по-русски. После каждой сборки - ссылка на jar и просьба проверить его антивирусом на ПК.
- Версию без просьбы не менять. Если 1.7 уже опубликована - предложить 1.7.1.
- Отправлять только в эту ветку, pull request без просьбы не создавать.
- Тесты - только затронутого правкой; полная матрица - по просьбе и перед выпуском версии.
- Ченджлог - кратко, без подробностей о тестах, относительно прошлой версии, английский и русский. Формат описания
  утверждён: менять только содержание.
- Файлы для автора прикреплять к ответу или давать полной ссылкой на GitHub: по пути в проекте они могут не открыться.
- Решения автора, которые не переделывать:
  - целеуказатель не наводится на блоки; ЛКМ по твёрдому блоку или в небо снимает цель;
  - вычислители, не связанные в одну сеть, друг на друга не влияют;
  - «сброс после N выстрелов» не убирает цель, а ставит её последней в своей группе, общее для всех пушек;
  - совместимости с печатной машинкой Wire Mod в моде нет: автор - разработчик Wire Mod, правка нужна там;
  - фикс антенны Create Radars сюда не возвращать (`handoff-radar-dish-fix.md`).
- Код и ресурсы чужих модов не копировать. Новые миксины в чужие моды и рефлексия - только если иначе никак: на них
  ругается антивирус автора.

## Новый контейнер
Кэш Gradle пуст, установочного скрипта у окружения нет: первый запуск - без `--offline`, дальше с ним быстрее.
Сеть - окружение `neoforge` (в Default сборка получает 403). Хост ассетов Minecraft `resources.download.minecraft.net` там не
разрешён, а игровым тестам ассеты не нужны: добавлять к прогонам `-x downloadAssets` и один раз создать заглушку
`printf 'assets_root=/nonexistent\nasset_index=17\n' > build/moddev/minecraft_assets.properties` (после первой компиляции).
Моды, которых нет в Modrinth Maven сборки, нужны для прогонов «все аддоны» и «моды топлива» (без них CBC-AT 0.1.4c роняет
сервер). Ссылки проверены 29.12.2026:
```bash
export M=${M:-$HOME/fcs_mods}
mkdir -p $M/extramods $M/fuelmods && cd $M/extramods
C=https://mediafilez.forgecdn.net/files D=https://cdn.modrinth.com/data
curl -sSfLO $C/9200/297/cbcatfix-1.1.4.jar
curl -sSfLO $C/9601/33/cbc-interception-1.21.1-1.0-release.jar
curl -sSfLo cbcmodernwarfare-0.0.6v+mc.1.21.1-neoforge.jar $C/8232/556/cbcmodernwarfare-0.0.6v%2Bmc.1.21.1-neoforge.jar
cp *.jar ../fuelmods/ && cd ../fuelmods
curl -sSfLO $D/USgVjXsk/versions/uDi14nbt/tfmg-1.2.0.jar
curl -sSfLO $D/ZM3tt6p1/versions/yzsE99E2/createdieselgenerators-1.21.1-1.3.16.jar
curl -sSfLO $D/evsgEBNC/versions/ei3FtAPI/petrochem-neoforge-1.21.1-1.3.3.jar
```

Прогоны - `./gradlew runGameTestServer <ключи>`, всего 227 тестов, полный прогон 3-6 минут:

| Сборка | Ключи | Итог 1.7 |
|---|---|---|
| Все аддоны | `-PfcsExtraMods=$M/extramods` | 227 из 227 |
| Минимальная | `-PfcsMinimal` | 227 из 227 |
| Без Enchanced Shells | `-PfcsNoEs -PfcsExtraMods=$M/extramods` | 227 из 227 |
| Моды топлива | `-Pneo_version=21.1.230 -PfcsExtraMods=$M/fuelmods` | 227 из 227 |
| Aeronautics 1.3.3 | `-Pneo_version=21.1.247 -Paeronautics_version=1.3.3+mc1.21.1 -PfcsExtraMods=$M/extramods` | 227 из 227 |
| Create Radars 5.1.3 (как у автора) | `-PfcsNoFpc -PfcsNoCbcAt -Pradars_runtime_version=5.1.3-1.21.1` | 227 из 227 |
| Старый CBC 5.11.3 | `-Pcbc_version=bsGaXKEd -Pradars_runtime_version=0.4.9.4-1.21.1 -PfcsNoFpc -PfcsNoCbcAt -PfcsNoEs` | 217 из 227, все 10 известны (ниже) |

- Только нужные тесты: `-PfcsTests=<подстроки имён методов в нижнем регистре через запятую>`, один тест - 25-40 с.
- Одновременно - не больше двух серверов (4 ядра, 15 ГБ) и только в разных копиях папки `radar_fcs`: `run/` общий.
- Известные падения на старом CBC (станки на постройках Sable там не собираются): `stressBearingTurretChaos`,
  `gunBearingTurretWithCbcMount`, `gunBearingTurretThroughIdlerAndLargeCog`, `stressSableMovesTurretWithAssembledCannon`,
  `gunBearingTurretOfThreeMountsHoldsSteady`, `stressTwoYawDrivesOnOneRing`, `shipBatteryEngagesShip`,
  `gunsNeverTargetTheirOwnShip`. В полном прогоне из-за корабля, оставшегося после последнего, падает и
  `shellsFromOwnZoneAreFriendly` (отдельно проходит).
- На Create Radars 0.4.9.4 падает и `radarDishDoesNotGlueNeighbours` - баг Create Radars, см. фикс антенны выше.

## Порядок правки
1. Код и игровой тест, который на старом коде падает.
2. Затронутые тесты: все аддоны и Create Radars 5.1.3; остальные сборки - по смыслу правки.
3. `./gradlew build coreTest`, затем `cp build/libs/radar_fcs-1.7.jar release/`.
4. Тексты: ченджлог, `features.md`, `test-status.md`; новая возможность - ещё README и описание
   (`python3 devtools/curseforge_description_html.py`).
5. Коммит, отправка, проверка ссылки на jar.

## Открытые вопросы (автор ещё не ответил)
- Пропускает ли антивирус текущий jar. Последний проверенный - `7f4705c` (SHA-256 `2c41b53e...`): 9 классов с
  `java/lang/reflect/Method`, 5 с `setAccessible`, 8 миксинов - с ним и сравнивать.
- Опубликована ли уже 1.7.
- Показывать ли у края экрана монитора цели за картой, по которым пушки стреляют сами (сейчас - только в списке окна).
- Обходить ли падение сервера из-за Sable («Body has been removed»): взрыв разрушает корабль, в котором застрял снаряд
  CBC. В стеке только Sable и CBC, см. конец п. 121.

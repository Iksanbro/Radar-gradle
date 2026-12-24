#!/usr/bin/env python3
"""Writes assets/bathhouse/lang/ru_ru.json and en_us.json (Russian is the primary language of the mod)."""
import glob
import json
import os
import re

import ponder_ru

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'bathhouse', 'lang')
PONDER = os.path.join(HERE, '..', 'src', 'main', 'java', 'com', 'radar', 'bathhouse', 'client', 'ponder')

# key: (russian, english)
L = {
    "itemGroup.bathhouse": ("Баня", "Bathhouse"),

    # ---- stove: fireboxes
    "block.bathhouse.steel_firebox": ("Стальная топка", "Steel Firebox"),
    "block.bathhouse.steel_firebox.tooltip": ("Ядро печи. Греет ровно, быстро разгорается.", "Stove core. Even heat, quick to start."),
    "block.bathhouse.cast_iron_firebox": ("Чугунная топка", "Cast Iron Firebox"),
    "block.bathhouse.cast_iron_firebox.tooltip": ("Ядро печи. Самая жаркая, но сушит воздух.", "Stove core. The hottest, but dries the air."),
    "block.bathhouse.brick_firebox": ("Кирпичная топка", "Brick Firebox"),
    "block.bathhouse.brick_firebox.tooltip": ("Ядро массивной печи: греется долго, жар держит ещё дольше.", "Core of a massive stove: slow to heat, holds heat even longer."),
    "block.bathhouse.heating_element": ("ТЭН-блок", "Heating Element"),
    "block.bathhouse.heating_element.tooltip": ("Ядро электропечи: работает от редстоун-сигнала, не дымит, зольник и труба не нужны.", "Electric stove core: runs on redstone, smokeless, needs no ash pit or chimney."),
    # ---- stove: parts
    "block.bathhouse.ash_pit": ("Зольник", "Ash Pit"),
    "block.bathhouse.ash_pit.tooltip": ("Под топкой: колосник и ящик для золы. Даёт тягу. Полный зольник (ПКМ — выгрести золу) душит огонь.", "Under the firebox: grate and ash drawer. Gives the draft. A full ash pit (right-click to empty) chokes the fire."),
    "block.bathhouse.closed_heater": ("Внутренняя каменка", "Inner Heater"),
    "block.bathhouse.closed_heater.tooltip": ("На топке: камни внутри печи, прямо в пламени. Лёгкий пар, мягкий жар: сама держит в парной около 72°C. Сердце парильни.", "On the firebox: stones inside the stove, in the flame. Light steam, soft heat: keeps the room at about 72 °C by itself. The heart of a steam lodge."),
    "block.bathhouse.open_heater": ("Внешняя каменка", "Outer Heater"),
    "block.bathhouse.open_heater.tooltip": ("На топке или поодаль, на трубе от неё: открытая сетка с камнями. Сухой жар для калильни: сама держит в парной около 97°C.", "On the firebox, or away from it on a pipe: an open stone basket. Dry heat for the ember room: keeps it at about 97 °C by itself."),
    "block.bathhouse.boiler": ("Котёл-парообразователь", "Steam Boiler"),
    "block.bathhouse.boiler.tooltip": ("На топке: залейте воду — даст пар для туманницы и сам держит в ней около 45°C.", "On the firebox: fill with water and it steams a mist hall, keeping it at about 45 °C by itself."),
    "block.bathhouse.water_tank": ("Бак для воды", "Water Tank"),
    "block.bathhouse.water_tank.tooltip": ("В трубе: греет воду горячими газами. Горячая вода в ковше даёт лёгкий пар и не трескает камни.", "In the flue: heats water with the hot gases. Hot water from the ladle makes light steam and never cracks stones."),
    "block.bathhouse.damper": ("Шибер", "Damper"),
    "block.bathhouse.damper.tooltip": ("В трубе. ПКМ — открыть/закрыть. Закрытый после прогорания держит жар; закрытый при топке — угар!", "In the flue. Right-click to open/close. Closed after the fire is out it keeps the heat; closed while burning: smoke!"),
    "block.bathhouse.fuel_tunnel": ("Топочный тоннель", "Fuel Tunnel"),
    "block.bathhouse.fuel_tunnel.tooltip": ("Перед дверцей топки, в стене: топите из предбанника, без дыма и сора в парной.", "In front of the firebox door, through the wall: stoke from the changing room, no smoke in the steam room."),
    "block.bathhouse.stove_cladding": ("Облицовка (талькохлорит)", "Soapstone Cladding"),
    "block.bathhouse.stove_cladding.tooltip": ("Сбоку от топки или каменки: больше теплоёмкость, мягче жар.", "Beside the firebox or heater: more heat capacity, softer heat."),
    "block.bathhouse.chimney": ("Дымоход", "Chimney"),
    "block.bathhouse.chimney.tooltip": ("Кирпичная труба. На печи — баня по-белому; в потолке парной при печи без своей трубы — по-серому.", "Brick flue. On the stove: heated white; in the ceiling for a stove without its own flue: gray."),
    "block.bathhouse.stove_pipe": ("Печная труба", "Stove Pipe"),
    "block.bathhouse.stove_pipe.tooltip": ("Стальная труба. Несёт дым и жар топки к внешней каменке, хоть через стену. Каждый блок трубы до каменки забирает 4% жара.", "Steel flue. Carries smoke and heat from the firebox to an outer heater, even through a wall. Every block of pipe before the heater takes 4% of the heat."),
    "bathhouse.tooltip.flue": ("Приставьте к боку трубы, каменки или топки (только не к дверце) — труба пойдёт вбок (крадучись — не соединится). На каждый блок вбок нужен блок вверх, иначе тяга слабеет.", "Put it against the side of a flue, a heater or a firebox (but not its door) and it turns sideways (sneak to keep them apart). Every block sideways needs one of height, or the draft gets weaker."),
    # ---- appliances and room
    "block.bathhouse.steam_generator": ("Парогенератор", "Steam Generator"),
    "block.bathhouse.steam_generator.tooltip": ("Залейте воду и подайте редстоун-сигнал: даёт пар и сам держит в парной около 45°C. Основа туманницы.", "Fill with water and give it redstone: makes steam and keeps the room at about 45 °C by itself. The basis of a mist hall."),
    "block.bathhouse.warm_lounger": ("Тёплый мраморный лежак", "Warm Marble Lounger"),
    "block.bathhouse.warm_lounger.tooltip": ("Подогреваемый мрамор (редстоун). В туманнице на нём парение идёт вдвое быстрее.", "Heated marble (redstone). In a mist hall sessions go twice as fast on it."),
    "block.bathhouse.bath_gauge": ("Банный термогигрометр", "Bath Thermo-hygrometer"),
    "block.bathhouse.bath_gauge.tooltip": ("Повесьте на стену закрытой парной: он определит тип бани, уровень парения и выдаст эффекты.", "Hang it in a closed steam room: it decides the bath type, the steam level and grants the buffs."),
    "block.bathhouse.bath_gauge.tooltip2": ("Левый циферблат — температура, правый — влажность. Зелёная лампа — баня готова, красная мигает — угар! ПКМ — подробный отчёт, компаратор — температура.", "Left dial: temperature, right dial: humidity. A green lamp means the bath is ready, a blinking red one means fumes! Right-click for a report; comparators read the temperature."),
    "block.bathhouse.smoke_vent": ("Волоковое окно", "Smoke Window"),
    "block.bathhouse.smoke_vent.tooltip": ("ПКМ — открыть или закрыть. Открытое выпускает дым, пар и немного тепла.", "Right-click to open or close. Open, it lets out smoke, steam and some heat."),
    # ---- water
    "block.bathhouse.water_barrel": ("Бочка для воды", "Water Barrel"),
    "block.bathhouse.water_barrel.tooltip": ("Восемь вёдер воды. В жаркой парной вода медленно греется.", "Holds eight buckets. In a hot room the water slowly warms up."),
    "block.bathhouse.wooden_basin": ("Деревянный таз", "Wooden Basin"),
    "block.bathhouse.wooden_basin.tooltip": ("Ведро воды: зачерпнуть ковшом или замочить веник.", "Holds one bucket: dip the ladle or soak a broom."),
    "block.bathhouse.copper_basin": ("Медный таз", "Copper Basin"),
    "block.bathhouse.copper_basin.tooltip": ("Два ведра воды. Медь быстро греется от воздуха парной.", "Holds two buckets. Copper quickly takes on the heat of the room."),
    "bathhouse.tooltip.vessel": ("ПКМ ведром, бутылкой или ковшом — налить и набрать; веником — замочить; пустой рукой — достать веник. Наполняется и дождём.", "Right-click with a bucket, bottle or ladle to pour and draw; with a broom to soak it; with an empty hand to take it out. Rain fills it too."),
    "bathhouse.vessel.empty": ("пусто", "empty"),
    "bathhouse.vessel.water": ("вода %s/%s вед., %s°C", "water %s/%s buckets, %s °C"),
    "bathhouse.vessel.soaking": ("веник замочен на %s%%", "broom %s%% soaked"),
    "bathhouse.vessel.soaked": ("веник распарен, можно доставать", "the broom is soaked, take it out"),
    "bathhouse.vessel.no_water": ("венику нужна вода", "the broom needs water"),
    # ---- plunge parts
    "block.bathhouse.plunge_wall_wood": ("Дубовая клёпка купели", "Oak Plunge Stave"),
    "block.bathhouse.plunge_wall_wood.tooltip": ("Стенка или дно купели: дуб со стальными обручами.", "Wall or floor of a plunge: oak with steel hoops."),
    "block.bathhouse.plunge_wall_composite": ("Композитная стенка купели", "Composite Plunge Wall"),
    "block.bathhouse.plunge_wall_composite.tooltip": ("Полимерная чаша в деревянной обшивке: лучше всех держит тепло.", "Polymer liner clad in wood: keeps the heat best."),
    "block.bathhouse.plunge_wall_tile": ("Плиточная стенка купели", "Tiled Plunge Wall"),
    "block.bathhouse.plunge_wall_tile.tooltip": ("Бетон с плиткой и мозаикой: чаша стоит в земле, поэтому вода в ней сама остывает для контраста. Тепло держит хуже дерева.", "Concrete with tiles and mosaic: the basin stands in the ground, so its water cools down for a contrast dip by itself. Keeps heat worse than wood."),
    "block.bathhouse.plunge_bench": ("Скамья купели", "Plunge Bench"),
    "block.bathhouse.plunge_bench.tooltip": ("Внутренняя скамья: сидя на ней, вы в воде по грудь. Обязательна в горячей купели.", "Inner bench: sitting on it the water reaches your chest. Required in a hot plunge."),
    "block.bathhouse.plunge_stove": ("Печь купели", "Plunge Stove"),
    "block.bathhouse.plunge_stove.tooltip": ("Дровяная печь: в стене (выносная) греет через одну грань, внутри чаши (встроенная) — всеми гранями.", "Wood stove: in the wall (outside) it heats through one face, inside the basin (built-in) through every face."),
    "block.bathhouse.plunge_chiller": ("Охладитель купели", "Plunge Chiller"),
    "block.bathhouse.plunge_chiller.tooltip": ("От редстоун-сигнала остужает воду студёной купели даже в жарких краях.", "Powered by redstone, cools a cold plunge even in hot lands."),
    "block.bathhouse.plunge_thermometer": ("Термометр купели", "Plunge Thermometer"),
    "block.bathhouse.plunge_thermometer.tooltip": ("Ставится в стенку купели на уровне края: находит чашу, держит температуру, отчёт по ПКМ.", "Goes into the plunge wall at rim height: finds the basin, keeps the temperature, right-click for a report."),
    "block.bathhouse.plunge_thermometer.tooltip2": ("Лёд или снег по термометру — остудить воду; цветок — заварить травы.", "Ice or snow on the thermometer chills the water; a flower steeps herbs."),
    "block.bathhouse.sawdust": ("Опилки", "Sawdust"),
    "block.bathhouse.sawdust.tooltip": ("Кедровые и липовые опилки — среда опилочной купели. В них вязнешь.", "Cedar and linden shavings: the medium of a sawdust plunge. You sink into them."),
    # ---- items
    "item.bathhouse.ladle": ("Банный ковш", "Bath Ladle"),
    "item.bathhouse.ladle.empty": ("Пустой", "Empty"),
    "item.bathhouse.ladle.cold": ("Холодная вода", "Cold water"),
    "item.bathhouse.ladle.hot": ("Горячая вода", "Hot water"),
    "item.bathhouse.ladle.tooltip": ("Одна порция воды: зачерпните из бочки, таза, бака печи, котла или водоёма; ПКМ по каменке — поддать пару.", "One portion of water: dip it into a barrel, basin, stove tank, cauldron or pond; right-click a heater to make steam."),
    "item.bathhouse.bath_broom": ("Банный веник", "Bath Broom"),
    "item.bathhouse.bath_broom.soaked": ("Распарен: хватит на %s взмахов", "Soaked: good for %s strokes"),
    "item.bathhouse.bath_broom.dry": ("Сухой: замочите в тазу или бочке (%s с в горячей воде, %s с в холодной)", "Dry: soak it in a basin or barrel (%s s in hot water, %s s in cold)"),
    "item.bathhouse.bath_broom.unfit": ("Веник сухой: лист летит, а толку мало. Замочите его в тазу или бочке", "The broom is dry: leaves fly and little else. Soak it in a basin or barrel"),
    "item.bathhouse.bath_broom.tooltip": ("Парение в парильне: ускоряет сеанс, лечит, засчитывается в ритуал (3 раза). В сухом жаре калильни пересыхает и обжигает.", "Whisking in a steam lodge: speeds up the session, heals, counts for the ritual (3 times). Dries out and scalds in an ember room."),
    "item.bathhouse.bath_broom.not_here": ("Веником парятся в готовой парильне", "Use the broom in a ready steam lodge"),
    "item.bathhouse.bath_broom.forbidden": ("В сухом жаре веник рассыпался и обжёг кожу!", "The broom crumbled in the dry heat and scalded your skin!"),
    "item.bathhouse.hand_thermometer": ("Ручной термометр", "Hand Thermometer"),
    "item.bathhouse.hand_thermometer.tooltip": ("ПКМ по блоку, воде или огню — узнать температуру: каменки, трубы, бочки, стены, купели. Лёгкий пар дают камни от 250 градусов.", "Right-click a block, water or fire to read its temperature: a heater, flue, barrel, wall or plunge. Stones make light steam from 250 degrees on."),
    "bathhouse.thermometer.reading": ("%s: %s — %s", "%s: %s — %s"),
    "bathhouse.thermometer.degrees": ("%s°C", "%s °C"),
    "bathhouse.thermometer.last": ("Последнее показание: %s", "Last reading: %s"),
    "bathhouse.thermometer.stones_ready": ("камни готовы, пар будет лёгкий", "the stones are ready for light steam"),
    "bathhouse.thermometer.stones_poor": ("камни прогреты не до конца, пара будет меньше", "the stones are not hot enough yet, less steam"),
    "bathhouse.thermometer.stones_cold": ("камни холодные, вода их только зальёт", "the stones are cold, water will only drown them"),
    "bathhouse.feel.freezing": ("мороз", "freezing"),
    "bathhouse.feel.cold": ("холодно", "cold"),
    "bathhouse.feel.cool": ("прохладно", "cool"),
    "bathhouse.feel.warm": ("тепло", "warm"),
    "bathhouse.feel.hot": ("горячо", "hot"),
    "bathhouse.feel.scalding": ("обжигает", "scalding"),
    "bathhouse.feel.glowing": ("раскалено", "red-hot"),
    "item.bathhouse.scrub_mitt": ("Рукавица-скребок", "Scrub Mitt"),
    "item.bathhouse.scrub_mitt.tooltip": ("Пилинг в туманнице: ускоряет сеанс, лечит, засчитывается в ритуал (2 раза).", "Scrubbing in a mist hall: speeds up the session, heals, counts for the ritual (2 times)."),
    "item.bathhouse.scrub_mitt.not_here": ("Рукавицей трутся в готовой туманнице", "Use the mitt in a ready mist hall"),

    # ---- effects (three parts each)
    "effect.bathhouse.purity": ("Чистота", "Purity"),
    "effect.bathhouse.satiety": ("Сытость", "Satiety"),
    "effect.bathhouse.cleansing": ("Очищение", "Cleansing"),
    "effect.bathhouse.fortitude": ("Крепость", "Fortitude"),
    "effect.bathhouse.prowess": ("Удаль", "Prowess"),
    "effect.bathhouse.steadfastness": ("Стойкость", "Steadfastness"),
    "effect.bathhouse.lightness": ("Лёгкость", "Lightness"),
    "effect.bathhouse.quick_hands": ("Быстрые руки", "Quick Hands"),
    "effect.bathhouse.knack": ("Сноровка", "Knack"),
    "effect.bathhouse.tempering": ("Закалка", "Tempering"),
    "effect.bathhouse.hardiness": ("Твёрдость", "Hardiness"),
    "effect.bathhouse.frostproof": ("Морозостойкость", "Frostproof"),
    "effect.bathhouse.bliss": ("Нега", "Bliss"),
    "effect.bathhouse.suppleness": ("Гибкость", "Suppleness"),
    "effect.bathhouse.featherlight": ("Невесомость", "Featherlight"),

    # ---- failed steaming: inverted parts at half strength
    "effect.bathhouse.clogged_pores": ("Забитые поры", "Clogged Pores"),
    "effect.bathhouse.stuffiness": ("Духота", "Stuffiness"),
    "effect.bathhouse.toxins": ("Шлаки", "Toxins"),
    "effect.bathhouse.frailty": ("Хилость", "Frailty"),
    "effect.bathhouse.limpness": ("Вялость", "Limpness"),
    "effect.bathhouse.unsteadiness": ("Шаткость", "Unsteadiness"),
    "effect.bathhouse.heaviness": ("Тяжесть", "Heaviness"),
    "effect.bathhouse.clumsiness": ("Неуклюжесть", "Clumsiness"),
    "effect.bathhouse.fumbling": ("Нерасторопность", "Fumbling"),
    "bathhouse.penalty": ("Неудачное парение — %s не задалась. Получено: %s", "Failed steaming: the %s went wrong. Received: %s"),
    "bathhouse.actionbar.failing": ("неудачное парение %s/%s с", "failed steaming %s/%s s"),

    # ---- bath types and variants
    "bathhouse.type.mist": ("Туманница", "Mist Hall"),
    "bathhouse.type.steam": ("Парильня", "Steam Lodge"),
    "bathhouse.type.ember": ("Калильня", "Ember Room"),
    "bathhouse.variant.white": ("по-белому", "(white)"),
    "bathhouse.variant.white.hint": ("у каждой топки своя труба, стены чистые", "every firebox has its own chimney, walls stay clean"),
    "bathhouse.variant.gray": ("по-серому", "(gray)"),
    "bathhouse.variant.gray.hint": ("у печи нет своей трубы, дым идёт через парную в дымоход в потолке; нагрев быстрый", "the stove has no flue of its own; smoke passes through the room into a ceiling flue; heats fast"),
    "bathhouse.variant.black": ("по-чёрному", "(black)"),
    "bathhouse.variant.black.hint": ("дым уходит только через дверь и волоковое окно; париться после прогорания и проветривания", "smoke leaves only through the door and smoke window; steam once the fire is out and the room aired"),
    "bathhouse.material.wood": ("дерево", "wood"),
    "bathhouse.material.stone": ("камень", "stone"),
    "bathhouse.material.glass": ("стекло", "glass"),
    "bathhouse.material.insulation": ("войлок", "felt"),
    "bathhouse.material.other": ("прочее", "other"),
    "bathhouse.chamber.none": ("без каменки", "no heater"),
    "bathhouse.chamber.closed": ("внутренняя каменка", "inner heater"),
    "bathhouse.chamber.open": ("внешняя каменка", "outer heater"),
    "bathhouse.chamber.boiler": ("котёл", "boiler"),
    "bathhouse.equipment.steam_source": ("парогенератор или печь с котлом", "steam generator or a stove with a boiler"),
    "bathhouse.equipment.closed_heater_stove": ("дровяная печь с внутренней каменкой", "wood stove with an inner heater"),
    "bathhouse.equipment.open_heater_stove": ("печь с внешней каменкой (дровяная или ТЭН)", "stove with an outer heater (wood or electric)"),
    "bathhouse.stones.excellent": ("отличные", "excellent"),
    "bathhouse.stones.good": ("хорошие", "good"),
    "bathhouse.stones.poor": ("плохие", "poor"),
    "bathhouse.stones.none": ("нет", "none"),

    # ---- steam levels and criteria
    "bathhouse.level.1": ("уровень парения 1", "steam level 1"),
    "bathhouse.level.2": ("уровень парения 2", "steam level 2"),
    "bathhouse.level.3": ("уровень парения 3", "steam level 3"),
    "bathhouse.criterion.canon.steam": ("массивная печь (кирпич или облицовка) с внутренней каменкой и зольником", "massive stove (brick or cladding) with an inner heater and ash pit"),
    "bathhouse.criterion.canon.ember": ("внешняя каменка на ТЭНе или топке с зольником", "outer heater on an electric element or a firebox with an ash pit"),
    "bathhouse.criterion.canon.mist": ("подогретый мраморный лежак", "heated marble lounger"),
    "bathhouse.criterion.finish.steam": ("дерево ≥ 80%", "wood ≥ 80%"),
    "bathhouse.criterion.finish.ember": ("дерево ≥ 80%", "wood ≥ 80%"),
    "bathhouse.criterion.finish.mist": ("камень ≥ 80%", "stone ≥ 80%"),
    "bathhouse.criterion.marble": ("мрамор ≥ 30%", "marble ≥ 30%"),
    "bathhouse.criterion.stones": ("каменка полна хороших камней", "heater full of good stones"),
    "bathhouse.criterion.steady": ("ровный климат", "steady climate"),
    "bathhouse.criterion.ritual.steam": ("веник ×3", "broom ×3"),
    "bathhouse.criterion.ritual.ember": ("поддать пару ×2", "throw water ×2"),
    "bathhouse.criterion.ritual.mist": ("рукавица ×2 или лежак", "mitt ×2 or lounger"),
    "bathhouse.criterion.unbroken": ("без перерывов", "no breaks"),
    "bathhouse.criterion.black": ("по-чёрному", "heated black"),
    "bathhouse.criterion.herbs": ("травы", "herbs"),
    "bathhouse.criterion.ideal_soak": ("ровная температура", "steady temperature"),
    "bathhouse.criterion.insulated": ("утеплённая чаша", "insulated basin"),
    "bathhouse.criterion.sawdust": ("опилки", "sawdust"),
    "bathhouse.criterion.warm_quality": ("хороший пар перед этим", "a good steam before"),
    "bathhouse.criterion.icy": ("вода 4–8°C", "water 4–8°C"),
    "bathhouse.criterion.cycle": ("второй круг", "second round"),

    # ---- problems
    "bathhouse.problem.no_room": ("Парная не найдена", "No steam room found"),
    "bathhouse.problem.leaky": ("Парная не замкнута (открыта дверь, люк или калитка) или в ней больше %s блоков воздуха", "The room is not closed (open door, trapdoor or gate) or holds more than %s blocks of air"),
    "bathhouse.problem.too_small": ("Слишком тесно: %s м³, нужно от %s м³", "Too cramped: %s m³, needs at least %s m³"),
    "bathhouse.problem.overheat": ("Опасный перегрев: %s°C", "Dangerous heat: %s °C"),
    "bathhouse.problem.equipment": ("Нет прибора: %s", "Missing: %s"),
    "bathhouse.problem.walls": ("Отделка: %s — %s%%, нужно не меньше %s%%", "Finish: %s %s%%, needs at least %s%%"),
    "bathhouse.problem.variant": ("%s не топится %s", "A %s cannot be heated %s"),
    "bathhouse.problem.temperature": ("Температура %s°C, нужно %s–%s°C", "Temperature %s °C, needs %s–%s °C"),
    "bathhouse.problem.humidity": ("Влажность %s%%, нужно %s–%s%%", "Humidity %s%%, needs %s–%s%%"),
    "bathhouse.problem.smoke": ("Дым %s%%: в бане %s нужно не больше %s%% — дождитесь прогорания и проветрите", "Smoke %s%%: a bath heated %s needs %s%% or less; let the fire burn out and air the room"),

    # ---- tooltips
    "bathhouse.tooltip.power": ("Мощность: %s кВт", "Power: %s kW"),
    "bathhouse.tooltip.stove_core": ("Печь собирается вокруг топки: снизу зольник, сверху каменка или котёл, выше труба.", "The stove is built around the firebox: ash pit below, heater or boiler on top, chimney above."),
    "bathhouse.tooltip.slot.below": ("Место: под топкой", "Goes: under the firebox"),
    "bathhouse.tooltip.slot.chamber": ("Место: прямо на топке", "Goes: right on the firebox"),
    "bathhouse.tooltip.slot.chamber_or_pipe": ("Место: на топке или на трубе от неё", "Goes: on the firebox, or on a pipe from it"),
    "bathhouse.tooltip.slot.flue": ("Место: в трубе (над каменкой или топкой)", "Goes: in the flue (above the heater or firebox)"),
    "bathhouse.tooltip.slot.front": ("Место: перед дверцей топки", "Goes: in front of the firebox door"),
    "bathhouse.tooltip.slot.side": ("Место: сбоку от топки или каменки", "Goes: beside the firebox or heater"),
    "bathhouse.tooltip.plunge_part": ("Часть купели", "Plunge part"),

    # ---- appliance / stove status
    "bathhouse.appliance.fuel_full": ("Топка полна", "The firebox is full"),
    "bathhouse.appliance.stones_cold": ("Камни холодные (%s°C) — вода просто стекает", "The stones are cold (%s °C); the water just runs off"),
    "bathhouse.appliance.core": ("нагрев %s°C", "core %s °C"),
    "bathhouse.appliance.fuel": ("топлива на %s", "fuel for %s"),
    "bathhouse.appliance.no_fuel": ("не топится", "not lit"),
    "bathhouse.appliance.power": ("мощность %s%%", "power %s%%"),
    "bathhouse.appliance.no_power": ("нет редстоун-сигнала", "no redstone signal"),
    "bathhouse.appliance.water": ("вода %s/%s вёдер", "water %s/%s buckets"),
    "bathhouse.appliance.no_water": ("нет воды", "no water"),
    "bathhouse.appliance.linked": ("в бане", "in a bath"),
    "bathhouse.appliance.unlinked": ("без термогигрометра", "no thermo-hygrometer"),
    "bathhouse.stove.no_firebox": ("Эта часть не стоит на печи: нужна топка", "This part is not on a stove: it needs a firebox"),
    "bathhouse.stove.tank_empty": ("Бак пуст", "The tank is empty"),
    "bathhouse.stove.damper_open": ("Шибер открыт", "Damper open"),
    "bathhouse.stove.damper_closed": ("шибер закрыт", "damper closed"),
    "bathhouse.stove.ash_taken": ("Зола выгребена: %s", "Ash taken out: %s"),
    "bathhouse.stove.stones": ("камни %s/%s (%s)", "stones %s/%s (%s)"),
    "bathhouse.stove.no_stones": ("Каменка пуста — заложите камни (базальт, чернокамень, туф, сланец…)", "The heater is empty: load stones (basalt, blackstone, tuff, deepslate…)"),
    "bathhouse.stove.stone_cracked": ("Плохой камень треснул от воды", "A poor stone cracked under the water"),
    "bathhouse.stove.no_ash_pit": ("нет зольника — слабая тяга", "no ash pit: weak draft"),
    "bathhouse.stove.ash": ("зольник %s/%s", "ash %s/%s"),
    "bathhouse.flue.out": ("труба", "chimney"),
    "bathhouse.flue.none": ("без трубы", "no chimney"),
    "bathhouse.flue.inside": ("труба кончается в парной", "the flue ends in the room"),
    "bathhouse.flue.blocked": ("труба перекрыта", "the flue is blocked"),
    "bathhouse.flue.pull": ("тяга трубы %s%%", "flue draft %s%%"),
    "bathhouse.stove.apart": ("каменка на трубе, блоков до неё: %s", "heater on the pipe, %s blocks away"),
    "bathhouse.stove.cladding": ("облицовка %s", "cladding %s"),
    "bathhouse.stove.holds": ("держит %s°C", "holds %s °C"),

    # ---- sounds
    "subtitles.bathhouse.gauge_tap": ("Стук по стеклу прибора", "Gauge glass tapped"),
    "subtitles.bathhouse.gauge_ready": ("Баня готова", "Bath is ready"),
    "subtitles.bathhouse.gauge_alarm": ("Колокольчик: угар", "Fume bell rings"),
    "subtitles.bathhouse.board_write": ("Мел скрипит по доске", "Chalk scratches"),

    # ---- clues: what one sees in the room after a tap on the gauge, and reads on the bath board
    "bathhouse.clue.no_room": ("Комната не закрыта", "The room is not closed"),
    "bathhouse.clue.ready": ("%s %s готова: можно париться до уровня %s", "%s %s is ready: you can reach level %s"),
    "bathhouse.clue.not_ready": ("%s ещё не готова: осмотритесь", "%s is not ready: look around"),
    "bathhouse.clue.nearly_ready": ("%s скоро будет готова", "%s will soon be ready"),
    "bathhouse.clue.fumes": ("Угар %s%%! Выходите", "Fumes %s%%! Get out"),
    "bathhouse.clue.some_fumes": ("Угар %s%%: пора проветрить", "Fumes %s%%: let in some air"),
    "bathhouse.clue.door": ("Открыто: сюда уходит жар", "Open: the heat gets out here"),
    "bathhouse.clue.opening": ("Здесь дыра", "There is a hole here"),
    "bathhouse.clue.too_large": ("Слишком просторно: %s блоков из %s", "Too large: %s blocks of %s"),
    "bathhouse.clue.no_walls": ("Повесьте прибор на стену закрытой комнаты, до %s блоков", "Hang it on the wall of a closed room of up to %s blocks"),
    "bathhouse.clue.too_small": ("Слишком тесно: %s блоков, нужно %s", "Too small: %s blocks, it needs %s"),
    "bathhouse.clue.smoke_leaves": ("Дым уходит: %s%%, нужно до %s%%", "The smoke leaves: %s%%, needs %s%%"),
    "bathhouse.clue.let_smoke_out": ("Откройте: дыма %s%%, а нужно до %s%%", "Open it: %s%% smoke, needs %s%%"),
    "bathhouse.clue.burns_black": ("Дрова горят: ждите снаружи", "The wood burns: wait outside"),
    "bathhouse.clue.smokes_without_ash_pit": ("Без зольника печь дымит сильнее", "Without an ash pit the stove smokes more"),
    "bathhouse.clue.flue_inside": ("Труба кончается в парной: выведите её наружу", "The flue ends in the room: lead it outside"),
    "bathhouse.clue.flue_blocked": ("Труба упёрлась сюда", "This blocks the flue"),
    "bathhouse.clue.damper": ("Шибер закрыт, а дрова горят!", "The damper is shut, and the wood burns!"),
    "bathhouse.clue.only_white": ("Туманнице нужна печь со своей трубой", "The stove of a Mist Hall needs its own flue"),
    "bathhouse.clue.no_stove.mist": ("Нужен парогенератор или печь с котлом", "It needs a steam generator or a stove with a boiler"),
    "bathhouse.clue.no_stove.steam": ("Нужна дровяная печь с внутренней каменкой", "It needs a wood stove with an inner heater"),
    "bathhouse.clue.no_stove.ember": ("Нужна печь с внешней каменкой", "It needs a stove with an outer heater"),
    "bathhouse.clue.wood_firebox": ("Нужна дровяная топка", "It needs a wood firebox"),
    "bathhouse.clue.chamber.mist": ("Сюда нужен котёл", "A boiler belongs here"),
    "bathhouse.clue.chamber.steam": ("Сюда нужна внутренняя каменка", "An inner heater belongs here"),
    "bathhouse.clue.chamber.ember": ("Сюда нужна внешняя каменка", "An outer heater belongs here"),
    "bathhouse.clue.no_fuel": ("Не топится: подбросьте дров", "No fire: put in some wood"),
    "bathhouse.clue.no_signal": ("Нужен сигнал редстоуна", "It needs a redstone signal"),
    "bathhouse.clue.no_water": ("Нужна вода", "It needs water"),
    "bathhouse.clue.warming": ("Греется: %s° из %s°", "Warming up: %s° of %s°"),
    "bathhouse.clue.reaches_only": ("Дотянет только до %s° из %s°", "It only gets to %s° of %s°"),
    "bathhouse.clue.too_weak": ("Дотянет только до %s° из %s°: нужна вторая печь или комната меньше", "It only gets to %s° of %s°: add a stove, or make the room smaller"),
    "bathhouse.clue.no_ash_pit": ("Сюда нужен зольник: без него огонь горит вполсилы", "An ash pit belongs here: without it the fire is weak"),
    "bathhouse.clue.ash_full": ("Зольник полон: выгребите золу", "The ash pit is full: empty it"),
    "bathhouse.clue.weak_pull": ("Тяга трубы %s%%: ей нужно больше высоты", "Flue draft %s%%: it needs more height"),
    "bathhouse.clue.window_open": ("Открыто: сюда уходит жар", "Open: the heat gets out here"),
    "bathhouse.clue.too_hot": ("Жарко: %s°, нужно до %s°. Откройте", "Too hot: %s°, needs %s°. Open it"),
    "bathhouse.clue.no_stones": ("Положите камни: базальт, туф, сланец", "Put in stones: basalt, tuff, deepslate"),
    "bathhouse.clue.stones_cold": ("Камни ещё холодные: %s°, пар будет со %s°", "The stones are cold: %s°, they steam from %s°"),
    "bathhouse.clue.too_dry": ("Сухо: %s%% из %s%%. Плесните на камни", "Too dry: %s%% of %s%%. Throw water on the stones"),
    "bathhouse.clue.too_humid": ("Сыро: %s%%, нужно до %s%%. Проветрите", "Too humid: %s%%, needs %s%%. Let in some air"),
    "bathhouse.clue.steaming_up": ("Пар набирается: %s%% из %s%%", "Steaming up: %s%% of %s%%"),
    "bathhouse.clue.walls.wood": ("Дерева %s%%, а нужно %s%%: замените эти блоки", "%s%% wood, needs %s%%: replace these blocks"),
    "bathhouse.clue.walls.stone": ("Камня %s%%, а нужно %s%%: замените эти блоки", "%s%% stone, needs %s%%: replace these blocks"),
    "bathhouse.clue.fails": ("%s с в такой бане — и она ослабит", "%s s in a bath like this will weaken you"),
    "bathhouse.clue.ash_pit": ("Зольник здесь — и +1 очко уровня", "An ash pit here adds a point"),
    "bathhouse.clue.cladding": ("Облицовка по бокам печи, ещё %s — и +1 очко", "%s more blocks of cladding beside the stove add a point"),
    "bathhouse.clue.lounger": ("Тёплый лежак — и +1 очко уровня", "A warm lounger adds a point"),
    "bathhouse.clue.lounger_cold": ("Подайте сигнал на лежак — и +1 очко", "Give the lounger a signal for one more point"),
    "bathhouse.clue.finish.wood": ("Дерева %s%%: с %s%% будет +1 очко", "%s%% wood: from %s%% on it adds a point"),
    "bathhouse.clue.finish.stone": ("Камня %s%%: с %s%% будет +1 очко", "%s%% stone: from %s%% on it adds a point"),
    "bathhouse.clue.marble": ("Мрамора %s%%: с %s%% будет +1 очко", "%s%% marble: from %s%% on it adds a point"),
    "bathhouse.clue.more_stones": ("Камней %s: с %s будет +1 очко", "%s stones: from %s on they add a point"),
    "bathhouse.clue.better_stones": ("Камни плохие: базальт или туф дадут +1 очко", "Poor stones: basalt or tuff add a point"),
    "bathhouse.clue.ritual.steam": ("Ритуал: веником ещё %s раз", "The ritual: %s more strokes with the broom"),
    "bathhouse.clue.ritual.ember": ("Ритуал: плеснуть на камни ещё %s раз", "The ritual: throw water %s more times"),
    "bathhouse.clue.ritual.mist": ("Ритуал: рукавицей ещё %s раз", "The ritual: rub %s more times with the mitt"),
    "bathhouse.clue.plunge.ready": ("%s готова: %s°", "%s is ready: %s°"),
    "bathhouse.clue.plunge.not_ready": ("Купель не готова", "The plunge is not ready"),
    "bathhouse.clue.plunge.temperature": ("%s: %s°, а нужно %s–%s°", "%s: %s°, it needs %s–%s°"),
    "bathhouse.clue.plunge.gap": ("Стенка прервана: сюда нужна стенка купели", "The wall is broken: a plunge wall belongs here"),
    "bathhouse.clue.plunge.rules.cold": ("Только после парной, %1$s–%2$s с, не прыгать", "Only after the steam room, %1$s–%2$s s, no jumping"),
    "bathhouse.clue.plunge.rules.hot": ("Сидеть на скамье %3$s с, но не дольше %4$s с", "Sit on the bench for %3$s s, but no more than %4$s s"),
    "bathhouse.clue.plunge.rules.sawdust": ("Сидеть в опилках %3$s с, но не дольше %4$s с", "Sit in the shavings for %3$s s, but no more than %4$s s"),
    "bathhouse.clue.plunge.herbs": ("Бросьте цветок: травы дают +1 очко", "Toss in a flower: herbs add a point"),
    "bathhouse.clue.plunge.insulated": ("Деревянные или композитные стенки от %s%% — +1 очко", "%s%% wooden or composite walls add a point"),
    "bathhouse.clue.plunge.icy": ("Вода до %s° даёт +1 очко", "Water of up to %s° adds a point"),
    "bathhouse.clue.plunge.too_weak": ("Дотянет только до %s°: добавьте печь или утеплите чашу", "It only gets to %s°: add a stove or insulate the basin"),
    "bathhouse.clue.plunge.too_hot": ("Бросьте льда или подождите", "Toss in some ice, or wait"),
    "bathhouse.clue.plunge.too_warm": ("Сама остынет только до %s°: бросьте льда или снега", "By itself it only cools to %s°: toss in ice or snow"),
    "bathhouse.clue.plunge.cooling": ("Остывает; со льдом быстрее", "Cooling down; ice makes it faster"),

    # ---- rewards and action bar
    "bathhouse.reward": ("Славно пропарились: %s %s — %s! Получено: %s", "A fine steam: %s %s — %s! Received: %s"),
    "bathhouse.reward.plunge": ("%s — %s! Получено: %s", "%s — %s! Received: %s"),
    "bathhouse.actionbar.progress": ("парение %s/%s с", "steaming %s/%s s"),
    "bathhouse.actionbar.not_ready": ("Баня не готова", "Bath not ready"),
    "bathhouse.climate.short": ("%s°C · %s%%", "%s °C · %s%%"),
    "bathhouse.climate.fumes": ("угар %s%%", "fumes %s%%"),
    "bathhouse.climate.smoke": ("дым %s%%", "smoke %s%%"),

    # ---- plunges
    "bathhouse.plunge.kind.cold": ("Студёная купель", "Cold Plunge"),
    "bathhouse.plunge.kind.hot": ("Горячая купель", "Hot Plunge"),
    "bathhouse.plunge.kind.sawdust": ("Опилочная купель", "Sawdust Plunge"),
    "bathhouse.plunge.problem.no_basin": ("Нет чаши: поставьте термометр в стенку купели на уровне края", "No basin: put the thermometer into the plunge wall at rim height"),
    "bathhouse.plunge.problem.too_big": ("Чаша больше %s блоков", "The basin is larger than %s blocks"),
    "bathhouse.plunge.problem.gap": ("Стенка прервана у %s %s %s: %s", "The wall is broken at %s %s %s: %s"),
    "bathhouse.plunge.problem.empty": ("Чаша пуста — налейте воды или насыпьте опилок", "The basin is empty: pour in water or add sawdust"),
    "bathhouse.plunge.problem.mixed": ("Вода и опилки вперемешку", "Water and sawdust mixed together"),
    "bathhouse.plunge.problem.half_empty": ("Заполнено %s из %s — нужно хотя бы наполовину", "Filled %s of %s: needs at least half"),
    "bathhouse.plunge.problem.too_small": ("Чаша слишком мала", "The basin is too small"),
    "bathhouse.plunge.problem.sawdust_needs_stove": ("Опилкам нужна печь купели", "Sawdust needs a plunge stove"),
    "bathhouse.plunge.problem.no_bench": ("В горячей купели нужна скамья", "A hot plunge needs a bench"),
    "bathhouse.plunge.stove_idle": ("заслонка прикрыта — тепло не нужно", "damper shut: no heat needed"),
    "bathhouse.plunge.herbs_added": ("Травы заварены", "Herbs steeped"),
    "bathhouse.plunge.temperature": ("%s°C (нужно %s–%s°C)", "%s °C (needs %s–%s °C)"),
    "bathhouse.plunge.herbs": ("с травами", "with herbs"),
    "bathhouse.plunge.cold_shock": ("Холодовой шок! В студёную купель — только после парильни или калильни.", "Cold shock! Only take the cold plunge after a steam lodge or ember room."),
    "bathhouse.plunge.abrupt": ("Резкое окунание! Не прыгайте в купель с разбега.", "Abrupt plunge! Don't run and jump into the plunge."),
    "bathhouse.plunge.head_under": ("Не окунайтесь в ледяную воду с головой!", "Don't duck your head under icy water!"),
    "bathhouse.plunge.chilled": ("Слишком долго в ледяной воде — переохлаждение!", "Too long in icy water: you're getting chilled!"),
    "bathhouse.plunge.dip_time": ("%s с (нужно %s–%s с)", "%s s (needs %s–%s s)"),
    "bathhouse.plunge.overload": ("Перегрузка сердца — пора выходить!", "Your heart is overloaded: time to get out!"),
    "bathhouse.plunge.soaked": ("нега получена · %s/%s с, не засиживайтесь", "bliss received · %s/%s s, don't overstay"),
    "bathhouse.plunge.too_deep_water": ("Вода выше груди — сядьте на скамью", "Water above the chest: sit on the bench"),
    "bathhouse.plunge.too_deep_sawdust": ("Опилки выше груди — отгребите немного", "Shavings above the chest: rake some out"),
    "bathhouse.plunge.ducking": ("Не погружайтесь с головой — сядьте ровно", "Don't duck under: sit up straight"),
    "bathhouse.plunge.too_cold": ("ещё не прогрелось", "not warm yet"),
    "bathhouse.plunge.too_hot": ("слишком горячо — подождите или добавьте льда", "too hot; wait or add ice"),
    "bathhouse.plunge.soak": ("отмокание %s/%s с", "soaking %s/%s s"),
    "bathhouse.plunge.contrast": ("Контраст", "Contrast"),
    "bathhouse.plunge.contrast.not_warm": ("Без прогрева в парной контраста не будет.", "No contrast without warming up in the steam room first."),
    "bathhouse.plunge.contrast.abrupt": ("Резкое окунание — контраст не засчитан.", "Abrupt plunge: contrast not counted."),
    "bathhouse.plunge.contrast.head_under": ("Окунание с головой — контраст не засчитан.", "Head under: contrast not counted."),
    "bathhouse.plunge.contrast.chilled": ("Переохлаждение — контраст не засчитан.", "Chilled: contrast not counted."),
    "bathhouse.plunge.contrast.too_short": ("Окунание %s с — слишком коротко для контраста.", "A %s s dip is too short for contrast."),
    "bathhouse.plunge.contrast.wrong_temperature": ("Вода не той температуры для контраста (нужно 4–12°C).", "Wrong water temperature for contrast (needs 4–12 °C)."),

    "death.attack.bathhouse.overheat": ("%1$s перегрелся в бане", "%1$s overheated in the bathhouse"),
    "death.attack.bathhouse.overheat.player": ("%1$s перегрелся в бане, спасаясь от %2$s", "%1$s overheated in the bathhouse while fleeing %2$s"),
}


def ponder():
    """The texts of the teaching scenes: the English ones out of the scenes, the Russian ones out of ponder_ru.py."""
    scenes = {}
    for path in sorted(glob.glob(os.path.join(PONDER, '*Scenes.java'))):
        with open(path, encoding='utf-8') as f:
            code = f.read()
        starts = list(re.finditer(r'new Script\(builder, util, "(\w+)", "([^"]+)"', code))
        for start, following in zip(starts, starts[1:] + [None]):
            body = code[start.end():following.start() if following else len(code)]
            scenes[start.group(1)] = (start.group(2), re.findall(r'"([^"]* [^"]*[.!?:])"\);', body))
    assert set(scenes) == set(ponder_ru.SCENES), set(scenes) ^ set(ponder_ru.SCENES)
    out = {}
    for scene, (title, texts) in scenes.items():
        title_ru, texts_ru = ponder_ru.SCENES[scene]
        assert len(texts) == len(texts_ru), '%s: %d texts, %d of them in Russian' % (scene, len(texts), len(texts_ru))
        out['bathhouse.ponder.%s.header' % scene] = (title_ru, title)
        for i, (en, ru) in enumerate(zip(texts, texts_ru)):
            # the game puts these through String.format
            out['bathhouse.ponder.%s.text_%d' % (scene, i + 1)] = (ru.replace('%', '%%'), en.replace('%', '%%'))
    with open(os.path.join(PONDER, 'BathPonders.java'), encoding='utf-8') as f:
        tags = re.findall(r'tag\(tags, "(\w+)", [\w.]+, "([^"]+)", "([^"]+)"', f.read())
    assert {t[0] for t in tags} == set(ponder_ru.TAGS)
    for tag, title, description in tags:
        title_ru, description_ru = ponder_ru.TAGS[tag]
        out['bathhouse.ponder.tag.%s' % tag] = (title_ru, title)
        out['bathhouse.ponder.tag.%s.description' % tag] = (description_ru, description)
    return out


if __name__ == '__main__':
    L.update(ponder())
    os.makedirs(ROOT, exist_ok=True)
    for index, name in ((0, 'ru_ru'), (1, 'en_us')):
        with open(os.path.join(ROOT, name + '.json'), 'w', encoding='utf-8') as f:
            json.dump({k: v[index] for k, v in L.items()}, f, ensure_ascii=False, indent=2)
            f.write('\n')
    print(len(L), 'keys written')

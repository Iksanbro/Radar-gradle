#!/usr/bin/env python3
"""Writes the mod's data: recipes, loot tables, tags; the font of pictures and the list of sounds. (Pictures: gen_textures.py, models: gen_models.py, texts: gen_lang.py.)

Run from the mod root:  python3 tools/gen_resources.py
"""
import json
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
NS = 'bathhouse'

FIREBOXES = ['steel_firebox', 'cast_iron_firebox', 'brick_firebox', 'heating_element']
APPLIANCES = ['steam_generator', 'warm_lounger']
FLUES = ['chimney', 'stove_pipe']
STOVE_PARTS = ['ash_pit', 'closed_heater', 'open_heater', 'boiler', 'water_tank', 'damper', 'fuel_tunnel', 'stove_cladding']
VESSELS = ['water_barrel', 'wooden_basin', 'copper_basin']
PLUNGE_PARTS = ['plunge_wall_wood', 'plunge_wall_composite', 'plunge_wall_tile', 'plunge_bench', 'plunge_stove',
                'plunge_chiller', 'plunge_thermometer', 'sawdust']


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write('\n')


def item(i):
    return {'tag': i[1:]} if i.startswith('#') else {'item': i}


def shaped(name, pattern, key, count=1):
    write(f'data/{NS}/recipe/{name}.json', {
        'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pattern,
        'key': {k: item(v) for k, v in key.items()},
        'result': {'count': count, 'id': f'{NS}:{name}'},
    })


def shapeless(name, ingredients, count=1):
    write(f'data/{NS}/recipe/{name}.json', {
        'type': 'minecraft:crafting_shapeless', 'category': 'misc',
        'ingredients': [item(i) for i in ingredients],
        'result': {'count': count, 'id': f'{NS}:{name}'},
    })


def data():
    blocks = FIREBOXES + STOVE_PARTS + FLUES + APPLIANCES + ['bath_gauge', 'smoke_vent'] + VESSELS + PLUNGE_PARTS
    for name in blocks:
        write(f'data/{NS}/loot_table/blocks/{name}.json', {
            'type': 'minecraft:block',
            'pools': [{
                'rolls': 1.0, 'bonus_rolls': 0.0,
                'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}'}],
                'conditions': [{'condition': 'minecraft:survives_explosion'}],
            }],
            'random_sequence': f'{NS}:blocks/{name}',
        })
    write(f'data/{NS}/loot_table/blocks/bath_board.json', {  # two blocks, one board
        'type': 'minecraft:block',
        'pools': [{
            'rolls': 1.0, 'bonus_rolls': 0.0,
            'entries': [{'type': 'minecraft:item', 'name': f'{NS}:bath_board', 'conditions': [
                {'condition': 'minecraft:block_state_property', 'block': f'{NS}:bath_board', 'properties': {'half': 'left'}}]}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}],
        }],
        'random_sequence': f'{NS}:blocks/bath_board',
    })

    write('data/minecraft/tags/block/mineable/pickaxe.json', {'values': [f'{NS}:{n}' for n in
          FIREBOXES + STOVE_PARTS + FLUES + APPLIANCES + ['copper_basin', 'plunge_stove', 'plunge_chiller', 'plunge_wall_tile']]})
    write('data/minecraft/tags/block/mineable/axe.json', {'values': [f'{NS}:{n}' for n in
          ['bath_gauge', 'bath_board', 'smoke_vent', 'water_barrel', 'wooden_basin', 'plunge_wall_wood', 'plunge_wall_composite', 'plunge_bench', 'plunge_thermometer']]})
    write('data/minecraft/tags/block/mineable/shovel.json', {'values': [f'{NS}:sawdust']})

    def opt(values):
        return [{'id': v, 'required': False} for v in values]

    write(f'data/{NS}/tags/block/bath_wood.json', {'values': opt([
        '#minecraft:logs', '#minecraft:planks', '#minecraft:wooden_slabs', '#minecraft:wooden_stairs',
        '#minecraft:wooden_doors', '#minecraft:wooden_trapdoors', '#minecraft:wooden_fences',
        '#minecraft:fence_gates', '#minecraft:wooden_pressure_plates', 'minecraft:barrel', 'minecraft:bookshelf',
        'minecraft:bamboo_mosaic', 'minecraft:bamboo_mosaic_slab', 'minecraft:bamboo_mosaic_stairs',
        'minecraft:bamboo_block', 'minecraft:stripped_bamboo_block'])})

    stone_families = ['stone', 'cobblestone', 'mossy_cobblestone', 'stone_brick', 'mossy_stone_brick', 'smooth_stone',
                      'andesite', 'polished_andesite', 'diorite', 'polished_diorite', 'granite', 'polished_granite',
                      'cobbled_deepslate', 'polished_deepslate', 'deepslate_brick', 'deepslate_tile',
                      'tuff', 'polished_tuff', 'tuff_brick', 'brick', 'mud_brick', 'sandstone', 'smooth_sandstone',
                      'cut_sandstone', 'red_sandstone', 'smooth_red_sandstone', 'quartz', 'smooth_quartz',
                      'prismarine', 'prismarine_brick', 'dark_prismarine', 'blackstone', 'polished_blackstone',
                      'polished_blackstone_brick', 'nether_brick', 'end_stone_brick', 'purpur']
    stone = ['#minecraft:stone_bricks', '#minecraft:terracotta', 'minecraft:calcite', 'minecraft:quartz_block',
             'minecraft:quartz_bricks', 'minecraft:quartz_pillar', 'minecraft:chiseled_quartz_block',
             'minecraft:stone_bricks', 'minecraft:bricks', 'minecraft:mud_bricks', 'minecraft:deepslate_bricks',
             'minecraft:deepslate_tiles', 'minecraft:tuff_bricks', 'minecraft:prismarine_bricks',
             'minecraft:polished_blackstone_bricks', 'minecraft:nether_bricks', 'minecraft:end_stone_bricks',
             'minecraft:purpur_block', 'minecraft:purpur_pillar', 'minecraft:deepslate', 'minecraft:dripstone_block',
             'minecraft:chiseled_stone_bricks', 'minecraft:chiseled_deepslate', 'minecraft:chiseled_tuff',
             'minecraft:chiseled_tuff_bricks', 'minecraft:chiseled_sandstone', 'minecraft:basalt', 'minecraft:smooth_basalt',
             'minecraft:polished_basalt', 'minecraft:packed_mud']
    for fam in stone_families:
        stone += [f'minecraft:{fam}', f'minecraft:{fam}_slab', f'minecraft:{fam}_stairs', f'minecraft:{fam}_wall']
    for color in ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray',
                  'cyan', 'purple', 'blue', 'brown', 'green', 'red', 'black']:
        stone += [f'minecraft:{color}_concrete', f'minecraft:{color}_glazed_terracotta']
    write(f'data/{NS}/tags/block/bath_stone.json', {'values': opt(sorted(set(stone)))})
    write(f'data/{NS}/tags/block/bath_marble.json', {'values': opt([
        'minecraft:calcite', 'minecraft:quartz_block', 'minecraft:smooth_quartz', 'minecraft:quartz_bricks',
        'minecraft:quartz_pillar', 'minecraft:chiseled_quartz_block', 'minecraft:quartz_slab', 'minecraft:quartz_stairs',
        'minecraft:smooth_quartz_slab', 'minecraft:smooth_quartz_stairs', 'minecraft:diorite', 'minecraft:polished_diorite',
        'minecraft:polished_diorite_slab', 'minecraft:polished_diorite_stairs', 'minecraft:white_concrete',
        'minecraft:white_glazed_terracotta', 'minecraft:white_terracotta'])})
    write(f'data/{NS}/tags/block/bath_glass.json', {'values': opt([
        '#c:glass_blocks', '#c:glass_panes', 'minecraft:glass', 'minecraft:glass_pane', 'minecraft:tinted_glass'])})
    # What keeps the heat in, by how well it does: see Insulation. (The c: tags also hold the bales of other mods: straw of
    # Farmer's Delight, flax of Supplementaries.)
    write(f'data/{NS}/tags/block/insulation/excellent.json', {'values': opt(['#minecraft:wool', 'supplementaries:feather_block'])})
    write(f'data/{NS}/tags/block/insulation/good.json', {'values': opt([
        'minecraft:hay_block', '#c:storage_blocks/wheat', '#c:storage_blocks/straw', '#c:storage_blocks/flax', 'farmersdelight:rice_bale',
        'minecraft:moss_block', 'minecraft:dried_kelp_block', '#c:storage_blocks/dried_kelp', f'{NS}:sawdust', '#minecraft:wool_carpets'])})
    write(f'data/{NS}/tags/block/insulation/fair.json', {'values': opt([
        '#minecraft:leaves', 'minecraft:snow_block', 'minecraft:packed_mud', 'minecraft:moss_carpet'])})
    write(f'data/{NS}/tags/block/bath_insulation.json', {'values': [
        f'#{NS}:insulation/excellent', f'#{NS}:insulation/good', f'#{NS}:insulation/fair']})

    # heater stones (item tags)
    write(f'data/{NS}/tags/item/heater_stones/excellent.json', {'values': opt([
        'minecraft:smooth_basalt', 'minecraft:basalt', 'minecraft:polished_basalt', 'minecraft:blackstone'])})
    write(f'data/{NS}/tags/item/heater_stones/good.json', {'values': opt([
        'minecraft:deepslate', 'minecraft:cobbled_deepslate', 'minecraft:tuff', 'minecraft:andesite',
        'minecraft:polished_andesite', 'minecraft:stone'])})
    write(f'data/{NS}/tags/item/heater_stones/poor.json', {'values': opt([
        'minecraft:cobblestone', 'minecraft:mossy_cobblestone', 'minecraft:granite', 'minecraft:diorite'])})

    write(f'data/{NS}/damage_type/overheat.json', {
        'exhaustion': 0.1, 'message_id': f'{NS}.overheat', 'scaling': 'never', 'effects': 'burning'})
    for tag in ('is_fire', 'bypasses_armor', 'no_knockback'):
        write(f'data/minecraft/tags/damage_type/{tag}.json', {'values': [f'{NS}:overheat']})

    # recipes: gauge and appliances
    shaped('bath_gauge', ['PGP', 'CRC'], {'P': '#minecraft:planks', 'G': 'minecraft:glass_pane',
                                          'C': 'minecraft:copper_ingot', 'R': 'minecraft:redstone'})
    shaped('bath_board', ['PPP', 'SCS', 'PPP'], {'P': '#minecraft:planks', 'S': 'minecraft:cobbled_deepslate', 'C': 'minecraft:bone_meal'})
    shaped('steam_generator', ['IGI', 'ICI', 'IRI'], {'I': 'minecraft:iron_ingot', 'G': 'minecraft:glass',
                                                      'C': 'minecraft:cauldron', 'R': 'minecraft:redstone'})
    shaped('warm_lounger', ['QQQ', 'CRC'], {'Q': 'minecraft:calcite', 'C': 'minecraft:copper_ingot', 'R': 'minecraft:redstone'})
    shapeless('smoke_vent', ['#minecraft:wooden_trapdoors', 'minecraft:iron_bars'])
    # stove
    shaped('steel_firebox', [' I ', 'IFI', 'III'], {'I': 'minecraft:iron_ingot', 'F': 'minecraft:furnace'})
    shaped('cast_iron_firebox', ['ICI', 'IFI', 'III'], {'I': 'minecraft:iron_ingot', 'C': '#minecraft:coals', 'F': 'minecraft:furnace'})
    shaped('brick_firebox', ['BBB', 'BFB', 'BBB'], {'B': 'minecraft:bricks', 'F': 'minecraft:furnace'})
    shaped('heating_element', ['III', 'RCR', 'III'], {'I': 'minecraft:iron_ingot', 'R': 'minecraft:redstone', 'C': 'minecraft:copper_ingot'})
    shaped('ash_pit', ['BXB', 'B B', 'BBB'], {'B': 'minecraft:brick', 'X': 'minecraft:iron_bars'})
    shaped('closed_heater', ['BIB', 'I I', 'BIB'], {'B': 'minecraft:bricks', 'I': 'minecraft:iron_ingot'})
    shaped('open_heater', ['X X', 'X X', 'XXX'], {'X': 'minecraft:iron_bars'})
    shaped('boiler', ['I I', 'ICI', 'III'], {'I': 'minecraft:copper_ingot', 'C': 'minecraft:cauldron'})
    shaped('water_tank', ['ICI', 'I I', 'III'], {'I': 'minecraft:iron_ingot', 'C': 'minecraft:copper_ingot'})
    shaped('damper', ['BIB'], {'B': 'minecraft:brick', 'I': 'minecraft:iron_ingot'})
    shaped('fuel_tunnel', ['B B', 'B B', 'B B'], {'B': 'minecraft:bricks'})
    shaped('stove_cladding', ['SC', 'CS'], {'S': 'minecraft:smooth_stone', 'C': 'minecraft:clay_ball'}, count=4)
    shaped('chimney', ['B B', 'B B', 'B B'], {'B': 'minecraft:brick'}, count=4)
    shaped('stove_pipe', ['I I', 'I I', 'I I'], {'I': 'minecraft:iron_ingot'}, count=8)
    # water
    shaped('water_barrel', ['P P', 'I I', 'PPP'], {'P': '#minecraft:planks', 'I': 'minecraft:iron_ingot'})
    shaped('wooden_basin', ['P P', 'SPS'], {'P': '#minecraft:planks', 'S': 'minecraft:stick'})
    shaped('copper_basin', ['C C', 'CCC'], {'C': 'minecraft:copper_ingot'})
    # plunge
    shaped('plunge_wall_wood', ['PIP', 'PIP'], {'P': '#minecraft:planks', 'I': 'minecraft:iron_ingot'}, count=4)
    shaped('plunge_wall_composite', ['PSP', 'PSP'], {'P': '#minecraft:planks', 'S': 'minecraft:slime_ball'}, count=4)
    shaped('plunge_wall_tile', ['TT', 'TT'], {'T': '#minecraft:terracotta'}, count=4)
    shaped('plunge_bench', ['PPP', 'S S'], {'P': '#minecraft:planks', 'S': 'minecraft:stick'}, count=2)
    shaped('plunge_stove', [' I ', 'IFI', ' I '], {'I': 'minecraft:iron_ingot', 'F': 'minecraft:furnace'})
    shaped('plunge_chiller', ['IRI', 'IPI', 'III'], {'I': 'minecraft:iron_ingot', 'R': 'minecraft:redstone', 'P': 'minecraft:packed_ice'})
    shapeless('plunge_thermometer', [f'{NS}:plunge_wall_wood', 'minecraft:glass_pane', 'minecraft:redstone'])
    shapeless('sawdust', ['#minecraft:logs'], count=8)
    # tools
    shapeless('ladle', ['minecraft:bowl', 'minecraft:stick'])
    shapeless('bath_broom', ['#minecraft:leaves', '#minecraft:leaves', '#minecraft:leaves', 'minecraft:stick', 'minecraft:string'])
    shapeless('scrub_mitt', ['#minecraft:wool', 'minecraft:leather', 'minecraft:string'])
    shaped('hand_thermometer', ['  G', ' R ', 'S  '], {'G': 'minecraft:glass_pane', 'R': 'minecraft:redstone', 'S': 'minecraft:stick'})

    write('pack.mcmeta', {'pack': {'description': 'Bathhouse resources', 'pack_format': 34}})


def font():
    """Small pictures as letters; the order is that of the enum Pictogram."""
    with open(os.path.join(ROOT, '..', 'java', 'com', 'radar', 'bathhouse', 'clue', 'Pictogram.java'), encoding='utf-8') as f:
        names = re.findall(r'\b[A-Z]{2,}\b(?=[,;])', f.read())
    chars = [chr(0xE000 + i) if i < len(names) else '\0' for i in range((len(names) + 7) // 8 * 8)]
    write(f'assets/{NS}/font/pictograms.json', {'providers': [{
        'type': 'bitmap', 'file': f'{NS}:font/pictograms.png', 'height': 8, 'ascent': 7,
        'chars': [''.join(chars[i:i + 8]) for i in range(0, len(chars), 8)],
    }]})


def sounds():
    """Sounds of the instruments, made of sounds that the game has."""
    def of(event, subtitle, volume, pitch):
        return {'subtitle': f'subtitles.{NS}.{subtitle}',
                'sounds': [{'name': f'minecraft:{event}', 'type': 'event', 'volume': volume, 'pitch': pitch}]}
    write(f'assets/{NS}/sounds.json', {
        'block.bath_gauge.tap': of('block.glass.hit', 'gauge_tap', 1.0, 1.9),
        'block.bath_gauge.ready': of('block.note_block.bell', 'gauge_ready', 0.8, 1.2),
        'block.bath_gauge.alarm': of('block.bell.use', 'gauge_alarm', 0.35, 1.9),
        'block.bath_board.write': of('ui.cartography_table.take_result', 'board_write', 0.7, 1.35),
    })


if __name__ == '__main__':
    import shutil
    for d in ('data/bathhouse/recipe', 'data/bathhouse/loot_table', 'data/bathhouse/tags', 'data/minecraft'):
        shutil.rmtree(os.path.join(ROOT, d), ignore_errors=True)
    data()
    font()
    sounds()
    print('resources written to', os.path.normpath(ROOT))

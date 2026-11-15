"""
Writes CRRP's Polytone colour maps for Conquest of Arborea's biomes (fabric/src/main/resources/resourcepacks/rp_crrp):

    python tools/crrp_palettes.py --acrp <ArdaCraft polytone dir> --jar <minecraft 26.1.2 client jar>
                                  [--arborea <Arborea src/main/resources>] [--grass <CR Main colormap/grass.png>]
                                  [--foliage <CR Main colormap/foliage.png>]

Per the user (2026-10-29): the ArdaCraft showcase maps' colour palettes come in as biomes of their own (Arborea's
palette biomes), never remapped onto existing ones, and the main tree species get colours of their own.

- Every Arborea biome gets its own column of the colour maps, from 64 on. The five it already had used to share a
  vanilla biome's column; they keep exactly the colours that column gave them.
- The palette biomes' columns are copied whole from the ArdaCraft colour map of the same family, at the column of
  the biome each palette came from (so their colour by height comes too). Fog and sky stay the template biome's and
  water is one colour per family: Arborea mixes a family's members at about 30 blocks, so anything but grass and leaves
  would show as blotches (per the user, 2026-10-30). ArdaCraft's river, ocean and jungle columns come in as palettes of
  their own that way; those vanilla biomes themselves never join a mix.
- Water on Arborea's biomes is one flat colour per family, the same at every height (WATER_COLOURS). Vanilla biomes
  keep CRRP's own water.
- New block families - grasses (grass blocks, mossy and overgrown ground, the other grasses), ferns, oak, beech, ash,
  light spruce, dark spruce, mangrove (ArdaCraft's sessile oak), dark oak (its maple) and acacia. Each gets a colour map
  whose vanilla and older Arborea columns hold exactly the colour those blocks get today (the biome's grass or foliage
  colour, or the evergreen constant), so nothing already there changes; only the palette biomes' columns differ.
  Columns past the last biome hold plains' colour. "Today" means CR Main's own grass and foliage colour maps, which
  replace vanilla's (and are far less saturated).
- Leaves stay green (KEEP_GREEN): ArdaCraft paints some source columns pale tan or autumnal (gold beech, yellow birch
  on its pine taiga, alpine and taiga columns), which looked washed out or autumnal in game. Each broadleaf family's
  palette columns, and the ArdaCraft families' whole maps, are kept no paler or yellower than the palette columns'
  median.

Biomes are season agnostic (per the user, 2026-10-29): no biome is named for a season, and leaves carry no autumn
colours.

Re-run after changing the palettes. The ArdaCraft pack is not part of this repository; its colours are copied in.
"""
import argparse
import json
import os
import re
import zipfile

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
CORE = os.path.dirname(HERE)
MODULES = os.path.dirname(CORE)
POLY = os.path.join(CORE, "fabric", "src", "main", "resources", "resourcepacks", "rp_crrp", "assets", "polytone", "polytone")
MAIN = os.path.join(MODULES, "ConquestReforged-Main-26.1", "common", "src", "main")
A = "conquest-of-arborea:"
Y_AXIS = "(POS_Y + 64 + 4 * (rand() - 0.5)) / 512"

# Arborea's palette biomes: column, ArdaCraft biome whose colours it takes, the biome its family shares fog and sky
# with. Each family's members run from cool and green to warm and yellow, the order Arborea's tone reads them in.
PALETTES = [
    ("temperate_forest_1", 70, "minecraft:birch_forest", "minecraft:forest"),
    ("temperate_forest_2", 71, "minecraft:forest", "minecraft:forest"),
    ("temperate_forest_3", 72, "minecraft:plains", "minecraft:forest"),
    ("temperate_grassland_1", 73, "minecraft:sunflower_plains", "minecraft:plains"),
    ("temperate_grassland_2", 74, "minecraft:ocean", "minecraft:plains"),
    ("coastal_sand_1", 75, "minecraft:wooded_badlands", "minecraft:plains"),
    ("coastal_grassland_1", 76, "minecraft:cold_ocean", "minecraft:plains"),
    ("coastal_grassland_2", 77, "minecraft:beach", "minecraft:plains"),
    ("riparian_1", 78, "minecraft:swamp", "minecraft:plains"),
    ("riparian_2", 79, "minecraft:lush_caves", "minecraft:plains"),
    ("riparian_3", 80, "minecraft:river", "minecraft:plains"),
    ("boreal_bog_1", 81, "minecraft:swamp", A + "marsh"),
    ("boreal_bog_2", 82, "minecraft:sparse_jungle", A + "marsh"),
    ("heath_1", 83, "minecraft:ocean", A + "heathland"),
    ("heath_2", 84, "minecraft:meadow", A + "heathland"),
    ("boreal_forest_1", 85, "minecraft:swamp", "minecraft:taiga"),
    ("boreal_forest_2", 86, "minecraft:old_growth_pine_taiga", "minecraft:taiga"),
    ("alpine_grassland_1", 87, "minecraft:jagged_peaks", "minecraft:meadow"),
    ("alpine_grassland_2", 88, "minecraft:stony_peaks", "minecraft:meadow"),
    ("alpine_grassland_3", 89, "minecraft:snowy_beach", "minecraft:meadow"),
    ("alpine_peaks_1", 90, "minecraft:jagged_peaks", "minecraft:meadow"),
    ("alpine_peaks_2", 91, "minecraft:stony_peaks", "minecraft:meadow"),
    ("alpine_scree_1", 92, "minecraft:meadow", "minecraft:meadow"),
    ("alpine_scree_2", 93, "minecraft:windswept_hills", "minecraft:meadow"),
    ("alpine_rock_1", 94, "minecraft:stony_shore", "minecraft:meadow"),
    ("alpine_rock_2", 95, "minecraft:sparse_jungle", "minecraft:meadow"),
]
# Every alpine palette has one sky and fog: meadow's up to the first height, stony peaks' (much lighter) from the second,
# in blocks. Scree and crests mix with the turf at about 30 blocks, so with their own the sky would pulse underfoot.
ALPINE_SKY_FROM, ALPINE_SKY_TO = 140, 220
# Arborea's older biomes: their own column from now on, with the colours of the column they shared (the last number).
# The water biomes (river_1 on) start from the column the river and the ocean shared, and differ from it only in water.
OLDER = [("marsh", 64), ("beech_forest", 65), ("pine_forest", 66), ("heathland", 67), ("lake", 68), ("frozen_lake", 69),
         ("river_1", 96), ("river_2", 97), ("lake_1", 98), ("lake_2", 99), ("pool_1", 100), ("shallows_1", 101),
         ("shallows_2", 102), ("pool_2", 103)]
SHARED = {"marsh": 6, "beech_forest": 8, "pine_forest": 8, "heathland": 15, "lake": 44, "frozen_lake": 44,
          "river_1": 44, "river_2": 44, "lake_1": 44, "lake_2": 44, "pool_1": 44, "pool_2": 44, "shallows_1": 44,
          "shallows_2": 44}
# minecraft:river has ArdaCraft's river column, which was free in CRRP, holding what the ocean's does in every map. It
# had silt water for a day (2026-10-31), which looked off in default worlds (the user, 2026-11-01). Silt is river_1's.
RIVER_COLUMN, OCEAN_COLUMN = 36, 44
# Water on Arborea's biomes, by biome or family (per the user, 2026-10-31). No change with height, as in ArdaCraft; the
# mixed families' colours are what it shows on streams beside that land, and streams take the land's biome.
WATER_COLOURS = {
    "river_1": "#857c6d", "river_2": "#8a969f", "lake_1": "#264a53", "lake_2": "#8fabac", "pool_1": "#979a29",
    "pool_2": "#504e47", "shallows_1": "#8a969f", "shallows_2": "#becbcb",
    "temperate_forest": "#535b5d", "beech_forest": "#535b5d", "temperate_grassland": "#565b69",
    "coastal_sand": "#6e757d", "coastal_grassland": "#6e757d", "riparian": "#787264",
    "boreal_bog": "#5a6c5f", "marsh": "#786b54", "boreal_forest": "#5f6f6b", "pine_forest": "#5f6f6b",
    "heath": "#6c847b", "heathland": "#6c847b", "alpine_grassland": "#7c8688", "alpine_peaks": "#7c8688",
    "alpine_scree": "#7c8688", "alpine_rock": "#7c8688", "lake": "#424652", "frozen_lake": "#424652",
}

GRASS, FOLIAGE, EVERGREEN = "grass", "foliage", "evergreen"
EVERGREEN_COLOUR = (0x61, 0x99, 0x61)  # FoliageColor.FOLIAGE_EVERGREEN, CR's evergreen tint
SHAPES = ("stairs", "slab", "layer", "corner_slab", "eighth_slab", "quarter_slab", "vertical_corner",
          "vertical_corner_slab", "vertical_quarter", "vertical_slab")
EXISTING_GRASSES = ("bottle_sedge", "green_meadow_fescue", "kentucky_bluegrass", "lush_grass", "meadow_fescue",
                    "small_fescue", "wavy_hair_grass")
FERNS = ("fern", "fern_1", "fern_2", "large_fern", "large_fern_1", "large_fern_2", "large_fern_3", "thick_fern")
# family: (tint the blocks have today, ArdaCraft family to copy, conquest bases (shape variants follow), vanilla ids)
FAMILIES = {
    "grasses": (GRASS, "grasses", None, ["minecraft:grass_block", "minecraft:short_grass", "minecraft:tall_grass"]),
    "ferns": (GRASS, "bracken", FERNS, ["minecraft:fern", "minecraft:large_fern"]),
    "oak": (FOLIAGE, "oak", ("oak_ground_leaves",), ["minecraft:oak_leaves"]),
    "beech": (FOLIAGE, "beech", ("beech_tree_leaves", "dark_beech_tree_leaves", "beech_tree_ground_leaves",
                                 "dark_beech_tree_ground_leaves"), []),
    "ash": (FOLIAGE, "ash", "ash", []),
    "light_spruce": (EVERGREEN, "spruce_light", ("light_spruce_needles", "light_spruce_leaf_branch",
                                                 "light_spruce_leaf_long_branch", "light_spruce_leaf_slab",
                                                 "light_spruce_leaf_top", "light_spruce_ground_needles"), []),
    "dark_spruce": (EVERGREEN, "spruce_dark", ("dark_spruce_needles", "dark_spruce_ground_needles", "spruce_leaf_branch",
                                               "spruce_leaf_long_branch", "spruce_leaf_slab", "spruce_leaf_top",
                                               "spruce_ground_needles"), []),
    "mangrove": (FOLIAGE, "mangrove", ("mangrove_ground_leaves",), ["minecraft:mangrove_leaves"]),
    "dark_oak": (FOLIAGE, "dark_oak", (), ["minecraft:dark_oak_leaves"]),
    "acacia": (FOLIAGE, "acacia", ("acacia_ground_leaves",), ["minecraft:acacia_leaves"]),
}
# Families coloured wholly as ArdaCraft colours them, vanilla biomes included (per the user, 2026-10-29): blocks that
# had no tint before (larch and weeping willow, now greyscale; dead grass, tint indexes from ACRP) or whose old colour
# map the user chose to give up (birch, CR's OptiFine-format map). family: (ArdaCraft family, conquest bases, vanilla ids)
# Sphagnum moss stays CR's own, untinted (per the user, 2026-10-30: an art revamp may be coming).
ACRP_FAMILIES = {
    "larch": ("larch", ("larch_needles", "larch_leaf_branch", "larch_leaf_long_branch", "larch_leaf_top",
                        "larch_leaf_slab", "larch_ground_needles"), []),
    "dead_grass": ("dead_grass", ("dead_grass",), []),
    "birch": ("birch", "birch", ["minecraft:birch_leaves"]),
    "weeping_willow_leaves": ("weeping_willow_leaves", ("weeping_willow_leaves",), []),
}
# CR's OptiFine-format colour maps that a Polytone family above replaces.
RETIRED_OPTIFINE = ("birch",)
# Leaf families that may run no paler (OKLab lightness) or yellower (hue, degrees) than this past their palette
# columns' median; colours it darkens keep at least 90% of the median chroma. The same rule picked the palette
# foliage colours Arborea's make_biomes.py softened.
KEEP_GREEN = ("oak", "beech", "ash", "birch", "larch", "weeping_willow_leaves", "mangrove", "dark_oak", "acacia")
PALER, YELLOWER = 0.02, 4


def read_mapper(path):
    return {k: int(v) for k, v in re.findall(r'"([^"]+)"\s*:\s*(\d+)', open(path, encoding="utf-8").read())}


def rgb(image):
    return np.asarray(Image.open(image).convert("RGB")).copy()


_LMS = np.array([[0.4122214708, 0.5363325363, 0.0514459929], [0.2119034982, 0.6806995451, 0.1073969566],
                 [0.0883024619, 0.2817188376, 0.6299787005]])
_LAB = np.array([[0.2104542553, 0.7936177850, -0.0040720468], [1.9779984951, -2.4285922050, 0.4505937099],
                 [0.0259040371, 0.7827717662, -0.8086757660]])


def oklch(rgb_values):
    c = np.asarray(rgb_values, float) / 255
    c = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    lab = np.cbrt(c @ _LMS.T) @ _LAB.T
    return np.stack([lab[..., 0], np.hypot(lab[..., 1], lab[..., 2]),
                     np.degrees(np.arctan2(lab[..., 2], lab[..., 1])) % 360], -1)


def srgb(lch):
    h = np.radians(lch[..., 2])
    lab = np.stack([lch[..., 0], lch[..., 1] * np.cos(h), lch[..., 1] * np.sin(h)], -1)
    c = np.clip((lab @ np.linalg.inv(_LAB).T) ** 3 @ np.linalg.inv(_LMS).T, 0, 1)
    c = np.where(c <= 0.0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - 0.055)
    return np.clip(np.round(c * 255), 0, 255).astype(np.uint8)


def keep_green(colours, reference):
    """Pulls the palest, yellowest of these colours back towards the reference colours' median (PALER, YELLOWER)."""
    lightness, chroma, hue = (np.median(oklch(reference)[..., i]) for i in range(3))
    lch = oklch(colours)
    pale = lch[..., 0] > lightness + PALER
    lch[..., 0] = np.minimum(lch[..., 0], lightness + PALER)
    lch[..., 1] = np.where(pale, np.maximum(lch[..., 1], 0.9 * chroma), lch[..., 1])
    lch[..., 2] = np.maximum(lch[..., 2], hue - YELLOWER)
    return srgb(lch)


def save(array, path):
    Image.fromarray(array.astype(np.uint8), "RGB").save(path)


def hex_colour(value):
    value = value.lstrip("#") if isinstance(value, str) else "%06x" % value
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))


def climate_pixel(colormap, temperature, downfall):
    """Vanilla's colormap lookup: temperature and downfall clamped, downfall scaled by temperature."""
    t = min(max(temperature, 0.0), 1.0)
    d = min(max(downfall, 0.0), 1.0) * t
    return tuple(int(v) for v in colormap[int((1 - d) * 255), int((1 - t) * 255)])


def tint_today(biome, tint, grass_map, foliage_map):
    """The colour a block with this tint has in this biome now, without Polytone families."""
    effects = biome.get("effects", {})
    if tint == EVERGREEN:
        return EVERGREEN_COLOUR
    if tint == FOLIAGE:
        if "foliage_color" in effects:
            return hex_colour(effects["foliage_color"])
        return climate_pixel(foliage_map, biome["temperature"], biome["downfall"])
    colour = hex_colour(effects["grass_color"]) if "grass_color" in effects \
        else climate_pixel(grass_map, biome["temperature"], biome["downfall"])
    modifier = effects.get("grass_color_modifier")
    if modifier == "swamp":
        return (0x6A, 0x70, 0x39)
    if modifier == "dark_forest":
        c = (colour[0] << 16) | (colour[1] << 8) | colour[2]
        c = ((c & 0xFEFEFE) + 0x28340A) >> 1
        return ((c >> 16) & 255, (c >> 8) & 255, c & 255)
    return colour


def conquest_blocks():
    names = set()
    for d in ("generated", "resources"):
        folder = os.path.join(MAIN, d, "assets", "conquest", "blockstates")
        if os.path.isdir(folder):
            names.update(f[:-5] for f in os.listdir(folder) if f.endswith(".json"))
    return names


def tinted_bases(tint_name):
    """Bases CR Main registers with this tint call (.grassColor() etc.), read from its block init sources."""
    init = os.path.join(MAIN, "java", "com", "conquest_main", "content", "blocks", "init", "block")
    found = set()
    for root, _, files in os.walk(init):
        for f in files:
            if not f.endswith(".java"):
                continue
            src = re.sub(r"//[^\n]*", "", open(os.path.join(root, f), encoding="utf-8").read())
            for chunk in src.split(".register("):
                names = re.findall(r'\.name\("([a-z0-9_]+)"\)', chunk)
                tints = re.findall(r"\.(grassColor|foliageColor|evergreenColor|birchColor|dryFoliageColor)\(\)", chunk)
                if names and tints and tints[-1] == tint_name:
                    found.add(names[-1])
    return found


def with_shapes(bases, blocks):
    ids = []
    for base in sorted(bases):
        for name in [base] + [f"{base}_{s}" for s in SHAPES]:
            if name in blocks:
                ids.append("conquest:" + name)
    return ids


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--acrp", required=True, help="ArdaCraft resource pack's assets/polytone/polytone folder")
    p.add_argument("--jar", required=True, help="Minecraft 26.1.2 client jar (vanilla biomes)")
    p.add_argument("--arborea", default=os.path.join(os.path.dirname(MODULES), "conquest-of-arborea-26.1.2", "src", "main", "resources"))
    p.add_argument("--grass", default=os.path.join(MAIN, "resources", "assets", "minecraft", "textures", "colormap", "grass.png"))
    p.add_argument("--foliage", default=os.path.join(MAIN, "resources", "assets", "minecraft", "textures", "colormap", "foliage.png"))
    args = p.parse_args()

    ac_mapper = read_mapper(os.path.join(args.acrp, "biome_id_mappers", "ardabiomes.json"))
    mapper_path = os.path.join(POLY, "biome_id_mappers", "biome_mapper.json")
    old_mapper = read_mapper(mapper_path)
    old_mapper.pop("texture_size", None)
    vanilla_index = {name: i for name, i in ac_mapper.items() if name.startswith("minecraft:") and i < 64}

    # ---- the mapper: Arborea's older biomes move to their own columns; the palettes are added
    previous = {A + name: old_mapper.get(A + name, SHARED[name]) for name, _ in OLDER}
    mapper = {k: v for k, v in old_mapper.items() if not k.startswith(A)}
    mapper["minecraft:river"] = RIVER_COLUMN
    for name, column in OLDER:
        mapper[A + name] = column
    for name, column, _, _ in PALETTES:
        mapper[A + name] = column
    with open(mapper_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("{\n" + ",\n".join(f' "{k}": {v}' for k, v in mapper.items()) + ',\n "texture_size": 256\n}')

    # ---- biome data: vanilla from the jar, Arborea's from its resources
    biomes = {}
    with zipfile.ZipFile(args.jar) as z:
        for name in vanilla_index:
            entry = f"data/minecraft/worldgen/biome/{name.split(':')[1]}.json"
            if entry in z.namelist():
                biomes[name] = json.loads(z.read(entry))
    for name, _ in OLDER:
        biomes[A + name] = json.load(open(os.path.join(args.arborea, "data", "conquest-of-arborea", "worldgen", "biome", name + ".json"), encoding="utf-8"))
    grass_map, foliage_map = rgb(args.grass), rgb(args.foliage)

    def template_column(template):
        return old_mapper[template] if template in old_mapper else vanilla_index[template]

    # ---- existing maps: the seven grasses, water, fog, sky
    existing = [(os.path.join(POLY, "block_modifiers", g + ".png"), os.path.join(args.acrp, "block_modifiers", g + ".png")) for g in EXISTING_GRASSES]
    for path, ac_path in existing:
        image, ac = rgb(path), rgb(ac_path)
        for biome, column in previous.items():
            image[:, mapper[biome]] = image[:, column]
        for name, column, source, _ in PALETTES:
            image[:, column] = ac[:, ac_mapper[source]]
        save(image, path)
    water_path = os.path.join(POLY, "fluid_properties", "water.png")
    water = rgb(water_path)
    for name, column in OLDER + [(name, column) for name, column, _, _ in PALETTES]:
        water[:, column] = hex_colour(WATER_COLOURS[name if name in WATER_COLOURS else re.sub(r"_\d+$", "", name)])
    save(water, water_path)
    for sky in ("overworld_fog.png", "overworld_sky.png"):
        path = os.path.join(POLY, "dimension_effects", sky)
        image = rgb(path)
        for biome, column in previous.items():
            image[:, mapper[biome]] = image[:, column]
        for name, column, _, template in PALETTES:
            image[:, column] = image[:, template_column(template)]
        height = np.arange(256)[:, None, None] * 2 - 64
        blend = np.clip((height - ALPINE_SKY_FROM) / (ALPINE_SKY_TO - ALPINE_SKY_FROM), 0, 1)
        low, high = image[:, [template_column("minecraft:meadow")]], image[:, [template_column("minecraft:stony_peaks")]]
        image[:, [column for name, column, _, _ in PALETTES if name.startswith("alpine_")]] = np.round(low + (high.astype(float) - low) * blend)
        image[:, RIVER_COLUMN] = image[:, OCEAN_COLUMN]
        save(image, path)

    # ---- new families
    palettes = [column for _, column, _, _ in PALETTES]
    blocks = conquest_blocks()
    grass_bases = tinted_bases("grassColor") - set(EXISTING_GRASSES) - set(FERNS)
    ash_bases = {b for b in tinted_bases("foliageColor") if b.startswith(("ash_", "diagonal_ash_"))}
    plains = biomes["minecraft:plains"]
    for family, (tint, ac_family, bases, vanilla_ids) in FAMILIES.items():
        bases = grass_bases if bases is None else ash_bases if bases == "ash" else bases
        targets = vanilla_ids + with_shapes(bases, blocks)
        image = np.zeros((256, 256, 3), dtype=np.uint8)
        image[:, :] = tint_today(plains, tint, grass_map, foliage_map)
        for name, column in vanilla_index.items():
            if name in biomes:
                image[:, column] = tint_today(biomes[name], tint, grass_map, foliage_map)
        for name, column in OLDER:
            image[:, column] = tint_today(biomes[A + name], tint, grass_map, foliage_map)
        ac = rgb(os.path.join(args.acrp, "block_modifiers", ac_family + ".png"))
        for name, column, source, _ in PALETTES:
            image[:, column] = ac[:, ac_mapper[source]]
        if family in KEEP_GREEN:
            image[:, palettes] = keep_green(image[:, palettes], image[:, palettes])
        save(image, os.path.join(POLY, "block_modifiers", family + ".png"))
        with open(os.path.join(POLY, "block_modifiers", family + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump({"targets": targets, "colormap": {"x_axis": "biome_id", "y_axis": Y_AXIS,
                                                        "biome_id_mapper": "polytone:biome_mapper"}}, f, indent=4)
        print(f"{family}: {len(targets)} blocks, {tint} today")

    birch_bases = tinted_bases("birchColor")
    for family, (ac_family, bases, vanilla_ids) in ACRP_FAMILIES.items():
        bases = birch_bases if bases == "birch" else bases
        targets = vanilla_ids + with_shapes(bases, blocks)
        ac = rgb(os.path.join(args.acrp, "block_modifiers", ac_family + ".png"))
        image = ac.copy()
        for name, column in OLDER:
            image[:, column] = ac[:, SHARED[name]]
        for name, column, source, _ in PALETTES:
            image[:, column] = ac[:, ac_mapper[source]]
        if family in KEEP_GREEN:
            image = keep_green(image, image[:, palettes])
        save(image, os.path.join(POLY, "block_modifiers", family + ".png"))
        with open(os.path.join(POLY, "block_modifiers", family + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump({"targets": targets, "colormap": {"x_axis": "biome_id", "y_axis": Y_AXIS,
                                                        "biome_id_mapper": "polytone:biome_mapper"}}, f, indent=4)
        print(f"{family}: {len(targets)} blocks, ArdaCraft's {ac_family} colours")
    # ---- the river's own column, and biomes a block map leaves black (cherry grove, which ArdaCraft's maps and CRRP's
    # grasses never filled): a black column draws a black block, so those take plains' colours
    for folder, _, files in os.walk(POLY):
        for f in files:
            if f.endswith(".json") and "polytone:biome_mapper" in open(os.path.join(folder, f), encoding="utf-8").read():
                path = os.path.join(folder, f[:-5] + ".png")
                if os.path.exists(path):
                    image = rgb(path)
                    image[:, RIVER_COLUMN] = image[:, OCEAN_COLUMN]
                    if os.path.basename(folder) == "block_modifiers":
                        for column in set(mapper.values()):
                            if not image[:, column].any():
                                image[:, column] = image[:, mapper["minecraft:plains"]]
                    save(image, path)
    optifine = os.path.join(os.path.dirname(os.path.dirname(POLY)), "minecraft", "optifine", "colormap")
    for name in RETIRED_OPTIFINE:
        for ext in (".properties", ".png"):
            path = os.path.normpath(os.path.join(optifine, name + ext))
            if os.path.exists(path):
                os.remove(path)
                print("retired", os.path.relpath(path, CORE))
    print(f"mapper: {len(mapper)} biomes; older Arborea biomes moved from {sorted(set(previous.values()))}")


if __name__ == "__main__":
    main()

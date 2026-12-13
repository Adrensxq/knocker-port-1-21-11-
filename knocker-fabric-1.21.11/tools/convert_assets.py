#!/usr/bin/env python3
"""
Конвертер ассетов Bedrock-аддона «Knocker» -> ресурсы Fabric-мода (MC 1.21.11, GeckoLib 5).

Использование:
    python3 tools/convert_assets.py <папка с распакованным .mcaddon> [папка проекта]

Ожидается, что внутри лежат KNOCKERbeh2/ и KNOCKERres2/.
Скрипт идемпотентный: можно запускать повторно, он перезапишет сгенерированные файлы.
"""
import collections
import json
import math
import os
import re
import shutil
import subprocess
import sys

MOD = "knocker"

src = sys.argv[1]
proj = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(__file__), "..")
BEH = os.path.join(src, "KNOCKERbeh2")
RES = os.path.join(src, "KNOCKERres2")
ASSETS = os.path.join(proj, "src/main/resources/assets", MOD)
DATA = os.path.join(proj, "src/main/resources/data", MOD)


def wjson(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def cp(a, b):
    os.makedirs(os.path.dirname(b), exist_ok=True)
    shutil.copyfile(a, b)


# ───────────────────────── текстуры ─────────────────────────
tex = os.path.join(RES, "textures/entity/knocker")
# GeckoLib 5 («Automatic GeoModel») ищет ассеты по registry id сущности: knocker:obsesion_for_you
variants = {"knocker": "obsesion_for_you", "knockerx": "obsesion_for_you_angry", "knockert": "obsesion_for_you_theft",
            "knockers": "obsesion_for_you_pyro", "knockerm": "obsesion_for_you_psy"}
for old, new in variants.items():
    cp(os.path.join(tex, old + ".png"), os.path.join(ASSETS, "textures/entity", new + ".png"))
cp(os.path.join(RES, "textures/entity/sharfik/sharfik.png"), os.path.join(ASSETS, "textures/entity/sharfik.png"))
cp(os.path.join(RES, "textures/items/whisper.png"), os.path.join(ASSETS, "textures/item/whisper.png"))

# Модель предмета (формат 1.21.4+: items/<id>.json + models/item/<id>.json)
wjson(os.path.join(ASSETS, "items/whisper.json"),
      {"model": {"type": "minecraft:model", "model": f"{MOD}:item/whisper"}})
wjson(os.path.join(ASSETS, "models/item/whisper.json"),
      {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/whisper"}})

# UI-текстуры (портреты, панель) пригодятся для будущего экрана на клиенте
ui = os.path.join(RES, "textures/ui")
for root, _, files in os.walk(ui):
    for fn in files:
        rel = os.path.relpath(os.path.join(root, fn), ui)
        cp(os.path.join(root, fn), os.path.join(ASSETS, "textures/gui", rel))

# ───────────────────────── геометрия ─────────────────────────
def convert_geo(path, out):
    old = json.load(open(path, encoding="utf-8"))
    if "minecraft:geometry" in old:                 # уже 1.12.0 — просто копируем
        wjson(out, old)
        return
    key = next(k for k in old if k.startswith("geometry."))
    g = old[key]
    wjson(out, {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": key.split(":")[0],
                "texture_width": g["texturewidth"],
                "texture_height": g["textureheight"],
                "visible_bounds_width": g.get("visible_bounds_width", 2),
                "visible_bounds_height": g.get("visible_bounds_height", 3),
                "visible_bounds_offset": g.get("visible_bounds_offset", [0, 1, 0]),
            },
            "bones": g["bones"],
        }],
    })


gl = os.path.join(ASSETS, "geckolib")
convert_geo(os.path.join(RES, "models/entity/scary_knocker.json"), os.path.join(gl, "models/entity/obsesion_for_you.geo.json"))
convert_geo(os.path.join(RES, "models/entity/sharfik.geo.json"), os.path.join(gl, "models/entity/sharfik.geo.json"))

# ───────────────────────── анимации ─────────────────────────
knocker_anims, sharfik_anims = {}, {}
for fn in sorted(os.listdir(os.path.join(RES, "animations"))):
    if fn.startswith("player_"):          # анимации игрока в Java без доп. мода (PlayerAnimator) не воспроизвести
        continue
    d = json.load(open(os.path.join(RES, "animations", fn), encoding="utf-8"))
    for name, anim in d["animations"].items():
        (sharfik_anims if name.startswith("animation.sharfik.") else knocker_anims)[name] = anim

# В Bedrock базовые idle/walk/look были ванильными (animation.humanoid.*) и в аддон не входили.
# Для GeckoLib их нужно задать явно — генерируем простую покачку конечностей.
def swing(bone, axis_vals, length):
    return {bone: {"rotation": axis_vals}}

def walk_cycle(length=1.0, amp=40.0):
    q = length / 4
    def tr(sign):
        return {"0.0": [0, 0, 0], f"{q}": [sign * amp, 0, 0], f"{2*q}": [0, 0, 0],
                f"{3*q}": [-sign * amp, 0, 0], f"{length}": [0, 0, 0]}
    return {
        "loop": True, "animation_length": length,
        "bones": {
            "rightArm": {"rotation": tr(1)}, "leftArm": {"rotation": tr(-1)},
            "rightLeg": {"rotation": tr(-1)}, "leftLeg": {"rotation": tr(1)},
        },
    }

knocker_anims["animation.knocker.base_walk"] = walk_cycle()
knocker_anims["animation.knocker.base_idle"] = {
    "loop": True, "animation_length": 4.0,
    "bones": {
        "body": {"rotation": {"0.0": [0, 0, 0], "2.0": [1.2, 0, 0], "4.0": [0, 0, 0]}},
        "rightArm": {"rotation": {"0.0": [0, 0, 2], "2.0": [0, 0, 4], "4.0": [0, 0, 2]}},
        "leftArm": {"rotation": {"0.0": [0, 0, -2], "2.0": [0, 0, -4], "4.0": [0, 0, -2]}},
    },
}
wjson(os.path.join(gl, "animations/entity/obsesion_for_you.animation.json"),
      {"format_version": "1.8.0", "animations": knocker_anims})
wjson(os.path.join(gl, "animations/entity/sharfik.animation.json"),
      {"format_version": "1.8.0", "animations": sharfik_anims})

# ───────────────────────── звуки ─────────────────────────
sd = json.load(open(os.path.join(RES, "sounds/sound_definitions.json"), encoding="utf-8"))
sounds_json, events = {}, []
used_files = set()
for ev, rec in sd.items():
    entries = rec["sounds"] if isinstance(rec, dict) else rec
    counter = collections.OrderedDict()
    for e in entries:
        name = e if isinstance(e, str) else e["name"]
        if not name:
            continue
        rel = name.replace("sounds/", "", 1)
        counter[rel] = counter.get(rel, 0) + 1
        used_files.add(rel)
    out = []
    for rel, w in counter.items():
        sid = f"{MOD}:{rel}"
        out.append(sid if w == 1 else {"name": sid, "weight": w})
    sounds_json[ev] = {"sounds": out}
    events.append(ev)
wjson(os.path.join(ASSETS, "sounds.json"), sounds_json)
for rel in used_files:
    a = os.path.join(RES, "sounds", rel + ".ogg")
    if os.path.exists(a):
        cp(a, os.path.join(ASSETS, "sounds", rel + ".ogg"))
    else:
        print("!! нет файла", a)
wjson(os.path.join(proj, "tools/generated_sound_events.json"), events)

# ───────────────────────── переводы ─────────────────────────
lang = {
    "entity.knocker.obsesion_for_you": "Кнокер",
    "entity.knocker.sharfik": "Шарфик",
    "item.knocker.whisper": "§8Шёпот",
    "itemGroup.knocker": "Кнокер",
}
wjson(os.path.join(ASSETS, "lang/ru_ru.json"), lang)
wjson(os.path.join(ASSETS, "lang/en_us.json"), lang)   # в оригинале en_US.lang тоже на русском

# ───────────────────────── диалоги ─────────────────────────
# 1) таблицы из main.js (node)
raw_path = os.path.join(proj, "tools/dialogue_raw.json")
subprocess.check_call(["node", os.path.join(proj, "tools/extract_data.js"),
                       os.path.join(BEH, "scripts/main.js"), os.path.join(proj, "tools")],
                      stdout=subprocess.DEVNULL)
raw = json.load(open(raw_path, encoding="utf-8"))
js = open(os.path.join(BEH, "scripts/main.js"), encoding="utf-8").read()

# 2) таблица прироста привязанности из handleCategory
m = re.search(r"const gain = \{(.*?)\n        \};", js, re.S)
gain = {k: int(v) for k, v in re.findall(r"([A-Za-z_0-9]+)\s*:\s*(-?\d+)", m.group(1))}

# 3) триггеры чата: функции заменяем символьными действиями
FN_MAP = [
    (r'handleOrder\(p, "sit"\)', "order:sit"),
    (r'handleOrder\(p, "stand"\)', "order:stand"),
    (r'handleOrder\(p, "escenas"\)', "order:scenes"),
    (r"chatFollow\(p, false\)", "follow:off"),
    (r"chatFollow\(p, true\)", "follow:on"),
    (r"placeBlackBed", "todo:black_bed"),
    (r"feedKnockerByPlayer", "todo:feed_knocker"),
    (r"giveHeldToKnocker", "todo:give_held"),
    (r"openKnockerInventory", "todo:inventory"),
    (r"const inv = invGet", "todo:fish_report"),
    (r"feedPlayer", "todo:feed_player"),
    (r"startFishing", "todo:go_fishing"),
    (r"chatGift", "todo:gift"),
    (r"BREAD_LINES", "bread"),
]
triggers = []
for t in raw["CHAT_TRIGGERS"]:
    act = t["action"]
    if act.startswith("FN:"):
        for pat, sym in FN_MAP:
            if re.search(pat, act):
                act = sym
                break
        else:
            raise SystemExit("не распознана функция триггера: " + act)
    triggers.append({"regex": t["regex"], "action": act, "anywhere": t["anywhere"]})

out = {k: v for k, v in raw.items() if k != "CHAT_TRIGGERS"}
out["CHAT_TRIGGERS"] = triggers
out["GAIN"] = gain
wjson(os.path.join(DATA, "dialogue.json"), out)

print("OK:", len(events), "звуковых событий,", len(triggers), "триггеров чата,", len(gain), "категорий прироста")

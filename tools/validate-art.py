#!/usr/bin/env python3
"""Checks app/src/main/assets/art against the sizes HarborArt.kt expects.

validate-art.py            shipped files: exit 1 on any missing, unexpected or malformed file
validate-art.py --missing  art still to be drawn, most visible first
"#" in a path means captain 0 to 9. Sizes are whole files in pixels: frame width x frames for sheets.
"""
import pathlib
import sys

ART = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/assets/art"
SHIPPED = {
    "arena/arena_background.png": (2000, 1120),
    "blocks/block_blue.png": (128, 128),
    "blocks/block_gold.png": (128, 128),
    "blocks/block_gray.png": (128, 128),
    "blocks/block_green.png": (128, 128),
    "blocks/block_red.png": (128, 128),
    "blocks/block_violet.png": (128, 128),
    "boats/boat_back_0#.png": (256, 160),
    "boats/boat_front_0#.png": (256, 160),
    "characters/captain_0#_portrait.png": (128, 128),
    "characters/captain_0#_sheet.png": (768, 192),
    "fx/explosion_small_sheet.png": (1536, 256),
    "fx/muzzle_flash_sheet.png": (512, 128),
    "gate/gate_cap_bottom.png": (64, 48),
    "gate/gate_cap_top.png": (64, 48),
    "gate/gate_collar_closed.png": (64, 32),
    "gate/gate_collar_open.png": (64, 32),
    "gate/gate_pillar_tile.png": (32, 96),
    "gate/gate_seal_closed.png": (96, 96),
    "gate/gate_shutter.png": (32, 64),
    "ui/button_blue_9slice.png": (96, 72),
    "ui/button_gold_9slice.png": (96, 72),
    "ui/button_green_9slice.png": (96, 72),
    "ui/button_red_9slice.png": (96, 72),
    "ui/health_fill_amber_9slice.png": (80, 48),
    "ui/health_fill_green_9slice.png": (80, 48),
    "ui/health_fill_red_9slice.png": (80, 48),
    "ui/health_track_9slice.png": (80, 48),
    "ui/heart_empty.png": (32, 32),
    "ui/heart_full.png": (32, 32),
    "ui/panel_9slice.png": (96, 96),
    "ui/portrait_ring.png": (80, 80),
    "ui/slot_highlight_9slice.png": (64, 80),
    "ui/well_9slice.png": (64, 64),
    "water/water_boat_lip_foam.png": (256, 64),
    "water/water_body_tile.png": (512, 512),
    "water/water_crest_strip.png": (1024, 64),
    "water/water_glitter_strip.png": (1024, 64),
    "weapons/weapon_bazooka.png": (128, 80),
    "weapons/weapon_bomb.png": (128, 80),
    "weapons/weapon_dynamite.png": (128, 80),
    "weapons/weapon_laser.png": (128, 80),
    "weapons/weapon_shotgun.png": (128, 80),
}
COLOURS = ("red", "green", "gold", "blue", "violet", "gray")
OPAQUE = {"arena/arena_background.png", "water/water_body_tile.png"}
# (path pattern, size, frames), in order of visible impact.
WANTED = (
    [(f"icons/item_{i:02d}.png", (64, 64), 1) for i in range(14) if i != 11]
    + [(f"projectiles/shell_{c}.png", (64, 64), 1) for c in COLOURS]
    + [("projectiles/bomb.png", (64, 64), 1)]
    + [(f"blocks/fx_block_break_sheet_{c}.png", (512, 128), 4) for c in COLOURS]
    + [("water/water_splash_sheet.png", (1280, 128), 5), ("water/water_wake_sheet.png", (1024, 128), 4),
       ("fx/explosion_bomb_sheet.png", (2304, 384), 6), ("fx/explosion_dynamite_sheet.png", (2688, 448), 6),
       ("projectiles/dynamite_bundle.png", (96, 96), 1), ("projectiles/lightning_orb.png", (64, 64), 1),
       ("fx/shield_bubble.png", (256, 288), 1), ("blocks/block_highlight.png", (160, 160), 1),
       ("blocks/block_supply_badge.png", (48, 48), 1)]
    + [(f"weapons/ammo_core_{c}.png", (40, 40), 1) for c in COLOURS]
    + [("fx/item_ring_sheet.png", (960, 192), 5), ("fx/ring_burst_sheet.png", (2304, 384), 6),
       ("fx/recolor_sheet.png", (512, 128), 4), ("fx/gate_hit_sheet.png", (512, 128), 4),
       ("fx/lightning_hit_sheet.png", (512, 128), 4), ("fx/lightning_beam_tile.png", (64, 128), 1),
       ("fx/fuse_spark_sheet.png", (128, 32), 4), ("fx/charge_glow.png", (128, 128), 1),
       ("fx/trail_dot.png", (32, 32), 1), ("fx/particle_soft_dot.png", (32, 32), 1),
       ("fx/particle_shard.png", (32, 32), 1)]
    + [(f"boats/boat_flag_sheet_0{i}.png", (256, 48), 4) for i in range(10)]
)


def expand(table):
    out = {}
    for pattern, size in table.items():
        for path in ([pattern.replace("#", str(i)) for i in range(10)] if "#" in pattern else [pattern]):
            out[path] = size
    return out


def problem(path, size):
    from PIL import Image
    try:
        with Image.open(ART / path) as im:
            im.load()
            if im.size != size:
                return f"is {im.size[0]}x{im.size[1]}, expected {size[0]}x{size[1]}"
            if path not in OPAQUE:
                if im.mode != "RGBA":
                    return f"is {im.mode}, expected RGBA"
                if im.getchannel("A").getextrema()[1] == 0:
                    return "is fully transparent"
    except Exception as error:  # unreadable or truncated file
        return f"cannot be read: {error}"
    return None


def main():
    shipped = expand(SHIPPED)
    present = {p.relative_to(ART).as_posix() for p in ART.rglob("*.png")}
    if "--missing" in sys.argv:
        todo = [w for w in WANTED if w[0] not in present]
        for path, (w, h), frames in todo:
            print(f"{path}  {w}x{h}" + (f"  ({frames} frames of {w // frames}x{h})" if frames > 1 else ""))
        print(f"{len(todo)} files still to draw")
        return 0
    wanted = {path: size for path, size, _ in WANTED}
    errors = [f"{p}: missing" for p in shipped if p not in present]
    for path in sorted(present):
        size = shipped.get(path) or wanted.get(path)
        error = problem(path, size) if size else "is not in the contract; add it to SHIPPED"
        if error:
            errors.append(f"{path}: {error}")
    print("\n".join(errors) or f"OK: {len(present)} art files match the contract")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())

#!/usr/bin/env python3
"""Regenerate NB 2F classroom doors from one JSON source of truth.

The script changes only room-door derived fields and appends/replaces the SVG overlay
identified by ``generated-room-doors``. It deliberately does not add these UNVERIFIED
door points to the Android A* graph.

Usage:
  python3 tools/generate_nb2f_floorplan.py
  python3 tools/generate_nb2f_floorplan.py --skip-png
"""
import argparse
import json
import re
import shutil
import subprocess
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
ASSET_DIR = ROOT / "app/src/main/assets/maps/nb2f"
JSON_PATH = ASSET_DIR / "source-floorplan.json"
SVG_PATH = ASSET_DIR / "source-floorplan.svg"
PNG_PATH = ASSET_DIR / "map.png"
BASE_PNG_PATH = ROOT / "tools/assets/nb2f-floorplan-base.png"
PNG_RENDERER = ROOT / "tools/render_nb2f_door_overlay.swift"

DOOR_WIDTH = 0.8
DEFAULT_OFFSET = 0.3
NAV_POINT_OFFSET = 0.5
ROOMS = (
    ("NB201", 3.85, 14.40),
    ("NB202", 14.40, 24.85),
    ("NB203", 24.85, 35.00),
    ("NB204", 35.00, 45.55),
    ("NB205", 45.55, 56.05),
    ("NB206", 56.05, 66.65),
)


def point_in_polygon(point, polygon):
    """Returns whether a point lies inside the floor boundary."""
    x, y = point
    inside = False
    for index, first in enumerate(polygon):
        second = polygon[index - 1]
        x1, y1 = first
        x2, y2 = second
        if ((y1 > y) != (y2 > y)) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            inside = not inside
    return inside


def in_rectangle(point, rectangle):
    x, y = point
    return rectangle["x"] <= x <= rectangle["x"] + rectangle["w"] and rectangle["y"] <= y <= rectangle["y"] + rectangle["h"]


def validate_nav_point(data, point):
    if not point_in_polygon(point, data["floor"]):
        return False, "outside floor polygon"
    for pillar in data.get("pillars", []):
        if in_rectangle(point, pillar):
            return False, "inside pillar " + pillar["id"]
    for zone in data.get("zones", []):
        if zone.get("kind") in ("stair", "fixture") and in_rectangle(point, zone):
            return False, "inside " + zone["id"]
    return True, "geometry-clear; corridor width and actual doorway access remain UNVERIFIED"


def rounded(value):
    return round(value, 3)


def build_rooms(data):
    meta = data.setdefault("meta", {})
    meta["door_width"] = DOOR_WIDTH
    meta.setdefault("door_offset_from_partition", DEFAULT_OFFSET)
    meta["nav_point_offset_from_wall"] = NAV_POINT_OFFSET
    meta["classroom_door_coordinate_status"] = "UNVERIFIED"
    meta["classroom_door_generation"] = "tools/generate_nb2f_floorplan.py"
    offset = float(meta["door_offset_from_partition"])
    if offset < 0 or DOOR_WIDTH + 2 * offset > min(x1 - x0 for _, x0, x1 in ROOMS):
        raise ValueError("door_offset_from_partition cannot fit two 0.8m doors in every classroom")

    rooms = []
    for room_id, x0, x1 in ROOMS:
        wall_y = 0.0
        west_a, west_b = rounded(x0 + offset), rounded(x0 + offset + DOOR_WIDTH)
        east_a, east_b = rounded(x1 - offset - DOOR_WIDTH), rounded(x1 - offset)
        doors = []
        for side, a, b in (("west", west_a, west_b), ("east", east_a, east_b)):
            nav_point = [rounded((a + b) / 2), rounded(wall_y + NAV_POINT_OFFSET)]
            clear, detail = validate_nav_point(data, nav_point)
            if not clear:
                raise ValueError(f"{room_id} {side} nav_point {nav_point}: {detail}")
            doors.append({
                "id": f"{room_id.lower()}_door_{side}",
                "name": "西側門" if side == "west" else "東側門",
                "side": side,
                "a": [a, wall_y],
                "b": [b, wall_y],
                "width": DOOR_WIDTH,
                "door_offset_from_partition": offset,
                "nav_point": nav_point,
                "nav_point_offset_from_wall": NAV_POINT_OFFSET,
                "nav_point_geometry_check": detail,
                "coordinate_status": "UNVERIFIED",
                "accessibility_status": "UNVERIFIED",
                "front_or_back": "UNVERIFIED"
            })
        rooms.append({
            "name": room_id,
            "x0": x0,
            "x1": x1,
            "wall_y": wall_y,
            "width": rounded(x1 - x0),
            "width_basis": "adjacent_pillar_center_distance",
            "note": "兩扇門、門距隔間牆與可通行性均待現場量測；不得用於即時行走導航。",
            "doors": doors
        })
    data["rooms"] = rooms


def svg_overlay(data):
    fragments = [
        '<g id="generated-room-doors" data-coordinate-status="UNVERIFIED">',
        '<title>Generated classroom doors: all coordinates and access are UNVERIFIED</title>'
    ]
    for room in data["rooms"]:
        for door in room["doors"]:
            x1, y1 = door["a"]
            x2, y2 = door["b"]
            nx, ny = door["nav_point"]
            title = (f'{room["name"]} {door["name"]}; width {door["width"]}m; '
                     'UNVERIFIED; not a route edge')
            fragments.extend((
                f'<line data-door-id="{door["id"]}" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" '
                f'stroke="#c26a00" stroke-width="0.22"><title>{title}</title></line>',
                f'<circle data-nav-point-for="{door["id"]}" cx="{nx}" cy="{ny}" r="0.12" fill="#c26a00">'
                f'<title>{room["name"]} door nav point; UNVERIFIED</title></circle>'
            ))
    fragments.append('</g>')
    return "".join(fragments)


def replace_svg_overlay(svg, overlay):
    svg = re.sub(r'<g id="generated-room-doors"[^>]*>.*?</g>', '', svg, flags=re.DOTALL)
    if "</svg>" not in svg:
        raise ValueError("SVG has no closing svg element")
    return svg.replace("</svg>", overlay + "</svg>")


def render_png(svg_path, png_path):
    """Overlay JSON-generated doors on the fixed, proportion-correct base PNG."""
    if not BASE_PNG_PATH.exists():
        raise RuntimeError("tools/assets/nb2f-floorplan-base.png is required to regenerate map.png")
    subprocess.run(["swift", str(PNG_RENDERER), str(BASE_PNG_PATH), str(JSON_PATH), str(png_path)],
                   check=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--skip-png", action="store_true", help="only regenerate JSON and SVG")
    parser.add_argument("--door-offset", type=float,
                        help="set meta.door_offset_from_partition before regenerating")
    args = parser.parse_args()
    data = json.loads(JSON_PATH.read_text(encoding="utf-8"))
    if args.door_offset is not None:
        data.setdefault("meta", {})["door_offset_from_partition"] = args.door_offset
    build_rooms(data)
    JSON_PATH.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    SVG_PATH.write_text(replace_svg_overlay(SVG_PATH.read_text(encoding="utf-8"), svg_overlay(data)),
                        encoding="utf-8")
    if not args.skip_png:
        render_png(SVG_PATH, PNG_PATH)


if __name__ == "__main__":
    main()

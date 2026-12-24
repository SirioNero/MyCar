#!/usr/bin/env python3
"""Does the car's "no map yet" page (car/NoMap.kt) show its button whole in every language?

The page has the least room on a small car screen at Large and Extra large, and the screenshots
of the car preview are in English, the shortest of the nine. This measures the words of all nine
languages, plain and pirate, with the app's own font (Inter, from res/font) and adds up the heights
the way NoMapYet lays them out, in the three tightest places of an 800x480 screen:

    python3 tools/no_map_fit.py          (needs Pillow: pip install pillow)

Run it after changing car_map_none_installed, car_map_none_installed_detail, car_map_show_on_phone
or maps_get in any language, or the sizes in NoMap.kt. The rooms below were read off the car
preview's screenshots (the panel, less the 24 dp round the words); a line that ends in "!" does
not fit and scrolls, with the button cut at the bottom.
"""
import os
import re
import sys

from PIL import ImageFont

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res")
FONTS = {k: ImageFont.truetype(os.path.join(RES, "font", f"inter_{k}.ttf"), 160) for k in ("regular", "medium", "semibold")}
LANGS = ["", "-it", "-es", "-de", "-fr", "-pt", "-el", "-ru", "-zh"]
BUTTON = 64          # MyCarSize.TouchTarget
BUTTON_PAD = 48      # GsButton: 24 dp each side
LOOK_ICON = 36       # the phone before "Now on your phone…", and its gap

# name, width and height for the words in dp, compact (NoMap.kt: room < ROOM_FOR_LARGE_WORDS)
PLACES = [
    ("beside the music at Extra large", 229, 253, True),
    ("alone at Extra large, in its panel", 341, 240, True),
    ("beside the music at Large", 302, 318, False),
]


def text(folder, name, file):
    path = os.path.join(RES, folder, file)
    if not os.path.exists(path):
        return None
    found = re.search(r'<string name="%s">(.*?)</string>' % name, open(path, encoding="utf-8").read(), re.S)
    return found.group(1).replace("\\'", "'").replace('\\"', '"') if found else None


def width(words, font, size, tracking=0.0):
    return FONTS[font].getlength(words) / 160.0 * size + tracking * len(words)


def wrap(widths, room, space):
    lines, line = 1, 0.0
    for w in widths:
        if line == 0:
            line = w
        elif line + space + w <= room:
            line += space + w
        else:
            lines, line = lines + 1, w
    return lines


def no_spaces(words):
    return any("\u4e00" <= c <= "\u9fff" for c in words)


def lines_of(words, room, font, size, tracking=0.0):
    if no_spaces(words):
        return int(width(words, font, size, tracking) // room) + 1
    return wrap([width(w, font, size, tracking) for w in words.split(" ")], room, width(" ", font, size, tracking))


def lines_of_detail(detail, button, room, size):
    """The button's name is semibold and never broken (NoMap.kt puts no-break spaces in it)."""
    name = button.replace(" ", "\u00a0")
    if no_spaces(detail):
        return int((width(detail.replace("%1$s", ""), "regular", size) + width(name, "semibold", size)) // room) + 1
    widths = []
    for word in detail.split(" "):
        if "%1$s" in word:
            before, after = word.split("%1$s")
            widths.append(width(before, "regular", size) + width(name, "semibold", size) + width(after, "regular", size))
        else:
            widths.append(width(word, "regular", size))
    return wrap(widths, room, width(" ", "regular", size))


def main():
    bad = 0
    for place, room_w, room_h, compact in PLACES:
        body, body_line, gap, label = (14, 20, 8, 14) if compact else (16, 24, 12, 16)
        tallest = (0, "")
        for lang in LANGS:
            for pirate in (False, True):
                plain = "values" + lang
                folder = "values" + (lang or "-en") + "-rXP" if pirate else plain
                get = lambda name, file: text(folder, name, file) or text(plain, name, file)
                if pirate and text(folder, "car_map_none_installed_detail", "strings_car_home.xml") is None \
                        and text(folder, "car_map_none_installed", "strings_car_home.xml") is None:
                    continue
                title = get("car_map_none_installed", "strings_car_home.xml")
                detail = get("car_map_none_installed_detail", "strings_car_home.xml")
                button = get("maps_get", "strings_maps.xml")
                show = get("car_map_show_on_phone", "strings_car_home.xml")
                look = get("car_map_look_at_phone", "strings_car_home.xml")
                # the title is titleLarge here: the room is narrow, or the page compact
                title_lines = lines_of(title, room_w, "semibold", 22, -0.2)
                detail_lines = lines_of_detail(detail, button, room_w, body)
                # a label too long for one line makes the button taller than its 64 dp
                label_lines = lines_of(show, room_w - BUTTON_PAD, "medium", label, 0.1)
                button_h = max(BUTTON, label_lines * (20 if compact else 24) + 20)
                # ...and so do the words that take its place for a moment after the tap
                look_h = max(BUTTON, lines_of(look, room_w - LOOK_ICON, "medium", label, 0.1) * (20 if compact else 24))
                height = title_lines * 28 + detail_lines * body_line + max(button_h, look_h) + gap * 2
                if height > tallest[0]:
                    tallest = (height, folder)
                if height > room_h:
                    bad += 1
                    print(f"  {folder:14s} needs {height:.0f} dp ! (title {title_lines} lines, words {detail_lines})")
        print(f"{place}: {room_w} x {room_h} dp, the tallest needs {tallest[0]:.0f} ({tallest[1]})")
    if bad:
        print(f"{bad} do not fit")
        return 1
    print("all fit")
    return 0


if __name__ == "__main__":
    sys.exit(main())

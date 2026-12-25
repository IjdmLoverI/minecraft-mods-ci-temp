"""Draws the pigman skins and the spawn egg from scratch. Run: python tools/make_texture.py

The layout of the boxes is the game's zombie model (adult) and its small zombie model (baby), both 64x64.
Left in a face is the viewer's left, which is the mob's right side: that is the side with the bare skull.
"""
import random
from PIL import Image

FOLDER = "src/main/resources/assets/classicpigman/textures/"
rnd = random.Random(1151)
img = None

PINK = [(236, 150, 144), (229, 137, 132), (241, 163, 156), (222, 124, 120)]
RAW = [(196, 84, 82), (208, 97, 94)]
ROT = [(98, 131, 60), (84, 112, 47), (112, 148, 77), (74, 93, 38)]
SKULL = [(196, 197, 189), (181, 183, 173), (211, 211, 203), (168, 171, 158)]
RIB = [(238, 229, 222), (226, 214, 208)]
CLOTH = [(126, 72, 45), (115, 65, 40), (135, 80, 51)]
BELT = [(88, 47, 31), (80, 42, 28)]
HOOF = [(118, 52, 50), (104, 44, 43)]
KEY = {"p": PINK, "r": RAW, "g": ROT, "s": SKULL, "b": RIB, "c": CLOTH, "D": BELT, "h": HOOF,
       "S": [(246, 178, 170), (242, 170, 163)], "n": (140, 62, 64), "w": (250, 248, 244), "k": (24, 20, 22), "d": (70, 34, 34)}
# Single colours for the touch-ups of the bare skull. They take nothing from the random numbers, so the rest of the skin stays as it was.
KEY.update({"1": (30, 30, 27), "2": (62, 66, 52), "3": (150, 153, 140), "4": (190, 191, 182), "5": (205, 205, 197), "6": (176, 178, 167),
            "7": (222, 220, 208), "8": (120, 108, 97), "9": (98, 131, 60), "0": (124, 78, 72)})


def put(x, y, pal):
    img.putpixel((x, y), (*(rnd.choice(pal) if isinstance(pal, list) else pal), 255))


def fill(x0, y0, w, h, pal):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            put(x, y, pal)


def box(u, v, w, h, d, pal):
    fill(u + d, v, w, d, pal)          # top
    fill(u + d + w, v, w, d, pal)      # bottom
    fill(u, v + d, 2 * (w + d), h, pal)


def draw(x0, y0, rows):
    """'.' keeps what is already there."""
    width = len(rows[0])
    for dy, row in enumerate(rows):
        assert len(row) == width, row
        for dx, c in enumerate(row):
            if c != ".":
                put(x0 + dx, y0 + dy, KEY[c])


# ---- adult ----
img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

box(0, 0, 8, 8, 8, PINK)
draw(8, 0, ["sggppppp", "sgppprpp", "ssgppppp", "ssggpppp", "sssgpppp", "sssggppp", "sssgpppp", "ssssgppp"])  # top
draw(16, 0, ["gsggpppp", "ggsgpppp", "rggppppp", "grgppprp", "ggppprpp", "gppppppp", "rgpppppp", "ggpppppp"])  # chin
draw(8, 8, [        # face
    "sssggppp",
    "ssssgppp",
    "sssgpprp",
    "kkksgpwk",
    "skSSSSpp",
    "ssnSSngp",
    "sgSSSSpg",
    "wdwdggpp",
])
draw(0, 8, [        # skull side
    "ppprggss",
    "pppggsss",
    "pprgsssk",
    "ppggsskk",
    "prggssss",
    "pgrrgsds",
    "pprggwdw",
    "gpprrggg",
])
draw(16, 8, [       # good side
    "pppppppp",
    "ppppprpp",
    "pppppppp",
    "ppprpppp",
    "pprrpppp",
    "gppppprp",
    "ggpppppp",
    "pggppprp",
])
draw(24, 8, [       # back
    "pppppppg",
    "pppppgpp",
    "pppppppp",
    "pprppprp",
    "prrppggp",
    "prppgggr",
    "ggpppggr",
    "rgggprgg",
])

box(16, 16, 8, 12, 4, PINK)
draw(20, 20, [      # chest with bare ribs
    "gggrpppp",
    "bbbbrgpp",
    "grrggrpp",
    "bbbgrpgp",
    "rggrppgr",
    "bbbgrppp",
    "grggprrp",
    "bbgrpprp",
    "gggrpggp",
    "rgpprgpp",
    "DDDDDDDD",
    "cccccccc",
])
draw(32, 20, [      # back with a bit of spine
    "pprgggrp",
    "prgbbbgp",
    "pprgrrgp",
    "prgbbbgg",
    "pprggrgp",
    "ppprrrpp",
    "prpgrpgp",
    "rppggppr",
    "prppgprp",
    "pprppppp",
    "DDDDDDDD",
    "cccccccc",
])
for x0 in (16, 28):
    draw(x0, 20, ["pppg", "prgg", "prgp", "pprg", "rppp", "rrpp", "prpg", "ppgg", "pprg", "pppp", "DDDD", "cccc"])
draw(16, 20, ["pggg", "pggb", "prrg", "pggb", "pprr"])   # the ribs reach round the side

box(40, 16, 4, 12, 4, PINK)
ARM = ["pppp", "pprp", "prrp", "prpp", "pppr", "pgpr", "pggr", "ppgp", "prpp", "prgp", "gggp", "rggg"]
for i, x0 in enumerate((40, 44, 48, 52)):
    draw(x0, 20, [row[i:] + row[:i] for row in ARM])

draw(48, 16, ["grgp", "ggpp", "rpgg", "gprg"])  # hands from the front, the arms are held out

box(0, 16, 4, 12, 4, PINK)
LEG = ["cccc", "cccc", "cccc", "DcDD", "gpgr", "gbrg", "rbpg", "gprg", "rppr", "pgpr", "hrph", "hhhh"]
for i, x0 in enumerate((0, 4, 8, 12)):
    draw(x0, 20, [row[i:] + row[:i] for row in LEG])
fill(4, 16, 4, 4, CLOTH)
fill(8, 16, 4, 4, HOOF)
# the skull half: a small sunken eye, bone up to the middle of the face, worn teeth
draw(8, 8, ["........", "........", "........", "1236....", "659.....", "..0.....", "..4.....", "78789..."])
draw(0, 8, ["........", "........", ".......4", "......53", "........", "......6.", ".....787", "........"])
img.save(FOLDER + "entity/zombie_pigman.png")

# ---- baby: the game's small zombie has its own, smaller layout ----
img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
box(3, 3, 6, 6, 6, PINK)
draw(9, 3, ["sgpppp", "sgpprp", "ssgppp", "ssgppp", "sssgpp", "sssgpp"])
draw(15, 3, ["gsgppp", "ggpppp", "rgpprp", "gppppp", "gpprpp", "ggpppp"])
draw(9, 9, [
    "sssgpp",
    "ssggpp",
    "kksgwk",
    "sSSSSp",
    "snSSng",
    "wdwgpp",
])
draw(3, 9, ["pprgss", "pggsss", "ppgssk", "prggss", "pgrgds", "gprrgg"])
draw(15, 9, ["pppppp", "pppprp", "pprppp", "pppppp", "gppprp", "ggpppp"])
draw(21, 9, ["pppppg", "ppprpp", "prpppp", "pppggp", "gppggr", "ggprgg"])
box(16, 16, 4, 5, 2, PINK)
draw(18, 18, ["ggrp", "bbgp", "grpp", "bbrg", "DDDD"])
draw(24, 18, ["pgbg", "prgg", "ppbg", "prrp", "DDDD"])
for x0 in (16, 22):
    draw(x0, 18, ["pg", "gr", "pg", "pp", "DD"])
for u in (28, 36):                       # arms
    box(u, 16, 2, 5, 2, PINK)
    draw(u, 18, ["pppppppp", "prppprpp", "ppgprppg", "gpggpprp", "ggrggpgg"])
for u in (0, 8):                         # legs
    box(u, 16, 2, 4, 2, PINK)
    draw(u, 18, ["cccccccc", "DcDDcDDc", "gprpgprp", "hhhhhhhh"])
    fill(u + 2, 16, 2, 2, CLOTH)
    fill(u + 4, 16, 2, 2, HOOF)
draw(9, 9, ["......", "......", "12....", ".9....", ".0....", "787..."])
draw(3, 9, ["......", "......", ".....4", "......", "....6.", "......"])
img.save(FOLDER + "entity/zombie_pigman_baby.png")

# ---- spawn egg, 16x16 ----
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
KEY["o"] = [(132, 60, 60), (121, 54, 55)]
draw(0, 0, [
    "......oooo......",
    ".....osgppo.....",
    "....ossgpppo....",
    "....osssgppo....",
    "...osssgppppo...",
    "...ossggppppo...",
    "..okksgpppwkpo..",
    "..okksgpppwkpo..",
    "..osssSSSSpppo..",
    "..ossgSSSSpppo..",
    "..ossgnSSnppgo..",
    "..orggSSSSpggo..",
    "...owdwdggpgo...",
    "...orgrgpppgo...",
    "....oorgppoo....",
    "......oooo......",
])
img.save(FOLDER + "item/zombie_pigman_spawn_egg.png")
print("saved")

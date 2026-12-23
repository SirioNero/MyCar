"""Roger for the status bar: ic_launcher_fg_roger in one colour, 24dp, its shapes a little bolder.

Writes app/src/main/res/drawable/ic_stat_roger.xml (or argv[1]) and, with argv[2], an SVG of the same
shapes to look at: python3 docs/icon/make_status_icon.py
The shapes are the app icon's own (108 units), drawn through one group that scales them into 24.
"""
import sys

S = 0.372                 # 59 units of icon (bone tip to bone tip) into 22 of the 24
CX, CY = 54.0, 54.2       # the middle of the icon's shapes
TX, TY = 12 - CX * S, 12 - CY * S

BONE_W = 6.0              # 5.2 in the app icon
KNOB_R = 3.4              # 3.0
SHACKLE_W = 5.6           # 5.0
EYE_R = 3.9               # 3.7
# The gap between the padlock and the bones (the flag's black ring in the app icon), a little wider.
RING = (29.8, 43.2, 78.2, 73.3, 9.2)   # x0, y0, x1, y1, corner

bones = ["M33,42 L75,72", "M75,42 L33,72"]
knobs = [(33.59, 39.11), (30.45, 43.50), (77.55, 70.50), (74.41, 74.89),
         (77.55, 43.50), (74.41, 39.11), (33.59, 74.89), (30.45, 70.50)]
def circle(cx, cy, r):
    return f"M{cx - r:.2f},{cy:.2f} a{r},{r} 0 1 0 {2 * r:.2f},0 a{r},{r} 0 1 0 {-2 * r:.2f},0 Z"
x0, y0, x1, y1, r = RING
# Everything but the ring: the whole square one way round, the ring the other (non-zero winding).
outside_ring = (f"M0,0 H108 V108 H0 Z M{x1 - r},{y0} H{x0 + r} A{r},{r} 0 0 0 {x0},{y0 + r} V{y1 - r} "
                f"A{r},{r} 0 0 0 {x0 + r},{y1} H{x1 - r} A{r},{r} 0 0 0 {x1},{y1 - r} V{y0 + r} "
                f"A{r},{r} 0 0 0 {x1 - r},{y0} Z")
shackle = "M45.5,46.5 V41.5 A8.5,8.5 0 0 1 62.5,41.5 V46.5"
body = ("M40,46.5 H68 A6,6 0 0 1 74,52.5 V64 A6,6 0 0 1 68,70 H40 A6,6 0 0 1 34,64 V52.5 A6,6 0 0 1 40,46.5 Z "
        "M54,55 A3.4,3.4 0 0 0 51.8,61 L50.8,66.2 H57.2 L56.2,61 A3.4,3.4 0 0 0 54,55 Z "
        + circle(44.5, 54.4, EYE_R) + " " + circle(63.5, 54.4, EYE_R))

def vector():
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<!-- Roger in the status bar (the small icon of myCar\'s own notifications): the shapes of',
           '     ic_launcher_fg_roger in one colour, a little bolder to read at that size. Android draws only its',
           '     alpha. The ring between the padlock and the bones is a gap, cut out of the bones by a clip.',
           '     Made by docs/icon/make_status_icon.py. -->',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="24dp"', '    android:height="24dp"',
           '    android:viewportWidth="24"', '    android:viewportHeight="24">',
           f'    <group android:scaleX="{S}" android:scaleY="{S}" android:translateX="{TX:.4f}" android:translateY="{TY:.4f}">',
           '        <group>',
           f'            <clip-path android:pathData="{outside_ring}"/>']
    for b in bones:
        out += [f'            <path android:pathData="{b}" android:strokeColor="#FFFFFFFF"',
                f'                android:strokeWidth="{BONE_W}" android:strokeLineCap="round"/>']
    for k in knobs:
        out += [f'            <path android:pathData="{circle(*k, KNOB_R)}" android:fillColor="#FFFFFFFF"/>']
    out += ['        </group>',
            f'        <path android:pathData="{shackle}" android:strokeColor="#FFFFFFFF"',
            f'            android:strokeWidth="{SHACKLE_W}" android:strokeLineCap="round"/>',
            f'        <path android:pathData="{body}" android:fillType="evenOdd" android:fillColor="#FFFFFFFF"/>',
            '    </group>', '</vector>', '']
    return "\n".join(out)

def svg(colour="#FFFFFF"):
    paths = "".join(f'<path d="{b}" stroke="{colour}" stroke-width="{BONE_W}" stroke-linecap="round" fill="none"/>' for b in bones)
    paths += "".join(f'<path d="{circle(*k, KNOB_R)}" fill="{colour}"/>' for k in knobs)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24">'
            f'<defs><clipPath id="c" clip-rule="nonzero"><path d="{outside_ring}"/></clipPath></defs>'
            f'<g transform="translate({TX:.4f},{TY:.4f}) scale({S})">'
            f'<g clip-path="url(#c)">{paths}</g>'
            f'<path d="{shackle}" stroke="{colour}" stroke-width="{SHACKLE_W}" stroke-linecap="round" fill="none"/>'
            f'<path d="{body}" fill-rule="evenodd" fill="{colour}"/></g></svg>')

if __name__ == "__main__":
    open(sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res/drawable/ic_stat_roger.xml", "w").write(vector())
    if len(sys.argv) > 2:
        open(sys.argv[2], "w").write(svg())

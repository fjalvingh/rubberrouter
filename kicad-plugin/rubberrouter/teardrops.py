"""Where KiCad's own teardrops would reach into an area closed to tracks (T126). Geometry only, no KiCad in
it: `plugin.py` (`teardrops_on`) takes the shapes from the board.

**This works round a fault of KiCad.** Its check takes a teardrop as a track, so one that reaches into a rule
area closed to tracks is an error ("Items not allowed"); but what draws the teardrops asks the rules for the
clearance only and never looks at such an area (`pcbnew/teardrop/`: 10.0.9, and the development version of
2027-01-02). When KiCad minds the areas itself, this module and its call can go.

A teardrop has its tip on the track, a length away from where the track crosses the edge of the pad, and its
base on the pad, cut to a width across the line from the tip to a point within the pad. `outline` gives the
convex shape round every corner KiCad may choose for it. It is larger than the teardrop, which takes only the two
outermost points of the base: one too many left off costs little, one too few is an error. Points are (x, y), in any one unit.
"""
import math


def _cut(poly, a, b):
    """The part of `poly` to the left of the line from a to b."""
    def side(p):
        return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])

    out = []
    for i, p in enumerate(poly):
        q = poly[(i + 1) % len(poly)]
        sp, sq = side(p), side(q)
        if sp >= 0:
            out.append(p)
        if (sp > 0 > sq) or (sp < 0 < sq):
            t = sp / (sp - sq)
            out.append((p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1])))
    return out


def common(poly, convex):
    """The part of `poly` inside `convex` (its corners counter-clockwise, as `hull` gives them)."""
    for i, a in enumerate(convex):
        if not poly:
            break
        poly = _cut(poly, a, convex[(i + 1) % len(convex)])
    return poly


def area(poly):
    return abs(sum(p[0] * q[1] - q[0] * p[1] for p, q in zip(poly, poly[1:] + poly[:1]))) / 2 if len(poly) > 2 else 0.0


def hull(points):
    """The convex hull, counter-clockwise."""
    points = sorted(set(points))
    if len(points) < 3:
        return points

    def half(ps):
        h = []
        for p in ps:
            while len(h) > 1 and (h[-1][1] - h[-2][1]) * (p[0] - h[-2][0]) - (h[-1][0] - h[-2][0]) * (p[1] - h[-2][1]) >= 0:
                h.pop()
            h.append(p)
        return h[:-1]

    return half(points) + half(points[::-1])


def crossing(poly, inside, outside):
    """Where the segment from `inside` to `outside` leaves `poly` for the last time, or None."""
    dx, dy = outside[0] - inside[0], outside[1] - inside[1]
    last = None
    for p, q in zip(poly, poly[1:] + poly[:1]):
        ex, ey = q[0] - p[0], q[1] - p[1]
        d = dx * ey - dy * ex
        if d == 0:
            continue
        t = ((p[0] - inside[0]) * ey - (p[1] - inside[1]) * ex) / d
        u = ((p[0] - inside[0]) * dy - (p[1] - inside[1]) * dx) / d
        if 0 <= t <= 1 and 0 <= u <= 1 and (last is None or t > last):
            last = t
    return None if last is None else (inside[0] + last * dx, inside[1] + last * dy)


def outline(pad, middle, path, more, track, length, width, least, round_pad):
    """What a teardrop keeps within, as a convex polygon; None where the track does not leave the pad.

    `pad` is the pad's (or via's) outline, `middle` its place; the track, `track` wide, runs along `path` from a
    point inside the pad (an arc as some points of it); `more` is the path of the track after it, from that
    one's end on, or empty. The teardrop is at most `length` long and `width` wide; `least` is the smaller side
    of the pad, `round_pad` whether it is a via or a round pad."""
    at = None
    for k in range(len(path) - 1, 0, -1):
        at = crossing(pad, path[k - 1], path[k])
        if at and math.dist(at, path[k]) > 0:
            break
    else:
        return None
    way = [at] + path[k:]
    v = _towards(way[0], way[1])
    short = length - sum(math.dist(p, q) for p, q in zip(way, way[1:]))
    if short > 0 and len(more) > 1:  # (KiCad goes on along one more track, if that does not turn more than 60 degrees)
        u, w = _towards(way[0], way[-1]), _towards(more[0], more[-1])
        if u[0] * w[0] + u[1] * w[1] >= 0.5:
            way += more[1:]
    tip, w, left = way[0], v, length
    for p, q in zip(way, way[1:]):
        d = math.dist(p, q)
        if d > 0:
            w = _towards(p, q)
            go = min(d, left)
            tip = (p[0] + w[0] * go, p[1] + w[1] * go)
            left -= go
            if left <= 0:
                break
    back = max((at[0] - middle[0]) * v[0] + (at[1] - middle[1]) * v[1], least / 2)
    end = (at[0] - v[0] * back, at[1] - v[1] * back)
    base = pad
    if not round_pad or width < least:
        a = _towards(end, tip)
        h = width / 2
        base = common(pad, hull([(p[0] + s * a[1] * h, p[1] - s * a[0] * h) for p in (tip, end) for s in (-1, 1)]))
    t = track / 2
    tips = [(tip[0] + s * w[1] * t, tip[1] - s * w[0] * t) for s in (-1, 1)]
    return hull(base + tips + [end])


def _towards(p, q):
    d = math.dist(p, q)
    return ((q[0] - p[0]) / d, (q[1] - p[1]) / d) if d else (0.0, 0.0)

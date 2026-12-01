"""Shape-quality metrics for the fat/muscle morphs.

A crease shows up as a large jump of the displacement field between neighbouring vertices;
a balloon shows up as an implausible total displacement. Both are reported per configuration so
that "looks wrong" becomes a number.
"""
import sys

import numpy as np

sys.path.insert(0, r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\tools")
from check_fsb2 import MASK_NAMES, Mesh  # noqa: E402

REGIONS = MASK_NAMES


def weights(mesh, sliders, mode="normalized", scale_pos=1.0, scale_neg=1.0):
    """sliders: dict name->0..1 (fat, sign decides heavy/skinny)."""
    n, r = mesh.v, mesh.r
    pos = np.zeros((n, r))
    neg = np.zeros((n, r))
    for name, v in sliders.items():
        k = REGIONS.index(name)
        if v >= 0:
            pos[:, k] = v
        else:
            neg[:, k] = -v
    m = mesh.mask
    if mode == "sum":
        wpos = (m * pos).sum(axis=1)
        wneg = (m * neg).sum(axis=1)
    else:
        den = np.maximum(m.sum(axis=1), 1e-4)
        cov = np.minimum(1.0, m.sum(axis=1))
        wpos = (m * pos).sum(axis=1) / den * cov
        wneg = (m * neg).sum(axis=1) / den * cov
    wpos = np.clip(wpos, 0, 1) * scale_pos
    wneg = np.clip(wneg, 0, 1) * scale_neg
    return wpos, wneg


def deform(mesh, wpos, wneg):
    p = mesh.pos.astype(np.float64)
    p = p + mesh.morph[0] * wpos[:, None] + mesh.morph[1] * wneg[:, None]
    return p


def crease_stats(mesh, pos):
    tri = mesh.idx
    v0, v1, v2 = pos[tri[:, 0]], pos[tri[:, 1]], pos[tri[:, 2]]
    fn = np.cross(v1 - v0, v2 - v0)
    area = np.linalg.norm(fn, axis=1) * 0.5
    L = np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-12)
    fn = fn / L
    first = {}
    pairs = []
    for f in range(len(tri)):
        for a, b in ((tri[f, 0], tri[f, 1]), (tri[f, 1], tri[f, 2]), (tri[f, 2], tri[f, 0])):
            key = (a, b) if a < b else (b, a)
            g = first.get(key)
            if g is None:
                first[key] = f
            else:
                pairs.append((g, f))
    ang = np.empty(len(pairs))
    tiny = np.empty(len(pairs), dtype=bool)
    for i, (g, f) in enumerate(pairs):
        d = float(np.clip(np.dot(fn[g], fn[f]), -1.0, 1.0))
        ang[i] = np.degrees(np.arccos(d))
        tiny[i] = min(area[g], area[f]) < 2e-6
    return ang, tiny


def report(label, mesh, sliders, mode, sp, sn, ref_angles=None, ref_pos=None):
    wpos, wneg = weights(mesh, sliders, mode, sp, sn)
    pos = deform(mesh, wpos, wneg)
    disp = np.linalg.norm(pos - mesh.pos, axis=1)
    ang, tiny = crease_stats(mesh, pos)
    bad = ~tiny
    added = ang - ref_angles[0]
    print("%-26s maxDisp=%5.1f p99=%5.1fcm | crease p99=%5.1f max=%5.1f | added p99=%5.1f max=%5.1f"
          " | #added>25°=%4d | #added>25°(无退化面)=%4d" % (
              label, disp.max() * 100, np.percentile(disp, 99) * 100,
              np.percentile(ang[bad], 99), ang[bad].max(),
              np.percentile(added[bad], 99), added[bad].max(),
              int((added[bad] > 25).sum()), int((added[bad & (ang < 179.0)] > 25).sum())))
    return pos, ang


if __name__ == "__main__":
    path = sys.argv[1]
    mesh = Mesh(path)
    print("mesh:", path, "verts", mesh.v)
    base = crease_stats(mesh, mesh.pos)
    base_ang = (base[0], base[1])
    print("BASE crease p99=%.1f max=%.1f  (degenerate-face edges: %d/%d)" % (
        np.percentile(base[0][base[1] == False], 99), base[0][base[1] == False].max(),
        int(base[1].sum()), len(base[1])))

    allout = {"abdomen": 1.0, "thigh": 1.0, "glute": 1.0, "upperarm": 1.0}
    for sp in (0.55, 0.40):
        report("ALL_FAT norm sp=%.2f" % sp, mesh, allout, "normalized", sp, 0.90, base_ang)
    for name in REGIONS:
        report("single %s" % name, mesh, {name: 1.0}, "normalized", 0.40, 0.90, base_ang)


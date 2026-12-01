"""Numeric checks for the FSB2 body binary: parse, stats, and a software rasteriser.

Because the agent has no visual output, every visual claim is verified by numbers:
coverage / silhouette bbox / mean colour, plus per-slider difference signatures.
"""
import json
import math
import struct
import sys

import numpy as np

ASSETS = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\app\src\main\assets\model3d"
MASK_NAMES = ["abdomen", "glute", "chest", "thigh", "calf", "upperarm", "forearm"]


class Mesh:
    def __init__(self, path):
        with open(path, "rb") as f:
            data = f.read()
        assert data[:4] == b"FSB2", "bad magic"
        v, i, m, r = struct.unpack_from("<4i", data, 4)
        o = 20
        self.v, self.i, self.m, self.r = v, i, m, r
        self.pos = np.frombuffer(data, dtype="<f4", count=v * 3, offset=o).reshape(v, 3).copy()
        o += v * 12
        self.nrm = np.frombuffer(data, dtype="<f4", count=v * 3, offset=o).reshape(v, 3).copy()
        o += v * 12
        self.uv = np.frombuffer(data, dtype="<f4", count=v * 2, offset=o).reshape(v, 2).copy()
        o += v * 8
        self.idx = np.frombuffer(data, dtype="<u4", count=i, offset=o).reshape(-1, 3).copy()
        o += i * 4
        self.morph = []
        for _ in range(m):
            self.morph.append(np.frombuffer(data, dtype="<f4", count=v * 3, offset=o).reshape(v, 3).copy())
            o += v * 12
        self.mask = np.frombuffer(data, dtype="u1", count=v * r, offset=o).reshape(v, r).astype(np.float32) / 255.0
        o += v * r
        self.meta = struct.unpack_from("<8f", data, o)
        assert o + 32 == len(data), "trailing bytes: %d vs %d" % (o + 32, len(data))

    def deformed(self, fat, slim, muscle):
        """fat/slim/muscle: dict mask-name -> signed weight in 0..1 units."""
        p = self.pos.copy()
        for name, w in fat.items():
            if abs(w) < 1e-4:
                continue
            k = MASK_NAMES.index(name)
            p += self.morph[0] * (self.mask[:, k:k + 1] * w)
        for name, w in slim.items():
            if abs(w) < 1e-4:
                continue
            k = MASK_NAMES.index(name)
            p += self.morph[1] * (self.mask[:, k:k + 1] * w)
        for name, w in muscle.items():
            if abs(w) < 1e-4:
                continue
            k = MASK_NAMES.index(name)
            p += self.nrm * (self.mask[:, k:k + 1] * w * MUSCLE_AMP[name])
        return p


MUSCLE_AMP = {"chest": 0.016, "upperarm": 0.011, "thigh": 0.012, "calf": 0.010,
              "abdomen": 0.006, "forearm": 0.008, "glute": 0.010}


def render(pos, width=360, height=440, yaw=-22.0, dist=3.75, fov=30.0, eye_y=0.98, target_y=0.90):
    """Reproduce the GLES camera; returns (rgb float array HxWx3 with alpha in [3], coverage mask)."""
    ry = math.radians(yaw)
    c, s = math.cos(ry), math.sin(ry)
    R = np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)
    p = pos.astype(np.float64) @ R.T

    eye = np.array([0.0, eye_y, dist])
    target = np.array([0.0, target_y, 0.0])
    fwd = target - eye
    fwd /= np.linalg.norm(fwd)
    right = np.cross(fwd, np.array([0.0, 1.0, 0.0]))
    right /= np.linalg.norm(right)
    upv = np.cross(right, fwd)

    rel = p - eye
    cam = np.stack([rel @ right, rel @ upv, rel @ fwd], axis=1)
    aspect = width / height
    f = 1.0 / math.tan(math.radians(fov) / 2)
    z = cam[:, 2]
    ok = z > 0.05
    ndc_x = (cam[:, 0] * f / aspect) / z
    ndc_y = (cam[:, 1] * f) / z
    sx = (ndc_x * 0.5 + 0.5) * width
    sy = (0.5 - ndc_y * 0.5) * height

    rgb = np.zeros((height, width, 3))
    cov = np.zeros((height, width), dtype=bool)
    zbuf = np.full((height, width), 1e9)

    tri = np.stack([sx, sy], axis=1)
    for t in range(len(idx_global)):
        a, b, cc = idx_global[t]
        if not (ok[a] and ok[b] and ok[cc]):
            continue
        x0, y0 = tri[a]
        x1, y1 = tri[b]
        x2, y2 = tri[cc]
        minx = max(int(math.floor(min(x0, x1, x2))), 0)
        maxx = min(int(math.ceil(max(x0, x1, x2))), width - 1)
        miny = max(int(math.floor(min(y0, y1, y2))), 0)
        maxy = min(int(math.ceil(max(y0, y1, y2))), height - 1)
        if minx > maxx or miny > maxy:
            continue
        den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(den) < 1e-9:
            continue
        xs = np.arange(minx, maxx + 1) + 0.5
        ys = np.arange(miny, maxy + 1) + 0.5
        gx, gy = np.meshgrid(xs, ys)
        l0 = ((y1 - y2) * (gx - x2) + (x2 - x1) * (gy - y2)) / den
        l1 = ((y2 - y0) * (gx - x2) + (x0 - x2) * (gy - y2)) / den
        l2 = 1.0 - l0 - l1
        inside = (l0 >= 0) & (l1 >= 0) & (l2 >= 0)
        if not inside.any():
            continue
        zz = l0 * z[a] + l1 * z[b] + l2 * z[cc]
        sub = zbuf[miny:maxy + 1, minx:maxx + 1]
        win = inside & (zz < sub)
        if not win.any():
            continue
        sub[win] = zz[win]
        n = (l0[..., None] * nrm_rot[a] + l1[..., None] * nrm_rot[b] + l2[..., None] * nrm_rot[cc])
        n /= np.maximum(np.linalg.norm(n, axis=2, keepdims=True), 1e-9)
        L1 = np.array([0.55, 0.85, 0.65]); L1 /= np.linalg.norm(L1)
        L2 = np.array([-0.65, 0.25, -0.75]); L2 /= np.linalg.norm(L2)
        d1 = np.maximum(n @ L1, 0)
        d2 = np.maximum(n @ L2, 0)
        shade = 0.20 + 0.80 * d1 + 0.22 * d2
        base = np.array([227, 181, 146]) / 255.0
        col = base[None, None, :] * shade[..., None]
        target_rgb = rgb[miny:maxy + 1, minx:maxx + 1]
        target_rgb[win] = col[win]
        cov[miny:maxy + 1, minx:maxx + 1] |= win
    return rgb, cov


def stats(rgb, cov, label):
    ys, xs = np.nonzero(cov)
    if len(xs) == 0:
        print("%s EMPTY RENDER" % label)
        return {}
    h, w = cov.shape
    bbox = dict(x0=int(xs.min()), x1=int(xs.max()), y0=int(ys.min()), y1=int(ys.max()))
    body = rgb[cov]
    info = dict(label=label, coverage=float(cov.mean()),
                bbox=bbox, aspect=float((bbox["x1"] - bbox["x0"]) / max(1, (bbox["y1"] - bbox["y0"]))),
                mean_rgb=[round(float(v), 3) for v in body.mean(axis=0)],
                centroid=[round(float(xs.mean()), 1), round(float(ys.mean()), 1)])
    print("%-14s cov=%.3f bbox=%s aspect=%.3f meanRGB=%s centroid=%s" % (
        label, info["coverage"], (bbox["x0"], bbox["y0"], bbox["x1"], bbox["y1"]), info["aspect"],
        info["mean_rgb"], info["centroid"]))
    return info


if __name__ == "__main__":
    which = sys.argv[1] if len(sys.argv) > 1 else "male"
    path = ASSETS + r"\body_%s.bin" % which
    mesh = Mesh(path)
    print("mesh %s: verts=%d tris=%d morphs=%d masks=%d meta=%s" % (
        which, mesh.v, len(mesh.idx), mesh.m, mesh.r, tuple(round(v, 3) for v in mesh.meta)))
    for k in range(mesh.m):
        d = mesh.morph[k]
        mag = np.linalg.norm(d, axis=1)
        print("  morph%d (%s): mean=%.3f p50=%.3f p99=%.3f max=%.3f  verts>0.30m=%d" % (
            k, "heavy" if k == 0 else "skinny", mag.mean(), np.median(mag), np.percentile(mag, 99),
            mag.max(), int((mag > 0.30).sum())))
    print("  bbox pos x=[%.3f,%.3f] y=[%.3f,%.3f] z=[%.3f,%.3f]" % (
        mesh.pos[:, 0].min(), mesh.pos[:, 0].max(), mesh.pos[:, 1].min(), mesh.pos[:, 1].max(),
        mesh.pos[:, 2].min(), mesh.pos[:, 2].max()))
    for k, nm in enumerate(MASK_NAMES):
        m = mesh.mask[:, k]
        on = m > 0.5
        if on.any():
            print("  mask %-8s n=%5d centroid x=%.1fcm y=%.1fcm z=%.1fcm" % (
                nm, int(on.sum()), mesh.pos[on, 0].mean() * 100, mesh.pos[on, 1].mean() * 100,
                mesh.pos[on, 2].mean() * 100))

    idx_global = mesh.idx
    nrm_rot = mesh.nrm
    base_rgb, base_cov = render(mesh.pos)
    stats(base_rgb, base_cov, "base")

    cases = [
        ("abdomen+", {"abdomen": 1.0}, {}, {}),
        ("glute+", {"glute": 1.0}, {}, {}),
        ("thigh+", {"thigh": 1.0}, {}, {}),
        ("arm_fat+", {"upperarm": 1.0, "forearm": 1.0}, {}, {}),
        ("abdomen-", {}, {"abdomen": 1.0}, {}),
        ("chest_muscle", {}, {}, {"chest": 1.0}),
        ("arm_muscle", {}, {}, {"upperarm": 1.0}),
        ("leg_muscle", {}, {}, {"thigh": 1.0, "calf": 1.0}),
    ]
    out = {"base": stats(base_rgb, base_cov, "base")}
    for name, fat, slim, mus in cases:
        pos = mesh.deformed(fat, slim, mus)
        rgb, cov = render(pos)
        diff = (np.abs(rgb - base_rgb).sum(axis=2) > 0.02) | (cov != base_cov)
        ys, xs = np.nonzero(diff)
        if len(xs) == 0:
            print("%-12s NO VISIBLE CHANGE" % name)
            out[name] = None
            continue
        h, w = cov.shape
        rel_y = ys.mean() / h
        # split by side to prove symmetry
        left = float((xs < w / 2).sum()) / len(xs)
        print("%-12s changed=%5d px  centroid=(%.0f,%.0f) relY=%.2f leftShare=%.2f" % (
            name, len(xs), xs.mean(), ys.mean(), rel_y, left))
        out[name] = dict(px=int(len(xs)), relY=round(rel_y, 3), leftShare=round(left, 3))
    print(json.dumps(out))

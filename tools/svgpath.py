# -*- coding: utf-8 -*-
"""字符级 SVG path 解析（正确处理圆弧紧凑标志位，如 a1.71 1.71 0 012.89 1.12）。"""
import re

NUM = re.compile(r"[-+]?(?:\d*\.\d+|\d+)(?:[eE][-+]?\d+)?")


class Scanner:
    def __init__(self, d):
        self.d = d
        self.i = 0

    def sep(self):
        while self.i < len(self.d) and self.d[self.i] in " ,\t\r\n":
            self.i += 1

    def peek_cmd(self):
        self.sep()
        if self.i < len(self.d) and self.d[self.i].isalpha():
            return self.d[self.i]
        return None

    def cmd(self):
        c = self.peek_cmd()
        if c:
            self.i += 1
        return c

    def num(self):
        self.sep()
        m = NUM.match(self.d, self.i)
        if not m:
            raise ValueError(f"期望数字，位置 {self.i}: {self.d[self.i:self.i + 14]!r}")
        self.i = m.end()
        return float(m.group())

    def flag(self):
        self.sep()
        if self.i < len(self.d) and self.d[self.i] in "01":
            v = self.d[self.i] == "1"
            self.i += 1
            return v
        raise ValueError(f"期望标志位，位置 {self.i}")


def _bez3(p0, p1, p2, p3, n=16):
    out = []
    for k in range(1, n + 1):
        t = k / n
        mt = 1 - t
        out.append((
            mt**3 * p0[0] + 3 * mt * mt * t * p1[0] + 3 * mt * t * t * p2[0] + t**3 * p3[0],
            mt**3 * p0[1] + 3 * mt * mt * t * p1[1] + 3 * mt * t * t * p2[1] + t**3 * p3[1],
        ))
    return out


def _bez2(p0, p1, p2, n=12):
    out = []
    for k in range(1, n + 1):
        t = k / n
        mt = 1 - t
        out.append((mt * mt * p0[0] + 2 * mt * t * p1[0] + t * t * p2[0],
                    mt * mt * p0[1] + 2 * mt * t * p1[1] + t * t * p2[1]))
    return out


def parse_path(d, arc_steps=10):
    sc = Scanner(d)
    subpaths, pts = [], []
    cur = (0.0, 0.0)
    start = (0.0, 0.0)
    prev_ctrl = None
    prev_cmd = None

    while True:
        sc.sep()
        if sc.i >= len(sc.d):
            break
        c = sc.cmd()
        if c is None:
            c = prev_cmd
            if c is None:
                break
        C = c.upper()
        rel = c.islower()

        if C == "Z":
            if pts:
                pts.append(start)
                subpaths.append(pts)
                pts = []
            cur = start
            prev_ctrl = None
            prev_cmd = c
            continue

        if C == "M":
            x, y = sc.num(), sc.num()
            if rel:
                x, y = cur[0] + x, cur[1] + y
            if pts:
                subpaths.append(pts)
            pts = [(x, y)]
            cur = start = (x, y)
            prev_ctrl = None
        elif C == "L":
            x, y = sc.num(), sc.num()
            if rel:
                x, y = cur[0] + x, cur[1] + y
            pts.append((x, y))
            cur = (x, y)
            prev_ctrl = None
        elif C == "H":
            x = sc.num()
            x = cur[0] + x if rel else x
            pts.append((x, cur[1]))
            cur = (x, cur[1])
            prev_ctrl = None
        elif C == "V":
            y = sc.num()
            y = cur[1] + y if rel else y
            pts.append((cur[0], y))
            cur = (cur[0], y)
            prev_ctrl = None
        elif C == "C":
            x1, y1 = sc.num(), sc.num()
            x2, y2 = sc.num(), sc.num()
            x, y = sc.num(), sc.num()
            if rel:
                x1, y1 = cur[0] + x1, cur[1] + y1
                x2, y2 = cur[0] + x2, cur[1] + y2
                x, y = cur[0] + x, cur[1] + y
            pts += _bez3(cur, (x1, y1), (x2, y2), (x, y))
            prev_ctrl = (x2, y2)
            cur = (x, y)
        elif C == "S":
            x2, y2 = sc.num(), sc.num()
            x, y = sc.num(), sc.num()
            if rel:
                x2, y2 = cur[0] + x2, cur[1] + y2
                x, y = cur[0] + x, cur[1] + y
            if prev_ctrl and prev_cmd and prev_cmd.upper() in ("C", "S"):
                x1, y1 = 2 * cur[0] - prev_ctrl[0], 2 * cur[1] - prev_ctrl[1]
            else:
                x1, y1 = cur
            pts += _bez3(cur, (x1, y1), (x2, y2), (x, y))
            prev_ctrl = (x2, y2)
            cur = (x, y)
        elif C == "Q":
            x1, y1 = sc.num(), sc.num()
            x, y = sc.num(), sc.num()
            if rel:
                x1, y1 = cur[0] + x1, cur[1] + y1
                x, y = cur[0] + x, cur[1] + y
            pts += _bez2(cur, (x1, y1), (x, y))
            prev_ctrl = (x1, y1)
            cur = (x, y)
        elif C == "T":
            x, y = sc.num(), sc.num()
            if rel:
                x, y = cur[0] + x, cur[1] + y
            if prev_ctrl and prev_cmd and prev_cmd.upper() in ("Q", "T"):
                x1, y1 = 2 * cur[0] - prev_ctrl[0], 2 * cur[1] - prev_ctrl[1]
            else:
                x1, y1 = cur
            pts += _bez2(cur, (x1, y1), (x, y))
            prev_ctrl = (x1, y1)
            cur = (x, y)
        elif C == "A":
            rx, ry = sc.num(), sc.num()
            rot = sc.num()
            large = sc.flag()
            sweep = sc.flag()
            x, y = sc.num(), sc.num()
            if rel:
                x, y = cur[0] + x, cur[1] + y
            # 圆弧用直线段近似（本图集圆弧都是小圆角）
            for k in range(1, arc_steps + 1):
                t = k / arc_steps
                pts.append((cur[0] + (x - cur[0]) * t, cur[1] + (y - cur[1]) * t))
            cur = (x, y)
            prev_ctrl = None
        else:
            # 未知命令：跳过
            prev_cmd = c
            continue

        prev_cmd = c

    if pts:
        subpaths.append(pts)
    return subpaths

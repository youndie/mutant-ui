#!/usr/bin/env python3
"""B-216: reads the motion bench's frames, from any host, by research D27, and prints a verdict a gesture.

    python3 scripts/motion-summary.py <frames.csv> [<frames.csv> ...]   one file a process, of one host
    python3 scripts/motion-summary.py --selftest                        frames made up to each verdict; part of `make check`

T is the median interval of the blank page's frames, a process at a time. An interval is read as a whole number of T, to
the nearest, and counts for a gesture where it overlaps its window, from its first event to 1000 ms after its last; of
the interval the first event falls in, what comes after it. The first gesture of a kind in a process is read apart. Exits 1
where a control does not read as it must, the page was hidden for a time, or Safari had it by plain http: then nothing else
in the file is to be believed.
"""
import sys
from collections import defaultdict
from statistics import median

WINDOW_NS = 1_000_000_000
NEEDED, PROCESSES = 60, 3
CONTROLS = ("Blank", "Late")


class Gesture:
    def __init__(self, kind, part, landed, start, last):
        self.kind, self.part, self.landed = kind, part, landed
        self.start, self.end = start, last + WINDOW_NS
        self.first = False
        self.intervals, self.work, self.collector = [], [], 0
        self.t = None

    def whole(self):
        return [int(i / self.t + 0.5) for i in self.intervals]

    def longest(self):
        return max(self.whole(), default=0)


def read(lines):
    about, gestures, frames = [], [], []
    for line in lines:
        line = line.rstrip("\n")
        if line.startswith("# "):
            about.append(line[2:])
        elif line.startswith("g,") and not line.startswith("g,id"):
            _, _, kind, part, landed, start, last = line.split(",")
            gestures.append(Gesture(kind, part, landed, int(start), int(last)))
        elif line.startswith("f,") and not line.startswith("f,gesture"):
            _, _, _, began, _, ended, collector = line.split(",")
            frames.append((int(began), int(ended), int(collector)))
    seen, at = set(), 1
    for g in gestures:
        g.first = g.kind not in seen
        seen.add(g.kind)
        while at < len(frames) and frames[at][0] <= g.start:
            at += 1
        i = at
        while i < len(frames) and frames[i - 1][0] < g.end:
            began, ended, collector = frames[i]
            before = frames[i - 1]
            # What a frame cost before the first event is not the gesture's; a stall that outlasts the window is.
            g.intervals.append(began - max(before[0], g.start))
            if ended >= 0:
                g.work.append(ended - began)
            if collector >= 0 and before[2] >= 0:
                g.collector += collector - before[2]
            i += 1
    blank = [i for g in gestures if g.kind == "Blank" for i in g.intervals]
    t = median(blank) if blank else None
    for g in gestures:
        g.t = t
    told = any(f[2] >= 0 for f in frames)
    return about, gestures, t, told


def at(values, share):
    """The value [share] of them do not exceed."""
    s = sorted(values)
    return s[min(len(s) - 1, max(0, -(-len(s) * share // 1).__int__() - 1))] if s else 0


def conditions(counted):
    """What of D27's first three conditions these gestures break."""
    longest = [g.longest() for g in counted]
    whole = [n for g in counted for n in g.whole()]
    broken = []
    if sum(n <= 2 for n in longest) < 0.95 * len(longest):
        broken.append("over 2 T in more than 5 %")
    if max(longest) > 3:
        broken.append("over 3 T")
    if sum(n >= 2 for n in whole) > 0.02 * len(whole):
        broken.append("missed over 2 %")
    return broken


def summary(runs):
    """The lines to print, and whether both controls read as they must."""
    out, sound, late_read = [], True, True
    by_kind = defaultdict(list)
    for name, (about, gestures, t, _) in runs:
        out += [f"# {name}"] + [f"#   {line}" for line in about]
        if t is None:
            return out + ["no blank page: nothing to take T from"], False
        out.append(f"#   T {t / 1e6:.2f} ms, {1e9 / t:.1f} Hz")
        for g in gestures:
            by_kind[g.kind].append(g)
        late = [g for g in gestures if g.kind == "Late"]
        caught = sum(g.longest() >= 2 for g in late)
        if not late or caught < len(late):
            sound = late_read = False
        if any(line.startswith("hidden ") and not line.startswith("hidden 0 ms") for line in about):
            sound = False
            out.append("#   VOID: the page was hidden, and a hidden page gets no frames")
        webkit = any(line.startswith("page ") and "Chrome/" not in line for line in about)
        if webkit and "not a secure page" in about:
            sound = False
            out.append("#   VOID: Safari runs a page of plain http without its JIT, some twenty times slower (B-252)")
        out.append(f"#   control, 1.5 T of busy-waiting in a frame: missed in {caught} of {len(late)}")
    told = all(run[3] for _, run in runs)
    out.append("")
    head = ("gesture", "counted", "longest p50", "p95", "max", "missed", "first", "work p50", "p95", "stopped", "verdict")
    row = "{:<25} {:>7} {:>12} {:>14} {:>14} {:>7} {:>14} {:>9} {:>6} {:>8}  {}"
    out.append(row.format(*head))

    def ms(ns, t):
        return f"{ns / 1e6:.1f} ({int(ns / t + 0.5)} T)"

    few, floor = [], []
    order = [k for k in by_kind if k not in CONTROLS]
    for kind in ["Blank"] + order + ["Late"]:
        all_of = by_kind[kind]
        # The control is not a gesture of the kit: its first is as good as the rest.
        counted = [g for g in all_of if not g.first or kind == "Late"]
        first = [g for g in all_of if g.first]
        if not counted:
            out.append(f"{kind:<25} {0:>7}  not measured: only first runs")
            few.append(kind)
            continue
        t = median(g.t for g in all_of)
        longest = [max(g.intervals, default=0) for g in counted]
        whole = [n for g in counted for n in g.whole()]
        work = [w for g in counted for w in g.work]
        firsts = max(first, key=lambda g: g.longest())
        lost = sum(g.landed == "no" for g in all_of)
        broken = conditions(counted)
        if firsts.longest() > 3:
            broken.append("first run over 3 T")
        if kind == "Blank":
            floor = conditions(counted)
            verdict = "the floor: " + ("holds" if not floor else ", ".join(floor))
        elif kind == "Late":
            verdict = "the control: " + ("missed, as it must be" if late_read else "NOT READ AS MISSED")
        else:
            verdict = "not held: " + ", ".join(broken) if broken else "held"
            if len(counted) < NEEDED:
                few.append(kind)
        if lost:
            verdict = f"void: {lost} of {len(all_of)} changed nothing"
            sound = sound and kind not in CONTROLS
        elif floor and kind not in CONTROLS:
            verdict = f"void by the floor ({verdict})"
        out.append(row.format(
            kind, len(counted), ms(at(longest, .5), t), ms(at(longest, .95), t), ms(max(longest), t),
            f"{100 * sum(n >= 2 for n in whole) / len(whole):.2f} %", ms(max(firsts.intervals, default=0), t),
            f"{at(work, .5) / 1e6:.1f}", f"{at(work, .95) / 1e6:.1f}",
            f"{sum(g.collector for g in counted) / len(counted) / 1e6:.1f}" if told else "-", verdict))
    out += ["", "longest: a gesture's longest interval, ms, as whole T; first: the longest of the first runs; work: the main",
            "thread's, ms a frame; stopped: by the collector, ms a gesture" + ("" if told else " (this host does not say)")]
    if len(runs) < PROCESSES or few:
        out.append(f"NOT A CELL of D27's matrix: {len(runs)} process(es) of {PROCESSES}, "
                   f"{len(few)} kind(s) under {NEEDED} counted gestures")
    return out, sound


def selftest():
    t = 16_666_667

    def run(slow=None, blank=None, late=2.0, landed="yes", gestures=70, before=None, hidden=0, page=()):
        """Frames at T; [slow] and [blank] say how long the nth interval of the gesture's or the blank page's windows is, in T;
        [before] is an interval that ends 0.1 ms after the gesture's first event."""
        g, f, now = [], [], 0
        f.append(f"f,,,{now},{now},{now + 2_000_000},-1")
        for n in range(gestures):
            for kind in ("Blank", "Pour", "Late"):
                stalls = before and kind == "Pour"
                start = now + int(t * before) - 100_000 if stalls else now + 1
                g.append(f"g,{len(g)},{kind},x,{landed if kind == 'Pour' else 'yes'},{start},{start + 40_000_000}")
                i = 0
                while now < start + 40_000_000 + WINDOW_NS:
                    long = {"Pour": slow, "Blank": blank}.get(kind)
                    factor = (long(n, i) if long else None) or 1
                    if stalls and i == 0:
                        factor = before
                    if kind == "Late" and i == 5:
                        factor = late
                    now += int(t * factor)
                    f.append(f"f,,,{now},{now},{now + 2_000_000},-1")
                    i += 1
        return [(f"p{p}", read([f"# hidden {hidden} ms of the run", *page] + g + f)) for p in range(3)]

    def verdict(runs):
        lines, sound = summary(runs)
        return next(line for line in lines if line.startswith("Pour")), sound, lines

    cases = [
        ("every frame in time", run(), "  held", True),
        ("2.4 T is two", run(lambda n, i: 2.4 if i == 3 else None), "  held", True),
        ("2.6 T is three, in every gesture", run(lambda n, i: 2.6 if i == 3 else None), "over 2 T in more than 5 %", True),
        ("three T in one of thirty", run(lambda n, i: 3 if i == 3 and n % 30 == 7 else None), "  held", True),
        ("a stall that ends as the touch comes", run(before=10), "  held", True),
        ("four T once", run(lambda n, i: 4 if i == 3 and n == 7 else None), "not held: over 3 T", True),
        ("four T in the first run alone", run(lambda n, i: 4 if i == 3 and n == 0 else None), "not held: first run over 3 T", True),
        ("three missed frames a gesture", run(lambda n, i: 2 if i in (3, 9, 20) else None), "not held: missed over 2 %", True),
        ("a touch that changed nothing", run(landed="no"), "void: 210 of 210", True),
        ("a blank page that stalls", run(blank=lambda n, i: 5 if i == 3 else None), "void by the floor", True),
        ("a late frame the reader does not see", run(late=1.0), "", False),
        ("a page hidden for a time", run(hidden=700), "", False),
        ("Safari by plain http", run(page=("# page 402x714 at 3x, Version/27.2 Safari/604.1", "# not a secure page")), "", False),
        ("Safari by https", run(page=("# page 402x714 at 3x, Version/27.2 Safari/604.1", "# a secure page")), "  held", True),
        ("Chrome by plain http", run(page=("# page 412x785 at 3x, Chrome/159.0.0.0", "# not a secure page")), "  held", True),
    ]
    for name, runs, expected, sound in cases:
        line, read_sound, _ = verdict(runs)
        assert expected in line and read_sound == sound, f"{name}: wanted {expected!r}, sound {sound}; got {line!r}, {read_sound}"
    assert "NOT A CELL" not in "\n".join(verdict(run())[2])
    assert "NOT A CELL" in "\n".join(verdict(run(gestures=20))[2])
    print(f"motion-summary: {len(cases) + 2} made-up runs read as they must")


if __name__ == "__main__":
    if sys.argv[1:] == ["--selftest"]:
        selftest()
        sys.exit(0)
    if not sys.argv[1:]:
        sys.exit(__doc__)
    runs = []
    for path in sys.argv[1:]:
        with open(path, encoding="utf-8") as file:
            runs.append((path.split("/")[-1], read(file)))
    lines, sound = summary(runs)
    print("\n".join(lines))
    sys.exit(0 if sound else 1)

# B-245: does reading a frame interval as a whole number of display intervals change a verdict, and which recorders need it?
# Run from the repository's root: python3 logs/b-245/whole-intervals.py
import csv, glob, statistics as st

def rows(f):
    return list(csv.DictReader(l for l in open(f) if not l.startswith('#')))

def verdict(rs, two, three):
    longest = [float(r['longest']) for r in rs]
    frames = list(rs[0])[-1]
    return (sum(x > two for x in longest) <= .05 * len(longest), max(longest) <= three,
            sum(int(r['missed']) for r in rs) / sum(int(r[frames]) for r in rs) <= .02)

T = 1000 / 60
n = changed = conditions = 0
for f in sorted(glob.glob('logs/b-151/*/gestures.csv')):
    loads = {}
    for r in rows(f):
        if int(r['round']) > 1: loads.setdefault(r[list(r)[1]], []).append(r)
    for name, rs in loads.items():
        a, b = verdict(rs, 33.4, 50), verdict(rs, 2.5 * T, 3.5 * T)
        n += 1; changed += all(a) != all(b); conditions += a != b
        if a != b: print(f"{f.split('/')[2]} {name}: (p95, max, missed) {a} as written, {b} in whole intervals, longest {max(float(r['longest']) for r in rs)} ms")
print(f'B-151: {n} loads, {changed} verdicts changed, {conditions} with a condition changed')
for host, f, col, ms in [('iOS simulator', 'ios-sim-frames.csv', 'interval_ns', 1e6), ('Chrome, macOS', 'chrome-mac/frames.csv', 'interval', 1),
                         ('Chrome, Pixel 6a', 'chrome-pixel/frames.csv', 'interval', 1), ('JVM, macOS', 'jvm/frames.csv', 'interval_ms', 1)]:
    scenes = {}
    for r in rows('logs/b-138/2026-11-19-' + f): scenes.setdefault(r['scene'], []).append(float(r[col]) / ms)
    print(f'B-138, {host}: intervals more than 0.1 T from a whole number of them')
    for s, v in scenes.items():
        v = [x for x in v if 0 < x < 5 * T]
        print(f'  {s:17} {100 * sum(abs(x / T - round(x / T)) > .1 for x in v) / len(v):5.1f} %  median {st.median(v):.2f} ms')

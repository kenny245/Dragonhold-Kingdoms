"""Reproduce the old atlas conflict. The two counts measure index entries, never loaded chunks."""
from itertools import combinations
from pathlib import Path


def coverage(rows, radius):
    slots = {}
    for h, t, x, _, z, _ in rows:
        if h == 0:
            continue
        r = 45 if h > 7 else (radius, 39, 30)[t]
        slots[h, t] = {(i, j) for i in range((x-r)//16, (x+r)//16+1)
                       for j in range((z-r)//16, (z+r)//16+1)}
    total = sum(len(slots[h, 0]) for h in range(1, 8))
    overlaps = [(a, b, len(slots[a] & slots[b])) for a, b in combinations(slots, 2)
                if slots[a] & slots[b]]
    return total, overlaps


if __name__ == '__main__':
    data = Path(__file__).resolve().parents[1]/'src/resources/realm/kingdoms/northwind.tsv'
    rows = [tuple(map(int, s.split())) for s in data.read_text(encoding='utf8').splitlines()
            if s.strip() and not s.lstrip().startswith('#')]
    small, large = (coverage(rows, r) for r in (60, 303))
    print('Old radius 60', small, 'Naive radius 303', large)
    assert small == (489, [])
    assert large == (10453, [((1, 0), (1, 1), 36), ((5, 0), (5, 1), 30), ((6, 0), (6, 1), 12)])

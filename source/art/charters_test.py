"""Run from source with python -B art/charters_test.py. No resource or world writes."""
from collections import Counter
from io import BytesIO
import struct
import unittest

from charters import DEFAULT_HOUSES, compile_house, encode, production
from cityplan import BorderPlan, Mark, make
from livery import DATA


class Charters(unittest.TestCase):
    def test_originals(self):
        for h in range(8):
            out = BytesIO()
            BorderPlan(h).write(out)
            self.assertEqual(out.getvalue(), (DATA/'border'/f'{h}.dkf').read_bytes(), h)

    def test_reader(self):
        # Independently consume the Java Charter and CityPlan.readPoints field order.
        for h in DEFAULT_HOUSES:
            source = make(h, 'border')
            stream = BytesIO(compile_house(h))

            def read(fmt):
                record = struct.Struct('>'+fmt)
                return record.unpack(stream.read(record.size))

            def text():
                return stream.read(read('H')[0]).decode('ascii')

            self.assertEqual(read('4sB'), (b'DKF3', 5))
            for rank, post in zip((1, 4, 4, 5, 5), source.posts):
                self.assertEqual(read('7b'), (rank, *post))
            self.assertEqual(read('B'), (6,))
            for rank, (job, *coords) in zip(source.cabin, source.beds):
                self.assertEqual((text(), read('8b')), (job, (rank, *coords)))
            palette = [text() for _ in range(read('H')[0])]
            cells = {}
            for _ in range(read('H')[0]):
                x, z, first, count = read('bbBB')
                ranks = []
                for _ in range(count):
                    phase, y, index = read('BBH')
                    key = x, y, z
                    self.assertNotIn(key, cells)
                    self.assertEqual(phase, source.log[key])
                    cells[key] = palette[index]
                    ranks.append(phase)
                self.assertEqual(first, min(ranks))
            self.assertEqual(source.cells.keys()-cells.keys(), {(-4, 1, z) for z in range(7, 16)})
            for z in range(7, 16):
                self.assertEqual(cells[-4, 0, z], 'water')
            points = []
            for _ in range(read('H')[0]):
                kind, key, profile, district = text(), text(), text(), text()
                at, stand, (phase,) = read('3h'), read('3h'), read('B')
                points.append(Mark(kind, key, at, profile, stand, district, phase))
            self.assertEqual(stream.read(), b'')
            self.assertEqual(len(points), len({m.id for m in points}))
            self.assertEqual(points[:-26], list(source.markers.values()))
            work = points[-26:]
            self.assertEqual(Counter(m.profile for m in work), {'crop': 18, 'log': 4, 'quarry': 4})
            for m in work:
                self.assertEqual((m.kind, m.stand, m.phase), ('work', m.at, source.log[m.at]))
                self.assertEqual(cells[m.at], source.cells[m.at])

    def test_decoration(self):
        old, plan = BorderPlan(3), make(3, 'border')
        original = production(old, plan)
        plan.rank = 3
        plan.set(5, 3, 9, 'oak_log axis=y')
        plan.set(-4, 1, 7, 'oak_planks')
        self.assertEqual(production(old, plan), original)
        self.assertEqual(plan.get(-4, 1, 7), 'oak_planks')

    def test_damage(self):
        # The last two regressions formerly depended on untouched natural ground.
        for h, rank, damage, expected in (
                (3, 2, lambda p: p.set(-3, 0, 7, 'water'), 'farmland'),
                (3, 3, lambda p: p.set(5, 3, 7, 'stone'), 'production'),
                (7, 3, lambda p: p.set(12, 1, 17, None), 'production'),
                (3, 2, lambda p: p.set(-13, 1, 14, None), 'bed'),
                (7, 2, lambda p: p.set(-14, 1, 8, 'bricks'), 'workstation'),
                (3, 5, lambda p: p.posts.pop(), 'patrols'),
                (7, 1, lambda p: p.set(-4, 1, -3, 'chest facing=north'), 'chest facing'),
                (7, 6, lambda p: p.set(-4, 2, -3, 'stone'), 'chest'),
                (3, 6, lambda p: p.set(-7, 1, 4, 'stone'), 'harvest_market'),
                (3, 3, lambda p: p.post(9, 18, 1, 4, 'dark_oak_log axis=y'), 'work_quarry'),
                (7, 5, lambda p: p.set(-18, 0, 18, None), 'farm_meal')):
            with self.subTest(house=h, rank=rank, error=expected):
                plan = make(h, 'border')
                plan.rank = rank
                damage(plan)
                with self.assertRaisesRegex(ValueError, expected):
                    encode(BorderPlan(h), plan)


if __name__ == '__main__':
    unittest.main()
